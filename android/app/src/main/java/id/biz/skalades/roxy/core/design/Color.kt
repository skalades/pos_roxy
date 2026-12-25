package id.biz.skalades.roxy.core.design

import androidx.compose.ui.graphics.Color

// Roxy POS & Admin Design System Tokens (synced with DESIGN.md)
object RoxyColors {
    val Canvas = Color(0xFFF8FAFC)          // slate-50
    val Surface = Color(0xFFFFFFFF)         // white
    val SurfaceMuted = Color(0xFFF1F5F9)    // slate-100
    val Border = Color(0xFFE2E8F0)          // slate-200
    val BorderStrong = Color(0xFFCBD5E1)    // slate-300

    val Primary = Color(0xFF0F766E)         // teal-700 (5.47:1 on white)
    val PrimaryDark = Color(0xFF115E59)     // teal-800 (7.58:1 on white)
    val PrimarySoft = Color(0xFFF0FDFA)     // teal-50
    val PrimaryBorder = Color(0xFF99F6E4)   // teal-200

    val Ink = Color(0xFF0F172A)             // slate-900 (17.06:1 on canvas)
    val TextMain = Color(0xFF0F172A)        // slate-900
    val TextMuted = Color(0xFF475569)       // slate-600 (7.24:1 on canvas)
    val TextSubtle = Color(0xFF64748B)      // slate-500

    // Semantic Status Tokens (all >= 4.5:1)
    val SuccessText = Color(0xFF047857)     // emerald-700
    val SuccessBg = Color(0xFFECFDF5)       // emerald-50
    val SuccessBorder = Color(0xFFA7F3D0)   // emerald-200

    val WarningText = Color(0xFFB45309)     // amber-700
    val WarningBg = Color(0xFFFFFBEB)       // amber-50
    val WarningBorder = Color(0xFFFDE68A)   // amber-200

    val DangerText = Color(0xFFBE123C)      // rose-700
    val DangerBg = Color(0xFFFFF1F2)        // rose-50
    val DangerBorder = Color(0xFFFECDD3)    // rose-200
    val DangerSolid = Color(0xFFE11D48)     // rose-600

    val InfoText = Color(0xFF1D4ED8)        // blue-700
    val InfoBg = Color(0xFFEFF6FF)          // blue-50
    val InfoBorder = Color(0xFFBFDBFE)      // blue-200

    val IndigoText = Color(0xFF4338CA)      // indigo-700
    val IndigoBg = Color(0xFFEEF2FF)        // indigo-50

    val PurpleText = Color(0xFF6D28D9)      // violet-700
    val PurpleBg = Color(0xFFF5F3FF)        // violet-50

    val CyanText = Color(0xFF0E7490)        // cyan-700
    val CyanBg = Color(0xFFECFEFF)          // cyan-50
}

fun semanticColorPair(colorKey: String?): Pair<Color, Color> = when (colorKey) {
    "teal" -> RoxyColors.Primary to RoxyColors.PrimarySoft
    "emerald" -> RoxyColors.SuccessText to RoxyColors.SuccessBg
    "amber" -> RoxyColors.WarningText to RoxyColors.WarningBg
    "rose" -> RoxyColors.DangerText to RoxyColors.DangerBg
    "blue" -> RoxyColors.InfoText to RoxyColors.InfoBg
    "indigo" -> RoxyColors.IndigoText to RoxyColors.IndigoBg
    "violet", "purple" -> RoxyColors.PurpleText to RoxyColors.PurpleBg
    "cyan" -> RoxyColors.CyanText to RoxyColors.CyanBg
    else -> RoxyColors.TextMuted to RoxyColors.SurfaceMuted
}
