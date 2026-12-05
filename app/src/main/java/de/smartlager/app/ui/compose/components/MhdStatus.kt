package de.smartlager.app.ui.compose.components

import androidx.compose.ui.graphics.Color
import java.util.Calendar
import kotlin.math.roundToInt

private fun parseMhdDiffDays(mhdStr: String?): Pair<String, Int>? {
    if (mhdStr.isNullOrBlank()) return null
    val trimmed = mhdStr.trim()
    try {
        val parts = when {
            trimmed.contains(".") -> trimmed.split(".")
            trimmed.contains("-") -> trimmed.split("-").reversed()
            else -> emptyList()
        }
        if (parts.size == 3) {
            val day = parts[0].trim().toInt()
            val month = parts[1].trim().toInt()
            var year = parts[2].trim().toInt()
            if (year in 0..99) year += 2000
            if (month !in 1..12 || day !in 1..31) return null

            val targetCal = Calendar.getInstance().apply {
                set(year, month - 1, day, 0, 0, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val nowCal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val diffDays = ((targetCal.timeInMillis - nowCal.timeInMillis) / 86_400_000.0).roundToInt()
            val formatted = "%02d.%02d.%04d".format(day, month, year)
            return Pair(formatted, diffDays)
        }
    } catch (_: Exception) {
        // Fallback below
    }
    return null
}

fun getMhdStatus(mhdStr: String?, isDark: Boolean = false): Pair<String, Color> {
    if (mhdStr.isNullOrBlank()) return Pair("", Color.Transparent)
    val errorColor = if (isDark) Color(0xFFF87171) else Color(0xFFDC2626)
    val warningColor = if (isDark) Color(0xFFFBBF24) else Color(0xFFD97706)
    val neutralColor = if (isDark) Color(0xFFCBD5E1) else Color(0xFF475569)
    val parsed = parseMhdDiffDays(mhdStr)
    if (parsed != null) {
        val (formatted, diffDays) = parsed
        return when {
            diffDays < 0 -> Pair("Abgelaufen ($formatted)", errorColor)
            diffDays == 0 -> Pair("Läuft heute ab!", errorColor)
            diffDays <= 3 -> Pair("Bald ab (${diffDays}T)", errorColor)
            diffDays <= 7 -> Pair("MHD: $formatted (${diffDays}T)", warningColor)
            else -> Pair("MHD: $formatted", neutralColor)
        }
    }
    return Pair("MHD: ${mhdStr.trim()}", neutralColor)
}

fun isMhdUrgent(mhdStr: String?): Boolean {
    val parsed = parseMhdDiffDays(mhdStr) ?: return false
    return parsed.second <= 7
}
