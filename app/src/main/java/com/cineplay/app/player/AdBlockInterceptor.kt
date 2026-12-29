package com.cineplay.app.player

import android.net.Uri
import android.webkit.WebResourceResponse
import java.io.ByteArrayInputStream

/** Network-level filtering for known advertising and tracking endpoints. */
object AdBlockInterceptor {
    private val blockedDomains = setOf(
        "doubleclick.net",
        "googlesyndication.com",
        "googleadservices.com",
        "adservice.google.com",
        "adservice.google.co.id",
        "googletagservices.com",
        "popads.net",
        "popcash.net",
        "propellerads.com",
        "exoclick.com",
        "juicyads.com",
        "adsterra.com",
        "highperformanceformat.com",
        "profitabledisplaynetwork.com",
        "profitablecpmrate.com",
        "effectiveratecpm.com",
        "a-ads.com",
        "trafficjunky.com",
        "taboola.com",
        "outbrain.com",
        "mgid.com",
        "onclickads.net",
        "ad-maven.com",
        "admaven.com",
        "monetag.com",
        "dtscout.com",
        "alwingulla.com",
        "onclickalgo.com",
        "onclickperformance.com",
        "onclickprediction.com",
        "pushwhy.com",
        "realpush.media",
        "realsrv.com",
        "syndication.realsrv.com",
        "wpushsdk.com",
        "adnxs.com",
        "adskeeper.com",
        "bidswitch.net",
        "clickadu.com",
        "hilltopads.net",
        "kadam.net",
        "magsrv.com",
        "popmyads.com",
        "trafficstars.com",
        "tsyndicate.com",
        "vidoomy.com",
        "yandexadexchange.net",
        // Tujuan iklan afiliasi marketplace yang sering dipakai overlay player
        "shopee.co.id",
        "shope.ee",
        "shp.ee",
        "susercontent.com",
        "lazada.co.id",
        "invol.co",
        "atid.me",
        // Teramati di daftar domain player saat pop-up judi muncul
        "afgodscarpe.com",
        "creoleshedgy.cyou"
    )

    private val blockedPathPatterns = listOf(
        "/popunder", "/pop-up", "/popup/", "/pop.js", "/pops.js",
        "/ads.js", "/ad.js", "/adserver", "/vast.xml", "/vpaid",
        "/prebid", "/invoke.js", "/banner-ad/", "/advertisement/"
    )

    private val blockedQueryKeys = setOf(
        "adserver", "adslot", "adunit", "vast", "vpaid", "popunder"
    )

    fun shouldBlock(uri: Uri?): Boolean {
        val target = uri ?: return false
        val host = target.host?.lowercase()?.trimEnd('.') ?: return false
        if (host.isBlank()) return false

        // Domain iklan acak yang teramati di player memakai TLD ini.
        if (host.endsWith(".qpon")) return true

        if (blockedDomains.any { domain -> host == domain || host.endsWith(".$domain") }) {
            return true
        }

        val path = target.encodedPath?.lowercase().orEmpty()
        if (blockedPathPatterns.any { pattern -> path.contains(pattern) }) return true

        val queryNames = target.queryParameterNames
        return queryNames.any { it.lowercase() in blockedQueryKeys }
    }

    /** Selain domain player sendiri, gambar hanya boleh datang dari domain berikut. */
    private val allowedImageDomains = setOf("tmdb.org", "themoviedb.org", "flagcdn.com")

    private val imageExtensions = listOf(".jpg", ".jpeg", ".png", ".gif", ".webp", ".avif", ".svg")

    fun isExternalImage(uri: Uri?, accept: String?, playerHost: String?): Boolean {
        val target = uri ?: return false
        if (target.scheme?.lowercase() !in setOf("http", "https")) return false
        val host = target.host?.lowercase()?.trimEnd('.') ?: return false
        val player = playerHost?.lowercase()?.removePrefix("www.") ?: return false

        val path = target.path?.lowercase().orEmpty()
        val isImage = accept?.trim()?.startsWith("image/", ignoreCase = true) == true ||
            imageExtensions.any { path.endsWith(it) }
        if (!isImage) return false

        return (allowedImageDomains + player).none { host == it || host.endsWith(".$it") }
    }

    fun emptyResponse(): WebResourceResponse = WebResourceResponse(
        "text/plain",
        "UTF-8",
        204,
        "No Content",
        mapOf("Cache-Control" to "no-store"),
        ByteArrayInputStream(ByteArray(0))
    )
}
