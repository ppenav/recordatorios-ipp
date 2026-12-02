package cl.ipp.recordatorios

import cl.ipp.recordatorios.data.ReminderRepository
import cl.ipp.recordatorios.data.SyncState
import cl.ipp.recordatorios.model.Reminder
import cl.ipp.recordatorios.model.ReminderDraft
import cl.ipp.recordatorios.model.Status
import cl.ipp.recordatorios.model.SyncStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map

class FakeReminderRepository : ReminderRepository {

    val reminders = MutableStateFlow<List<Reminder>>(emptyList())
    var failOnSave = false

    override val syncState: StateFlow<SyncState> = MutableStateFlow(SyncState.Idle)

    override fun observeReminders(): Flow<List<Reminder>> = reminders

    override fun observeReminder(id: String): Flow<Reminder?> = reminders.map { list -> list.find { it.id == id } }

    override suspend fun create(draft: ReminderDraft): String {
        if (failOnSave) throw IllegalStateException()
        val id = "r${reminders.value.size + 1}"
        reminders.value = reminders.value + draft.toReminder(id)
        return id
    }

    override suspend fun update(id: String, draft: ReminderDraft) {
        if (failOnSave) throw IllegalStateException()
        reminders.value = reminders.value.map { if (it.id == id) draft.toReminder(id) else it }
    }

    override suspend fun setStatus(id: String, status: Status) {
        reminders.value = reminders.value.map { if (it.id == id) it.copy(status = status) else it }
    }

    override suspend fun delete(id: String) {
        reminders.value = reminders.value.filterNot { it.id == id }
    }

    override fun requestSync() = Unit

    override suspend fun syncNow(): Boolean = true

    override suspend fun clearLocalSession() {
        reminders.value = emptyList()
    }

    override suspend fun tryReadAccount(uid: String): String = "Lectura rechazada"

    private fun ReminderDraft.toReminder(id: String) = Reminder(
        id = id,
        title = title,
        category = category,
        priority = priority,
        status = Status.Pending,
        description = description,
        syncStatus = SyncStatus.PENDING
    )
}
