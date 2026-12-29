package com.cineplay.app

import com.cineplay.app.data.model.DefaultServers
import org.junit.Assert.assertEquals
import org.junit.Test

class WatchUrlBuilderTest {
    @Test
    fun movieAndTvTemplates_fillCorrectly() {
        val cinezo = DefaultServers.LIST.first { it.id == "cinezo" }
        assertEquals(
            "https://player.cinezo.live/embed/movie/299534",
            cinezo.buildMovieUrl(299534)
        )
        assertEquals(
            "https://player.cinezo.live/embed/tv/62286/2/5",
            cinezo.buildTvUrl(62286, 2, 5)
        )
    }

    @Test
    fun defaultServers_containsTwelveEntries() {
        assertEquals(12, DefaultServers.LIST.size)
    }
}