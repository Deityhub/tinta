package com.example.data

enum class ExportAspectSize(
    val id: String,
    val label: String,
    val subtitle: String,
    val width: Int,
    val height: Int,
    val proceduralAspect: WallpaperAspect,
) {
    PHONE_9_16("phone_9_16", "Phone", "9:16 · 1080×1920", 1080, 1920, WallpaperAspect.PORTRAIT_9_16),
    FOLD_COVER_9_21("fold_9_21", "Tall / Cover", "9:21 · 1080×2520", 1080, 2520, WallpaperAspect.PORTRAIT_9_16),
    TABLET_3_4("tablet_3_4", "Tablet / Unfolded", "3:4 · 1440×1920", 1440, 1920, WallpaperAspect.PORTRAIT_3_4),
    SQUARE_1_1("square_1_1", "Square", "1:1 · 1440×1440", 1440, 1440, WallpaperAspect.SQUARE_1_1),
    DESKTOP_16_9("desktop_16_9", "Desktop", "16:9 · 2560×1440", 2560, 1440, WallpaperAspect.LANDSCAPE_16_9),
    ULTRAWIDE_21_9("ultrawide_21_9", "Ultrawide", "21:9 · 2560×1080", 2560, 1080, WallpaperAspect.LANDSCAPE_16_9),
}
