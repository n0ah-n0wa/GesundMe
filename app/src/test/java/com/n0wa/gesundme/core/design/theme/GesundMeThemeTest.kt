package com.n0wa.gesundme.core.design.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GesundMeThemeTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `brand tokens use charcoal surfaces and a muted rose accent`() {
        assertEquals(Color(0xFF161618), GesundMeColors.Background)
        assertEquals(Color(0xFF1F1F23), GesundMeColors.Surface)
        assertEquals(Color(0xFF2A2A2F), GesundMeColors.SurfaceVariant)
        assertEquals(Color(0xFFC9899A), GesundMeColors.PrimaryRose)
        assertEquals(Color(0xFFF3EEEF), GesundMeColors.TextPrimary)
        assertEquals(Color(0xFF8E8A8C), GesundMeColors.Outline)
        assertEquals(Color(0xFF3A3A40), GesundMeColors.Divider)
        assertEquals(Color(0xFF8FBC8F), GesundMeColors.Success)
        assertEquals(Color(0xFFD4B483), GesundMeColors.Warning)
        assertEquals(Color(0xFFE08A8A), GesundMeColors.Error)
    }

    @Test
    fun `spacing shape and elevation tokens are named and reusable`() {
        assertEquals(16.dp, GesundMeSpacing.Medium)
        assertEquals(12.dp, GesundMeShapes.CardRadius)
        assertEquals(4.dp, GesundMeElevation.Card)
    }

    @Test
    fun `default theme keeps the brand palette instead of dynamic wallpaper colors`() {
        var primary: Color? = null
        var background: Color? = null
        var dynamicDefault: Boolean? = null

        composeRule.setContent {
            dynamicDefault = GesundMeThemeDefaults.DYNAMIC_COLOR
            GesundMeTheme(darkTheme = true) {
                primary = MaterialTheme.colorScheme.primary
                background = MaterialTheme.colorScheme.background
            }
        }

        composeRule.waitForIdle()
        assertFalse(dynamicDefault!!)
        assertEquals(GesundMeColors.PrimaryRose, primary)
        assertEquals(GesundMeColors.Background, background)
        assertNotEquals(Color(0xFFD0BCFF), primary)
    }
}
