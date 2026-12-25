package com.rupleide.netfix

import com.rupleide.netfix.core.whatsnew.WhatsNew
import com.rupleide.netfix.core.whatsnew.WhatsNewIds
import com.rupleide.netfix.core.whatsnew.WhatsNewTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WhatsNewTest {

    @Test
    fun featureIsNewOnlyInItsOwnVersion() {
        assertTrue(WhatsNew.isNew(WhatsNewIds.HELP, "1.0.5"))
        assertTrue(WhatsNew.isNew(WhatsNewIds.HELP, "1.0.6"))
        assertFalse(WhatsNew.isNew(WhatsNewIds.HELP, "1.0.7"))
        assertFalse(WhatsNew.isNew(WhatsNewIds.HELP, "1.0.4"))
        assertTrue(WhatsNew.isNew(WhatsNewIds.TG_BLOCKS, "1.0.6"))
        assertFalse(WhatsNew.isNew(WhatsNewIds.TG_BLOCKS, "1.0.5"))
        assertFalse(WhatsNew.isNew(WhatsNewIds.TG_BLOCKS, "1.0.7"))
        assertTrue(WhatsNew.isNew(WhatsNewIds.TG_DC_ADDRESSES, "1.0.6"))
        assertFalse(WhatsNew.isNew(WhatsNewIds.TG_DC_ADDRESSES, "1.0.5"))
        assertFalse(WhatsNew.isNew(WhatsNewIds.TG_DC_ADDRESSES, "1.0.7"))
        assertTrue(WhatsNew.isNew(WhatsNewIds.TG_NO_POPUP, "1.0.7"))
        assertTrue(WhatsNew.isNew(WhatsNewIds.CLEAN_UPDATE, "1.0.7"))
        assertFalse(WhatsNew.isNew(WhatsNewIds.TG_NO_POPUP, "1.0.6"))
        assertTrue(WhatsNew.isNew(WhatsNewIds.PLAY_PROTECT_107, "1.0.7"))
        assertTrue(WhatsNew.isNew(WhatsNewIds.SHARE_107, "1.0.7"))
        assertTrue(WhatsNew.isNew(WhatsNewIds.TG_FAILOVER, "1.0.7"))
        assertTrue(WhatsNew.isNew(WhatsNewIds.TV_YOUTUBE_107, "1.0.7"))
        assertTrue(WhatsNew.isNew(WhatsNewIds.ROUTE_108, "1.0.8"))
        assertFalse(WhatsNew.isNew(WhatsNewIds.ROUTE_108, "1.0.7"))
        assertEquals("1.0.8", WhatsNew.releases.first().version)
    }

    @Test
    fun whatsNewRowIsNewWhileCurrentVersionHasNotes() {
        assertTrue(WhatsNew.isNew(WhatsNewIds.WHATS_NEW, "1.0.5"))
        assertFalse(WhatsNew.isNew(WhatsNewIds.WHATS_NEW, "9.9.9"))
    }

    @Test
    fun unknownIdIsNeverNew() {
        assertFalse(WhatsNew.isNew("something_else", "1.0.5"))
    }

    @Test
    fun rootOpensFineTuningRow() {
        assertEquals(WhatsNewIds.TELEGRAM, WhatsNew.settingRowFor(WhatsNewIds.ROOT))
        assertEquals(WhatsNewIds.DNS_108, WhatsNew.settingRowFor(WhatsNewIds.TUNNEL_DNS))
    }

    @Test
    fun releasesAreUniqueAndNewestFirst() {
        val versions = WhatsNew.releases.map { it.version }
        assertEquals(versions.distinct(), versions)
        val sorted = versions.sortedWith(compareByDescending<String> { it.split('.').map(String::toInt).let { p -> p[0] * 10000 + p[1] * 100 + p[2] } })
        assertEquals(sorted, versions)
    }

    @Test
    fun itemsHaveUniqueIdsTextsAndOpenLabels() {
        WhatsNew.releases.forEach { release ->
            val ids = release.items.map { it.id }
            assertEquals(release.version, ids.distinct(), ids)
            release.items.forEach { item ->
                assertTrue(item.id, item.title.isNotBlank() && item.text.isNotBlank())
                assertFalse(item.id, item.text.contains('—'))
                if (item.target != WhatsNewTarget.None) assertTrue(item.id, item.openLabel.isNotBlank())
            }
        }
    }

    @Test
    fun olderSectionsHaveNoBadgeButStayInTheList() {
        listOf(WhatsNewIds.HELP_108, WhatsNewIds.DNS_108, WhatsNewIds.COMPAT).forEach { id ->
            assertTrue(id, WhatsNew.isNew(id, "1.0.8"))
            assertFalse(id, WhatsNew.hasBadge(id, "1.0.8"))
        }
        assertTrue(WhatsNew.hasBadge(WhatsNewIds.ROUTE_108, "1.0.8"))
        assertFalse(WhatsNew.hasBadge(WhatsNewIds.ROUTE_108, "1.0.7"))
    }
}
