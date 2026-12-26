package com.example.linkpad.data.metadata

object PlatformDetector {

    fun detect(url: String): Platform {
        val host = UrlExtractor.extractHost(url) ?: return Platform.WEB

        return when {
            hostMatches(host, "instagram.com", "instagr.am") -> Platform.INSTAGRAM
            hostMatches(host, "youtube.com", "youtu.be") -> Platform.YOUTUBE
            hostMatches(host, "discord.com", "discord.gg") -> Platform.DISCORD
            hostMatches(host, "twitch.tv") -> Platform.TWITCH
            hostMatches(host, "tiktok.com") -> Platform.TIKTOK
            hostMatches(host, "x.com", "twitter.com") -> Platform.X
            hostMatches(host, "reddit.com", "redd.it") -> Platform.REDDIT
            else -> Platform.WEB
        }
    }

    fun fallbackTitle(url: String, platform: Platform = detect(url)): String {
        val host = UrlExtractor.extractHost(url)
        return when (platform) {
            Platform.WEB -> host ?: platform.fallbackTitle
            else -> platform.fallbackTitle
        }
    }

    private fun hostMatches(host: String, vararg domains: String): Boolean {
        return domains.any { domain ->
            host == domain || host.endsWith(".$domain")
        }
    }
}
