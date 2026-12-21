package com.n0wa.gesundme.presentation.screens.main

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.hilt.navigation.compose.hiltViewModel
import com.n0wa.gesundme.R
import com.n0wa.gesundme.presentation.components.GesundMeCard
import com.n0wa.gesundme.presentation.util.DateFormatter
import com.n0wa.gesundme.presentation.util.WeightFormatter
import com.n0wa.gesundme.presentation.viewmodel.MainViewModel
import com.n0wa.gesundme.ui.theme.GesundMeSpacing

@Composable
fun MainScreen(
    onAddWeightClick: () -> Unit,
    onViewAllEntriesClick: () -> Unit,
    viewModel: MainViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    MainScreenContent(
        uiState = uiState,
        onAddWeightClick = onAddWeightClick,
        onViewAllEntriesClick = onViewAllEntriesClick
    )
}

@Composable
internal fun MainScreenContent(
    uiState: MainUiState,
    onAddWeightClick: () -> Unit,
    onViewAllEntriesClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(GesundMeSpacing.Medium)
            .verticalScroll(rememberScrollState())
            .testTag("home_screen"),
        verticalArrangement = Arrangement.spacedBy(GesundMeSpacing.Medium)
    ) {
        if (uiState.isLoading && uiState.lastWeightEntry == null) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else {
            LastWeightCard(
                weightEntry = uiState.lastWeightEntry,
                userSettings = uiState.userSettings
            )

            RecentEntriesCard(
                entries = uiState.recentEntries.take(5),
                userSettings = uiState.userSettings,
                onViewAllClick = onViewAllEntriesClick
            )

            Button(
                onClick = onAddWeightClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = GesundMeSpacing.MinTouchTarget)
                    .testTag("home_add_weight")
            ) {
                Text(stringResource(R.string.add_weight))
            }

            uiState.errorMessage?.let { error ->
                Text(
                    text = error,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}

@Composable
private fun LastWeightCard(
    weightEntry: com.n0wa.gesundme.domain.model.WeightEntry?,
    userSettings: com.n0wa.gesundme.domain.model.UserSettings?
) {
    GesundMeCard {
        Text(
            text = stringResource(R.string.last_recorded_weight),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(GesundMeSpacing.Small))
        if (weightEntry != null) {
            Text(
                text = WeightFormatter.formatWeight(weightEntry.weightKg, userSettings),
                style = MaterialTheme.typography.displayMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(GesundMeSpacing.ExtraSmall))
            Text(
                text = DateFormatter.formatDate(weightEntry.timestamp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Text(
                text = stringResource(R.string.no_entries_yet),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun RecentEntriesCard(
    entries: List<com.n0wa.gesundme.domain.model.WeightEntry>,
    userSettings: com.n0wa.gesundme.domain.model.UserSettings?,
    onViewAllClick: () -> Unit
) {
    GesundMeCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.recent_entries),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (entries.isNotEmpty()) {
                TextButton(
                    onClick = onViewAllClick,
                    modifier = Modifier.heightIn(min = GesundMeSpacing.MinTouchTarget)
                ) {
                    Text(stringResource(R.string.view_all))
                }
            }
        }

        Spacer(modifier = Modifier.height(GesundMeSpacing.Small))

        if (entries.isEmpty()) {
            Text(
                text = stringResource(R.string.no_entries_yet),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Column(
                verticalArrangement = Arrangement.spacedBy(GesundMeSpacing.Small)
            ) {
                entries.forEach { entry ->
                    RecentEntryItem(
                        entry = entry,
                        userSettings = userSettings
                    )
                }
            }
        }
    }
}

@Composable
private fun RecentEntryItem(
    entry: com.n0wa.gesundme.domain.model.WeightEntry,
    userSettings: com.n0wa.gesundme.domain.model.UserSettings?
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = WeightFormatter.formatWeight(entry.weightKg, userSettings),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(GesundMeSpacing.ExtraSmall / 2))
            Row(
                horizontalArrangement = Arrangement.spacedBy(GesundMeSpacing.Small)
            ) {
                Text(
                    text = DateFormatter.formatDateShort(entry.timestamp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = DateFormatter.formatTime(entry.timestamp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
