package com.n0wa.gesundme.presentation.screens.weight_entries_list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.n0wa.gesundme.presentation.util.DateFormatter
import com.n0wa.gesundme.presentation.util.WeightFormatter
import com.n0wa.gesundme.presentation.viewmodel.WeightEntriesListViewModel
import com.n0wa.gesundme.ui.theme.GesundMeElevation
import com.n0wa.gesundme.ui.theme.GesundMeSpacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeightEntriesListScreen(
    onBackClick: () -> Unit,
    onEditEntryClick: (Long) -> Unit,
    viewModel: WeightEntriesListViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            androidx.compose.material3.TopAppBar(
                title = { Text("Weight Entries") },
                navigationIcon = {
                    TextButton(onClick = onBackClick) {
                        Text("Back")
                    }
                },
                windowInsets = WindowInsets(0, 0, 0, 0)
            )
        }
    ) { paddingValues ->
        WeightEntriesListScreenContent(
            uiState = uiState,
            onEditClick = onEditEntryClick,
            onDeleteClick = viewModel::showDeleteConfirmation,
            modifier = Modifier.padding(paddingValues)
        )

        // Delete Confirmation Dialog
        uiState.entryToDelete?.let { entryId ->
            DeleteConfirmationDialog(
                onConfirm = {
                    viewModel.deleteEntry(entryId)
                    viewModel.hideDeleteConfirmation()
                },
                onDismiss = viewModel::hideDeleteConfirmation
            )
        }
    }
}

@Composable
internal fun WeightEntriesListScreenContent(
    uiState: WeightEntriesListUiState,
    onEditClick: (Long) -> Unit,
    onDeleteClick: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    if (uiState.isLoading && uiState.entries.isEmpty()) {
        Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator()
        }
    } else if (uiState.entries.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .testTag("entries_list_screen"),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "No weight entries yet",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    } else {
        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .padding(GesundMeSpacing.Medium)
                .testTag("entries_list_screen"),
            verticalArrangement = Arrangement.spacedBy(GesundMeSpacing.Small)
        ) {
            items(uiState.entries) { entry ->
                WeightEntryItem(
                    entry = entry,
                    userSettings = uiState.userSettings,
                    onEditClick = { onEditClick(entry.id) },
                    onDeleteClick = { onDeleteClick(entry.id) }
                )
            }
        }
    }

    // Error Message
    uiState.errorMessage?.let { error ->
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(GesundMeSpacing.Medium),
            contentAlignment = Alignment.BottomCenter
        ) {
            Text(
                text = error,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Composable
private fun WeightEntryItem(
    entry: com.n0wa.gesundme.domain.model.WeightEntry,
    userSettings: com.n0wa.gesundme.domain.model.UserSettings?,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.small,
        elevation = CardDefaults.cardElevation(defaultElevation = GesundMeElevation.Card)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(GesundMeSpacing.Medium),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = WeightFormatter.formatWeight(entry.weightKg, userSettings),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = DateFormatter.formatDateShort(entry.timestamp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = DateFormatter.formatTime(entry.timestamp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onEditClick) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = "Edit",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            IconButton(onClick = onDeleteClick) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Delete",
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
private fun DeleteConfirmationDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete Entry") },
        text = { Text("Are you sure you want to delete this entry?") },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Yes, delete")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("No, keep")
            }
        }
    )
}

