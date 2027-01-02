package app.podiumpodcasts.podium.stabilization

import app.podiumpodcasts.podium.ui.vm.historySections
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class HistorySectionsTest {
    @Test fun sectionsNeverOverlap() {
        generateSequence(LocalDate.of(2026, 1, 1)) { it.plusDays(1) }.take(800).forEach { day ->
            val s = historySections(day)
            assertTrue("$day: $s", s.year <= s.month && s.month <= s.week && s.week <= day)
        }
    }
    @Test fun midMonthKeepsCalendarSections() {
        val s = historySections(LocalDate.of(2026, 7, 22))
        assertEquals(LocalDate.of(2026, 7, 20), s.week)
        assertEquals(LocalDate.of(2026, 7, 1), s.month)
        assertEquals(LocalDate.of(2026, 1, 1), s.year)
    }
}
