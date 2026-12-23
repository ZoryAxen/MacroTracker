package com.macrotracker.app.ui.logger

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.macrotracker.app.data.media.PhotoStorageManager
import com.macrotracker.app.data.repository.MacroRepository
import com.macrotracker.app.domain.EditableMealItem
import com.macrotracker.app.domain.MealTag
import com.macrotracker.app.domain.formatCalories
import com.macrotracker.app.domain.formatMacro
import com.macrotracker.app.ui.components.ItemEditorDialog
import com.macrotracker.app.ui.components.ModernCard
import com.macrotracker.app.ui.components.ModernSectionHeader
import com.macrotracker.app.ui.components.PhotoLightboxDialog
import com.macrotracker.app.ui.components.ScaleItemDialog
import com.macrotracker.app.ui.components.SecondaryMacrosRow
import com.macrotracker.app.ui.components.adaptiveHorizontalPadding
import com.macrotracker.app.ui.components.windowWidthBucket
import com.macrotracker.app.ui.theme.tabular
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MealLoggerScreen(
    repository: MacroRepository,
    daySessionId: Long?,
    mealId: Long?,
    startManual: Boolean,
    onBack: () -> Unit,
    onGoToSettings: () -> Unit
) {
    val vm: MealLoggerViewModel = viewModel(
        key = "logger_${daySessionId}_${mealId}_$startManual",
        factory = MealLoggerViewModel.Factory(repository, daySessionId, mealId, startManual)
    )
    val state by vm.uiState.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var showAddItemDialog by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<EditableMealItem?>(null) }
    var scalingItem by remember { mutableStateOf<EditableMealItem?>(null) }
    var lightboxFile by remember { mutableStateOf<File?>(null) }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            vm.addPhotoUris(listOf(uri))
        }
        pendingCameraUri = null
    }

    val pickPhotosLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 5)
    ) { uris ->
        if (uris.isNotEmpty()) {
            vm.addPhotoUris(uris)
        }
    }

    LaunchedEffect(Unit) {
        vm.events.collect { event ->
            if (event is MealLoggerViewModel.LoggerEvent.Saved) {
                onBack()
            }
        }
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.surface
                ),
                title = {
                    Text(
                        text = if (state.isEditingExisting) "Edit / Refine Meal" else "Log Meal",
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        bottomBar = {
            Surface(
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding()
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${formatCalories(state.totals.calories)} kcal",
                                        style = MaterialTheme.typography.titleMedium.tabular(),
                                        color = MaterialTheme.colorScheme.secondary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${formatMacro(state.totals.proteinGrams)}g P",
                                        style = MaterialTheme.typography.titleMedium.tabular(),
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                SecondaryMacrosRow(
                                    carbsGrams = state.totals.carbsGrams,
                                    fatGrams = state.totals.fatGrams
                                )
                            }

                            Button(
                                onClick = { vm.saveMeal() },
                                enabled = state.items.isNotEmpty() && !state.isSaving,
                                shape = RoundedCornerShape(999.dp),
                                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp)
                            ) {
                                if (state.isSaving) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                }
                                Text(
                                    text = if (state.isEditingExisting) "Update Meal" else "Save Meal",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { vm.toggleSaveAsFavorite(!state.alsoSaveAsFavorite) }
                                .padding(vertical = 2.dp)
                        ) {
                            Checkbox(
                                checked = state.alsoSaveAsFavorite,
                                onCheckedChange = { vm.toggleSaveAsFavorite(it) },
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Also save to Favorites for 1-tap offline logging",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    ) { padding ->
        val launchCamera: () -> Unit = {
            val uri = vm.createTempCameraUri()
            pendingCameraUri = uri
            takePictureLauncher.launch(uri)
        }
        val launchGallery: () -> Unit = {
            pickPhotosLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            val horizontalPadding = adaptiveHorizontalPadding(windowWidthBucket(maxWidth))
            val isTwoPane = maxWidth >= 800.dp

            if (isTwoPane) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = horizontalPadding),
                    horizontalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(0.5f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                            .padding(top = 8.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        if (state.showMissingKeyBanner) {
                            MissingGeminiKeyBanner(onGoToSettings = onGoToSettings)
                        }
                        PhotosSectionCard(
                            photoPaths = state.photoPaths,
                            photoStorage = repository.photoStorage,
                            onTakePhoto = launchCamera,
                            onPickPhotos = launchGallery,
                            onRemovePhoto = { vm.removePhoto(it) },
                            onOpenLightbox = { lightboxFile = it }
                        )
                        GeminiChatSectionCard(
                            state = state,
                            onPromptChange = { vm.updatePrompt(it) },
                            onAnalyze = { vm.analyzeWithGemini() },
                            onClearError = { vm.clearError() }
                        )
                    }

                    LazyColumn(
                        modifier = Modifier
                            .weight(0.5f)
                            .fillMaxHeight(),
                        contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            MealTitleTagCard(
                                title = state.title,
                                mealTag = state.mealTag,
                                onTitleChange = { vm.updateTitle(it) },
                                onToggleTag = { vm.toggleTag(it) }
                            )
                        }

                        item {
                            FoodItemsHeader(
                                count = state.items.size,
                                onAddManually = { showAddItemDialog = true }
                            )
                        }

                        if (state.items.isEmpty()) {
                            item { EmptyFoodItemsHint() }
                        } else {
                            items(state.items, key = { it.localId }) { item ->
                                LoggerItemRow(
                                    item = item,
                                    onScale = { scalingItem = item },
                                    onEdit = { editingItem = item },
                                    onDelete = { vm.deleteItem(item.localId) }
                                )
                            }
                        }
                    }
                }
            } else {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    LazyColumn(
                        modifier = Modifier
                            .widthIn(max = 720.dp)
                            .fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = horizontalPadding,
                            end = horizontalPadding,
                            top = 8.dp,
                            bottom = 24.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        if (state.showMissingKeyBanner) {
                            item {
                                MissingGeminiKeyBanner(onGoToSettings = onGoToSettings)
                            }
                        }

                        item {
                            PhotosSectionCard(
                                photoPaths = state.photoPaths,
                                photoStorage = repository.photoStorage,
                                onTakePhoto = launchCamera,
                                onPickPhotos = launchGallery,
                                onRemovePhoto = { vm.removePhoto(it) },
                                onOpenLightbox = { lightboxFile = it }
                            )
                        }

                        item {
                            GeminiChatSectionCard(
                                state = state,
                                onPromptChange = { vm.updatePrompt(it) },
                                onAnalyze = { vm.analyzeWithGemini() },
                                onClearError = { vm.clearError() }
                            )
                        }

                        item {
                            MealTitleTagCard(
                                title = state.title,
                                mealTag = state.mealTag,
                                onTitleChange = { vm.updateTitle(it) },
                                onToggleTag = { vm.toggleTag(it) }
                            )
                        }

                        item {
                            FoodItemsHeader(
                                count = state.items.size,
                                onAddManually = { showAddItemDialog = true }
                            )
                        }

                        if (state.items.isEmpty()) {
                            item { EmptyFoodItemsHint() }
                        } else {
                            items(state.items, key = { it.localId }) { item ->
                                LoggerItemRow(
                                    item = item,
                                    onScale = { scalingItem = item },
                                    onEdit = { editingItem = item },
                                    onDelete = { vm.deleteItem(item.localId) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddItemDialog) {
        ItemEditorDialog(
            title = "Add Food Item",
            onDismiss = { showAddItemDialog = false },
            onSave = { name, qty, cal, pro, carb, fat ->
                vm.addManualItem(name, qty, cal, pro, carb, fat)
                showAddItemDialog = false
            }
        )
    }

    editingItem?.let { item ->
        ItemEditorDialog(
            title = "Edit Food Item",
            initialName = item.name,
            initialQuantity = item.quantityLabel,
            initialCalories = item.calories,
            initialProtein = item.proteinGrams,
            initialCarbs = item.carbsGrams,
            initialFat = item.fatGrams,
            onDismiss = { editingItem = null },
            onSave = { name, qty, cal, pro, carb, fat ->
                vm.updateItem(
                    item.copy(
                        name = name,
                        quantityLabel = qty,
                        calories = cal,
                        proteinGrams = pro,
                        carbsGrams = carb,
                        fatGrams = fat
                    )
                )
                editingItem = null
            }
        )
    }

    scalingItem?.let { item ->
        ScaleItemDialog(
            itemName = item.name,
            onDismiss = { scalingItem = null },
            onScale = { factor ->
                vm.scaleItem(item.localId, factor)
                scalingItem = null
            }
        )
    }

    lightboxFile?.let { file ->
        PhotoLightboxDialog(file = file, onDismiss = { lightboxFile = null })
    }
}

@Composable
private fun MissingGeminiKeyBanner(onGoToSettings: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.22f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Gemini API key not set",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
                Text(
                    text = "Add your free Google AI Studio key in Settings, or use manual entry below.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
            TextButton(onClick = onGoToSettings) {
                Text("Settings")
            }
        }
    }
}

@Composable
private fun PhotosSectionCard(
    photoPaths: List<String>,
    photoStorage: PhotoStorageManager,
    onTakePhoto: () -> Unit,
    onPickPhotos: () -> Unit,
    onRemovePhoto: (String) -> Unit,
    onOpenLightbox: (File) -> Unit
) {
    ModernCard(shape = RoundedCornerShape(20.dp)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Meal Photos (optional)",
                style = MaterialTheme.typography.titleSmall
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onTakePhoto,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Outlined.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Camera", style = MaterialTheme.typography.labelLarge)
                }
                OutlinedButton(
                    onClick = onPickPhotos,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Gallery", style = MaterialTheme.typography.labelLarge)
                }
            }

            if (photoPaths.isNotEmpty()) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    photoPaths.forEach { fileName ->
                        val file = remember(fileName) {
                            photoStorage.resolvePhotoFile(fileName)
                        }
                        Box(modifier = Modifier.size(84.dp)) {
                            AsyncImage(
                                model = file,
                                contentDescription = "Meal photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onOpenLightbox(file) }
                            )
                            IconButton(
                                onClick = { onRemovePhoto(fileName) },
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(3.dp)
                                    .size(22.dp)
                                    .background(Color.Black.copy(alpha = 0.65f), CircleShape)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Remove photo",
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GeminiChatSectionCard(
    state: MealLoggerUiState,
    onPromptChange: (String) -> Unit,
    onAnalyze: () -> Unit,
    onClearError: () -> Unit
) {
    ModernCard(shape = RoundedCornerShape(20.dp)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(28.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Text(
                    text = "Gemini AI Analysis & Refinement",
                    style = MaterialTheme.typography.titleSmall
                )
            }

            if (state.chatHistory.isNotEmpty()) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    state.chatHistory.forEach { turn ->
                        val isUser = turn.role == "user"
                        val bubbleShape = if (isUser) {
                            RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 4.dp)
                        } else {
                            RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 4.dp, bottomEnd = 16.dp)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
                        ) {
                            Surface(
                                shape = bubbleShape,
                                color = if (isUser) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                modifier = Modifier.widthIn(max = 290.dp)
                            ) {
                                Text(
                                    text = turn.text,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isUser) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                                )
                            }
                        }
                    }
                }
            }

            val hint = if (state.items.isEmpty()) {
                "e.g., 2 eggs, sourdough toast, and iced latte..."
            } else {
                "Refine: \"ate half the rice\", \"add 1 scoop whey\"..."
            }

            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = state.promptInput,
                    onValueChange = onPromptChange,
                    placeholder = { Text(hint, style = MaterialTheme.typography.bodySmall) },
                    maxLines = 4,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = onAnalyze,
                    enabled = !state.isAnalyzing,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp)
                ) {
                    if (state.isAnalyzing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Send,
                            contentDescription = "Send to Gemini",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            if (state.photoPaths.isNotEmpty() && state.items.isEmpty() && state.promptInput.isBlank()) {
                Text(
                    text = "Tip: Tap Send right away to analyze your photo(s), or add notes like portion size or sauces.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            state.errorMessage?.let { error ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = error,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = onClearError,
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Dismiss",
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MealTitleTagCard(
    title: String,
    mealTag: MealTag?,
    onTitleChange: (String) -> Unit,
    onToggleTag: (MealTag) -> Unit
) {
    ModernCard(shape = RoundedCornerShape(20.dp)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = title,
                onValueChange = onTitleChange,
                label = { Text("Meal title") },
                placeholder = { Text("e.g., Chicken Rice Bowl") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MealTag.entries.forEach { tag ->
                    FilterChip(
                        selected = mealTag == tag,
                        onClick = { onToggleTag(tag) },
                        label = { Text(tag.displayName) }
                    )
                }
            }
        }
    }
}

@Composable
private fun FoodItemsHeader(
    count: Int,
    onAddManually: () -> Unit
) {
    ModernSectionHeader(
        title = "Food Items",
        countBadge = count.toString(),
        trailing = {
            TextButton(onClick = onAddManually) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Add Manually")
            }
        }
    )
}

@Composable
private fun EmptyFoodItemsHint() {
    ModernCard(
        shape = RoundedCornerShape(16.dp),
        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = "No items yet. Analyze with Gemini above or tap \"Add Manually\".",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(18.dp)
        )
    }
}

@Composable
private fun LoggerItemRow(
    item: EditableMealItem,
    onScale: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    ModernCard(shape = RoundedCornerShape(16.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = item.quantityLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${formatCalories(item.calories)} kcal · ${formatMacro(item.proteinGrams)}g P" +
                        "  (C ${formatMacro(item.carbsGrams)}g / F ${formatMacro(item.fatGrams)}g)",
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    color = MaterialTheme.colorScheme.primary
                )
            }
            IconButton(onClick = onScale) {
                Icon(Icons.Rounded.Tune, contentDescription = "Scale item", modifier = Modifier.size(20.dp))
            }
            IconButton(onClick = onEdit) {
                Icon(Icons.Outlined.Edit, contentDescription = "Edit item", modifier = Modifier.size(20.dp))
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Outlined.DeleteOutline,
                    contentDescription = "Delete item",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
