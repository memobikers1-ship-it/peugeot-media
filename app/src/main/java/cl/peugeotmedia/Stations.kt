package cl.peugeotmedia

import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import java.text.Normalizer

fun normalize(s: String): String =
    Normalizer.normalize(s, Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "")
        .lowercase()
        .replace(Regex("[^a-z0-9]"), "")

data class Station(
    val name: String,
    val detail: String,
    val queries: List<String>,
    val knownUrls: List<String> = emptyList()
) {
    val id: String get() = name.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')

    val initials: String
        get() {
            val words = name.split(' ', '-')
                .filter { it.isNotEmpty() && it.first().isLetterOrDigit() && !it.equals("Radio", ignoreCase = true) }
            val letters = words.take(2).map { it.first().uppercaseChar() }.joinToString("")
            return if (letters.isNotEmpty()) letters else name.take(2).uppercase()
        }

    fun toBrowseItem(): MediaItem = MediaItem.Builder()
        .setMediaId(id)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(name)
                .setSubtitle(detail)
                .setIsBrowsable(false)
                .setIsPlayable(true)
                .setMediaType(MediaMetadata.MEDIA_TYPE_RADIO_STATION)
                .build()
        )
        .build()
}

object Stations {
    val all: List<Station> = listOf(
        Station("Radio Bío-Bío", "88.1 FM · Temuco", listOf("Radio Bío-Bío", "Biobio", "Bio Bio"),
            listOf("https://unlimited5-us.dps.live/biobiosantiago/aac/icecast.audio")),
        Station("Radio Futuro", "104.7 FM · Temuco", listOf("Futuro"),
            listOf("https://playerservices.streamtheworld.com/api/livestream-redirect/FUTURO_SC.mp3")),
        Station("Rock & Pop", "93.5 FM · Temuco", listOf("Rock & Pop", "Rock and Pop", "Rock&Pop")),
        Station("Radio Pudahuel", "90.3 FM · Temuco", listOf("Pudahuel")),
        Station("Cooperativa", "103.1 FM · Temuco", listOf("Cooperativa")),
        Station("UFRO Radio", "89.3 FM · Temuco", listOf("UFRO", "Ufroradio")),
        Station("Radio Araucana", "95.9 FM · Temuco", listOf("Araucana")),
        Station("La Retro 80s Chile", "Online · Chile", listOf("Retro 80"),
            listOf("https://s2.radio.co:80/s9ecef4f68/listen")),
        Station("ADN Radio", "Nacional · Noticias", listOf("ADN")),
        Station("Radio Carolina", "Nacional · Pop", listOf("Carolina")),
        Station("Radio Corazón", "Nacional · Clásicos", listOf("Corazón", "Corazon")),
        Station("Radio Concierto", "Nacional · Pop y rock", listOf("Concierto")),
        Station("FM Dos", "Nacional · Adulto contemporáneo", listOf("FM Dos", "FMDOS")),
        Station("Radio Imagina", "Nacional · Pop", listOf("Imagina")),
        Station("Los 40", "Nacional · Éxitos", listOf("Los 40", "Los40")),
        Station("Radioactiva", "Nacional · Rock", listOf("Radioactiva", "Radio Activa")),
        Station("Sonar FM", "Santiago · Rock", listOf("Sonar FM", "Sonar")),
        Station("Radio Romántica", "Santiago · Música y compañía", listOf("Radio Romantica", "Romantica")),
        Station("Tele13 Radio", "Santiago · Noticias y actualidad", listOf("Tele13 Radio", "T13 Radio")),
        Station("Radio Infinita", "Santiago · Actualidad", listOf("Radio Infinita", "Infinita")),
        Station("Radio Pauta", "Santiago · Actualidad", listOf("Radio Pauta", "Pauta")),
        Station("Radio Universo", "Santiago · Música", listOf("Radio Universo", "Universo")),
        Station("Radio Disney", "Online · Música", listOf("Radio Disney Chile", "Radio Disney", "Disney Chile")),
        Station("Oasis FM", "Nacional · Retro", listOf("Oasis")),
        Station("Radio Zero", "Nacional · Pop", listOf("Zero")),
        Station("Radio Duna", "Nacional · Pop", listOf("Duna")),
        Station("Radio Agricultura", "Nacional · Noticias", listOf("Agricultura")),
        Station("Radio Beethoven", "Nacional · Clásica", listOf("Beethoven")),
        Station("Play FM", "Nacional · Pop", listOf("Play FM", "PlayFM")),
        Station("FM Hit", "Nacional · Éxitos", listOf("FM Hit", "FMHit")),
        Station("Radio Nuevo Mundo", "Nacional · Clásicos", listOf("Nuevo Mundo")),
        Station("Radio Positiva", "Temuco · Pop", listOf("Positiva")),
        Station("Radio Uno", "Nacional · Pop", listOf("Radio Uno")),
        Station("Radio Paulina", "Nacional · Pop", listOf("Paulina")),
        Station("Radio Horizonte", "Nacional · Adulto contemporáneo", listOf("Horizonte")),
        Station("Radio Chilena", "Nacional · Noticias", listOf("Radio Chilena", "Chilena")),
        Station("Radio Santa María", "Nacional · Noticias", listOf("Santa Maria", "Santa María")),
        Station("Radio Portales", "Santiago · Noticias", listOf("Portales")),
        Station("Radio Rumba", "Nacional · Tropical", listOf("Rumba")),
        Station("Radio Tiempo", "Temuco · Variada", listOf("Radio Tiempo", "FM Tiempo")),
        Station("Radio Frontera", "Temuco · Variada", listOf("Radio Frontera", "Frontera")),
        Station("Radio Pehuén", "La Araucanía · Variada", listOf("Pehuen", "Pehuén")),
        Station("Radio Mix", "Nacional · Pop", listOf("Radio Mix")),
        Station("Radio Estrella", "Nacional · Variada", listOf("Radio Estrella"))
    )

