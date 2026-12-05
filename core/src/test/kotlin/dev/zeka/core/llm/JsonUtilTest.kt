package dev.zeka.core.llm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class JsonUtilTest {

    @Test
    fun extractContent() {
        val json = """{"choices":[{"message":{"role":"assistant","content":"Merhaba dünya"}}]}"""
        assertEquals("Merhaba dünya", JsonUtil.extractContent(json))
    }

    @Test
    fun escapeAndUnescape() {
        val s = "Satır\nve \"tırnak\""
        val esc = JsonUtil.escape(s)
        assertFalse(esc.contains("\n"))
        assertEquals(s, JsonUtil.unescape(esc))
    }

    @Test
    fun unescapeUnicodeSequences() {
        // \u0041 = 'A', \u00e9 = 'é'; ardışık kaçışlar birbirini yememeli.
        assertEquals("Aé!", JsonUtil.unescape("\\u0041\\u00e9!"))
    }
}
