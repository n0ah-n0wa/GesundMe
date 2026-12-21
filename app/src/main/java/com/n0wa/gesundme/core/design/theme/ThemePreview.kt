package com.n0wa.gesundme.core.design.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview

@Preview(name = "GesundMe dark brand", showBackground = true)
@Composable
fun GesundMeDarkThemePreview() {
    GesundMeTheme(darkTheme = true, dynamicColor = false) {
        ThemePreviewSurface()
    }
}

@Preview(name = "GesundMe light brand", showBackground = true)
@Composable
fun GesundMeLightThemePreview() {
    GesundMeTheme(darkTheme = false, dynamicColor = false) {
        ThemePreviewSurface()
    }
}

@Composable
private fun ThemePreviewSurface() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .padding(GesundMeSpacing.Medium),
        verticalArrangement = Arrangement.spacedBy(GesundMeSpacing.Medium),
    ) {
        Text(
            text = "GesundMe",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.small,
            elevation = CardDefaults.cardElevation(defaultElevation = GesundMeElevation.Card),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(
                modifier = Modifier.padding(GesundMeSpacing.Medium),
                verticalArrangement = Arrangement.spacedBy(GesundMeSpacing.Small),
            ) {
                Text(
                    text = "Last recorded weight",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "70.0 kg",
                    style = MaterialTheme.typography.displayMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(GesundMeSpacing.Small)) {
                    Text("Saved", color = GesundMeColors.Success)
                    Text("Check reminder", color = GesundMeColors.Warning)
                    Text("Could not save", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}
