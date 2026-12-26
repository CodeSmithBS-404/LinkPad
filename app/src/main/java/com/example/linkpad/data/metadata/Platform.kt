package com.example.linkpad.data.metadata

import androidx.compose.ui.graphics.Color

enum class Platform(
    val storageKey: String,
    val displayName: String,
    val fallbackTitle: String,
    val accentColor: Color,
    val gradientEndColor: Color
) {
    INSTAGRAM(
        storageKey = "INSTAGRAM",
        displayName = "Instagram",
        fallbackTitle = "Instagram Post",
        accentColor = Color(0xFFE1306C),
        gradientEndColor = Color(0xFFF77737)
    ),
    YOUTUBE(
        storageKey = "YOUTUBE",
        displayName = "YouTube",
        fallbackTitle = "YouTube Video",
        accentColor = Color(0xFFFF0033),
        gradientEndColor = Color(0xFFB31217)
    ),
    DISCORD(
        storageKey = "DISCORD",
        displayName = "Discord",
        fallbackTitle = "Discord Link",
        accentColor = Color(0xFF5865F2),
        gradientEndColor = Color(0xFF3C45A5)
    ),
    TWITCH(
        storageKey = "TWITCH",
        displayName = "Twitch",
        fallbackTitle = "Twitch Stream",
        accentColor = Color(0xFF9146FF),
        gradientEndColor = Color(0xFF5B21B6)
    ),
    TIKTOK(
        storageKey = "TIKTOK",
        displayName = "TikTok",
        fallbackTitle = "TikTok Video",
        accentColor = Color(0xFF00F2EA),
        gradientEndColor = Color(0xFFFF0050)
    ),
    X(
        storageKey = "X",
        displayName = "X",
        fallbackTitle = "X Post",
        accentColor = Color(0xFF64748B),
        gradientEndColor = Color(0xFF334155)
    ),
    REDDIT(
        storageKey = "REDDIT",
        displayName = "Reddit",
        fallbackTitle = "Reddit Post",
        accentColor = Color(0xFFFF4500),
        gradientEndColor = Color(0xFFC2410C)
    ),
    WEB(
        storageKey = "WEB",
        displayName = "Web",
        fallbackTitle = "Saved Link",
        accentColor = Color(0xFF0EA5E9),
        gradientEndColor = Color(0xFF0369A1)
    );

    companion object {
        fun fromKey(key: String): Platform =
            entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: WEB
    }
}

enum class PlatformFilter(val label: String) {
    ALL("All"),
    INSTAGRAM("Instagram"),
    YOUTUBE("YouTube"),
    DISCORD("Discord"),
    TWITCH("Twitch"),
    TIKTOK("TikTok"),
    OTHER("Other");

    fun matches(platformKey: String): Boolean {
        val platform = Platform.fromKey(platformKey)
        return when (this) {
            ALL -> true
            INSTAGRAM -> platform == Platform.INSTAGRAM
            YOUTUBE -> platform == Platform.YOUTUBE
            DISCORD -> platform == Platform.DISCORD
            TWITCH -> platform == Platform.TWITCH
            TIKTOK -> platform == Platform.TIKTOK
            OTHER -> platform == Platform.X || platform == Platform.REDDIT || platform == Platform.WEB
        }
    }
}
