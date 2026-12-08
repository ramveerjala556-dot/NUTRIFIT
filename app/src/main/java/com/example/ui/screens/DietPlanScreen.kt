package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.LocalAppStrings
import com.example.core.localizedLabel
import com.example.domain.PdfPlanExporter
import com.example.domain.ShoppingListAggregator
import com.example.model.AppLanguage
import com.example.model.DietPlanRecord
import com.example.model.PlannedMeal
import com.example.model.UserProfile
import com.example.viewmodel.AsyncActionState
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DietPlanScreen(
    profile: UserProfile,
    plans: List<DietPlanRecord>,
    planGenState: AsyncActionState,
    swapMealState: AsyncActionState,
    onGeneratePlan: () -> Unit,
    onSwapMeal: (DietPlanRecord, Int, Int, String) -> Unit,
    onSelectActivePlan: (String) -> Unit,
    onFlagUnverifiedFood: (String) -> Unit,
    onShowToast: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val language = AppLanguage.fromRaw(profile.preferredLanguage)
    val activePlan = plans.firstOrNull { it.activePlan } ?: plans.firstOrNull()
    val days = remember(activePlan) { activePlan?.parsedDays() ?: emptyList() }

    var selectedDayIdx by remember { mutableIntStateOf(0) }
    val safeDayIdx = selectedDayIdx.coerceIn(0, (days.size - 1).coerceAtLeast(0))
    val currentDay = days.getOrNull(safeDayIdx)

    var detailMealPair by remember { mutableStateOf<Pair<Int, PlannedMeal>?>(null) }
    var swapTargetPair by remember { mutableStateOf<Pair<Int, PlannedMeal>?>(null) }
    var swapPreference by remember { mutableStateOf("") }
    var showShoppingSheet by remember { mutableStateOf(false) }
    var showHistorySheet by remember { mutableStateOf(false) }

    val pdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null && activePlan != null) {
            PdfPlanExporter.writeDietPlanPdf(context, uri, profile, activePlan)
                .onSuccess { onShowToast("7-Day Diet Plan PDF saved!") }
                .onFailure { onShowToast(it.localizedMessage ?: "PDF export failed") }
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().widthIn(max = 700.dp),
            contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.large
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = activePlan?.title ?: strings.emptyPlanTitle,
                                    style = MaterialTheme.typography.titleLarge
                                )
                                Text(
                                    text = if (activePlan != null)
                                        "Target ${activePlan.dailyCalorieTarget} kcal • Avg ${activePlan.plannedAvgCalories} kcal • ~₹${activePlan.estimatedWeeklyCostInr}/week"
                                    else strings.emptyPlanBody,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (planGenState is AsyncActionState.Loading) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.5.dp)
                                Text(planGenState.status.ifBlank { strings.generatingPlan }, style = MaterialTheme.typography.bodyMedium)
                            }
                        } else if (planGenState is AsyncActionState.Error) {
                            Text(planGenState.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = onGeneratePlan,
                                enabled = planGenState !is AsyncActionState.Loading,
                                modifier = Modifier.weight(1f).testTag("generate_diet_plan_button")
                            ) {
                                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (activePlan == null) strings.generatePlan else strings.regeneratePlan)
                            }
                            if (plans.size > 1) {
                                OutlinedButton(onClick = { showHistorySheet = true }) {
                                    Icon(Icons.Outlined.History, contentDescription = strings.planHistory, modifier = Modifier.size(18.dp))
                                }
                            }
                        }

                        if (activePlan != null) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = { showShoppingSheet = true },
                                    modifier = Modifier.weight(1f).testTag("open_shopping_list_btn")
                                ) {
                                    Icon(Icons.Outlined.ShoppingCart, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(strings.shoppingList)
                                }
                                OutlinedButton(
                                    onClick = { pdfLauncher.launch("NutriFit_7Day_Plan.pdf") },
                                    modifier = Modifier.weight(1f).testTag("export_pdf_btn")
                                ) {
                                    Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(strings.exportPdf)
                                }
                            }
                        }
                    }
                }
            }

            if (days.isNotEmpty()) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        itemsIndexed(days) { idx, day ->
                            FilterChip(
                                selected = idx == safeDayIdx,
                                onClick = { selectedDayIdx = idx },
                                label = {
                                    Text(if (day.workoutDay) "${day.dayCode} • Gym" else day.dayCode)
                                }
                            )
                        }
                    }
                }
            }

            if (currentDay != null) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${currentDay.dayName} ${if (currentDay.workoutDay) "(Workout Day)" else "(Rest Day)"}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Planned: ${currentDay.totalCalories} / ${currentDay.targetCalories} kcal • ~₹${currentDay.estimatedCostInr}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            Text(
                                text = "P ${currentDay.totalProteinG}g • C ${currentDay.totalCarbsG}g • F ${currentDay.totalFatG}g",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }

                itemsIndexed(currentDay.meals, key = { idx, m -> "${currentDay.dayCode}_${m.mealId}_$idx" }) { mealIdx, meal ->
                    Card(
                        onClick = { detailMealPair = mealIdx to meal },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = meal.slot,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Surface(
                                    color = if (meal.verified) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.tertiaryContainer,
                                    shape = MaterialTheme.shapes.small
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (meal.verified) {
                                            Icon(Icons.Outlined.Verified, contentDescription = null, modifier = Modifier.size(13.dp))
                                            Spacer(Modifier.width(4.dp))
                                        }
                                        Text(
                                            text = if (meal.verified) strings.verifiedBadge else strings.estimatedBadge,
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                }
                            }
                            Text(meal.foodName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "${meal.calories} kcal • P ${meal.proteinG}g • C ${meal.carbsG}g • F ${meal.fatG}g • Fiber ${meal.fiberG}g • ~₹${meal.estimatedCostInr}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                                TextButton(
                                    onClick = {
                                        swapPreference = ""
                                        swapTargetPair = mealIdx to meal
                                    }
                                ) {
                                    Icon(Icons.Outlined.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(strings.swapMeal)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Meal Detail Sheet
    detailMealPair?.let { (idx, meal) ->
        ModalBottomSheet(onDismissRequest = { detailMealPair = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("${meal.slot} • ${meal.foodName}", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "${meal.calories} kcal | Protein ${meal.proteinG}g | Carbs ${meal.carbsG}g | Fat ${meal.fatG}g | Fiber ${meal.fiberG}g",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                if (meal.unverifiedNotes.isNotBlank()) {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
                        Text(meal.unverifiedNotes, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
                    }
                }
                Text(strings.ingredientsLabel, style = MaterialTheme.typography.titleMedium)
                meal.ingredients.forEach { ing ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${ing.foodName} (${ing.quantityGrams.roundToInt()}g • ${ing.householdMeasure})", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "${ing.calories.roundToInt()} kcal • ${ing.dataSource}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (!ing.verified) {
                            TextButton(onClick = { onFlagUnverifiedFood(ing.foodName) }) {
                                Icon(Icons.Outlined.Flag, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Verify")
                            }
                        }
                    }
                }
                if (meal.prepSteps.isNotBlank()) {
                    Text(strings.prepStepsLabel, style = MaterialTheme.typography.titleMedium)
                    Text(meal.prepSteps, style = MaterialTheme.typography.bodyMedium)
                }
                Button(
                    onClick = {
                        detailMealPair = null
                        swapTargetPair = idx to meal
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(strings.swapMeal)
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }

    // Swap Meal Dialog
    swapTargetPair?.let { (mealIdx, meal) ->
        AlertDialog(
            onDismissRequest = { if (swapMealState !is AsyncActionState.Loading) swapTargetPair = null },
            title = { Text("${strings.swapMeal}: ${meal.slot}") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Replacing '${meal.foodName}' without regenerating the full week.")
                    OutlinedTextField(
                        value = swapPreference,
                        onValueChange = { swapPreference = it },
                        label = { Text("What would you prefer instead? (optional)") },
                        placeholder = { Text("e.g. Dosa instead of oats, or cheaper high-protein") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (swapMealState is AsyncActionState.Loading) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text(swapMealState.status, style = MaterialTheme.typography.bodySmall)
                        }
                    } else if (swapMealState is AsyncActionState.Error) {
                        Text(swapMealState.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = swapMealState !is AsyncActionState.Loading && activePlan != null,
                    onClick = {
                        activePlan?.let {
                            onSwapMeal(it, safeDayIdx, mealIdx, swapPreference)
                            swapTargetPair = null
                        }
                    }
                ) { Text(strings.swapMeal) }
            },
            dismissButton = {
                TextButton(onClick = { swapTargetPair = null }) { Text(strings.cancel) }
            }
        )
    }

    // Shopping List Bottom Sheet
    if (showShoppingSheet && activePlan != null) {
        val grouped = remember(days) { ShoppingListAggregator.buildFromPlan(days) }
        ModalBottomSheet(onDismissRequest = { showShoppingSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("${strings.shoppingList} (~₹${activePlan.estimatedWeeklyCostInr})", style = MaterialTheme.typography.headlineSmall)
                grouped.forEach { (category, list) ->
                    Text(category.localizedLabel(language), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    list.forEach { item ->
                        val qty = if (item.totalGrams >= 1000) "${(item.totalGrams / 100.0).roundToInt() / 10.0} kg" else "${item.totalGrams.roundToInt()} g"
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${item.foodName} ($qty)", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            Text("₹${item.estimatedCostInr}", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    // Saved Plans & Comparison Sheet
    if (showHistorySheet) {
        ModalBottomSheet(onDismissRequest = { showHistorySheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("${strings.planHistory} (${plans.size})", style = MaterialTheme.typography.headlineSmall)
                plans.forEach { plan ->
                    Card(
                        onClick = {
                            onSelectActivePlan(plan.id)
                            showHistorySheet = false
                        },
                        colors = CardDefaults.cardColors(
                            containerColor = if (plan.activePlan) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                        )
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                            Text(plan.title, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Target ${plan.dailyCalorieTarget} kcal • Planned Avg ${plan.plannedAvgCalories} kcal • ₹${plan.estimatedWeeklyCostInr}/wk • ${plan.language}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}
