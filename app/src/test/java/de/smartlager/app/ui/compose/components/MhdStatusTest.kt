package de.smartlager.app.ui.compose.components

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class MhdStatusTest {

    private fun dateOffsetDays(days: Int, pattern: String = "dd.MM.yyyy"): String {
        val cal = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, days)
        }
        return SimpleDateFormat(pattern, Locale.ROOT).format(cal.time)
    }

    @Test
    fun yesterdayIsMarkedExpiredAndUrgent() {
        val yesterday = dateOffsetDays(-1)
        val (text, _) = getMhdStatus(yesterday)
        assertTrue("Expected Abgelaufen for $yesterday, got '$text'", text.startsWith("Abgelaufen"))
        assertTrue(isMhdUrgent(yesterday))
    }

    @Test
    fun todayIsMarkedExpiringTodayAndUrgent() {
        val today = dateOffsetDays(0)
        val (text, _) = getMhdStatus(today)
        assertTrue("Expected Läuft heute ab for $today, got '$text'", text.contains("heute"))
        assertTrue(isMhdUrgent(today))
    }

    @Test
    fun farFutureDateIsNotUrgent() {
        val future = dateOffsetDays(30, "yyyy-MM-dd")
        val (text, _) = getMhdStatus(future)
        assertTrue(text.startsWith("MHD:"))
        assertFalse(isMhdUrgent(future))
    }
}