    /** Sitio web de cada radio: de ahi se saca el logo cuando el directorio no trae uno. */
    val DOMAINS: Map<String, String> = mapOf(
        "radio-futuro" to "futuro.cl",
        "rock-pop" to "rockandpop.cl",
        "radio-pudahuel" to "pudahuel.cl",
        "cooperativa" to "cooperativa.cl",
        "ufro-radio" to "radio.ufro.cl",
        "radio-araucana" to "radioaraucana.cl",
        "adn-radio" to "adnradio.cl",
        "radio-carolina" to "carolina.cl",
        "radio-coraz-n" to "corazon.cl",
        "radio-concierto" to "concierto.cl",
        "fm-dos" to "fmdos.cl",
        "radio-imagina" to "imagina.cl",
        "los-40" to "los40.cl",
        "radioactiva" to "radioactiva.cl",
        "sonar-fm" to "sonarfm.cl",
        "radio-rom-ntica" to "romantica.cl",
        "tele13-radio" to "t13.cl",
        "radio-infinita" to "infinita.cl",
        "radio-pauta" to "pauta.cl",
        "radio-universo" to "universo.cl",
        "radio-disney" to "radiodisney.cl",
        "oasis-fm" to "oasis.cl",
        "radio-zero" to "radiozero.cl",
        "radio-duna" to "duna.cl",
        "radio-agricultura" to "radioagricultura.cl",
        "radio-beethoven" to "beethovenfm.cl",
        "play-fm" to "playfm.cl",
        "fm-hit" to "fmhit.cl",
        "radio-nuevo-mundo" to "nuevomundo.cl",
        "radio-positiva" to "positiva.cl",
        "radio-uno" to "radiouno.cl",
        "radio-paulina" to "paulina.cl",
        "radio-horizonte" to "horizonte.cl",
        "radio-chilena" to "radiochilena.cl",
        "radio-portales" to "radioportales.cl",
        "radio-rumba" to "rumba.cl",
        "radio-b-o-b-o" to "biobiochile.cl"
    )

    fun byId(id: String): Station? = all.firstOrNull { it.id == id }
}
