package id.zayi.films

import id.zayi.films.data.FilmCard
import id.zayi.films.data.advancedServerField
import id.zayi.films.data.cleanServerInput
import id.zayi.films.data.isNewerVersion
import id.zayi.films.data.plainReleaseNotes
import id.zayi.films.data.resolveServerUrl
import id.zayi.films.data.updateBadgeVersion
import id.zayi.films.data.updateButtonLabel
import id.zayi.films.ui.formatBytes
import id.zayi.films.ui.formatClock
import id.zayi.films.ui.formatDuration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CoreLogicTest {
    @Test fun serverAddressRules() {
        assertEquals("https://films.zayi.my.id", resolveServerUrl(""))
        assertEquals("https://films.zayi.my.id", resolveServerUrl(null))
        assertEquals("https://example.test", resolveServerUrl("https://example.test/"))
        assertEquals("", advancedServerField("https://films.zayi.my.id"))
        assertEquals("https://example.test", advancedServerField("https://example.test"))
        assertEquals("https://films.zayi.my.id", cleanServerInput(""))
        assertEquals("https://example.test", cleanServerInput("example.test"))
    }

    @Test fun versionRules() {
        assertTrue(isNewerVersion("1.0.1", "1.0.0"))
        assertTrue(isNewerVersion("1.10.0", "1.9.9"))
        assertFalse(isNewerVersion("1.0.0", "1.0.0"))
        assertEquals("1.0.1", updateBadgeVersion("1.0.1", "1.0.0"))
        assertNull(updateBadgeVersion("1.0.0", "1.0.0"))
        assertEquals("Check for updates", updateButtonLabel(null, false, false))
        assertEquals("Download update 1.0.1", updateButtonLabel("1.0.1", false, false))
        assertEquals(
            "Install update 1.0.1",
            updateButtonLabel("1.0.1", false, false, "1.0.1"),
        )
    }

    @Test fun releaseNotesArePlain() {
        val notes = plainReleaseNotes(
            "## 1.0.1\n- **Faster** home\nSHA-256: " + "a".repeat(64)
        )
        assertTrue(notes.contains("Faster home"))
        assertFalse(notes.contains("SHA"))
        assertFalse(notes.contains("**"))
    }

    @Test fun formatting() {
        assertEquals("1h 23m", formatDuration(4980))
        assertEquals("45m", formatDuration(2700))
        assertEquals("", formatDuration(0))
        assertEquals("12:34", formatClock(754))
        assertEquals("1:02:34", formatClock(3754))
        assertEquals("143 MB", formatBytes(143L * 1024 * 1024))
        assertEquals("1.4 GB", formatBytes(1434L * 1024 * 1024))
    }

    @Test fun cardFacts() {
        val card = FilmCard(
            title = "Test",
            duration_seconds = 3600,
            position_seconds = 600,
            actors = listOf("Ann Lee"),
            genres = listOf("Drama", "Comedy", "Extra"),
            countries = listOf("Korea"),
        )
        assertEquals(3000, card.remainingSeconds)
        assertEquals("Ann Lee · Drama, Comedy · Korea", card.tagLine)
    }
}
