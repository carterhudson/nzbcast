package nzbcast.server.browser

/** The GPU the box encodes and decodes on (Intel Quick Sync through VAAPI). */
private const val RENDER_DEVICE = "/dev/dri/renderD128"

/**
 * The ffmpeg command that turns [input] into fragmented MP4 on stdout, starting [startSeconds] in. Fragmented MP4
 * needs no seeking in the output, so it streams as it is made; the browser seeks by asking again with a new start.
 * Progress lines go to stderr for the log.
 */
fun ffmpegArgs(
    plan: PlayPlan.Convert,
    input: String,
    startSeconds: Double,
): List<String> = buildList {
    addAll(listOf("ffmpeg", "-hide_banner", "-loglevel", "error", "-nostats", "-progress", "pipe:2"))
    if (!plan.copyVideo) {
        addAll(listOf("-hwaccel", "vaapi", "-hwaccel_device", RENDER_DEVICE, "-hwaccel_output_format", "vaapi"))
    }
    // Before -i, so ffmpeg jumps there with a range request instead of decoding its way to it.
    if (startSeconds > 0) addAll(listOf("-ss", startSeconds.toString()))
    addAll(listOf("-i", input))
    addAll(listOf("-map", "0:${plan.video.index}"))
    plan.audio?.let { addAll(listOf("-map", "0:${it.index}")) }
    if (plan.copyVideo) {
        addAll(listOf("-c:v", "copy"))
        // Safari plays HEVC in MP4 only under this tag.
        if (plan.video.codec == "hevc") addAll(listOf("-tag:v", "hvc1"))
    } else {
        // ponytail: HDR is converted to 8-bit without tone mapping, so it looks washed out; add tonemap_vaapi when
        // HDR releases matter in the browser.
        addAll(
            listOf(
                "-vf", "scale_vaapi=w=1920:h=1080:force_original_aspect_ratio=decrease:format=nv12",
                "-c:v", "h264_vaapi", "-b:v", "8M", "-maxrate", "10M", "-bufsize", "16M",
            ),
        )
    }
    if (plan.audio != null) {
        if (plan.copyAudio) addAll(listOf("-c:a", "copy")) else addAll(listOf("-c:a", "aac", "-ac", "2", "-b:a", "192k"))
    }
    addAll(listOf("-sn", "-dn", "-f", "mp4", "-movflags", "frag_keyframe+empty_moov+default_base_moof", "pipe:1"))
}
