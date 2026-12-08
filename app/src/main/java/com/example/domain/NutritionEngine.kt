package com.example.domain

import com.example.model.ActivityLevel
import com.example.model.DietDay
import com.example.model.FitnessGoal
import com.example.model.FoodCategory
import com.example.model.FoodItem
import com.example.model.Gender
import com.example.model.MealIngredient
import com.example.model.NutritionTargets
import com.example.model.PlannedMeal
import com.example.model.SafetyAssessment
import com.example.model.UserProfile
import com.example.model.VerificationStatus
import kotlin.math.roundToInt

object NutritionEngine {

    fun calculateTargets(profile: UserProfile): NutritionTargets {
        val gender = Gender.fromRaw(profile.gender)
        val activity = ActivityLevel.fromRaw(profile.activityLevel)
        val goal = FitnessGoal.fromRaw(profile.fitnessGoal)

        val base = 10.0 * profile.currentWeightKg + 6.25 * profile.heightCm - 5.0 * profile.age
        val bmrDouble = when (gender) {
            Gender.MALE -> base + 5.0
            Gender.FEMALE -> base - 161.0
            Gender.OTHER -> base - 78.0
        }.coerceAtLeast(1000.0)

        val tdeeDouble = bmrDouble * activity.multiplier
        val isMinor = profile.age < 18

        // Conservative adjustments; disable automated weight-loss deficits for users under 18
        val adjustment = when {
            isMinor && (goal == FitnessGoal.WEIGHT_LOSS || goal == FitnessGoal.BODY_RECOMPOSITION) -> 0.0
            goal == FitnessGoal.WEIGHT_LOSS -> -400.0
            goal == FitnessGoal.MUSCLE_GAIN -> 300.0
            goal == FitnessGoal.HEALTHY_WEIGHT_GAIN -> 350.0
            goal == FitnessGoal.BODY_RECOMPOSITION -> -100.0
            goal == FitnessGoal.SPORTS_PERFORMANCE -> 200.0
            else -> 0.0
        }

        val minSafeCalories = when {
            isMinor -> 1600
            gender == Gender.FEMALE -> 1250
            else -> 1500
        }

        val dailyCalories = (tdeeDouble + adjustment)
            .roundToInt()
            .coerceIn(minSafeCalories, 4800)

        val proteinFactor = when (goal) {
            FitnessGoal.MUSCLE_GAIN, FitnessGoal.BODY_RECOMPOSITION, FitnessGoal.SPORTS_PERFORMANCE -> 1.8
            FitnessGoal.WEIGHT_LOSS -> 1.6
            else -> 1.25
        }
        val proteinG = (profile.currentWeightKg * proteinFactor)
            .roundToInt()
            .coerceIn(45, 260)

        val fatCalories = (dailyCalories * 0.27)
        val fatG = (fatCalories / 9.0).roundToInt().coerceIn(30, 140)
        val remainingCarbsKcal = (dailyCalories - (proteinG * 4) - (fatG * 9)).coerceAtLeast(240)
        val carbsG = (remainingCarbsKcal / 4.0).roundToInt().coerceIn(50, 600)

        val waterMl = (profile.currentWeightKg * 35.0)
            .roundToInt()
            .coerceIn(1800, 4500)

        return NutritionTargets(
            bmr = bmrDouble.roundToInt(),
            tdee = tdeeDouble.roundToInt(),
            dailyCalories = dailyCalories,
            proteinG = proteinG,
            carbsG = carbsG,
            fatG = fatG,
            waterMl = waterMl
        )
    }

    fun assessSafety(profile: UserProfile): SafetyAssessment {
        val warnings = mutableListOf<String>()
        val isMinor = profile.age < 18
        if (isMinor) {
            warnings.add("Minor safeguard (<18): restrictive calorie deficits are blocked to protect healthy growth.")
        }
        val highRiskKeywords = listOf("pregnant", "pregnancy", "breastfeeding", "lactating", "eating disorder", "anorexia", "bulimia", "kidney", "renal", "dialysis")
        val lowerCustom = profile.customConditions.lowercase()
        val hasHighRiskKeyword = highRiskKeywords.any { it in lowerCustom }
        val hasMedical = profile.healthConditions.isNotEmpty() || profile.customConditions.isNotBlank()
        if (hasMedical) {
            warnings.add("Medical conditions detected (${profile.healthConditions.joinToString(", ").ifBlank { "custom note" }}). Follow qualified physician/dietitian advice.")
        }
        if (hasHighRiskKeyword) {
            warnings.add("High-risk condition noted: seek direct clinical nutrition supervision before changing your diet.")
        }
        return SafetyAssessment(
            hasMedicalConditions = hasMedical,
            isMinorUnder18 = isMinor,
            isHighRisk = hasHighRiskKeyword,
            warnings = warnings,
            hardAllergies = profile.allergies.map { it.trim() }.filter { it.isNotBlank() }
        )
    }

