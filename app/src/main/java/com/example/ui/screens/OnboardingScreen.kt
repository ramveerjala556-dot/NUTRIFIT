package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.LocalAppStrings
import com.example.domain.NutritionEngine
import com.example.model.ActivityLevel
import com.example.model.BudgetTier
import com.example.model.FitnessExperience
import com.example.model.FitnessGoal
import com.example.model.FoodPreference
import com.example.model.Gender
import com.example.model.UserProfile
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    initialProfile: UserProfile,
    isEditing: Boolean = false,
    onCancelEdit: (() -> Unit)? = null,
    onComplete: (UserProfile) -> Unit
) {
    val strings = LocalAppStrings.current
    var step by remember { mutableIntStateOf(1) }

    var displayName by remember { mutableStateOf(initialProfile.displayName) }
    var ageText by remember { mutableStateOf(initialProfile.age.toString()) }
    var gender by remember { mutableStateOf(Gender.fromRaw(initialProfile.gender)) }
    var weightText by remember { mutableStateOf(initialProfile.currentWeightKg.toString()) }
    var heightText by remember { mutableStateOf(initialProfile.heightCm.toString()) }
    var targetWeightText by remember { mutableStateOf(initialProfile.targetWeightKg.toString()) }
    var activityLevel by remember { mutableStateOf(ActivityLevel.fromRaw(initialProfile.activityLevel)) }
    var experience by remember { mutableStateOf(FitnessExperience.fromRaw(initialProfile.fitnessExperience)) }

    var fitnessGoal by remember { mutableStateOf(FitnessGoal.fromRaw(initialProfile.fitnessGoal)) }
    var foodPreference by remember { mutableStateOf(FoodPreference.fromRaw(initialProfile.foodPreference)) }
    var selectedCultures by remember { mutableStateOf(initialProfile.foodCultures.toSet()) }
    var selectedStaples by remember { mutableStateOf(initialProfile.preferredStaples.toSet()) }
    var budgetTier by remember { mutableStateOf(BudgetTier.fromRaw(initialProfile.budgetTier)) }
    var selectedConditions by remember { mutableStateOf(initialProfile.healthConditions.toSet()) }
    var customConditions by remember { mutableStateOf(initialProfile.customConditions) }
    var allergiesText by remember { mutableStateOf(initialProfile.allergies.joinToString(", ")) }
    var workoutDays by remember { mutableStateOf(initialProfile.workoutDays.toSet()) }
    var workoutTime by remember { mutableStateOf(initialProfile.workoutTime) }
    var workoutType by remember { mutableStateOf(initialProfile.workoutType) }
    var workoutDurationMin by remember { mutableIntStateOf(initialProfile.workoutDurationMin) }

    val ageVal = ageText.toIntOrNull()?.coerceIn(10, 110) ?: 25
    val weightVal = weightText.toDoubleOrNull()?.coerceIn(25.0, 280.0) ?: 70.0
    val heightVal = heightText.toDoubleOrNull()?.coerceIn(100.0, 240.0) ?: 170.0
    val targetWeightVal = targetWeightText.toDoubleOrNull()?.coerceIn(25.0, 280.0) ?: 68.0

    val stepTitle = when (step) {
        1 -> strings.step1Title
        2 -> strings.step2Title
        3 -> strings.step3Title
        4 -> strings.step4Title
        5 -> strings.step5Title
        6 -> strings.step6Title
        else -> strings.step7Title
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .then(
                if (!isEditing) Modifier.windowInsetsPadding(WindowInsets.safeDrawing).imePadding()
                else Modifier
            )
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .align(Alignment.CenterHorizontally)
                .fillMaxSize()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(strings.onboardingTitle, style = MaterialTheme.typography.headlineMedium)
                    Text(
                        text = "${String.format(strings.stepOf, step)} • $stepTitle",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (isEditing && onCancelEdit != null) {
                    OutlinedButton(onClick = onCancelEdit) { Text(strings.cancel) }
                }
            }

            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { step / 7f },
                modifier = Modifier.fillMaxWidth().height(8.dp)
            )
            Spacer(Modifier.height(16.dp))

            AnimatedContent(
                targetState = step,
                modifier = Modifier.weight(1f),
                label = "onboarding_step"
            ) { currentStep ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    when (currentStep) {
                        1 -> {
                            OutlinedTextField(
                                value = displayName,
                                onValueChange = { displayName = it },
                                label = { Text("Your Name") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("onboarding_name_input")
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = ageText,
                                    onValueChange = { ageText = it.filter { c -> c.isDigit() } },
                                    label = { Text(strings.ageLabel) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = heightText,
                                    onValueChange = { heightText = it },
                                    label = { Text(strings.heightLabel) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = weightText,
                                    onValueChange = { weightText = it },
                                    label = { Text(strings.currentWeightLabel) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = targetWeightText,
                                    onValueChange = { targetWeightText = it },
                                    label = { Text(strings.targetWeightLabel) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Text(strings.genderLabel, style = MaterialTheme.typography.titleSmall)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Gender.entries.forEach { g ->
                                    FilterChip(
                                        selected = gender == g,
                                        onClick = { gender = g },
                                        label = { Text(g.labelEn) }
                                    )
                                }
                            }
                            Text(strings.activityLabel, style = MaterialTheme.typography.titleSmall)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ActivityLevel.entries.forEach { a ->
                                    FilterChip(
                                        selected = activityLevel == a,
                                        onClick = { activityLevel = a },
                                        label = { Text(a.labelEn) }
                                    )
                                }
                            }
                            Text(strings.experienceLabel, style = MaterialTheme.typography.titleSmall)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FitnessExperience.entries.forEach { ex ->
                                    FilterChip(
                                        selected = experience == ex,
                                        onClick = { experience = ex },
                                        label = { Text(ex.labelEn) }
                                    )
                                }
                            }
                        }

                        2 -> {
                            FitnessGoal.entries.forEach { goal ->
                                Card(
                                    onClick = { fitnessGoal = goal },
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (fitnessGoal == goal)
                                            MaterialTheme.colorScheme.primaryContainer
                                        else MaterialTheme.colorScheme.surface
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(16.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = goal.labelEn,
                                            style = MaterialTheme.typography.titleMedium,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (fitnessGoal == goal) {
                                            Icon(Icons.Default.Check, contentDescription = "Selected")
                                        }
                                    }
                                }
                            }
                        }

                        3 -> {
                            FoodPreference.entries.forEach { pref ->
                                Card(
                                    onClick = { foodPreference = pref },
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (foodPreference == pref)
                                            MaterialTheme.colorScheme.primaryContainer
                                        else MaterialTheme.colorScheme.surface
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(16.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = pref.labelEn,
                                            style = MaterialTheme.typography.titleMedium,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (foodPreference == pref) {
                                            Icon(Icons.Default.Check, contentDescription = "Selected")
                                        }
                                    }
                                }
                            }
                        }

                        4 -> {
                            Text("Regional & Cuisine Preferences", style = MaterialTheme.typography.titleSmall)
                            val cultures = listOf(
                                "INDIAN" to "Indian Food",
                                "SOUTH_INDIAN" to "South Indian Meals",
                                "NORTH_INDIAN" to "North Indian Meals",
                                "INTERNATIONAL" to "International Food"
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                cultures.forEach { (code, label) ->
                                    val selected = code in selectedCultures
                                    FilterChip(
                                        selected = selected,
                                        onClick = {
                                            selectedCultures = if (selected && selectedCultures.size > 1) {
                                                selectedCultures - code
                                            } else selectedCultures + code
                                        },
                                        label = { Text(label) }
                                    )
                                }
                            }

                            Spacer(Modifier.height(6.dp))
                            Text("Include Favorite Foods", style = MaterialTheme.typography.titleSmall)
                            val staples = listOf(
                                "Idli", "Dosa", "Rice", "Roti", "Dal", "Sambar", "Paneer",
                                "Eggs", "Chicken", "Fish", "Curd", "Oats", "Fruits", "Vegetables", "Nuts"
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                staples.forEach { staple ->
                                    val selected = staple in selectedStaples
                                    FilterChip(
                                        selected = selected,
                                        onClick = {
                                            selectedStaples = if (selected) selectedStaples - staple else selectedStaples + staple
                                        },
                                        label = { Text(staple) }
                                    )
                                }
                            }
                        }

                        5 -> {
                            Text(strings.budgetNote, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            BudgetTier.entries.forEach { tier ->
                                Card(
                                    onClick = { budgetTier = tier },
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (budgetTier == tier)
                                            MaterialTheme.colorScheme.primaryContainer
                                        else MaterialTheme.colorScheme.surface
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(16.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(tier.labelEn, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                            Text(tier.rangeInr, style = MaterialTheme.typography.bodyMedium)
                                        }
                                        if (budgetTier == tier) {
                                            Icon(Icons.Default.Check, contentDescription = "Selected")
                                        }
                                    }
                                }
                            }
                        }

                        6 -> {
                            Text("Medical & Health Conditions", style = MaterialTheme.typography.titleSmall)
                            val conditions = listOf("Diabetes", "High Blood Pressure", "PCOS / PCOD", "Thyroid Conditions")
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                conditions.forEach { cond ->
                                    val selected = cond in selectedConditions
                                    FilterChip(
                                        selected = selected,
                                        onClick = {
                                            selectedConditions = if (selected) selectedConditions - cond else selectedConditions + cond
                                        },
                                        label = { Text(cond) }
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = customConditions,
                                onValueChange = { customConditions = it },
                                label = { Text(strings.customConditionsLabel) },
                                modifier = Modifier.fillMaxWidth(),
                                maxLines = 3
                            )
                            OutlinedTextField(
                                value = allergiesText,
                                onValueChange = { allergiesText = it },
                                label = { Text(strings.allergiesHint) },
                                modifier = Modifier.fillMaxWidth()
                            )

                            if (ageVal < 18 || selectedConditions.isNotEmpty() || customConditions.isNotBlank()) {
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
                                        Text(
                                            text = if (ageVal < 18) strings.minorSafetyBody else strings.medicalReferralBody,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer
                                        )
                                    }
                                }
                            }
                        }

                        else -> {
                            Text(strings.workoutDaysLabel, style = MaterialTheme.typography.titleSmall)
                            val days = listOf("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN")
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                days.forEach { d ->
                                    val selected = d in workoutDays
                                    FilterChip(
                                        selected = selected,
                                        onClick = {
                                            workoutDays = if (selected) workoutDays - d else workoutDays + d
                                        },
                                        label = { Text(d) }
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = workoutTime,
                                onValueChange = { workoutTime = it },
                                label = { Text(strings.workoutTimeLabel) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            val types = listOf("Strength & Cardio", "Home Bodyweight", "Gym Hypertrophy", "Running / Brisk Walk", "Yoga & Mobility", "Sports Training")
                            Text(strings.workoutTypeLabel, style = MaterialTheme.typography.titleSmall)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                types.forEach { t ->
                                    FilterChip(
                                        selected = workoutType == t,
                                        onClick = { workoutType = t },
                                        label = { Text(t) }
                                    )
                                }
                            }
                            Text("${strings.workoutDurationLabel}: $workoutDurationMin min", style = MaterialTheme.typography.titleSmall)
                            Slider(
                                value = workoutDurationMin.toFloat(),
                                onValueChange = { workoutDurationMin = it.roundToInt() },
                                valueRange = 15f..120f
                            )

                            val previewProfile = buildProfileDraft(
                                initialProfile, displayName, ageVal, gender, weightVal, heightVal,
                                targetWeightVal, activityLevel, experience, fitnessGoal, foodPreference,
                                selectedCultures, selectedStaples, budgetTier, selectedConditions,
                                customConditions, allergiesText, workoutDays, workoutTime,
                                workoutType, workoutDurationMin
                            )
                            val previewTargets = NutritionEngine.calculateTargets(previewProfile)
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text("Estimated Daily Targets", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${previewTargets.dailyCalories} kcal • P ${previewTargets.proteinG}g • C ${previewTargets.carbsG}g • F ${previewTargets.fatG}g • Water ${previewTargets.waterMl} ml",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (step > 1) {
                    OutlinedButton(
                        onClick = { step-- },
                        modifier = Modifier.weight(1f).height(52.dp).testTag("onboarding_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(strings.back)
                    }
                }
                Button(
                    onClick = {
                        if (step < 7) {
                            step++
                        } else {
                            val result = buildProfileDraft(
                                initialProfile, displayName, ageVal, gender, weightVal, heightVal,
                                targetWeightVal, activityLevel, experience, fitnessGoal, foodPreference,
                                selectedCultures, selectedStaples, budgetTier, selectedConditions,
                                customConditions, allergiesText, workoutDays, workoutTime,
                                workoutType, workoutDurationMin
                            )
                            onComplete(result)
                        }
                    },
                    modifier = Modifier.weight(1.4f).height(52.dp).testTag("onboarding_next_button")
                ) {
                    Text(if (step < 7) strings.next else strings.finishSetup)
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        if (step < 7) Icons.AutoMirrored.Filled.ArrowForward else Icons.Default.Check,
                        contentDescription = null
                    )
                }
            }
        }
    }
}

private fun buildProfileDraft(
    base: UserProfile,
    displayName: String,
    age: Int,
    gender: Gender,
    weightKg: Double,
    heightCm: Double,
    targetWeightKg: Double,
    activityLevel: ActivityLevel,
    experience: FitnessExperience,
    fitnessGoal: FitnessGoal,
    foodPreference: FoodPreference,
    cultures: Set<String>,
    staples: Set<String>,
    budgetTier: BudgetTier,
    conditions: Set<String>,
    customConditions: String,
    allergiesText: String,
    workoutDays: Set<String>,
    workoutTime: String,
    workoutType: String,
    workoutDurationMin: Int
): UserProfile {
    val parsedAllergies = allergiesText.split(",")
        .map { it.trim() }
        .filter { it.isNotBlank() }
        .distinct()
    return base.copy(
        displayName = displayName.trim().ifBlank { base.displayName },
        age = age,
        gender = gender.name,
        currentWeightKg = weightKg,
        heightCm = heightCm,
        targetWeightKg = targetWeightKg,
        activityLevel = activityLevel.name,
        fitnessExperience = experience.name,
        fitnessGoal = fitnessGoal.name,
        foodPreference = foodPreference.name,
        foodCultures = cultures.toList().ifEmpty { listOf("INDIAN") },
        preferredStaples = staples.toList(),
        budgetTier = budgetTier.name,
        dailyBudgetInr = budgetTier.defaultDailyInr,
        healthConditions = conditions.toList(),
        customConditions = customConditions.trim(),
        allergies = parsedAllergies,
        workoutDays = workoutDays.toList(),
        workoutTime = workoutTime.trim().ifBlank { "07:00 AM" },
        workoutType = workoutType.trim(),
        workoutDurationMin = workoutDurationMin
    )
}
