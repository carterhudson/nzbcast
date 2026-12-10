package nzbcast.tv.settings

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Switches the HDMI card's PipeWire profile (stereo, 5.1, 7.1). WirePlumber remembers the choice across reboots.
 */
class AudioOutput(private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO) : AudioOutputControl {
    override suspend fun current(): AudioChoice? {
        val card = hdmiCard() ?: return null
        return AudioChoice.entries.firstOrNull { it.profile == card.activeProfile }
    }

    /** False when the card has no such profile or wpctl refuses. */
    override suspend fun select(choice: AudioChoice): Boolean {
        val card = hdmiCard() ?: return false
        val index = card.profiles[choice.profile] ?: return false
        return run("wpctl", "set-profile", "${card.id}", "$index").second == 0
    }

    private suspend fun hdmiCard(): HdmiCard? = parseHdmiCard(run("pw-dump").first)

    private suspend fun run(vararg command: String): Pair<String, Int> = runInterruptible(ioDispatcher) {
        val process = ProcessBuilder(*command).redirectErrorStream(true).start()
        val output = process.inputStream.bufferedReader().readText()
        output to process.waitFor()
    }
}

internal class HdmiCard(
    val id: Int,
    val activeProfile: String?,
    val profiles: Map<String, Int>,
)

/** Finds the device offering HDMI output profiles in `pw-dump` output. */
internal fun parseHdmiCard(pwDump: String): HdmiCard? {
    val objects = runCatching { Json.parseToJsonElement(pwDump).jsonArray }.getOrNull() ?: return null
    for (element in objects) {
        val node = element as? JsonObject ?: continue
        val params = (node["info"] as? JsonObject)?.get("params") as? JsonObject ?: continue
        val profiles = (params["EnumProfile"] as? JsonArray)?.mapNotNull { profile ->
            val fields = profile as? JsonObject ?: return@mapNotNull null
            val name = fields["name"]?.jsonPrimitive?.content ?: return@mapNotNull null
            val index = fields["index"]?.jsonPrimitive?.int ?: return@mapNotNull null
            (name to index).takeIf { name.startsWith("output:hdmi") }
        }.orEmpty()
        if (profiles.isEmpty()) continue
        val active = (params["Profile"] as? JsonArray)?.firstOrNull()?.jsonObject?.get("name")?.jsonPrimitive?.content
        return HdmiCard(
            id = node["id"]?.jsonPrimitive?.int ?: continue,
            activeProfile = active,
            profiles = profiles.toMap(),
        )
    }
    return null
}
