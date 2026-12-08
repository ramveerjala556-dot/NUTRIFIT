package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.LocalAppStrings
import com.example.domain.NutritionEngine
import com.example.model.DailyLog
import com.example.model.DietPlanRecord
import com.example.model.PlannedMeal
import com.example.model.UserProfile
import com.example.ui.theme.MacroCarbsColor
import com.example.ui.theme.MacroFatColor
import com.example.ui.theme.MacroProteinColor
import com.example.ui.theme.WaterBlueColor
import java.util.Calendar
import kotlin.math.roundToInt

@Composable
fun DashboardScreen(
    profile: UserProfile,
    activePlan: DietPlanRecord?,
    todayLog: DailyLog?,
    todayDayCode: String,
    onAddWater: (Int) -> Unit,
    onToggleMealCompleted: (PlannedMeal) -> Unit,
    onToggleMealSkipped: (PlannedMeal) -> Unit,
    onToggleWorkout: (Int, String) -> Unit,
    onNavigateToPlan: () -> Unit
) {
    val strings = LocalAppStrings.current
    val safety = NutritionEngine.assessSafety(profile)
    val log = todayLog ?: DailyLog(userId = profile.userId, dateKey = "")
    val todayPlannedDay = activePlan?.parsedDays()?.firstOrNull { it.dayCode.equals(todayDayCode, ignoreCase = true) }
        ?: activePlan?.parsedDays()?.firstOrNull()

    val consumedCal = log.caloriesConsumed
    val targetCal = profile.dailyCalorieTarget.coerceAtLeast(1)
    val remainingCal = (targetCal - consumedCal).coerceAtLeast(0)
    val calProgress by animateFloatAsState(
        targetValue = (consumedCal.toFloat() / targetCal.toFloat()).coerceIn(0f, 1f),
        label = "cal_ring"
    )
    val waterProgress by animateFloatAsState(
        targetValue = (log.waterMl.toFloat() / profile.waterTargetMl.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f),
        label = "water_bar"
    )

    val dayOfYear = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
    val quote = strings.motivationQuotes[dayOfYear % strings.motivationQuotes.size]

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().widthIn(max = 680.dp),
            contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Hi, ${profile.displayName}",
                            style = MaterialTheme.typography.headlineMedium
                        )
                        Text(
                            text = "${profile.fitnessGoal.replace('_', ' ')} • ${profile.budgetTier} ₹${profile.dailyBudgetInr}/day",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = todayDayCode,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            if (safety.isMinorUnder18 || safety.hasMedicalConditions) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
                    ) {
                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
                            Icon(
                                Icons.Outlined.WarningAmber,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = if (safety.isMinorUnder18) "Safety Safeguard" else strings.medicalReferralTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                                Text(
                                    text = if (safety.isMinorUnder18) strings.minorSafetyBody else strings.medicalReferralBody,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        }
                    }
                }
            }

            // Calorie & Macro Telemetry Card
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.large
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text(strings.caloriesToday, style = MaterialTheme.typography.titleLarge)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(18.dp)
                        ) {
                            val trackColor = MaterialTheme.colorScheme.surfaceVariant
                            val ringColor = MaterialTheme.colorScheme.primary
                            Box(modifier = Modifier.size(124.dp), contentAlignment = Alignment.Center) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val stroke = Stroke(width = 12.dp.toPx(), cap = StrokeCap.Round)
                                    drawArc(
                                        color = trackColor,
                                        startAngle = -90f,
                                        sweepAngle = 360f,
                                        useCenter = false,
                                        style = stroke
                                    )
                                    drawArc(
                                        color = ringColor,
                                        startAngle = -90f,
                                        sweepAngle = 360f * calProgress,
                                        useCenter = false,
                                        style = stroke
                                    )
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "$remainingCal",
                                        style = MaterialTheme.typography.headlineMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = strings.remainingLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    StatLabelValue(strings.targetLabel, "$targetCal kcal")
                                    StatLabelValue(strings.consumedLabel, "$consumedCal kcal")
                                }
                                MacroBar(
                                    label = strings.proteinLabel,
                                    current = log.proteinConsumedG,
                                    target = profile.proteinTargetG.toDouble(),
                                    color = MacroProteinColor
                                )
                                MacroBar(
                                    label = strings.carbsLabel,
                                    current = log.carbsConsumedG,
                                    target = profile.carbsTargetG.toDouble(),
                                    color = MacroCarbsColor
                                )
                                MacroBar(
                                    label = strings.fatLabel,
                                    current = log.fatConsumedG,
                                    target = profile.fatTargetG.toDouble(),
                                    color = MacroFatColor
                                )
                            }
                        }
                    }
                }
            }

            // Water & Workout Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Card(
                        modifier = Modifier.weight(1f),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.WaterDrop, contentDescription = null, tint = WaterBlueColor)
                                Spacer(Modifier.width(6.dp))
                                Text(strings.waterIntake, style = MaterialTheme.typography.titleSmall)
                            }
                            Text(
                                text = "${log.waterMl} / ${profile.waterTargetMl} ml",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            LinearProgressIndicator(
                                progress = { waterProgress },
                                color = WaterBlueColor,
                                modifier = Modifier.fillMaxWidth().height(7.dp)
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilledTonalButton(
                                    onClick = { onAddWater(250) },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("add_water_250")
                                ) { Text("+250ml", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) }
                                FilledTonalButton(
                                    onClick = { onAddWater(500) },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("add_water_500")
                                ) { Text("+500ml", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) }
                            }
                        }
                    }

                    val isWorkoutScheduledToday = profile.workoutDays.any { it.equals(todayDayCode, ignoreCase = true) }
                    Card(
                        modifier = Modifier.weight(1f),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.FitnessCenter, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(6.dp))
                                Text(strings.todaysWorkout, style = MaterialTheme.typography.titleSmall)
                            }
                            Text(
                                text = if (isWorkoutScheduledToday) "${profile.workoutType} (${profile.workoutDurationMin}m)" else "Rest & Recovery Day",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (isWorkoutScheduledToday) profile.workoutTime else "Light stretching or walk",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = { onToggleWorkout(profile.workoutDurationMin, profile.workoutType) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.fillMaxWidth().testTag("toggle_workout_button")
                            ) {
                                Text(
                                    text = if (log.workoutCompleted) strings.workoutCompleted else strings.markWorkoutDone,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }
                }
            }

            // Today's Meals Section
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(strings.todaysMeals, style = MaterialTheme.typography.titleLarge)
                    OutlinedButton(onClick = onNavigateToPlan) {
                        Text(strings.navPlan)
                    }
                }
            }

            if (todayPlannedDay == null || todayPlannedDay.meals.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(strings.emptyPlanTitle, style = MaterialTheme.typography.titleMedium)
                            Text(strings.emptyPlanBody, style = MaterialTheme.typography.bodyMedium)
                            Button(onClick = onNavigateToPlan, modifier = Modifier.testTag("go_generate_plan_btn")) {
                                Text(strings.generatePlan)
                            }
                        }
                    }
                }
            } else {
                items(todayPlannedDay.meals, key = { it.mealId }) { meal ->
                    val completed = meal.mealId in log.completedMealIds
                    val skipped = meal.mealId in log.skippedMealIds
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = when {
                                completed -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                skipped -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                                else -> MaterialTheme.colorScheme.surface
                            }
                        ),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = meal.slot,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = meal.foodName,
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "${meal.calories} kcal • P ${meal.proteinG}g • C ${meal.carbsG}g • F ${meal.fatG}g",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = { onToggleMealCompleted(meal) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = if (completed) Icons.Filled.CheckCircle else Icons.Outlined.CheckCircle,
                                    contentDescription = "Mark meal completed",
                                    tint = if (completed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = { onToggleMealSkipped(meal) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Mark meal skipped",
                                    tint = if (skipped) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Daily Motivation Card
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = strings.dailyMotivation,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = quote,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatLabelValue(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun MacroBar(label: String, current: Double, target: Double, color: Color) {
    val pct = (current / target.coerceAtLeast(1.0)).toFloat().coerceIn(0f, 1f)
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelSmall)
            Text("${current.roundToInt()}/${target.roundToInt()}g", style = MaterialTheme.typography.labelSmall)
        }
        LinearProgressIndicator(
            progress = { pct },
            color = color,
            modifier = Modifier.fillMaxWidth().height(6.dp)
        )
    }
}
