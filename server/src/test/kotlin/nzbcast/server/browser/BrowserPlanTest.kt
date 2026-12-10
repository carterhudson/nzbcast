package nzbcast.server.browser

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BrowserPlanTest {
    private val chrome = BrowserCodecs.fromQuery(video = "h264,av1,vp9", audio = "aac,opus,mp3,flac")
    private val english = listOf("en", "eng")

    @Test
    fun `reads tracks, languages and bit depth from ffprobe output, skipping cover art`() {
        val media = assertNotNull(ProbedMedia.parse(MKV_HEVC_EAC3))

        assertEquals("matroska,webm", media.container)
        assertEquals(MediaTrack(index = 1, codec = "hevc", language = "eng", highBitDepth = true), media.video)
        assertEquals(listOf("eac3" to "eng", "ac3" to "jpn"), media.audio.map { it.codec to it.language })
        assertEquals(7265.3, media.durationSeconds)
    }

    @Test
    fun `refuses output with no video stream`() {
        assertNull(ProbedMedia.parse("""{"format":{"format_name":"mp3"},"streams":[{"index":0,"codec_type":"audio","codec_name":"mp3"}]}"""))
        assertNull(ProbedMedia.parse("not json"))
    }

    @Test
    fun `plays an MP4 the browser decodes as it is`() {
        val media = media(container = "mov,mp4,m4a,3gp,3g2,mj2", video = "h264", audio = "aac")

        assertEquals(PlayPlan.Direct, planFor(media = media, codecs = chrome, audioLanguages = english))
    }

    @Test
    fun `remuxes an MKV the browser decodes without touching its streams`() {
        val plan = planFor(media = media(video = "h264", audio = "aac"), codecs = chrome, audioLanguages = english)

        assertEquals(true to true, (plan as PlayPlan.Convert).copyVideo to plan.copyAudio)
    }

    @Test
    fun `copies the video and encodes only audio the browser cannot decode`() {
        val plan = planFor(media = media(video = "h264", audio = "eac3"), codecs = chrome, audioLanguages = english)

        assertEquals(true to false, (plan as PlayPlan.Convert).copyVideo to plan.copyAudio)
    }

    @Test
    fun `transcodes HEVC for a browser without it, and 10-bit H264 for every browser`() {
        val hevc = planFor(media = media(video = "hevc", audio = "aac"), codecs = chrome, audioLanguages = english)
        val hi10 = planFor(
            media = media(video = "h264", audio = "aac", highBitDepth = true),
            codecs = chrome,
            audioLanguages = english,
        )

        assertEquals(false, (hevc as PlayPlan.Convert).copyVideo)
        assertEquals(false, (hi10 as PlayPlan.Convert).copyVideo)
    }

    @Test
    fun `picks the first audio track in a preferred language, else the first track`() {
        val media = assertNotNull(ProbedMedia.parse(MKV_HEVC_EAC3))

        val english = planFor(media = media, codecs = chrome, audioLanguages = listOf("eng")) as PlayPlan.Convert
        val french = planFor(media = media, codecs = chrome, audioLanguages = listOf("fre")) as PlayPlan.Convert

        assertEquals(2, english.audio?.index)
        assertEquals(2, french.audio?.index)
        assertEquals(
            3,
            (planFor(media = media, codecs = chrome, audioLanguages = listOf("jpn")) as PlayPlan.Convert).audio?.index,
        )
    }

    @Test
    fun `seeks on the input, maps the chosen tracks and writes fragmented MP4 to stdout`() {
        val args = ffmpegArgs(
            plan = PlayPlan.Convert(
                video = MediaTrack(index = 1, codec = "hevc"),
                audio = MediaTrack(index = 3, codec = "eac3"),
                copyVideo = true,
                copyAudio = false,
            ),
            input = "http://127.0.0.1:8700/stream/abc",
            startSeconds = 90.0,
        )

        assertTrue(args.indexOf("-ss") < args.indexOf("-i"), "seek before the input, so ffmpeg jumps with a range")
        assertEquals(listOf("-map", "0:1", "-map", "0:3"), args.windowed(4).first { it.first() == "-map" })
        assertTrue(args.containsAll(listOf("-tag:v", "hvc1", "aac")))
        assertEquals("pipe:1", args.last())
        assertTrue("frag_keyframe+empty_moov+default_base_moof" in args)
        assertTrue("-hwaccel" !in args, "copied video needs no GPU")
    }

    @Test
    fun `decodes and encodes on the GPU when transcoding, and starts at the beginning without -ss`() {
        val args = ffmpegArgs(
            plan = PlayPlan.Convert(
                video = MediaTrack(index = 0, codec = "hevc"),
                audio = null,
                copyVideo = false,
                copyAudio = true,
            ),
            input = "in",
            startSeconds = 0.0,
        )

        assertTrue(args.indexOf("-hwaccel") < args.indexOf("-i"))
        assertTrue(args.containsAll(listOf("h264_vaapi", "vaapi")))
        assertTrue("-ss" !in args && "-c:a" !in args)
    }

    private fun media(
        container: String = "matroska,webm",
        video: String,
        audio: String,
        highBitDepth: Boolean = false,
    ) = ProbedMedia(
        container = container,
        video = MediaTrack(index = 0, codec = video, highBitDepth = highBitDepth),
        audio = listOf(MediaTrack(index = 1, codec = audio, language = "eng")),
        durationSeconds = 100.0,
    )
}

private val MKV_HEVC_EAC3 = """
{
  "streams": [
    {"index": 0, "codec_name": "mjpeg", "codec_type": "video", "disposition": {"attached_pic": 1}},
    {"index": 1, "codec_name": "hevc", "codec_type": "video", "pix_fmt": "yuv420p10le", "tags": {"language": "eng"}},
    {"index": 2, "codec_name": "eac3", "codec_type": "audio", "tags": {"language": "eng"}},
    {"index": 3, "codec_name": "ac3", "codec_type": "audio", "tags": {"language": "jpn"}},
    {"index": 4, "codec_name": "subrip", "codec_type": "subtitle", "tags": {"language": "eng"}}
  ],
  "format": {"format_name": "matroska,webm", "duration": "7265.300000"}
}
"""
