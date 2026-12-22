package com.n0wa.gesundme.core.design.theme

import androidx.compose.ui.graphics.Color

/**
 * Named GesundMe brand tokens.
 *
 * Dark charcoal/graphite surfaces and a muted rose accent are the primary
 * visual identity. Screens should reuse these tokens instead of duplicating
 * raw color literals.
 */
object GesundMeColors {
    val Background = Color(0xFF161618)
    val Surface = Color(0xFF1F1F23)
    val SurfaceVariant = Color(0xFF2A2A2F)
    val SurfaceElevated = Color(0xFF323238)

    val PrimaryRose = Color(0xFFC9899A)
    val PrimaryRoseMuted = Color(0xFFA86F7E)
    val OnPrimary = Color(0xFF2A161C)

    val TextPrimary = Color(0xFFF3EEEF)
    val TextSecondary = Color(0xFFC4BFC1)
    val TextDisabled = Color(0xFF8A8587)

    val Outline = Color(0xFF8E8A8C)
    val Divider = Color(0xFF3A3A40)

    val Success = Color(0xFF8FBC8F)
    val Warning = Color(0xFFD4B483)
    val Error = Color(0xFFE08A8A)
    val OnError = Color(0xFF2A1212)

    val LightBackground = Color(0xFFF6F2F3)
    val LightSurface = Color(0xFFFFFBFC)
    val LightSurfaceVariant = Color(0xFFEDE6E8)
    val LightTextPrimary = Color(0xFF1C1B1F)
    val LightTextSecondary = Color(0xFF5C5658)
    val LightOutline = Color(0xFF8A8184)
}
