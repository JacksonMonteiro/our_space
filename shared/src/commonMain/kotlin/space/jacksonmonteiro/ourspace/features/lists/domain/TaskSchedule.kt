package space.jacksonmonteiro.ourspace.features.lists.domain

import kotlinx.datetime.LocalDate

/** Tipo de recorrência persistido no Firestore. */
internal enum class Recurrence(val wire: String, val interval: Int?) {
    Once("once", null),
    Weekly("weekly", 7),
    Every30Days("every30Days", 30),
    Every60Days("every60Days", 60),
    Custom("custom", null);

    companion object {
        /** Recupera uma recorrência persistida ou selecionada no formulário. */
        fun fromWire(value: String) = entries.first { it.wire == value }
    }
}

/** Regra de agendamento baseada em dias de calendário do espaço. */
internal data class TaskSchedule(val recurrence: Recurrence, val date: String?, val intervalDays: Int? = null) {
    private val start = date?.let {
        require(Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}").matches(it)) { "Use o formato AAAA-MM-DD." }
        runCatching { LocalDate.parse(it) }.getOrElse { error("Informe uma data válida.") }
    }

    private val interval = recurrence.interval ?: intervalDays

    init {
        require(if (recurrence == Recurrence.Custom) intervalDays in 1..365 else intervalDays == null) {
            "Informe um intervalo de 1 a 365 dias para a recorrência personalizada."
        }
        require(recurrence == Recurrence.Once || start != null) { "Informe o primeiro vencimento." }
    }

    val weekday: Int? get() = if (recurrence == Recurrence.Weekly) start?.dayOfWeek?.ordinal?.plus(1) else null

    /** Retorna a primeira data programada após o dia da conclusão. */
    fun nextAfter(completionDate: String): String? {
        val interval = interval ?: return null
        val anchor = checkNotNull(start).toEpochDays()
        val elapsed = LocalDate.parse(completionDate).toEpochDays() - anchor
        val steps = if (elapsed < 0) 0 else elapsed / interval + 1
        return LocalDate.fromEpochDays(anchor + steps * interval).toString()
    }

    /** Retorna a data programada mais recente menor ou igual à data informada. */
    fun lastOnOrBefore(date: String): String? {
        val interval = interval ?: return null
        val anchor = checkNotNull(start).toEpochDays()
        val elapsed = LocalDate.parse(date).toEpochDays() - anchor
        if (elapsed < 0) return null
        return LocalDate.fromEpochDays(anchor + elapsed / interval * interval).toString()
    }
}

/** Dados editáveis do item. Um agendamento nulo preserva a ocorrência atual ao editar. */
internal data class TaskInput(val title: String, val categoryId: String?, val schedule: ScheduleInput?)

/** Entrada de calendário validada antes de gravar. */
internal data class ScheduleInput(val recurrence: Recurrence, val date: String?, val intervalDays: Int? = null) {
    /** Valida a data e materializa a regra. */
    fun validate() = TaskSchedule(recurrence, date, intervalDays)
}
