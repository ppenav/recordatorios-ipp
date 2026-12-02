package cl.ipp.recordatorios

import android.app.Application
import android.content.Context
import cl.ipp.recordatorios.data.OfflineFirstReminderRepository
import cl.ipp.recordatorios.data.ReminderRepository
import cl.ipp.recordatorios.data.auth.AuthRepository
import cl.ipp.recordatorios.data.auth.FirebaseAuthRepository
import cl.ipp.recordatorios.data.auth.SessionState
import cl.ipp.recordatorios.data.local.AppDatabase
import cl.ipp.recordatorios.data.network.ConnectivityObserver
import cl.ipp.recordatorios.data.preferences.PreferencesRepository
import cl.ipp.recordatorios.data.preferences.userPreferencesStore
import cl.ipp.recordatorios.data.remote.FirestoreReminderSource
import cl.ipp.recordatorios.data.work.SyncWorker
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MemoryCacheSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch

class AppContainer(context: Context) {

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val connectivity = ConnectivityObserver(context)

    private val firestore = FirebaseFirestore.getInstance().apply {
        firestoreSettings = FirebaseFirestoreSettings.Builder()
            .setLocalCacheSettings(MemoryCacheSettings.newBuilder().build())
            .build()
    }

    val authRepository: AuthRepository = FirebaseAuthRepository(
        auth = FirebaseAuth.getInstance(),
        marker = context.getSharedPreferences("sesion", Context.MODE_PRIVATE)
    )

    val preferencesRepository = PreferencesRepository(context.userPreferencesStore)

    val reminderRepository: ReminderRepository = OfflineFirstReminderRepository(
        dao = AppDatabase.getInstance(context).reminderDao(),
        remote = FirestoreReminderSource(firestore),
        auth = authRepository,
        preferences = preferencesRepository,
        scope = applicationScope,
        isOnline = connectivity::isOnlineNow
    )

    fun start() {
        applicationScope.launch { authRepository.verifySession() }
        applicationScope.launch {
            combine(authRepository.session, connectivity.isOnline) { session, online ->
                (session as? SessionState.SignedIn)?.uid to online
            }
                .distinctUntilChanged()
                .filter { (uid, online) -> uid != null && online }
                .collect { reminderRepository.requestSync() }
        }
    }
}

class RecordatoriosApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.start()
        SyncWorker.schedule(this)
    }
}
