package com.example.data

import java.util.Calendar
import java.util.Locale
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan

/**
 * Coarse latitude bands for zero-permission approximate sunrise/sunset calculations.
 * Keeps Auto-Rotate solar scheduling 100% private without requesting GPS/location access.
 */
enum class SolarLatitudeBand(
    val label: String,
    val latitudeDegrees: Double,
) {
    EQUATORIAL("Tropical", 10.0),
    TEMPERATE_NORTH("Temperate (N)", 40.0),
    HIGH_NORTH("Northern", 55.0),
    TEMPERATE_SOUTH("Southern", -34.0),
}

data class SolarTimes(
    val sunriseHour: Int,
    val sunriseMinute: Int,
    val sunsetHour: Int,
    val sunsetMinute: Int,
) {
    val sunriseTotalMinutes: Int get() = sunriseHour * 60 + sunriseMinute
    val sunsetTotalMinutes: Int get() = sunsetHour * 60 + sunsetMinute

    fun formatSunrise(): String = formatClock(sunriseHour, sunriseMinute)
    fun formatSunset(): String = formatClock(sunsetHour, sunsetMinute)

    fun isDaytime(hourOfDay: Int, minuteOfHour: Int = 0): Boolean {
        val nowMins = hourOfDay * 60 + minuteOfHour
        return nowMins in sunriseTotalMinutes until sunsetTotalMinutes
    }

    private fun formatClock(hour24: Int, minute: Int): String {
        val suffix = if (hour24 < 12) "AM" else "PM"
        val hour12 = when (val mod = hour24 % 12) {
            0 -> 12
            else -> mod
        }
        return String.format(Locale.US, "%d:%02d %s", hour12, minute, suffix)
    }
}

object SolarScheduleHelper {
    /**
     * Computes approximate local sunrise and sunset times using solar declination and the
     * hour angle equation, referenced to solar noon (12:00 local standard time).
     * Accurate to within ~15-30 minutes across the year with zero network or location calls.
     */
    fun computeSolarTimes(
        band: SolarLatitudeBand,
        dayOfYear: Int = Calendar.getInstance().get(Calendar.DAY_OF_YEAR),
    ): SolarTimes {
        val clampedDay = dayOfYear.coerceIn(1, 366)
        // Approximate solar declination in radians
        val declinationDeg = -23.44 * cos((2.0 * PI / 365.0) * (clampedDay + 10.0))
        val declinationRad = declinationDeg * PI / 180.0
        val latRad = band.latitudeDegrees * PI / 180.0

        // Zenith angle for sunrise/sunset (90.833 deg accounts for refraction + solar disk radius)
        val zenithCos = cos(90.833 * PI / 180.0)
        val cosH = ((zenithCos / (cos(latRad) * cos(declinationRad))) - tan(latRad) * tan(declinationRad))
            .coerceIn(-0.98, 0.98)

        val halfDayHours = (acos(cosH) * 180.0 / PI) / 15.0
        val sunriseMins = ((12.0 - halfDayHours) * 60.0).roundToInt().coerceIn(240, 540)
        val sunsetMins = ((12.0 + halfDayHours) * 60.0).roundToInt().coerceIn(900, 1320)

        return SolarTimes(
            sunriseHour = sunriseMins / 60,
            sunriseMinute = sunriseMins % 60,
            sunsetHour = sunsetMins / 60,
            sunsetMinute = sunsetMins % 60,
        )
    }
}
