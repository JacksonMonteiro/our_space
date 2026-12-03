package space.jacksonmonteiro.ourspace.features.timers.domain

/** Uma duração reutilizável. Prazo e execução existem apenas durante a contagem. */
internal data class Timer(
    val id: String,
    val name: String,
    val durationMs: Long,
    val remainingMs: Long = durationMs,
    val deadlineMs: Long? = null,
    val runId: String? = null,
) {
    /** Calcula o saldo sem persistir os segundos exibidos. */
    fun remainingAt(nowMs: Long): Long =
        deadlineMs?.let { (it - nowMs).coerceIn(0, durationMs) } ?: remainingMs
}
