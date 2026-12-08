package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties

enum class AppLanguage(val code: String, val nativeLabel: String, val localeTag: String) {
    EN("EN", "English", "en-IN"),
    TE("TE", "తెలుగు", "te-IN"),
    HI("HI", "हिन्दी", "hi-IN");

    companion object {
        fun fromRaw(raw: String?): AppLanguage =
            entries.firstOrNull { it.name == raw } ?: EN
    }
}

enum class Gender(val labelEn: String) {
    MALE("Male"),
    FEMALE("Female"),
    OTHER("Other");

    companion object {
        fun fromRaw(raw: String?): Gender = entries.firstOrNull { it.name == raw } ?: MALE
    }
}

enum class ActivityLevel(val labelEn: String, val multiplier: Double) {
    SEDENTARY("Sedentary", 1.2),
    MODERATE("Moderate", 1.45),
    ACTIVE("Active", 1.725);

    companion object {
        fun fromRaw(raw: String?): ActivityLevel =
            entries.firstOrNull { it.name == raw } ?: MODERATE
    }
}

enum class FitnessExperience(val labelEn: String) {
    BEGINNER("Beginner"),
    INTERMEDIATE("Intermediate"),
    ADVANCED("Advanced");

    companion object {
        fun fromRaw(raw: String?): FitnessExperience =
            entries.firstOrNull { it.name == raw } ?: BEGINNER
    }
}

enum class FitnessGoal(val labelEn: String) {
    WEIGHT_LOSS("Weight Loss / Fat Loss"),
    MUSCLE_GAIN("Muscle Gain / Bulking"),
    HEALTHY_WEIGHT_GAIN("Healthy Weight Gain"),
    MAINTENANCE("Weight Maintenance"),
    BODY_RECOMPOSITION("Lean Muscle / Recomposition"),
    GENERAL_HEALTH("General Health & Fitness"),
    SPORTS_PERFORMANCE("Sports Performance");

    companion object {
        fun fromRaw(raw: String?): FitnessGoal =
            entries.firstOrNull { it.name == raw } ?: GENERAL_HEALTH
    }
}

enum class FoodPreference(val labelEn: String) {
    VEGETARIAN("Vegetarian"),
    NON_VEGETARIAN("Non-Vegetarian"),
    VEGAN("Vegan"),
    EGGETARIAN("Eggetarian"),
    KETO("Keto"),
    NO_PREFERENCE("No Specific Preference");

    companion object {
        fun fromRaw(raw: String?): FoodPreference =
            entries.firstOrNull { it.name == raw } ?: NO_PREFERENCE
    }
}

enum class BudgetTier(val labelEn: String, val defaultDailyInr: Int, val rangeInr: String) {
    LOW("Low Budget", 160, "₹120 – ₹200/day"),
    MEDIUM("Medium Budget", 280, "₹220 – ₹380/day"),
    HIGH("High Budget", 450, "₹400+/day");

