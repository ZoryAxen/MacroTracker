package com.macrotracker.app.ui.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.macrotracker.app.data.repository.MacroRepository
import com.macrotracker.app.domain.GoalMode
import com.macrotracker.app.domain.ThemeMode
import com.macrotracker.app.domain.formatFileSize
import com.macrotracker.app.ui.components.ModernCard
import com.macrotracker.app.ui.components.adaptiveHorizontalPadding
import com.macrotracker.app.ui.components.windowWidthBucket
import com.macrotracker.app.ui.theme.tabular
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(repository: MacroRepository) {
    val vm: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory(repository))
    val state by vm.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    var showApiKey by remember { mutableStateOf(false) }
    var modelDropdownExpanded by remember { mutableStateOf(false) }
    var showClearPhotosConfirm by remember { mutableStateOf(false) }
    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        uri?.let { vm.exportJsonBackup(it) }
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) pendingRestoreUri = uri
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        uri?.let { vm.exportCsv(it) }
    }

    LaunchedEffect(Unit) {
        vm.refreshStorageSize()
        vm.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val geminiCard: @Composable () -> Unit = {
        SettingsCard(
            icon = Icons.Outlined.AutoAwesome,
            title = "Gemini AI (Free Tier)"
        ) {
            Text(
                text = "Get a free API key at aistudio.google.com → \"Get API key\" (no credit card required). Your key is encrypted locally on this phone using Android Keystore.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(
                value = state.apiKeyDraft,
                onValueChange = { vm.updateApiKeyDraft(it) },
                label = { Text("Gemini API Key") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showApiKey = !showApiKey }) {
                        Icon(
                            imageVector = if (showApiKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = if (showApiKey) "Hide key" else "Show key"
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )

            ExposedDropdownMenuBox(
                expanded = modelDropdownExpanded && state.availableModels.isNotEmpty(),
                onExpandedChange = {
                    if (state.availableModels.isNotEmpty()) {
                        modelDropdownExpanded = !modelDropdownExpanded
                    }
                }
            ) {
                OutlinedTextField(
                    value = state.modelDraft,
                    onValueChange = { vm.updateModelDraft(it) },
                    label = { Text("Model ID") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    trailingIcon = {
                        if (state.availableModels.isNotEmpty()) {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = modelDropdownExpanded)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(MenuAnchorType.PrimaryEditable, enabled = true)
                )
                ExposedDropdownMenu(
                    expanded = modelDropdownExpanded && state.availableModels.isNotEmpty(),
                    onDismissRequest = { modelDropdownExpanded = false }
                ) {
                    state.availableModels.forEach { model ->
                        DropdownMenuItem(
                            text = { Text(model) },
                            onClick = {
                                vm.updateModelDraft(model)
                                modelDropdownExpanded = false
                            }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { vm.fetchModels() },
                    enabled = !state.isFetchingModels,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (state.isFetchingModels) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text("Fetch Models", style = MaterialTheme.typography.labelLarge)
                }
                OutlinedButton(
                    onClick = { vm.testConnection() },
                    enabled = !state.isTestingConnection,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (state.isTestingConnection) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text("Test Key", style = MaterialTheme.typography.labelLarge)
                }
            }

            state.connectionStatusMessage?.let { status ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = status,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            Button(
                onClick = { vm.saveAiSettings() },
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Save AI Settings", style = MaterialTheme.typography.labelLarge)
            }
        }
    }

    val targetsCard: @Composable () -> Unit = {
        SettingsCard(
            icon = Icons.Outlined.TrackChanges,
            title = "Default Daily Targets"
        ) {
            Text(
                text = "Used automatically whenever you tap \"New Day\". Past days keep their own target snapshots.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = state.caloriesDraft,
                    onValueChange = { vm.updateCaloriesDraft(it) },
                    label = { Text("Calories (kcal)") },
                    textStyle = MaterialTheme.typography.bodyMedium.tabular(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = state.proteinDraft,
                    onValueChange = { vm.updateProteinDraft(it) },
                    label = { Text("Protein (g)") },
                    textStyle = MaterialTheme.typography.bodyMedium.tabular(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GoalMode.entries.forEach { mode ->
                    FilterChip(
                        selected = state.goalModeDraft == mode,
                        onClick = { vm.updateGoalModeDraft(mode) },
                        label = { Text(mode.displayName) }
                    )
                }
            }
            Text(
                text = state.goalModeDraft.shortDescription,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { vm.saveDefaultTargets(applyToActiveDay = false) },
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Save Defaults", style = MaterialTheme.typography.labelLarge)
                }
                FilledTonalButton(
                    onClick = { vm.saveDefaultTargets(applyToActiveDay = true) },
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Apply Today Too", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }

    val appearanceCard: @Composable () -> Unit = {
        SettingsCard(
            icon = Icons.Outlined.Palette,
            title = "Appearance"
        ) {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                ThemeMode.entries.forEachIndexed { idx, mode ->
                    SegmentedButton(
                        selected = state.settings.themeMode == mode,
                        onClick = { vm.setThemeMode(mode) },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = idx,
                            count = ThemeMode.entries.size
                        )
                    ) {
                        Text(mode.displayName, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }

    val photoStorageCard: @Composable () -> Unit = {
        SettingsCard(
            icon = Icons.Outlined.PhotoLibrary,
            title = "Photo Storage"
        ) {
            Text(
                text = "Local meal photos used: ${formatFileSize(state.photoStorageBytes)}",
                style = MaterialTheme.typography.bodyMedium.tabular()
            )
            Text(
                text = "Auto-prune old photos (keeps macro logs):",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            val options = listOf(0 to "Never", 30 to "30 days", 90 to "90 days")
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                options.forEach { (days, label) ->
                    FilterChip(
                        selected = state.settings.photoRetentionDays == days,
                        onClick = { vm.setPhotoRetentionDays(days) },
                        label = { Text(label) }
                    )
                }
            }
            OutlinedButton(
                onClick = { showClearPhotosConfirm = true },
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    Icons.Outlined.DeleteOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Clear All Saved Photos",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }

    val backupCard: @Composable () -> Unit = {
        SettingsCard(
            icon = Icons.Outlined.Download,
            title = "Backup & Export"
        ) {
            Text(
                text = "JSON backups include all logged days, meals, items, favorites, and preferences. Your Gemini API key is never included for security.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            val todayStamp = LocalDate.now().toString()
            Button(
                onClick = { exportJsonLauncher.launch("macrotracker-backup-$todayStamp.json") },
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Export JSON Backup", style = MaterialTheme.typography.labelLarge)
            }
            OutlinedButton(
                onClick = { importJsonLauncher.launch(arrayOf("application/json", "*/*")) },
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Outlined.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Restore JSON Backup", style = MaterialTheme.typography.labelLarge)
            }
            OutlinedButton(
                onClick = { exportCsvLauncher.launch("macrotracker-logs-$todayStamp.csv") },
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Export CSV for Spreadsheets", style = MaterialTheme.typography.labelLarge)
            }
        }
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.surface
                ),
                title = {
                    Text(
                        text = "Settings",
                        style = MaterialTheme.typography.titleLarge
                    )
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            val horizontalPadding = adaptiveHorizontalPadding(windowWidthBucket(maxWidth))
            val isTwoColumn = maxWidth >= 840.dp

            if (isTwoColumn) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(
                            start = horizontalPadding,
                            end = horizontalPadding,
                            top = 8.dp,
                            bottom = 32.dp
                        ),
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        geminiCard()
                        appearanceCard()
                        photoStorageCard()
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        targetsCard()
                        backupCard()
                    }
                }
            } else {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    LazyColumn(
                        modifier = Modifier
                            .widthIn(max = 680.dp)
                            .fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = horizontalPadding,
                            end = horizontalPadding,
                            top = 8.dp,
                            bottom = 32.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        item { geminiCard() }
                        item { targetsCard() }
                        item { appearanceCard() }
                        item { photoStorageCard() }
                        item { backupCard() }
                    }
                }
            }
        }
    }

    if (showClearPhotosConfirm) {
        AlertDialog(
            onDismissRequest = { showClearPhotosConfirm = false },
            shape = RoundedCornerShape(24.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = "Clear all saved photos?",
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text("This deletes all compressed meal photos from app storage to free up space. Your logged meals, macros, and favorites will remain intact.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearPhotosConfirm = false
                        vm.clearAllPhotos()
                    }
                ) {
                    Text("Clear Photos", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearPhotosConfirm = false }) { Text("Cancel") }
            }
        )
    }

    pendingRestoreUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingRestoreUri = null },
            shape = RoundedCornerShape(24.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = "Restore backup?",
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text("Restoring a JSON backup will replace your current logged days and favorites with the contents of the selected file. Your stored Gemini API key will remain untouched.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingRestoreUri = null
                        vm.importJsonBackup(uri)
                    },
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text("Restore")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestoreUri = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SettingsCard(
    icon: ImageVector,
    title: String,
    content: @Composable () -> Unit
) {
    ModernCard(
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium
                )
            }
            content()
        }
    }
}
