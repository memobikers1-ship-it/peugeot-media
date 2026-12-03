package cl.peugeotmedia

data class Station(
    val name: String,
    val frequency: String,
    val area: String,
    val url: String?,
    val website: String
) {
    val id: String get() = name.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')
}

object Stations {
    val all = listOf(
        Station("UFRO Radio", "89.3 FM", "Temuco", null, "https://www.ufromedios.cl/ufroradio/"),
        Station("Radio Bío-Bío", "88.1 FM", "Temuco", "https://unlimited5-us.dps.live/biobiosantiago/aac/icecast.audio", "https://www.biobiochile.cl/"),
        Station("Radio Araucana", "95.9 FM", "Temuco", null, "https://radioaraucana.cl/"),
        Station("Radio Futuro", "104.7 FM", "Temuco", "https://playerservices.streamtheworld.com/api/livestream-redirect/FUTURO_SC.mp3", "https://envivo.futuro.cl/"),
        Station("Rock & Pop", "93.5 FM", "Temuco", null, "https://www.rockandpop.cl/"),
        Station("Radio Pudahuel", "90.3 FM", "Temuco", null, "https://www.pudahuel.cl/"),
        Station("Cooperativa", "103.1 FM", "Temuco", null, "https://www.cooperativa.cl/"),
        Station("La Retro 80s Chile", "Online", "Chile", "https://s2.radio.co:80/s9ecef4f68/listen", "https://s2.radio.co:80/s9ecef4f68/listen")
    )

    val playable: List<Station> get() = all.filter { it.url != null }

    fun byId(id: String): Station? = all.firstOrNull { it.id == id }
}
