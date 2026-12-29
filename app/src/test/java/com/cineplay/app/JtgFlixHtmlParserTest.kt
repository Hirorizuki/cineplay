package com.cineplay.app

import com.cineplay.app.data.parser.JtgFlixHtmlParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JtgFlixHtmlParserTest {
    @Test
    fun parseCards_extractsValidMovieCard() {
        val html = """
            <div>
              <a href="/movie/299534?ref=home">
                <img src="https://image.tmdb.org/t/p/w500/poster.jpg" alt="Avengers: Endgame" />
                <span>2019 8.3</span>
              </a>
            </div>
        """.trimIndent()

        val cards = JtgFlixHtmlParser.parseCards(html)
        assertEquals(1, cards.size)
        assertEquals(299534, cards[0].id)
        assertEquals("movie", cards[0].type)
        assertEquals("Avengers: Endgame", cards[0].title)
        assertEquals(2019, cards[0].year)
        assertEquals(8.3, cards[0].rating ?: 0.0, 0.01)
    }

    @Test
    fun parseSections_groupsCardsUnderH2() {
        val html = """
            <h2>Top 10 Today</h2>
            <a href="/tv/62286"><img src="https://image.tmdb.org/t/p/w500/a.jpg" alt="Series A" /><span>2024 8.0</span></a>
        """.trimIndent()

        val sections = JtgFlixHtmlParser.parseSections(html)
        assertEquals(1, sections.size)
        assertEquals("Top 10 Today", sections[0].title)
        assertEquals(1, sections[0].items.size)
    }

    @Test
    fun parseServerDefsFromJs_extractsEmbedTemplates() {
        val js = """
            const s = [{id:"cinezo",name:"Server 1 (Cinezo)",build:r(e=>`https://player.cinezo.live/embed/movie/${'$'}{e}`,(e,t,r)=>`https://player.cinezo.live/embed/tv/${'$'}{e}/${'$'}{t}/${'$'}{r}`)}];
        """.trimIndent()

        val defs = JtgFlixHtmlParser.parseServerDefsFromJs(js)
        assertTrue(defs.isNotEmpty())
        assertEquals("cinezo", defs[0].id)
        assertEquals("https://player.cinezo.live/embed/movie/{id}", defs[0].movieTpl)
        assertEquals("https://player.cinezo.live/embed/tv/{id}/{s}/{e}", defs[0].tvTpl)
    }
}