    companion object {
        fun fromRaw(raw: String?): BudgetTier =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

enum class FoodCategory(val labelEn: String) {
    GRAINS("Grains"),
    VEGETABLES("Vegetables"),
    FRUITS("Fruits"),
    DAIRY("Dairy"),
    PROTEIN("Protein Sources"),
    NUTS_SEEDS("Nuts & Seeds"),
    OTHER("Other Ingredients");

    companion object {
        fun fromRaw(raw: String?): FoodCategory =
            entries.firstOrNull { it.name == raw } ?: OTHER
    }
}

enum class VerificationStatus {
    VERIFIED, PENDING_REVIEW, ESTIMATED;

    companion object {
        fun fromRaw(raw: String?): VerificationStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING_REVIEW
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Athlete",
    val email: String = "",
    val age: Int = 25,
    val gender: String = Gender.MALE.name,
    val currentWeightKg: Double = 70.0,
    val heightCm: Double = 170.0,
    val targetWeightKg: Double = 68.0,
    val activityLevel: String = ActivityLevel.MODERATE.name,
    val fitnessExperience: String = FitnessExperience.BEGINNER.name,
    val fitnessGoal: String = FitnessGoal.GENERAL_HEALTH.name,
    val foodPreference: String = FoodPreference.NO_PREFERENCE.name,
    val foodCultures: List<String> = listOf("INDIAN"),
    val preferredStaples: List<String> = listOf("Idli", "Rice", "Roti", "Dal", "Fruits"),
    val budgetTier: String = BudgetTier.MEDIUM.name,
    val dailyBudgetInr: Int = 280,
    val healthConditions: List<String> = emptyList(),
    val customConditions: String = "",
    val allergies: List<String> = emptyList(),
    val workoutDays: List<String> = listOf("MON", "WED", "FRI"),
    val workoutTime: String = "07:00 AM",
    val workoutType: String = "Strength & Cardio",
    val workoutDurationMin: Int = 45,
    val preferredLanguage: String = AppLanguage.EN.name,
    val themePreference: String = "SYSTEM",
    val onboardingCompleted: Boolean = false,
    val dailyCalorieTarget: Int = 2000,
    val proteinTargetG: Int = 110,
    val carbsTargetG: Int = 240,
    val fatTargetG: Int = 60,
    val waterTargetMl: Int = 2500,
    val mealRemindersEnabled: Boolean = false,
    val waterRemindersEnabled: Boolean = false,
    val workoutRemindersEnabled: Boolean = false,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> {
        val base = mutableMapOf<String, Any?>(
            "userId" to userId,
            "displayName" to displayName.take(100).ifBlank { "Athlete" },
            "email" to email.take(150).ifBlank { null },
            "age" to age.coerceIn(10, 110),
            "gender" to gender,
            "currentWeightKg" to currentWeightKg.coerceIn(20.0, 300.0),
            "heightCm" to heightCm.coerceIn(90.0, 250.0),
            "targetWeightKg" to targetWeightKg.coerceIn(20.0, 300.0),
            "activityLevel" to activityLevel,
            "fitnessExperience" to fitnessExperience,
            "fitnessGoal" to fitnessGoal,
            "foodPreference" to foodPreference,
            "foodCultures" to foodCultures.take(6),
            "preferredStaples" to preferredStaples.take(25),
            "budgetTier" to budgetTier,
            "dailyBudgetInr" to dailyBudgetInr.coerceIn(50, 5000),
            "healthConditions" to healthConditions.take(15),
            "customConditions" to customConditions.take(500),
            "allergies" to allergies.take(25),
            "workoutDays" to workoutDays.take(7),
            "workoutTime" to workoutTime.take(30),
            "workoutType" to workoutType.take(80),
            "workoutDurationMin" to workoutDurationMin.coerceIn(0, 300),
            "preferredLanguage" to preferredLanguage,
            "themePreference" to themePreference,
            "onboardingCompleted" to onboardingCompleted,
            "dailyCalorieTarget" to dailyCalorieTarget.coerceIn(800, 6000),
            "proteinTargetG" to proteinTargetG.coerceIn(20, 400),
            "carbsTargetG" to carbsTargetG.coerceIn(20, 800),
            "fatTargetG" to fatTargetG.coerceIn(15, 250),
            "waterTargetMl" to waterTargetMl.coerceIn(500, 8000),
            "mealRemindersEnabled" to mealRemindersEnabled,
            "waterRemindersEnabled" to waterRemindersEnabled,
            "workoutRemindersEnabled" to workoutRemindersEnabled,
            "createdAt" to (createdAt ?: FieldValue.serverTimestamp()),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return base.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class FoodItem(
    @DocumentId val id: String = "",
    val name: String = "",
    val category: String = FoodCategory.OTHER.name,
    val servingSizeG: Double = 100.0,
    val householdMeasure: String = "100g",
    val caloriesPer100g: Double = 0.0,
    val proteinPer100g: Double = 0.0,
    val carbsPer100g: Double = 0.0,
    val fatPer100g: Double = 0.0,
    val fiberPer100g: Double = 0.0,
    val estimatedCostInrPer100g: Double = 10.0,
    val dataSource: String = "IFCT",
    val sourceId: String = "",
    val verificationStatus: String = VerificationStatus.VERIFIED.name,
    val dietTags: List<String> = emptyList(),
    val allergenTags: List<String> = emptyList(),
    val createdBy: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toFirestoreMap(isCreate: Boolean, creatorUid: String): Map<String, Any> {
        val map = mutableMapOf<String, Any>(
            "name" to name.take(120).ifBlank { "Food Item" },
            "category" to category,
            "servingSizeG" to servingSizeG.coerceIn(1.0, 1000.0),
            "householdMeasure" to householdMeasure.take(80).ifBlank { "1 serving" },
            "caloriesPer100g" to caloriesPer100g.coerceIn(0.0, 1000.0),
            "proteinPer100g" to proteinPer100g.coerceIn(0.0, 100.0),
            "carbsPer100g" to carbsPer100g.coerceIn(0.0, 100.0),
            "fatPer100g" to fatPer100g.coerceIn(0.0, 100.0),
            "fiberPer100g" to fiberPer100g.coerceIn(0.0, 100.0),
            "estimatedCostInrPer100g" to estimatedCostInrPer100g.coerceIn(0.0, 5000.0),
            "dataSource" to dataSource,
            "sourceId" to sourceId.take(80),
            "verificationStatus" to verificationStatus,
            "dietTags" to dietTags.take(10),
            "allergenTags" to allergenTags.take(10),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (isCreate) {
            map["createdBy"] = creatorUid
            map["createdAt"] = FieldValue.serverTimestamp()
        }
        return map
    }
}

data class MealIngredient(
    val foodName: String = "",
    val foodId: String = "",
    val category: String = FoodCategory.OTHER.name,
    val quantityGrams: Double = 100.0,
    val householdMeasure: String = "1 serving",
    val calories: Double = 0.0,
    val proteinG: Double = 0.0,
    val carbsG: Double = 0.0,
    val fatG: Double = 0.0,
    val fiberG: Double = 0.0,
    val estimatedCostInr: Double = 0.0,
    val verified: Boolean = true,
    val dataSource: String = "IFCT"
) {
    fun toMap(): Map<String, Any> = mapOf(
        "foodName" to foodName,
        "foodId" to foodId,
        "category" to category,
        "quantityGrams" to quantityGrams,
        "householdMeasure" to householdMeasure,
        "calories" to calories,
        "proteinG" to proteinG,
        "carbsG" to carbsG,
        "fatG" to fatG,
        "fiberG" to fiberG,
        "estimatedCostInr" to estimatedCostInr,
        "verified" to verified,
        "dataSource" to dataSource
    )

    companion object {
        fun fromMap(map: Map<*, *>): MealIngredient = MealIngredient(
            foodName = map["foodName"] as? String ?: "",
            foodId = map["foodId"] as? String ?: "",
            category = map["category"] as? String ?: FoodCategory.OTHER.name,
            quantityGrams = (map["quantityGrams"] as? Number)?.toDouble() ?: 0.0,
            householdMeasure = map["householdMeasure"] as? String ?: "",
            calories = (map["calories"] as? Number)?.toDouble() ?: 0.0,
            proteinG = (map["proteinG"] as? Number)?.toDouble() ?: 0.0,
            carbsG = (map["carbsG"] as? Number)?.toDouble() ?: 0.0,
            fatG = (map["fatG"] as? Number)?.toDouble() ?: 0.0,
            fiberG = (map["fiberG"] as? Number)?.toDouble() ?: 0.0,
            estimatedCostInr = (map["estimatedCostInr"] as? Number)?.toDouble() ?: 0.0,
            verified = map["verified"] as? Boolean ?: false,
            dataSource = map["dataSource"] as? String ?: "ESTIMATED"
        )
    }
}

data class PlannedMeal(
    val mealId: String = "",
    val slot: String = "Breakfast",
    val foodName: String = "",
    val prepSteps: String = "",
    val ingredients: List<MealIngredient> = emptyList(),
    val calories: Int = 0,
    val proteinG: Double = 0.0,
    val carbsG: Double = 0.0,
    val fatG: Double = 0.0,
    val fiberG: Double = 0.0,
    val estimatedCostInr: Int = 0,
    val verified: Boolean = true,
    val unverifiedNotes: String = ""
) {
    fun toMap(): Map<String, Any> = mapOf(
        "mealId" to mealId,
        "slot" to slot,
        "foodName" to foodName,
        "prepSteps" to prepSteps,
        "ingredients" to ingredients.map { it.toMap() },
        "calories" to calories,
        "proteinG" to proteinG,
        "carbsG" to carbsG,
        "fatG" to fatG,
        "fiberG" to fiberG,
        "estimatedCostInr" to estimatedCostInr,
        "verified" to verified,
        "unverifiedNotes" to unverifiedNotes
    )

    companion object {
        fun fromMap(map: Map<*, *>): PlannedMeal {
            val rawIngredients = (map["ingredients"] as? List<*>)?.mapNotNull { it as? Map<*, *> } ?: emptyList()
            return PlannedMeal(
                mealId = map["mealId"] as? String ?: "",
                slot = map["slot"] as? String ?: "Meal",
                foodName = map["foodName"] as? String ?: "",
                prepSteps = map["prepSteps"] as? String ?: "",
                ingredients = rawIngredients.map { MealIngredient.fromMap(it) },
                calories = (map["calories"] as? Number)?.toInt() ?: 0,
                proteinG = (map["proteinG"] as? Number)?.toDouble() ?: 0.0,
                carbsG = (map["carbsG"] as? Number)?.toDouble() ?: 0.0,
                fatG = (map["fatG"] as? Number)?.toDouble() ?: 0.0,
                fiberG = (map["fiberG"] as? Number)?.toDouble() ?: 0.0,
                estimatedCostInr = (map["estimatedCostInr"] as? Number)?.toInt() ?: 0,
                verified = map["verified"] as? Boolean ?: false,
                unverifiedNotes = map["unverifiedNotes"] as? String ?: ""
            )
        }
    }
}

data class DietDay(
    val dayName: String = "Monday",
    val dayCode: String = "MON",
    val workoutDay: Boolean = false,
    val targetCalories: Int = 2000,
    val totalCalories: Int = 0,
    val totalProteinG: Double = 0.0,
    val totalCarbsG: Double = 0.0,
    val totalFatG: Double = 0.0,
    val totalFiberG: Double = 0.0,
    val estimatedCostInr: Int = 0,
    val meals: List<PlannedMeal> = emptyList()
) {
    fun toMap(): Map<String, Any> = mapOf(
        "dayName" to dayName,
        "dayCode" to dayCode,
        "workoutDay" to workoutDay,
        "targetCalories" to targetCalories,
        "totalCalories" to totalCalories,
        "totalProteinG" to totalProteinG,
        "totalCarbsG" to totalCarbsG,
        "totalFatG" to totalFatG,
        "totalFiberG" to totalFiberG,
        "estimatedCostInr" to estimatedCostInr,
        "meals" to meals.map { it.toMap() }
    )

    companion object {
        fun fromMap(map: Map<*, *>): DietDay {
            val rawMeals = (map["meals"] as? List<*>)?.mapNotNull { it as? Map<*, *> } ?: emptyList()
            return DietDay(
                dayName = map["dayName"] as? String ?: "Monday",
                dayCode = map["dayCode"] as? String ?: "MON",
                workoutDay = map["workoutDay"] as? Boolean ?: false,
                targetCalories = (map["targetCalories"] as? Number)?.toInt() ?: 2000,
                totalCalories = (map["totalCalories"] as? Number)?.toInt() ?: 0,
                totalProteinG = (map["totalProteinG"] as? Number)?.toDouble() ?: 0.0,
                totalCarbsG = (map["totalCarbsG"] as? Number)?.toDouble() ?: 0.0,
                totalFatG = (map["totalFatG"] as? Number)?.toDouble() ?: 0.0,
                totalFiberG = (map["totalFiberG"] as? Number)?.toDouble() ?: 0.0,
                estimatedCostInr = (map["estimatedCostInr"] as? Number)?.toInt() ?: 0,
                meals = rawMeals.map { PlannedMeal.fromMap(it) }
            )
        }
    }
}

@Keep
@IgnoreExtraProperties
data class DietPlanRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val goal: String = "",
    val dailyCalorieTarget: Int = 2000,
    val plannedAvgCalories: Int = 0,
    val language: String = AppLanguage.EN.name,
    val budgetTier: String = BudgetTier.MEDIUM.name,
    val estimatedWeeklyCostInr: Int = 0,
    val activePlan: Boolean = true,
    val days: List<Map<String, Any>> = emptyList(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun parsedDays(): List<DietDay> = days.map { DietDay.fromMap(it) }

    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "title" to title.take(120).ifBlank { "7-Day Diet Plan" },
        "goal" to goal.take(60),
        "dailyCalorieTarget" to dailyCalorieTarget.coerceIn(800, 6000),
        "plannedAvgCalories" to plannedAvgCalories.coerceIn(0, 8000),
        "language" to language,
        "budgetTier" to budgetTier,
        "estimatedWeeklyCostInr" to estimatedWeeklyCostInr.coerceIn(0, 50000),
        "activePlan" to activePlan,
        "days" to days,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class DailyLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dateKey: String = "",
    val waterMl: Int = 0,
    val caloriesConsumed: Int = 0,
    val proteinConsumedG: Double = 0.0,
    val carbsConsumedG: Double = 0.0,
    val fatConsumedG: Double = 0.0,
    val completedMealIds: List<String> = emptyList(),
    val skippedMealIds: List<String> = emptyList(),
    val loggedEntries: List<Map<String, Any>> = emptyList(),
    val workoutCompleted: Boolean = false,
    val workoutMinutes: Int = 0,
    val workoutType: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "dateKey" to dateKey,
        "waterMl" to waterMl.coerceIn(0, 15000),
        "caloriesConsumed" to caloriesConsumed.coerceIn(0, 15000),
        "proteinConsumedG" to proteinConsumedG.coerceIn(0.0, 1000.0),
        "carbsConsumedG" to carbsConsumedG.coerceIn(0.0, 2000.0),
        "fatConsumedG" to fatConsumedG.coerceIn(0.0, 1000.0),
        "completedMealIds" to completedMealIds.take(30),
        "skippedMealIds" to skippedMealIds.take(30),
        "loggedEntries" to loggedEntries.take(50),
        "workoutCompleted" to workoutCompleted,
        "workoutMinutes" to workoutMinutes.coerceIn(0, 600),
        "workoutType" to workoutType.take(80),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class WeightLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dateKey: String = "",
    val weightKg: Double = 70.0,
    val note: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

data class ChatCitation(
    val title: String = "",
    val uri: String = ""
) {
    fun toMap(): Map<String, Any> = mapOf("title" to title, "uri" to uri)

    companion object {
        fun fromMap(map: Map<*, *>): ChatCitation = ChatCitation(
            title = map["title"] as? String ?: "Source",
            uri = map["uri"] as? String ?: ""
        )
    }
}

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = "user",
    val text: String = "",
    val citations: List<Map<String, Any>> = emptyList(),
    val flagged: Boolean = false,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun parsedCitations(): List<ChatCitation> = citations.map { ChatCitation.fromMap(it) }
}

@Keep
@IgnoreExtraProperties
data class PublicRecipe(
    @DocumentId val id: String = "",
    val title: String = "",
    val culture: String = "Indian",
    val summary: String = "",
    val calories: Int = 350,
    val proteinG: Double = 18.0,
    val createdBy: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ReportedAiResponse(
    @DocumentId val id: String = "",
    val userId: String = "",
    val reportType: String = "AI_RESPONSE",
    val prompt: String = "",
    val responseText: String = "",
    val reason: String = "",
    val status: String = "OPEN",
    val adminNote: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

data class NutritionTargets(
    val bmr: Int,
    val tdee: Int,
    val dailyCalories: Int,
    val proteinG: Int,
    val carbsG: Int,
    val fatG: Int,
    val waterMl: Int
)

data class SafetyAssessment(
    val hasMedicalConditions: Boolean,
    val isMinorUnder18: Boolean,
    val isHighRisk: Boolean,
    val warnings: List<String>,
    val hardAllergies: List<String>
)

data class DetectedFoodItem(
    val name: String,
    val estimatedGrams: Double,
    val confidence: String,
    val matchedFood: FoodItem?,
    val calories: Int,
    val proteinG: Double,
    val carbsG: Double,
    val fatG: Double,
    val verified: Boolean
)

data class FoodScanResult(
    val summary: String,
    val items: List<DetectedFoodItem>,
    val overallConfidenceNote: String
)

data class ShoppingListItem(
    val foodName: String,
    val category: FoodCategory,
    val totalGrams: Double,
    val estimatedCostInr: Int,
    val verified: Boolean
)