    fun findBestFoodMatch(
        ingredientName: String,
        catalog: List<FoodItem>,
        hardAllergies: List<String> = emptyList()
    ): FoodItem? {
        val query = ingredientName.trim().lowercase()
        if (query.isBlank()) return null

        val safeCatalog = catalog.filter { food ->
            !violatesAllergy(food, hardAllergies)
        }

        // 1. Exact or substring match prioritizing VERIFIED items
        val exact = safeCatalog.firstOrNull { it.name.lowercase() == query }
        if (exact != null) return exact

        val containsMatch = safeCatalog
            .filter { it.name.lowercase().contains(query) || query.contains(it.name.lowercase()) }
            .sortedByDescending { it.verificationStatus == VerificationStatus.VERIFIED.name }
            .firstOrNull()
        if (containsMatch != null) return containsMatch

        // 2. Token overlap match
        val queryTokens = query.split(" ", ",", "-", "(", ")").filter { it.length > 2 }.toSet()
        if (queryTokens.isEmpty()) return null

        return safeCatalog
            .map { food ->
                val foodTokens = food.name.lowercase().split(" ", ",", "-", "(", ")").filter { it.length > 2 }.toSet()
                val overlap = queryTokens.intersect(foodTokens).size
                food to overlap
            }
            .filter { it.second > 0 }
            .maxByOrNull { (food, overlap) ->
                overlap * 10 + if (food.verificationStatus == VerificationStatus.VERIFIED.name) 1 else 0
            }
            ?.first
    }

    private fun allergyMatchesText(allergy: String, textLower: String): Boolean {
        val raw = allergy.trim().lowercase()
        if (raw.isBlank()) return false
        val stem = if (raw.length > 3 && raw.endsWith("s")) raw.dropLast(1) else raw
        return textLower.contains(raw) || textLower.contains(stem)
    }

    fun violatesAllergy(food: FoodItem, hardAllergies: List<String>): Boolean {
        if (hardAllergies.isEmpty()) return false
        val nameLower = food.name.lowercase()
        val tagsLower = food.allergenTags.map { it.lowercase() }
        return hardAllergies.any { allergy ->
            allergyMatchesText(allergy, nameLower) ||
                tagsLower.any { tag -> allergyMatchesText(allergy, tag) || allergyMatchesText(tag, allergy.lowercase()) }
        }
    }

    fun computeIngredientFromDb(
        food: FoodItem,
        quantityGrams: Double,
        householdMeasureOverride: String = ""
    ): MealIngredient {
        val factor = quantityGrams.coerceAtLeast(1.0) / 100.0
        return MealIngredient(
            foodName = food.name,
            foodId = food.id,
            category = food.category,
            quantityGrams = (quantityGrams * 10.0).roundToInt() / 10.0,
            householdMeasure = householdMeasureOverride.ifBlank { food.householdMeasure },
            calories = (food.caloriesPer100g * factor * 10.0).roundToInt() / 10.0,
            proteinG = (food.proteinPer100g * factor * 10.0).roundToInt() / 10.0,
            carbsG = (food.carbsPer100g * factor * 10.0).roundToInt() / 10.0,
            fatG = (food.fatPer100g * factor * 10.0).roundToInt() / 10.0,
            fiberG = (food.fiberPer100g * factor * 10.0).roundToInt() / 10.0,
            estimatedCostInr = (food.estimatedCostInrPer100g * factor * 10.0).roundToInt() / 10.0,
            verified = food.verificationStatus == VerificationStatus.VERIFIED.name,
            dataSource = food.dataSource
        )
    }

