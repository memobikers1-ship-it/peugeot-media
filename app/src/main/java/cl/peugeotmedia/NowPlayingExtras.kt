package cl.peugeotmedia

import java.text.Normalizer

/** Una línea de letra sincronizada: desde qué milisegundo se canta. */
data class LyricLine(val timeMs: Long, val text: String)

/** Letras en formato LRC ("[mm:ss.xx] texto"), como las entrega LRCLIB. Sin Android, para poder probarlo. */
object Lyrics {
    private val stamp = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")

    fun parseLrc(text: String): List<LyricLine> {
        val out = ArrayList<LyricLine>()
        for (raw in text.lineSequence()) {
            val stamps = stamp.findAll(raw).toList()
            if (stamps.isEmpty() || stamps.first().range.first != 0) continue
            val lyric = raw.substring(stamps.last().range.last + 1).trim().ifEmpty { "♪" }
            for (m in stamps) {
                val min = m.groupValues[1].toLong()
                val sec = m.groupValues[2].toLong()
                val frac = m.groupValues[3]
                val ms = when (frac.length) {
                    0 -> 0L
                    1 -> frac.toLong() * 100
                    2 -> frac.toLong() * 10
                    else -> frac.take(3).toLong()
                }
                out.add(LyricLine(min * 60_000 + sec * 1_000 + ms, lyric))
            }
        }
        return out.sortedBy { it.timeMs }
    }

    /** Índice de la línea que se está cantando en [positionMs], o -1 si todavía no empieza. */
    fun currentIndex(lines: List<LyricLine>, positionMs: Long): Int {
        var found = -1
        for (i in lines.indices) {
            if (lines[i].timeMs <= positionMs) found = i else break
        }
        return found
    }
}

/** "Otras versiones" de la canción que suena (en vivo, acústica, de otro artista…). */
object Versions {
    fun baseTitle(title: String): String =
        Normalizer.normalize(title, Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
            .lowercase()
            .replace(Regex("""\([^)]*\)|\[[^]]*]"""), " ")
            .replace(Regex("""\s+-\s+.*$"""), " ")
            .replace(Regex("[^a-z0-9]+"), " ")
            .trim()

    fun <T> otherVersions(
        currentUri: String,
        currentTitle: String,
        candidates: List<T>,
        uriOf: (T) -> String,
        titleOf: (T) -> String,
        artistOf: (T) -> String,
    ): List<T> {
        val base = baseTitle(currentTitle)
        if (base.isEmpty()) return emptyList()
        return candidates
            .filter { uriOf(it) != currentUri && baseTitle(titleOf(it)) == base }
            .distinctBy { titleOf(it).lowercase().trim() + "|" + artistOf(it).lowercase().trim() }
    }
}
