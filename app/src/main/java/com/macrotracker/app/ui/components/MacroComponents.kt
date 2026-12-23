package com.macrotracker.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.macrotracker.app.data.local.MealItemEntity
import com.macrotracker.app.data.local.MealWithItems
import com.macrotracker.app.data.media.PhotoStorageManager
import com.macrotracker.app.domain.EditableMealItem
import com.macrotracker.app.domain.GoalMode
import com.macrotracker.app.domain.formatCalories
import com.macrotracker.app.domain.formatMacro
import com.macrotracker.app.domain.formatTime
import com.macrotracker.app.ui.theme.CarbsTint
import com.macrotracker.app.ui.theme.FatTint
import com.macrotracker.app.ui.theme.tabular
import java.io.File

@Composable
fun MacroProgressRing(
    title: String,
    valueText: String,
    targetText: String,
    statusText: String,
    progress: Float,
    ringColor: Color,
    modifier: Modifier = Modifier,
    size: Dp = 132.dp,
    strokeWidth: Dp = 12.dp
) {
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val clamped = progress.coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = clamped,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "ringProgress"
    )
    val valueStyle = if (size >= 126.dp) {
        MaterialTheme.typography.headlineMedium.tabular()
    } else {
        MaterialTheme.typography.headlineSmall.tabular()
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(size)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = strokeWidth.toPx()
                val inset = stroke / 2f
                val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
                drawArc(
                    color = trackColor,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
                if (animatedProgress > 0f) {
                    drawArc(
                        color = ringColor,
                        startAngle = -90f,
                        sweepAngle = 360f * animatedProgress,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = valueText,
                    style = valueStyle,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                Text(
                    text = targetText,
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(4.dp))
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = ringColor.copy(alpha = 0.12f)
        ) {
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelSmall.tabular(),
                color = ringColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
    }
}

@Composable
fun SecondaryMacrosRow(
    carbsGrams: Double,
    fatGrams: Double,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CompactMacroChip(label = "Carbs", value = "${formatMacro(carbsGrams)}g", tint = CarbsTint)
        CompactMacroChip(label = "Fat", value = "${formatMacro(fatGrams)}g", tint = FatTint)
    }
}

@Composable
fun CompactMacroChip(
    label: String,
    value: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = tint.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.22f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(tint)
            )
            Text(
                text = "$label $value",
                style = MaterialTheme.typography.labelSmall.tabular(),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun MealCard(
    mealWithItems: MealWithItems,
    photoStorage: PhotoStorageManager,
    onEditMeal: () -> Unit,
    onSaveFavorite: () -> Unit,
    onLogAgain: () -> Unit,
    onDeleteMeal: () -> Unit,
    onUpdateItem: (MealItemEntity) -> Unit,
    onScaleItem: (MealItemEntity, Double) -> Unit,
    onDeleteItem: (Long) -> Unit,
    modifier: Modifier = Modifier,
    initiallyExpanded: Boolean = false
) {
    var expanded by remember(mealWithItems.meal.id) { mutableStateOf(initiallyExpanded) }
    var showMenu by remember { mutableStateOf(false) }
    var lightboxFile by remember { mutableStateOf<File?>(null) }
    var editingItem by remember { mutableStateOf<MealItemEntity?>(null) }
    var scalingItem by remember { mutableStateOf<MealItemEntity?>(null) }

    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
        label = "mealChevron"
    )

    val photos = remember(mealWithItems.meal.photoPathsJson) {
        mealWithItems.meal.decodePhotoPaths()
            .map { photoStorage.resolvePhotoFile(it) }
            .filter { it.exists() }
    }
    val totals = mealWithItems.totals
    val sortedItems = mealWithItems.sortedItems

    ModernCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = mealWithItems.meal.title,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        mealWithItems.tag?.let { tag ->
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = tag.displayName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = formatTime(mealWithItems.meal.loggedAt),
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Box {
                    IconButton(
                        onClick = { showMenu = true },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "Meal actions"
                        )
                    }
                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Edit / Refine with AI") },
                            leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                            onClick = {
                                showMenu = false
                                onEditMeal()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Save to Favorites") },
                            leadingIcon = { Icon(Icons.Outlined.BookmarkAdd, contentDescription = null) },
                            onClick = {
                                showMenu = false
                                onSaveFavorite()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Log Again Today") },
                            leadingIcon = { Icon(Icons.Outlined.ContentCopy, contentDescription = null) },
                            onClick = {
                                showMenu = false
                                onLogAgain()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Delete Meal", color = MaterialTheme.colorScheme.error) },
                            leadingIcon = {
                                Icon(
                                    Icons.Outlined.DeleteOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                            },
                            onClick = {
                                showMenu = false
                                onDeleteMeal()
                            }
                        )
                    }
                }
            }

            if (photos.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    photos.forEach { file ->
                        AsyncImage(
                            model = file,
                            contentDescription = "Meal photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(70.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { lightboxFile = file }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Primary macros prominent, C/F quiet
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { expanded = !expanded }
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "${formatCalories(totals.calories)} kcal",
                        style = MaterialTheme.typography.titleMedium.tabular(),
                        color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${formatMacro(totals.proteinGrams)}g protein",
                        style = MaterialTheme.typography.titleSmall.tabular(),
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Icon(
                    imageVector = Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Hide items" else "Show items",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.rotate(chevronRotation)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                SecondaryMacrosRow(
                    carbsGrams = totals.carbsGrams,
                    fatGrams = totals.fatGrams
                )
                Text(
                    text = "${sortedItems.size} item${if (sortedItems.size == 1) "" else "s"}",
                    style = MaterialTheme.typography.labelSmall.tabular(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(modifier = Modifier.padding(top = 12.dp)) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    Spacer(modifier = Modifier.height(10.dp))

                    if (mealWithItems.meal.aiSummary.isNotBlank()) {
                        Text(
                            text = mealWithItems.meal.aiSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 10.dp)
                        )
                    }

                    sortedItems.forEachIndexed { idx, item ->
                        if (idx > 0) {
                            Spacer(modifier = Modifier.height(6.dp))
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = "${item.quantityLabel} · ${formatCalories(item.calories)} kcal · ${formatMacro(item.proteinGrams)}g P" +
                                            " (C ${formatMacro(item.carbsGrams)}g / F ${formatMacro(item.fatGrams)}g)",
                                        style = MaterialTheme.typography.bodySmall.tabular(),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = { scalingItem = item },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Tune,
                                        contentDescription = "Scale portion",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { editingItem = item },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Edit,
                                        contentDescription = "Edit item",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteItem(item.id) },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = "Delete item",
                                        modifier = Modifier.size(18.dp),
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onEditMeal,
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Refine / Edit")
                        }
                        OutlinedButton(
                            onClick = onLogAgain,
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Log Again")
                        }
                    }
                }
            }
        }
    }

    lightboxFile?.let { file ->
        PhotoLightboxDialog(file = file, onDismiss = { lightboxFile = null })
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
                onUpdateItem(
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
                onScaleItem(item, factor)
                scalingItem = null
            }
        )
    }
}