    fun validateAndComputeMeal(
        mealId: String,
        slot: String,
        foodName: String,
        prepSteps: String,
        rawIngredients: List<Triple<String, Double, String>>,
        catalog: List<FoodItem>,
        hardAllergies: List<String>,
        fallbackEstimates: Map<String, Double> = emptyMap()
    ): PlannedMeal {
        val unverifiedNames = mutableListOf<String>()
        val computedIngredients = rawIngredients.mapNotNull { (ingName, grams, measure) ->
            val safeGrams = grams.coerceIn(5.0, 1000.0)
            val matched = findBestFoodMatch(ingName, catalog, hardAllergies)
            if (matched != null) {
                computeIngredientFromDb(matched, safeGrams, measure)
            } else {
                // Never silently treat unknown food as zero; check allergy & flag clearly as estimate
                val ingLower = ingName.lowercase()
                val rawAllergyInCatalog = catalog.any {
                    it.name.equals(ingName.trim(), ignoreCase = true) && violatesAllergy(it, hardAllergies)
                }
                val allergyConflict = rawAllergyInCatalog || hardAllergies.any { a -> allergyMatchesText(a, ingLower) }
                if (allergyConflict) {
                    null
                } else {
                    unverifiedNames.add(ingName)
                    val factor = safeGrams / 100.0
                    val estCalPer100 = (fallbackEstimates["caloriesPer100g"] ?: 120.0).coerceIn(10.0, 900.0)
                    val estProtPer100 = (fallbackEstimates["proteinPer100g"] ?: 4.0).coerceIn(0.0, 80.0)
                    val estCarbPer100 = (fallbackEstimates["carbsPer100g"] ?: 16.0).coerceIn(0.0, 90.0)
                    val estFatPer100 = (fallbackEstimates["fatPer100g"] ?: 3.0).coerceIn(0.0, 90.0)
                    val estFiberPer100 = (fallbackEstimates["fiberPer100g"] ?: 2.0).coerceIn(0.0, 50.0)
                    MealIngredient(
                        foodName = ingName,
                        foodId = "",
                        category = FoodCategory.OTHER.name,
                        quantityGrams = safeGrams,
                        householdMeasure = measure.ifBlank { "${safeGrams.roundToInt()}g" },
                        calories = (estCalPer100 * factor * 10.0).roundToInt() / 10.0,
                        proteinG = (estProtPer100 * factor * 10.0).roundToInt() / 10.0,
                        carbsG = (estCarbPer100 * factor * 10.0).roundToInt() / 10.0,
                        fatG = (estFatPer100 * factor * 10.0).roundToInt() / 10.0,
                        fiberG = (estFiberPer100 * factor * 10.0).roundToInt() / 10.0,
                        estimatedCostInr = (12.0 * factor * 10.0).roundToInt() / 10.0,
                        verified = false,
                        dataSource = "ESTIMATE_NEEDS_REVIEW"
                    )
                }
            }
        }

        val totalCalories = computedIngredients.sumOf { it.calories }.roundToInt()
        val totalProtein = (computedIngredients.sumOf { it.proteinG } * 10.0).roundToInt() / 10.0
        val totalCarbs = (computedIngredients.sumOf { it.carbsG } * 10.0).roundToInt() / 10.0
        val totalFat = (computedIngredients.sumOf { it.fatG } * 10.0).roundToInt() / 10.0
        val totalFiber = (computedIngredients.sumOf { it.fiberG } * 10.0).roundToInt() / 10.0
        val totalCost = computedIngredients.sumOf { it.estimatedCostInr }.roundToInt()
        val allVerified = computedIngredients.isNotEmpty() && computedIngredients.all { it.verified }

        return PlannedMeal(
            mealId = mealId,
            slot = slot,
            foodName = foodName,
            prepSteps = prepSteps,
            ingredients = computedIngredients,
            calories = totalCalories,
            proteinG = totalProtein,
            carbsG = totalCarbs,
            fatG = totalFat,
            fiberG = totalFiber,
            estimatedCostInr = totalCost,
            verified = allVerified,
            unverifiedNotes = if (unverifiedNames.isEmpty()) "" else "Estimated (pending DB verification): ${unverifiedNames.joinToString(", ")}"
        )
    }

    fun recomputeDay(day: DietDay): DietDay {
        val calories = day.meals.sumOf { it.calories }
        val protein = (day.meals.sumOf { it.proteinG } * 10.0).roundToInt() / 10.0
        val carbs = (day.meals.sumOf { it.carbsG } * 10.0).roundToInt() / 10.0
        val fat = (day.meals.sumOf { it.fatG } * 10.0).roundToInt() / 10.0
        val fiber = (day.meals.sumOf { it.fiberG } * 10.0).roundToInt() / 10.0
        val cost = day.meals.sumOf { it.estimatedCostInr }
        return day.copy(
            totalCalories = calories,
            totalProteinG = protein,
            totalCarbsG = carbs,
            totalFatG = fat,
            totalFiberG = fiber,
            estimatedCostInr = cost
        )
    }
}
