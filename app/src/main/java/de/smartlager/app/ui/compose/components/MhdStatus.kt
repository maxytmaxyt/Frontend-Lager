package de.smartlager.app.ui.compose.components

import androidx.compose.ui.graphics.Color
import java.util.Calendar

fun getMhdStatus(mhdStr: String?): Pair<String, Color> {
    if (mhdStr.isNullOrEmpty()) return Pair("", Color.Transparent)
    try {
        val parts = if (mhdStr.contains(".")) mhdStr.split(".") else if (mhdStr.contains("-")) mhdStr.split("-").reversed() else emptyList()
        if (parts.size == 3) {
            val day = parts[0].toInt()
            val month = parts[1].toInt()
            val year = parts[2].toInt()
            val targetCal = Calendar.getInstance().apply { set(year, month - 1, day) }
            val nowCal = Calendar.getInstance()
            val diffMillis = targetCal.timeInMillis - nowCal.timeInMillis
            val diffDays = (diffMillis / (1000 * 60 * 60 * 24)).toInt()

            return when {
                diffDays < 0 -> Pair("Abgelaufen!", Color(0xFFD32F2F))
                diffDays <= 3 -> Pair("Bald ab (${diffDays}T)", Color(0xFFD32F2F))
                diffDays <= 7 -> Pair("MHD: $mhdStr (${diffDays}T)", Color(0xFFF57C00))
                else -> Pair("MHD: $mhdStr", Color.Gray)
            }
        }
    } catch (e: Exception) {
        // ignored
    }
    return Pair("MHD: $mhdStr", Color.Gray)
}
