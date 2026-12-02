package cl.ipp.recordatorios.data.remote

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreException.Code
import com.google.firebase.firestore.Source
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout

class FirestoreReminderSource(
    private val firestore: FirebaseFirestore,
    private val timeoutMillis: Long = 8_000
) : RemoteReminderSource {

    private fun reminders(uid: String) = firestore.collection("users").document(uid).collection("reminders")

    override suspend fun fetchAll(uid: String): RemoteResult<List<ReminderDto>> = call {
        reminders(uid).get(Source.SERVER).await().documents.mapNotNull { it.toDto() }
    }

    override suspend fun upsert(uid: String, reminder: ReminderDto): RemoteResult<Unit> = call {
        reminders(uid).document(reminder.id).set(reminder.toMap()).await()
        Unit
    }

    override suspend fun delete(uid: String, id: String): RemoteResult<Unit> = call {
        reminders(uid).document(id).delete().await()
        Unit
    }

    private suspend fun <T> call(block: suspend () -> T): RemoteResult<T> =
        try {
            RemoteResult.Success(withTimeout(timeoutMillis) { block() })
        } catch (e: TimeoutCancellationException) {
            RemoteResult.Failure(RemoteError.TIMEOUT)
        } catch (e: FirebaseFirestoreException) {
            RemoteResult.Failure(e.code.toRemoteError())
        }

    private fun Code.toRemoteError(): RemoteError = when (this) {
        Code.PERMISSION_DENIED -> RemoteError.PERMISSION_DENIED
        Code.INVALID_ARGUMENT, Code.FAILED_PRECONDITION -> RemoteError.INVALID_DATA
        Code.UNAUTHENTICATED -> RemoteError.UNAUTHENTICATED
        Code.UNAVAILABLE -> RemoteError.NO_CONNECTION
        Code.DEADLINE_EXCEEDED -> RemoteError.TIMEOUT
        else -> RemoteError.SERVER
    }

    private fun ReminderDto.toMap(): Map<String, Any?> = mapOf(
        "id" to id,
        "title" to title,
        "description" to description,
        "category" to category,
        "priority" to priority,
        "status" to status,
        "createdAt" to createdAt,
        "updatedAt" to updatedAt
    )

    private fun DocumentSnapshot.toDto(): ReminderDto? {
        return ReminderDto(
            id = getString("id") ?: return null,
            title = getString("title") ?: return null,
            description = getString("description"),
            category = getString("category") ?: return null,
            priority = getString("priority") ?: return null,
            status = getString("status") ?: return null,
            createdAt = getLong("createdAt") ?: return null,
            updatedAt = getLong("updatedAt") ?: return null
        )
    }
}
