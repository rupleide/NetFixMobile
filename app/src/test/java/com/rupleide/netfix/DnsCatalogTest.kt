package com.rupleide.netfix

import com.rupleide.netfix.core.dnscheck.DnsCatalog
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Base64

class DnsCatalogTest {
    private val signedFile = listOf(File("../dns-presets.json"), File("dns-presets.json")).first { it.exists() }

    @Test
    fun publishedCatalogIsSignedWithAppKey() {
        val content = DnsCatalog.open(signedFile.readText(), DnsCatalog.PUBLIC_KEY)
        assertNotNull(content)
        assertTrue(content!!.revision >= 1)
        assertTrue(content.presets.any { it.name == "Comss" && it.ai })
    }

    @Test
    fun changedPayloadIsRejected() {
        val root = JSONObject(signedFile.readText())
        val payload = String(Base64.getDecoder().decode(root.getString("payload"))).replace("dns.comss.one", "evil.example.com")
        val forged = """{"payload":"${Base64.getEncoder().encodeToString(payload.toByteArray())}","signature":"${root.getString("signature")}"}"""
        assertNull(DnsCatalog.open(forged, DnsCatalog.PUBLIC_KEY))
    }

    @Test
    fun deeplyNestedJunkDoesNotCrash() {
        val junk = "[".repeat(100_000)
        assertNull(DnsCatalog.open(junk, DnsCatalog.PUBLIC_KEY))
        assertNull(DnsCatalog.open("""{"payload":"${"[".repeat(5000)}","signature":"AAAAAAAA"}""", DnsCatalog.PUBLIC_KEY))
    }

    @Test
    fun invalidEntriesAreSkipped() {
        val content = DnsCatalog.parse(
            """{"schemaVersion":1,"revision":3,"presets":[{"name":"A","address":"1.2.3.4"},{"name":"","address":"x.y"},{"name":"B","address":"https://bad/dns-query"},{"name":"C","address":"dns.example.org","ai":true}]}"""
        )
        assertEquals(listOf("A", "C"), content!!.presets.map { it.name })
        assertNull(DnsCatalog.parse("""{"schemaVersion":2,"revision":3,"presets":[{"name":"A","address":"1.2.3.4"}]}"""))
    }

    @Test
    fun builtInMatchesPublishedFirstRevision() {
        val published = DnsCatalog.open(signedFile.readText(), DnsCatalog.PUBLIC_KEY)!!
        if (published.revision == 1) assertEquals(DnsCatalog.builtIn, published.presets)
    }
}
