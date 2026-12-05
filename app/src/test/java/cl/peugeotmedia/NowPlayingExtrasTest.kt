package cl.peugeotmedia

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NowPlayingExtrasTest {

    private val lrc = """
        [ar: Kyuss]
        [00:12.50] Primera línea
        [00:15.00][01:30.00] Coro
        [00:20.123]   Tercera  
        [00:25.00]
        sin tiempo
    """.trimIndent()

    @Test
    fun parsea_lrc_ordenado_con_tiempos_repetidos_y_lineas_vacias() {
        val lines = Lyrics.parseLrc(lrc)
        assertEquals(listOf(12_500L, 15_000L, 20_123L, 25_000L, 90_000L), lines.map { it.timeMs })
        assertEquals(listOf("Primera línea", "Coro", "Tercera", "♪", "Coro"), lines.map { it.text })
    }

    @Test
    fun lrc_vacio_o_sin_tiempos() {
        assertTrue(Lyrics.parseLrc("").isEmpty())
        assertTrue(Lyrics.parseLrc("hola\nchao").isEmpty())
    }

    @Test
    fun linea_actual_segun_el_progreso() {
        val lines = Lyrics.parseLrc(lrc)
        assertEquals(-1, Lyrics.currentIndex(lines, 0))
        assertEquals(0, Lyrics.currentIndex(lines, 12_500))
        assertEquals(1, Lyrics.currentIndex(lines, 19_999))
        assertEquals(4, Lyrics.currentIndex(lines, 200_000))
        assertEquals(-1, Lyrics.currentIndex(emptyList(), 5_000))
    }

    @Test
    fun titulo_base_quita_versiones_y_tildes() {
        assertEquals("magnolia", Versions.baseTitle("Magnolia"))
        assertEquals("magnolia", Versions.baseTitle("Magnolia - Live at Roadburn"))
        assertEquals("cancion", Versions.baseTitle("Canción (feat. Otro) [Remastered 2011]"))
        assertEquals("100", Versions.baseTitle("100°"))
    }

    @Test
    fun otras_versiones_mismo_titulo_distinta_cancion() {
        data class T(val uri: String, val name: String, val artist: String)
        val found = listOf(
            T("u1", "Magnolia", "Deafheaven"),           // la misma que suena
            T("u2", "Magnolia (Live)", "Deafheaven"),
            T("u3", "Magnolia - Acoustic", "Deafheaven"),
            T("u4", "Magnolia", "Otro Artista"),
            T("u5", "Magnolias en flor", "Deafheaven"),   // otro título
            T("u6", "Magnolia (Live)", "Deafheaven"),     // repetida
        )
        val result = Versions.otherVersions("u1", "Magnolia", found, { it.uri }, { it.name }, { it.artist })
        assertEquals(listOf("u2", "u3", "u4"), result.map { it.uri })
    }
}
