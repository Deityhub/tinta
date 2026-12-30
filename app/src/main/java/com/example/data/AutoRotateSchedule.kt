package com.example.data

import java.util.Calendar
import java.util.concurrent.TimeUnit

fun resolveAiRotationStyle(
    config: AutoRotateConfig,
    history: List<DailyFreshPlan>,
): WallpaperStyle {
    val singleStyle = config.dailyFreshStyle.takeIf { it != WallpaperStyle.ALL }
        ?: WallpaperStyle.ABSTRACT_3D
    if (!config.aiRotationStylePlaylistEnabled) return singleStyle

    val playlist = config.aiRotationStylePlaylist
        .filter { it != WallpaperStyle.ALL }
        .distinct()
        .sortedBy { it.ordinal }
        .ifEmpty { listOf(singleStyle) }
    if (playlist.size == 1) return playlist.first()

    val lastStyle = history.firstOrNull()?.style
    val lastIndex = playlist.indexOf(lastStyle)
    return if (lastIndex >= 0) {
        playlist[(lastIndex + 1) % playlist.size]
    } else {
        playlist.first()
    }
}

fun millisUntilNextDayNightTransition(
    config: AutoRotateConfig,
    nowMs: Long = System.currentTimeMillis(),
): Long {
    val now = Calendar.getInstance().apply { timeInMillis = nowMs }
    val (dayMins, nightMins) = config.effectiveDayNightMinutes(now.get(Calendar.DAY_OF_YEAR))
    val candidates = listOf(dayMins, nightMins).map { totalMins ->
        (now.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, (totalMins / 60).coerceIn(0, 23))
            set(Calendar.MINUTE, (totalMins % 60).coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= nowMs + 60_000L) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }.timeInMillis
    }
    return (candidates.minOrNull() ?: (nowMs + TimeUnit.HOURS.toMillis(6L))) - nowMs
}

fun scheduledRotationDueAtMillis(
    config: AutoRotateConfig,
    nowMs: Long = System.currentTimeMillis(),
): Long? {
    if (!config.enabled) return null
    if (config.dayNightEnabled) {
        return nowMs + millisUntilNextDayNightTransition(config, nowMs)
    }
    val intervalMs = TimeUnit.HOURS.toMillis(config.intervalHours.toLong().coerceAtLeast(1))
    val anchor = config.lastRotationAttemptAt.takeIf { it > 0L } ?: nowMs
    return anchor + intervalMs
}

fun nextAiRotationRunAtMillis(
    config: AutoRotateConfig,
    nowMs: Long = System.currentTimeMillis(),
): Long? = scheduledRotationDueAtMillis(config, nowMs)?.coerceAtLeast(nowMs)
