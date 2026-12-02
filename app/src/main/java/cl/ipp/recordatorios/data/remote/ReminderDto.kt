package cl.ipp.recordatorios.data.remote

data class ReminderDto(
    val id: String,
    val title: String,
    val description: String?,
    val category: String,
    val priority: String,
    val status: String,
    val createdAt: Long,
    val updatedAt: Long
)
