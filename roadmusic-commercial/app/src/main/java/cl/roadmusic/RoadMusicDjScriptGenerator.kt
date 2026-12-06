package cl.roadmusic

import kotlin.random.Random

data class DjListeningContext(
    val currentArtist: String? = null,
    val topArtists: List<String> = emptyList(),
    val topGenres: List<String> = emptyList(),
    val recentlyPlayedCount: Int = 0,
    val skippedRecently: Boolean = false,
    val isFirstSession: Boolean = false
)

data class DjScript(val id: String, val text: String)

/** Original Spanish DJ copy. It deliberately avoids claiming facts not present in listening data. */
class RoadMusicDjScriptGenerator {
    fun next(context: DjListeningContext, previousId: String? = null): DjScript {
        val options = buildList {
            if (context.isFirstSession) {
                add(DjScript("welcome_1", "Bienvenido a RoadMusic. Ya estamos en marcha, y tengo música preparada para acompañarte. Vamos a disfrutar el recorrido."))
                add(DjScript("welcome_2", "Qué bueno que estés aquí. En RoadMusic la música sigue tu camino. Comenzamos con una selección para entrar en ambiente."))
            }
            context.topGenres.firstOrNull()?.let { genre ->
                add(DjScript("genre_$genre", "He visto que últimamente suena bastante $genre en tus sesiones. Vamos a seguir explorando ese sonido, con alguna sorpresa por el camino."))
            }
            context.topArtists.firstOrNull()?.let { artist ->
                add(DjScript("artist_$artist", "Hay artistas a los que siempre vale la pena volver. $artist aparece entre tus escuchas habituales, así que hoy vamos a mantener esa buena conexión musical."))
            }
            context.currentArtist?.let { artist ->
                add(DjScript("discovery_$artist", "Seguimos con $artist. Si te gusta este sonido, más adelante podemos explorar artistas que van por una línea parecida."))
            }
            if (context.recentlyPlayedCount >= 5) {
                add(DjScript("session_milestone", "Llevamos un buen recorrido musical. Gracias por dejar que RoadMusic ponga la banda sonora. Todavía queda mucho por escuchar."))
            }
            if (context.skippedRecently) {
                add(DjScript("mood_shift", "Vamos a cambiar un poco de aire. A veces encontrar la canción indicada también es parte del viaje."))
            }
            add(DjScript("road_energy", "Seguimos en ruta con buena música. Ajusta el volumen a tu gusto y disfruta el camino."))
            add(DjScript("fresh_mix", "Tengo más sonidos preparados para esta sesión. Vamos a darle espacio a nuevas canciones y a esos temas que siempre funcionan."))
        }
        val distinct = options.distinctBy { it.id }
        val eligible = distinct.filterNot { it.id == previousId }
        return (eligible.ifEmpty { distinct }).random(Random.Default)
    }
}
