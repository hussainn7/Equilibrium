package com.hussainn7.equilibrium.ui.shell

import org.junit.rules.ExternalResource
import java.time.ZoneId
import java.util.Locale
import java.util.TimeZone

/** Language, clock and place of the phone while a test runs. Stands in for what Android knows about dates. */
class PhoneSettings(
    private val locale: Locale = Locale.UK, private val is24Hour: Boolean = true, private val zone: String = "Europe/London",
) : ExternalResource() {
    private val oldLocale = Locale.getDefault()
    private val oldZone = TimeZone.getDefault()

    override fun before() = use(locale, is24Hour, zone)

    override fun after() {
        Locale.setDefault(oldLocale)
        TimeZone.setDefault(oldZone)
        DayLabel.is24Hour = true
    }

    fun use(locale: Locale = this.locale, is24Hour: Boolean = this.is24Hour, zone: String = this.zone) {
        Locale.setDefault(locale)
        TimeZone.setDefault(TimeZone.getTimeZone(ZoneId.of(zone)))
        DayLabel.is24Hour = is24Hour
        DayLabel.pattern = ::pattern
    }

    private fun pattern(locale: Locale, skeleton: String): String = when (skeleton) {
        "Hm" -> "HH:mm"
        "hm" -> "h:mm a"
        "h" -> "h a"
        "dMMM" -> when (locale) {
            Locale.US -> "MMM d"
            Locale.GERMANY -> "d. MMM"
            else -> "d MMM"
        }
        "EEEdMMM" -> when (locale) {
            Locale.US -> "EEE, MMM d"
            Locale.GERMANY -> "EEE, d. MMM"
            else -> "EEE d MMM"
        }
        else -> skeleton
    }
}
