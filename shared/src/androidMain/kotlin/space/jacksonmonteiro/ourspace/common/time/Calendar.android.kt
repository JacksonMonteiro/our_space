package space.jacksonmonteiro.ourspace.common.time

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** Formata a data corrente no fuso do espaço, inclusive nas APIs 24 e 25. */
internal actual fun todayIn(timeZone: String): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        this.timeZone = TimeZone.getTimeZone(timeZone)
    }.format(Date())

/** Fuso atual do dispositivo. */
internal actual fun deviceTimeZone(): String = TimeZone.getDefault().id
