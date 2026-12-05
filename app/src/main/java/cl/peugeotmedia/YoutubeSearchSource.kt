package cl.peugeotmedia

import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import org.schabi.newpipe.extractor.search.SearchInfo
import org.schabi.newpipe.extractor.playlist.PlaylistInfo
import org.schabi.newpipe.extractor.playlist.PlaylistInfoItem
import org.schabi.newpipe.extractor.InfoItem
import org.schabi.newpipe.extractor.stream.DeliveryMethod
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import org.schabi.newpipe.extractor.stream.StreamType
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Searches YouTube and resolves a progressive audio-only stream for the in-app player. */
data class YoutubeSearchResult(
    val url: String,
    val title: String,
    val uploader: String,
    val thumbnailUrl: String?,
    val durationSeconds: Long
)

data class YoutubePlaylistResult(
    val url: String,
    val title: String,
    val uploader: String,
    val thumbnailUrl: String?,
    val streamCount: Long
)

data class YoutubePlaylistDetails(
    val playlist: YoutubePlaylistResult,
    val tracks: List<YoutubeSearchResult>
)

class YoutubeSearchSource {
    fun search(query: String, limit: Int = 20): List<YoutubeSearchResult> {
        val clean = query.trim().take(160)
        require(clean.isNotEmpty()) { "Escribe una canción o artista." }
        initialize()
        val service = ServiceList.YouTube
        val handler = service.searchQHFactory.fromQuery(clean, listOf("videos"), "")
        val info = SearchInfo.getInfo(service, handler)
        return info.relatedItems
            .filterIsInstance<StreamInfoItem>()
            .filter { it.streamType == StreamType.VIDEO_STREAM || it.streamType == StreamType.AUDIO_STREAM }
            .map { item ->
                YoutubeSearchResult(
                    url = item.url,
                    title = item.name,
                    uploader = item.uploaderName.orEmpty(),
                    thumbnailUrl = item.thumbnails.maxByOrNull { it.height }?.url,
                    durationSeconds = item.duration.coerceAtLeast(0)
                )
            }
            .distinctBy { it.url }
            .take(limit.coerceIn(1, 30))
    }

    /** Search YouTube playlists and return their public metadata. */
    fun searchPlaylists(query: String, limit: Int = 20): List<YoutubePlaylistResult> {
        val clean = query.trim().take(160)
        require(clean.isNotEmpty()) { "Escribe el nombre de una playlist." }
        initialize()
        val service = ServiceList.YouTube
        val handler = service.searchQHFactory.fromQuery(clean, listOf("playlists"), "")
        val info = SearchInfo.getInfo(service, handler)
        return info.relatedItems
            .filterIsInstance<PlaylistInfoItem>()
            .map { item ->
                YoutubePlaylistResult(
                    url = item.url,
                    title = item.name,
                    uploader = item.uploaderName.orEmpty(),
                    thumbnailUrl = item.thumbnails.maxByOrNull { it.height }?.url,
                    streamCount = item.streamCount.coerceAtLeast(0)
                )
            }
            .distinctBy { it.url }
            .take(limit.coerceIn(1, 30))
    }

    /** Extract all available video entries from a public YouTube playlist. */
    fun loadPlaylist(playlist: YoutubePlaylistResult): YoutubePlaylistDetails {
        initialize()
        val info = PlaylistInfo.getInfo(ServiceList.YouTube, playlist.url)
        val tracks = info.relatedItems
            .filterIsInstance<StreamInfoItem>()
            .filter { it.streamType == StreamType.VIDEO_STREAM || it.streamType == StreamType.AUDIO_STREAM }
            .map { item ->
                YoutubeSearchResult(
                    url = item.url,
                    title = item.name,
                    uploader = item.uploaderName.orEmpty(),
                    thumbnailUrl = item.thumbnails.maxByOrNull { it.height }?.url,
                    durationSeconds = item.duration.coerceAtLeast(0)
                )
            }
            .distinctBy { it.url }
        val metadata = YoutubePlaylistResult(
            url = info.url,
            title = info.name,
            uploader = info.uploaderName.orEmpty(),
            thumbnailUrl = info.thumbnails.maxByOrNull { it.height }?.url ?: playlist.thumbnailUrl,
            streamCount = tracks.size.toLong()
        )
        return YoutubePlaylistDetails(metadata, tracks)
    }

    /**
     * Resolves a short-lived progressive audio URL. The URL is returned only for immediate
     * playback and must not be persisted in the local library.
     */
    fun resolveAudioUrl(videoUrlOrQuery: String): String {
        // "q:artista canción" = canción que viene de Spotify; se busca en YouTube recién al reproducirla.
        val videoUrl = if (videoUrlOrQuery.startsWith("q:")) {
            search(videoUrlOrQuery.removePrefix("q:"), 5).firstOrNull()?.url
                ?: throw IllegalStateException("No encontré esta canción.")
        } else videoUrlOrQuery
        require(videoUrl.startsWith("https://", ignoreCase = true)) {
            "El resultado no tiene una dirección HTTPS válida."
        }
        initialize()
        val info = StreamInfo.getInfo(ServiceList.YouTube, videoUrl)
        val audio = info.audioStreams
            .asSequence()
            .filter { it.isUrl && it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP }
            .filter {
                val uri = runCatching { java.net.URI(it.content) }.getOrNull()
                uri?.scheme.equals("https", ignoreCase = true) && !uri?.host.isNullOrBlank()
            }
            .maxByOrNull { it.averageBitrate }
            ?: throw IllegalStateException("YouTube no entregó una pista de audio compatible.")
        return audio.content
    }

    private fun initialize() {
        if (initialized) return
        synchronized(LOCK) {
            if (!initialized) {
                NewPipe.init(ExtractorHttpDownloader())
                initialized = true
            }
        }
    }

    private class ExtractorHttpDownloader : Downloader() {
        override fun execute(request: Request): Response {
            val connection = URL(request.url()).openConnection() as HttpURLConnection
            try {
                connection.requestMethod = request.httpMethod()
                connection.connectTimeout = 15000
                connection.readTimeout = 20000
                connection.instanceFollowRedirects = true
                connection.setRequestProperty("User-Agent", USER_AGENT)
                request.headers().forEach { (name, values) ->
                    if (values.isNotEmpty()) connection.setRequestProperty(name, values.joinToString(","))
                }
                val payload = request.dataToSend()
                if (payload != null && request.httpMethod() !in listOf("GET", "HEAD")) {
                    connection.doOutput = true
                    connection.outputStream.use { it.write(payload) }
                }
                val code = connection.responseCode
                if (code == 429) throw ReCaptchaException("YouTube request rate limited", request.url())
                val stream = if (code >= 400) connection.errorStream else connection.inputStream
                val body = stream?.use { input ->
                    val output = ByteArrayOutputStream()
                    input.copyTo(output)
                    output.toString(Charsets.UTF_8.name())
                }.orEmpty()
                return Response(
                    code,
                    connection.responseMessage.orEmpty(),
                    connection.headerFields.filterKeys { it != null },
                    body,
                    connection.url.toString()
                )
            } catch (e: ReCaptchaException) {
                throw e
            } catch (e: IOException) {
                throw e
            } finally {
                connection.disconnect()
            }
        }

        companion object {
            private const val USER_AGENT =
                "Mozilla/5.0 (Linux; Android 16) AppleWebKit/537.36 Chrome/131.0.0.0 Mobile Safari/537.36"
        }
    }

    companion object {
        private val LOCK = Any()
        @Volatile private var initialized = false
    }
}
