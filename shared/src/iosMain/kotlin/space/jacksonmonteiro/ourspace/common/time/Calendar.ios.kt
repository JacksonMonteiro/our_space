package space.jacksonmonteiro.ourspace.common.time

import platform.Foundation.NSDate
import platform.Foundation.NSDateFormatter
import platform.Foundation.NSLocale
import platform.Foundation.NSTimeZone

/** Formata a data corrente no fuso do espaço. */
internal actual fun todayIn(timeZone: String): String =
    NSDateFormatter().apply {
        locale = NSLocale(localeIdentifier = "en_US_POSIX")
        dateFormat = "yyyy-MM-dd"
        this.timeZone = NSTimeZone.timeZoneWithName(timeZone) ?: NSTimeZone.localTimeZone
    }.stringFromDate(NSDate())

/** Fuso atual do dispositivo. */
internal actual fun deviceTimeZone(): String = NSTimeZone.localTimeZone.name
