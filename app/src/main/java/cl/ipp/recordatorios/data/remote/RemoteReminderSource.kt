package cl.ipp.recordatorios.data.remote

enum class RemoteError(val message: String, val stopsSync: Boolean) {
    PERMISSION_DENIED("El servicio no permitió la operación", false),
    INVALID_DATA("El servicio rechazó los datos del recordatorio", false),
    UNAUTHENTICATED("La sesión ya no es válida", true),
    SERVER("El servicio respondió con un error", true),
    TIMEOUT("El servicio tardó demasiado en responder", true),
    NO_CONNECTION("Sin conexión con el servicio", true)
}

sealed interface RemoteResult<out T> {
    data class Success<T>(val value: T) : RemoteResult<T>
    data class Failure(val error: RemoteError) : RemoteResult<Nothing>
}

interface RemoteReminderSource {
    suspend fun fetchAll(uid: String): RemoteResult<List<ReminderDto>>
    suspend fun upsert(uid: String, reminder: ReminderDto): RemoteResult<Unit>
    suspend fun delete(uid: String, id: String): RemoteResult<Unit>
}