@Composable
fun PhotoLightboxDialog(
    file: File,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.92f))
                .clickable(onClick = onDismiss)
        ) {
            AsyncImage(
                model = file,
                contentDescription = "Full meal photo",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(20.dp)
                    .background(Color.Black.copy(alpha = 0.5f), CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close",
                    tint = Color.White
                )
            }
        }
    }
}

@Composable
fun ItemEditorDialog(
    title: String,
    initialName: String = "",
    initialQuantity: String = "1 serving",
    initialCalories: Double = 0.0,
    initialProtein: Double = 0.0,
    initialCarbs: Double = 0.0,
    initialFat: Double = 0.0,
    onDismiss: () -> Unit,
    onSave: (name: String, quantity: String, calories: Double, protein: Double, carbs: Double, fat: Double) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var quantity by remember { mutableStateOf(initialQuantity) }
    var calories by remember { mutableStateOf(if (initialCalories == 0.0 && initialName.isEmpty()) "" else formatMacro(initialCalories)) }
    var protein by remember { mutableStateOf(if (initialProtein == 0.0 && initialName.isEmpty()) "" else formatMacro(initialProtein)) }
    var carbs by remember { mutableStateOf(if (initialCarbs == 0.0 && initialName.isEmpty()) "" else formatMacro(initialCarbs)) }
    var fat by remember { mutableStateOf(if (initialFat == 0.0 && initialName.isEmpty()) "" else formatMacro(initialFat)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Food name") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = quantity,
                    onValueChange = { quantity = it },
                    label = { Text("Portion / quantity") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = calories,
                        onValueChange = { calories = it },
                        label = { Text("Calories") },
                        textStyle = MaterialTheme.typography.bodyMedium.tabular(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = protein,
                        onValueChange = { protein = it },
                        label = { Text("Protein (g)") },
                        textStyle = MaterialTheme.typography.bodyMedium.tabular(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = carbs,
                        onValueChange = { carbs = it },
                        label = { Text("Carbs (g)") },
                        textStyle = MaterialTheme.typography.bodyMedium.tabular(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = fat,
                        onValueChange = { fat = it },
                        label = { Text("Fat (g)") },
                        textStyle = MaterialTheme.typography.bodyMedium.tabular(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        name.trim().ifBlank { "Food item" },
                        quantity.trim().ifBlank { "1 serving" },
                        calories.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
                        protein.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
                        carbs.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
                        fat.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                    )
                },
                shape = RoundedCornerShape(999.dp)
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScaleItemDialog(
    itemName: String,
    onDismiss: () -> Unit,
    onScale: (Double) -> Unit
) {
    var custom by remember { mutableStateOf("") }
    val presets = listOf(0.5 to "0.5×", 0.75 to "0.75×", 1.25 to "1.25×", 1.5 to "1.5×", 2.0 to "2×")

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = "Scale Portion",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Multiply macros for \"$itemName\":",
                    style = MaterialTheme.typography.bodyMedium
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    presets.forEach { (factor, label) ->
                        AssistChip(
                            onClick = { onScale(factor) },
                            shape = RoundedCornerShape(999.dp),
                            label = {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge.tabular()
                                )
                            }
                        )
                    }
                }
                OutlinedTextField(
                    value = custom,
                    onValueChange = { custom = it },
                    label = { Text("Custom multiplier (e.g. 0.33)") },
                    textStyle = MaterialTheme.typography.bodyMedium.tabular(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val value = custom.toDoubleOrNull()
                    if (value != null && value > 0.0) onScale(value)
                },
                enabled = (custom.toDoubleOrNull() ?: 0.0) > 0.0,
                shape = RoundedCornerShape(999.dp)
            ) {
                Text("Apply")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun EditTargetsDialog(
    title: String = "Edit Targets",
    initialCalories: Int,
    initialProtein: Int,
    initialMode: GoalMode,
    onDismiss: () -> Unit,
    onSave: (calories: Int, protein: Int, mode: GoalMode) -> Unit
) {
    var caloriesText by remember { mutableStateOf(initialCalories.toString()) }
    var proteinText by remember { mutableStateOf(initialProtein.toString()) }
    var selectedMode by remember { mutableStateOf(initialMode) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = caloriesText,
                    onValueChange = { caloriesText = it },
                    label = { Text("Calorie target (kcal)") },
                    textStyle = MaterialTheme.typography.bodyMedium.tabular(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = proteinText,
                    onValueChange = { proteinText = it },
                    label = { Text("Protein minimum (g)") },
                    textStyle = MaterialTheme.typography.bodyMedium.tabular(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Goal Mode",
                    style = MaterialTheme.typography.labelLarge
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GoalMode.entries.forEach { mode ->
                        FilterChip(
                            selected = selectedMode == mode,
                            onClick = { selectedMode = mode },
                            label = { Text(mode.displayName) }
                        )
                    }
                }
                Text(
                    text = selectedMode.shortDescription,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cal = caloriesText.toIntOrNull() ?: initialCalories
                    val pro = proteinText.toIntOrNull() ?: initialProtein
                    onSave(cal.coerceIn(500, 10000), pro.coerceIn(20, 600), selectedMode)
                },
                shape = RoundedCornerShape(999.dp)
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

fun EditableMealItem.toEntity(mealId: Long, sortOrder: Int): MealItemEntity = MealItemEntity(
    mealId = mealId,
    name = name,
    quantityLabel = quantityLabel,
    calories = calories,
    proteinGrams = proteinGrams,
    carbsGrams = carbsGrams,
    fatGrams = fatGrams,
    sortOrder = sortOrder
)
