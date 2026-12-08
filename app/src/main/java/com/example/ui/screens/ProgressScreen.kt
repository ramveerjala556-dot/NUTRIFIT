package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.RestaurantMenu
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.LocalAppStrings
import com.example.model.DailyLog
import com.example.model.PublicRecipe
import com.example.model.UserProfile
import com.example.model.WeightLog
import com.example.ui.theme.MacroProteinColor
import com.example.ui.theme.WaterBlueColor
import kotlin.math.roundToInt

@Composable
fun ProgressScreen(
    profile: UserProfile,
    weightLogs: List<WeightLog>,
    dailyLogs: List<DailyLog>,
    publicRecipes: List<PublicRecipe>,
    onLogWeight: (Double, String) -> Unit
) {
    val strings = LocalAppStrings.current
    var showWeightDialog by remember { mutableStateOf(false) }
    var weightInput by remember { mutableStateOf((weightLogs.lastOrNull()?.weightKg ?: profile.currentWeightKg).toString()) }
    var noteInput by remember { mutableStateOf("") }

    val orderedLogs = remember(dailyLogs) { dailyLogs.sortedBy { it.dateKey }.takeLast(7) }
    val latestWeight = weightLogs.lastOrNull()?.weightKg ?: profile.currentWeightKg
    val avgCalories = if (orderedLogs.isEmpty()) 0 else orderedLogs.sumOf { it.caloriesConsumed } / orderedLogs.size
    val avgWaterMl = if (orderedLogs.isEmpty()) 0 else orderedLogs.sumOf { it.waterMl } / orderedLogs.size
    val workoutsDone = orderedLogs.count { it.workoutCompleted }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().widthIn(max = 680.dp),
            contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Weight Trend Card
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = MaterialTheme.shapes.large) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(strings.weightTracker, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${(latestWeight * 10.0).roundToInt() / 10.0} kg → Goal ${profile.targetWeightKg} kg",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Button(
                                onClick = { showWeightDialog = true },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("open_log_weight_button")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text(strings.logWeight)
                            }
                        }

                        if (weightLogs.size >= 2) {
                            WeightTrendChart(
                                weights = weightLogs.map { it.weightKg },
                                targetWeight = profile.targetWeightKg,
                                lineColor = MaterialTheme.colorScheme.primary,
                                targetColor = MaterialTheme.colorScheme.tertiary
                            )
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(weightLogs.first().dateKey, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(weightLogs.last().dateKey, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        } else {
                            Text(
                                "Log at least 2 weigh-ins to plot your weight trend line.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.small) {
                            Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.Info, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(strings.weightFluctuationNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            // Weekly Nutrition & Adherence Bars
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = MaterialTheme.shapes.large) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(strings.weeklySummary, style = MaterialTheme.typography.titleMedium)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            StatPill("Avg Intake", "$avgCalories kcal")
                            StatPill("Avg Water", "$avgWaterMl ml")
                            StatPill("Workouts", "$workoutsDone / 7d")
                        }

                        if (orderedLogs.isNotEmpty()) {
                            Text("Calories vs Target (${profile.dailyCalorieTarget} kcal)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            WeeklyBarChart(
                                values = orderedLogs.map { it.caloriesConsumed.toFloat() },
                                labels = orderedLogs.map { it.dateKey.takeLast(5) },
                                target = profile.dailyCalorieTarget.toFloat(),
                                barColor = MaterialTheme.colorScheme.primary
                            )
                            Text("Protein & Hydration Snapshot", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("Protein (g)", style = MaterialTheme.typography.labelSmall, color = MacroProteinColor)
                                    WeeklyBarChart(
                                        values = orderedLogs.map { it.proteinConsumedG.toFloat() },
                                        labels = orderedLogs.map { it.dateKey.takeLast(2) },
                                        target = profile.proteinTargetG.toFloat(),
                                        barColor = MacroProteinColor,
                                        heightDp = 90
                                    )
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("Water (L)", style = MaterialTheme.typography.labelSmall, color = WaterBlueColor)
                                    WeeklyBarChart(
                                        values = orderedLogs.map { it.waterMl / 1000f },
                                        labels = orderedLogs.map { it.dateKey.takeLast(2) },
                                        target = profile.waterTargetMl / 1000f,
                                        barColor = WaterBlueColor,
                                        heightDp = 90
                                    )
                                }
                            }
                        } else {
                            Text(
                                "Complete meals, water, and workouts on the Today tab to build your weekly charts.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Workout Consistency Card
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant), shape = MaterialTheme.shapes.large) {
                    Row(modifier = Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.FitnessCenter, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text("Scheduled Training", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${profile.workoutDays.joinToString(", ")} • ${profile.workoutTime} • ${profile.workoutType} (${profile.workoutDurationMin} min)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Curated Healthy Recipes (Admin Managed)
            if (publicRecipes.isNotEmpty()) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.RestaurantMenu, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Curated High-Protein Recipes", style = MaterialTheme.typography.titleMedium)
                    }
                }
                items(publicRecipes, key = { it.id }) { recipe ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = MaterialTheme.shapes.medium) {
                        Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(recipe.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = MaterialTheme.shapes.small) {
                                    Text(
                                        "${recipe.calories} kcal • ${recipe.proteinG.roundToInt()}g P",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            Text(recipe.culture, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            Text(recipe.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }

    if (showWeightDialog) {
        AlertDialog(
            onDismissRequest = { showWeightDialog = false },
            title = { Text(strings.logWeight) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = weightInput,
                        onValueChange = { weightInput = it },
                        label = { Text(strings.currentWeightLabel) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth().testTag("weight_input_field")
                    )
                    OutlinedTextField(
                        value = noteInput,
                        onValueChange = { noteInput = it },
                        label = { Text("Note (optional)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val w = weightInput.toDoubleOrNull()
                        if (w != null && w in 20.0..300.0) {
                            onLogWeight(w, noteInput)
                            noteInput = ""
                            showWeightDialog = false
                        }
                    },
                    modifier = Modifier.testTag("confirm_log_weight_button")
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showWeightDialog = false }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
private fun StatPill(label: String, value: String) {
    Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.medium) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun WeightTrendChart(
    weights: List<Double>,
    targetWeight: Double,
    lineColor: Color,
    targetColor: Color
) {
    Canvas(modifier = Modifier.fillMaxWidth().height(140.dp).padding(vertical = 8.dp)) {
        val all = weights + targetWeight
        val minVal = (all.minOrNull() ?: 50.0) - 1.5
        val maxVal = (all.maxOrNull() ?: 80.0) + 1.5
        val range = (maxVal - minVal).coerceAtLeast(1.0)

        fun yFor(w: Double): Float = size.height - (((w - minVal) / range).toFloat() * size.height)

        val targetY = yFor(targetWeight)
        drawLine(
            color = targetColor.copy(alpha = 0.6f),
            start = Offset(0f, targetY),
            end = Offset(size.width, targetY),
            strokeWidth = 3f
        )

        val path = Path()
        val stepX = if (weights.size > 1) size.width / (weights.size - 1) else size.width
        weights.forEachIndexed { idx, w ->
            val x = idx * stepX
            val y = yFor(w)
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path = path, color = lineColor, style = Stroke(width = 6f, cap = StrokeCap.Round))
        weights.forEachIndexed { idx, w ->
            drawCircle(color = lineColor, radius = 8f, center = Offset(idx * stepX, yFor(w)))
        }
    }
}

@Composable
private fun WeeklyBarChart(
    values: List<Float>,
    labels: List<String>,
    target: Float,
    barColor: Color,
    heightDp: Int = 120
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Canvas(modifier = Modifier.fillMaxWidth().height(heightDp.dp)) {
            val maxV = maxOf(values.maxOrNull() ?: 1f, target, 1f) * 1.1f
            val count = values.size.coerceAtLeast(1)
            val slotW = size.width / count
            val barW = slotW * 0.52f

            val targetY = size.height - ((target / maxV) * size.height)
            drawLine(
                color = barColor.copy(alpha = 0.35f),
                start = Offset(0f, targetY),
                end = Offset(size.width, targetY),
                strokeWidth = 2f
            )

            values.forEachIndexed { idx, v ->
                val h = ((v / maxV) * size.height).coerceAtLeast(4f)
                val x = idx * slotW + (slotW - barW) / 2f
                drawRect(
                    color = barColor,
                    topLeft = Offset(x, size.height - h),
                    size = androidx.compose.ui.geometry.Size(barW, h)
                )
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
            labels.forEach { lbl ->
                Text(lbl, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
