package com.n0wa.gesundme.core.design.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

object GesundMeSpacing {
    val ExtraSmall = 4.dp
    val Small = 8.dp
    val Medium = 16.dp
    val Large = 24.dp
    val ExtraLarge = 32.dp
    val MinTouchTarget = 48.dp
}

object GesundMeElevation {
    val None = 0.dp
    val Card = 4.dp
    val Dialog = 8.dp
}

object GesundMeShapes {
    val CardRadius = 12.dp
    val DialogRadius = 16.dp

    val Material = Shapes(
        extraSmall = RoundedCornerShape(8.dp),
        small = RoundedCornerShape(CardRadius),
        medium = RoundedCornerShape(DialogRadius),
        large = RoundedCornerShape(20.dp),
        extraLarge = RoundedCornerShape(28.dp),
    )
}

object GesundMeThemeDefaults {
    const val DYNAMIC_COLOR = false
    const val DARK_THEME_PRIMARY = true
}
