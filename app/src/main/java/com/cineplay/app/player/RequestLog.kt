package com.cineplay.app.player

/** Catatan domain yang diminta player, untuk melacak sumber iklan. Hanya di memori. */
object RequestLog {
    private const val LIMIT = 150
    private val hosts = LinkedHashMap<String, Boolean>()

    @Synchronized
    fun add(host: String?, blocked: Boolean) {
        if (host.isNullOrBlank() || (hosts.size >= LIMIT && host !in hosts)) return
        hosts[host] = blocked
    }

    @Synchronized
    fun clear() = hosts.clear()

    @Synchronized
    fun snapshot(): String = hosts.entries.joinToString("\n") { (host, blocked) ->
        if (blocked) "$host (diblokir)" else host
    }
}
