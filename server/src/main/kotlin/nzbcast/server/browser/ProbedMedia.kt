package nzbcast.server.browser

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** What a release holds, read once with ffprobe. */
data class ProbedMedia(
    /** ffprobe's format name, such as "matroska,webm" or "mov,mp4,m4a,3gp,3g2,mj2". */
    val container: String,
    val video: MediaTrack,
    val audio: List<MediaTrack>,
    val durationSeconds: Double,
) {
    companion object {
        /** Reads `ffprobe -show_format -show_streams -of json` output; null when there is no video to play. */
        fun parse(json: String): ProbedMedia? {
            val root = runCatching { Json.parseToJsonElement(json).jsonObject }.getOrNull() ?: return null
            val format = root["format"]?.jsonObject ?: return null
            val streams = root["streams"]?.jsonArray?.map { it.jsonObject }.orEmpty()
            val video = streams.firstOrNull { it.text("codec_type") == "video" && !it.isAttachedPicture() }
                ?: return null
            return ProbedMedia(
                container = format.text("format_name") ?: return null,
                video = video.toTrack(),
                audio = streams.filter { it.text("codec_type") == "audio" }.map { it.toTrack() },
                durationSeconds = format.text("duration")?.toDoubleOrNull() ?: 0.0,
            )
        }
    }
}

private fun JsonObject.text(key: String): String? = this[key]?.jsonPrimitive?.contentOrNull

/** Cover art in MKV and MP4 shows up as a one-frame video stream. */
private fun JsonObject.isAttachedPicture(): Boolean =
    this["disposition"]?.jsonObject?.get("attached_pic")?.jsonPrimitive?.intOrNull == 1

private fun JsonObject.toTrack(): MediaTrack = MediaTrack(
    index = this["index"]?.jsonPrimitive?.intOrNull ?: 0,
    codec = text("codec_name").orEmpty(),
    language = this["tags"]?.jsonObject?.text("language"),
    highBitDepth = text("pix_fmt").orEmpty().let { "10" in it || "12" in it },
)
