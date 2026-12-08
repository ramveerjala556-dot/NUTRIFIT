package com.example

import com.example.domain.NutritionEngine
import com.example.domain.ShoppingListAggregator
import com.example.model.ActivityLevel
import com.example.model.DietDay
import com.example.model.FitnessGoal
import com.example.model.FoodCategory
import com.example.model.FoodItem
import com.example.model.Gender
import com.example.model.MealIngredient
import com.example.model.PlannedMeal
import com.example.model.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NutritionEngineTest {

    @Test
    fun `calculateTargets enforces under 18 safety against restrictive deficit`() {
        val minorProfile = UserProfile(
            age = 16,
            gender = Gender.MALE.name,
            currentWeightKg = 62.0,
            heightCm = 170.0,
            targetWeightKg = 55.0,
            activityLevel = ActivityLevel.MODERATE.name,
            fitnessGoal = FitnessGoal.WEIGHT_LOSS.name
        )
        val targets = NutritionEngine.calculateTargets(minorProfile)
        assertTrue("Under-18 calories must not drop below TDEE", targets.dailyCalories >= targets.tdee)
        assertTrue(NutritionEngine.assessSafety(minorProfile).isMinorUnder18)
    }

    @Test
    fun `validateAndComputeMeal uses authoritative formula grams div 100 times per100g`() {
        val oats = FoodItem(
            id = "oats",
            name = "Rolled Oats",
            category = FoodCategory.GRAINS.name,
            caloriesPer100g = 389.0,
            proteinPer100g = 16.9,
            carbsPer100g = 66.3,
            fatPer100g = 6.9,
            fiberPer100g = 10.6,
            estimatedCostInrPer100g = 22.0,
            dataSource = "USDA",
            verificationStatus = "VERIFIED"
        )
        val computed = NutritionEngine.computeIngredientFromDb(oats, 50.0)
        assertEquals(194.5, computed.calories, 0.2)
        assertEquals(8.5, computed.proteinG, 0.1)
        assertEquals(11.0, computed.estimatedCostInr, 0.1)
        assertTrue(computed.verified)
    }

    @Test
    fun `validateAndComputeMeal blocks hard allergy and flags unknown ingredients as unverified`() {
        val catalog = listOf(
            FoodItem(
                id = "peanut_butter",
                name = "Peanut Butter",
                category = FoodCategory.NUTS_SEEDS.name,
                caloriesPer100g = 588.0,
                proteinPer100g = 25.0,
                carbsPer100g = 20.0,
                fatPer100g = 50.0,
                allergenTags = listOf("Peanuts"),
                verificationStatus = "VERIFIED"
            )
        )
        val meal = NutritionEngine.validateAndComputeMeal(
            mealId = "m1",
            slot = "Breakfast",
            foodName = "Smoothie",
            prepSteps = "Blend",
            rawIngredients = listOf(
                Triple("Peanut Butter", 30.0, "2 tbsp"),
                Triple("Exotic Berry Powder", 20.0, "1 scoop")
            ),
            catalog = catalog,
            hardAllergies = listOf("Peanuts")
        )
        assertEquals(1, meal.ingredients.size)
        assertEquals("Exotic Berry Powder", meal.ingredients.first().foodName)
        assertFalse(meal.verified)
        assertTrue(meal.unverifiedNotes.contains("Exotic Berry Powder"))
    }

    @Test
    fun `recomputeDay sums meal totals accurately`() {
        val m1 = PlannedMeal(mealId = "1", calories = 400, proteinG = 25.0, carbsG = 50.0, fatG = 10.0, fiberG = 6.0, estimatedCostInr = 60)
        val m2 = PlannedMeal(mealId = "2", calories = 650, proteinG = 40.0, carbsG = 70.0, fatG = 20.0, fiberG = 9.0, estimatedCostInr = 110)
        val day = NutritionEngine.recomputeDay(DietDay(meals = listOf(m1, m2)))
        assertEquals(1050, day.totalCalories)
        assertEquals(65.0, day.totalProteinG, 0.01)
        assertEquals(170, day.estimatedCostInr)
    }

    @Test
    fun `shopping list aggregates ingredients by foodName and category`() {
        val ing1 = MealIngredient(foodName = "Brown Rice", category = FoodCategory.GRAINS.name, quantityGrams = 150.0, estimatedCostInr = 15.0)
        val ing2 = MealIngredient(foodName = "Brown Rice", category = FoodCategory.GRAINS.name, quantityGrams = 200.0, estimatedCostInr = 20.0)
        val day = DietDay(meals = listOf(PlannedMeal(ingredients = listOf(ing1, ing2))))
        val grouped = ShoppingListAggregator.buildFromPlan(listOf(day))
        val grains = grouped[FoodCategory.GRAINS].orEmpty()
        assertEquals(1, grains.size)
        assertEquals(350.0, grains.first().totalGrams, 0.1)
        assertEquals(35, grains.first().estimatedCostInr)
    }
}
