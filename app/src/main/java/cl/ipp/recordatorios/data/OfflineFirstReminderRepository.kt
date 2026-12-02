package cl.ipp.recordatorios.data

import cl.ipp.recordatorios.data.auth.AuthRepository
import cl.ipp.recordatorios.data.auth.SessionState
import cl.ipp.recordatorios.data.local.PendingAction
import cl.ipp.recordatorios.data.local.ReminderDao
import cl.ipp.recordatorios.data.local.ReminderEntity
import cl.ipp.recordatorios.data.preferences.PreferencesRepository
import cl.ipp.recordatorios.data.preferences.SortOrder
import cl.ipp.recordatorios.data.remote.RemoteError
import cl.ipp.recordatorios.data.remote.RemoteReminderSource
import cl.ipp.recordatorios.data.remote.RemoteResult
import cl.ipp.recordatorios.model.Reminder
import cl.ipp.recordatorios.model.ReminderDraft
import cl.ipp.recordatorios.model.Status
import cl.ipp.recordatorios.model.SyncStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import java.util.UUID

@OptIn(ExperimentalCoroutinesApi::class)
class OfflineFirstReminderRepository(
    private val dao: ReminderDao,
    private val remote: RemoteReminderSource,
    private val auth: AuthRepository,
    private val preferences: PreferencesRepository,
    private val scope: CoroutineScope,
    private val isOnline: () -> Boolean
) : ReminderRepository {

    private val syncMutex = Mutex()

    @Volatile
    private var syncRequested = false

    private val _syncState = MutableStateFlow<SyncState>(SyncState.Idle)
    override val syncState: StateFlow<SyncState> = _syncState.asStateFlow()

    private val currentUid: String?
        get() = (auth.session.value as? SessionState.SignedIn)?.uid

    private val sessionUid: Flow<String?> = auth.session.map { (it as? SessionState.SignedIn)?.uid }

    override fun observeReminders(): Flow<List<Reminder>> =
        combine(sessionUid, preferences.preferences) { uid, prefs -> uid to prefs }
            .flatMapLatest { (uid, prefs) ->
                if (uid == null) {
                    flowOf(emptyList())
                } else {
                    dao.observeVisible(uid, prefs.showCompleted).map { entities ->
                        entities.map { it.toDomain() }.sortedWith(prefs.sortOrder.comparator())
                    }
                }
            }

    override fun observeReminder(id: String): Flow<Reminder?> =
        sessionUid.flatMapLatest { uid ->
            if (uid == null) flowOf(null) else dao.observeById(uid, id).map { it?.toDomain() }
        }

    override suspend fun create(draft: ReminderDraft): String {
        val uid = requireUid()
        val now = System.currentTimeMillis()
        val entity = ReminderEntity(
            id = UUID.randomUUID().toString(),
            ownerUid = uid,
            title = draft.title,
            description = draft.description,
            category = draft.category.code,
            priority = draft.priority.code,
            status = Status.Pending.code,
            createdAt = now,
            updatedAt = now,
            syncStatus = SyncStatus.PENDING.name,
            pendingAction = PendingAction.CREATE.name,
            isDeleted = false,
            lastError = null
        )
        dao.insert(entity)
        requestSync()
        return entity.id
    }

    override suspend fun update(id: String, draft: ReminderDraft) = modify(id) {
        it.copy(
            title = draft.title,
            description = draft.description,
            category = draft.category.code,
            priority = draft.priority.code
        )
    }

    override suspend fun setStatus(id: String, status: Status) = modify(id) { it.copy(status = status.code) }

    override suspend fun delete(id: String) {
        val uid = requireUid()
        val current = dao.getById(uid, id) ?: return
        if (current.pendingAction == PendingAction.CREATE.name) {
            dao.deleteById(uid, id)
            return
        }
        dao.update(
            current.copy(
                isDeleted = true,
                updatedAt = System.currentTimeMillis(),
                syncStatus = SyncStatus.PENDING.name,
                pendingAction = PendingAction.DELETE.name
            )
        )
        requestSync()
    }

    override fun requestSync() {
        syncRequested = true
        scope.launch { runSync() }
    }

    override suspend fun syncNow(): Boolean {
        syncRequested = true
        runSync()
        return _syncState.value !is SyncState.Failed
    }

    override suspend fun clearLocalSession() {
        val uid = currentUid ?: return
        dao.deleteSynced(uid)
        _syncState.value = SyncState.Idle
    }

    override suspend fun tryReadAccount(uid: String): String =
        when (val result = remote.fetchAll(uid)) {
            is RemoteResult.Success -> "Lectura permitida: ${result.value.size} recordatorios"
            is RemoteResult.Failure -> "Lectura rechazada: ${result.error.message}"
        }

    private fun requireUid(): String = currentUid ?: throw IllegalStateException("Sin sesión activa")

    private suspend fun modify(id: String, change: (ReminderEntity) -> ReminderEntity) {
        val uid = requireUid()
        val current = dao.getById(uid, id) ?: return
        val action = if (current.pendingAction == PendingAction.CREATE.name) PendingAction.CREATE else PendingAction.UPDATE
        dao.update(
            change(current).copy(
                updatedAt = System.currentTimeMillis(),
                syncStatus = SyncStatus.PENDING.name,
                pendingAction = action.name,
                lastError = null
            )
        )
        requestSync()
    }

    private suspend fun runSync() {
        if (!syncMutex.tryLock()) return
        var failed = false
        try {
            while (syncRequested && !failed) {
                syncRequested = false
                val uid = currentUid ?: break
                if (!isOnline()) {
                    _syncState.value = SyncState.Failed(RemoteError.NO_CONNECTION.message)
                    failed = true
                    break
                }
                _syncState.value = SyncState.Syncing
                val error = pushPending(uid) ?: pullRemote(uid)
                failed = error != null
                _syncState.value = if (error == null) SyncState.Synced(System.currentTimeMillis()) else SyncState.Failed(error.message)
                if (error == RemoteError.UNAUTHENTICATED) auth.invalidateSession()
            }
        } finally {
            syncMutex.unlock()
        }
        if (syncRequested && !failed) runSync()
    }

    private suspend fun pushPending(uid: String): RemoteError? {
        var firstError: RemoteError? = null
        for (entity in dao.getPending(uid)) {
            val deleting = entity.pendingAction == PendingAction.DELETE.name
            val result: RemoteResult<Unit> =
                if (deleting) remote.delete(uid, entity.id) else remote.upsert(uid, entity.toDto())
            when (result) {
                is RemoteResult.Success ->
                    if (deleting) dao.deleteById(uid, entity.id) else dao.markSynced(uid, entity.id, entity.updatedAt)
                is RemoteResult.Failure -> {
                    if (result.error != RemoteError.NO_CONNECTION) dao.markFailed(uid, entity.id, result.error.message)
                    if (firstError == null) firstError = result.error
                    if (result.error.stopsSync) return result.error
                }
            }
        }
        return firstError
    }

    private suspend fun pullRemote(uid: String): RemoteError? =
        when (val result = remote.fetchAll(uid)) {
            is RemoteResult.Failure -> result.error
            is RemoteResult.Success -> {
                val valid = result.value.filter { it.isValid() }
                valid.forEach { dto ->
                    val local = dao.getById(uid, dto.id)
                    val canReplace = local == null ||
                        (local.pendingAction == PendingAction.NONE.name && dto.updatedAt >= local.updatedAt)
                    if (canReplace) dao.upsert(dto.toEntity(uid))
                }
                dao.deleteSyncedNotIn(uid, valid.map { it.id })
                null
            }
        }

    private fun SortOrder.comparator(): Comparator<Reminder> = when (this) {
        SortOrder.NEWEST -> compareByDescending { it.createdAt }
        SortOrder.PRIORITY -> compareByDescending<Reminder> { it.priority.weight }.thenByDescending { it.createdAt }
        SortOrder.TITLE -> compareBy { it.title.lowercase() }
    }
}
