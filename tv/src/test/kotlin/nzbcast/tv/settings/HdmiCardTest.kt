package nzbcast.tv.settings

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class HdmiCardTest {
    @Test
    fun `finds the HDMI card its profiles and the active one`() {
        val pwDump = """
            [
              {"id": 30, "info": {"params": {}}},
              {"id": 48, "info": {"params": {
                "EnumProfile": [
                  {"index": 0, "name": "off"},
                  {"index": 4, "name": "output:hdmi-stereo"},
                  {"index": 13, "name": "output:hdmi-surround"}
                ],
                "Profile": [{"index": 13, "name": "output:hdmi-surround"}]
              }}}
            ]
        """.trimIndent()
        val card = assertNotNull(parseHdmiCard(pwDump))
        assertEquals(48, card.id)
        assertEquals("output:hdmi-surround", card.activeProfile)
        assertEquals(mapOf("output:hdmi-stereo" to 4, "output:hdmi-surround" to 13), card.profiles)
    }
}
