package com.example.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiNutritionRepository
import com.example.data.NutriFitRepository
import com.example.domain.NutritionEngine
import com.example.model.ChatMessage
import com.example.model.DailyLog
import com.example.model.DetectedFoodItem
import com.example.model.DietDay
import com.example.model.DietPlanRecord
import com.example.model.FoodItem
import com.example.model.FoodScanResult
import com.example.model.PlannedMeal
import com.example.model.PublicRecipe
import com.example.model.ReportedAiResponse
import com.example.model.UserProfile
import com.example.model.WeightLog
import com.google.firebase.ai.type.UnknownException
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private const val VM_TAG = "NutriFitVM"
private const val STOP_TIMEOUT_MS = 5000L

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface AsyncActionState {
    data object Idle : AsyncActionState
    data class Loading(val status: String = "") : AsyncActionState
    data class Error(val message: String) : AsyncActionState
}

sealed interface CoachStreamState {
    data object Idle : CoachStreamState
    data object Loading : CoachStreamState
    data class Streaming(val partialText: String) : CoachStreamState
    data class Error(val message: String) : CoachStreamState
}

sealed interface FoodScanUiState {
    data object Idle : FoodScanUiState
    data object Analyzing : FoodScanUiState
    data class ResultReady(val result: FoodScanResult) : FoodScanUiState
    data class Error(val message: String) : FoodScanUiState
}

@OptIn(ExperimentalCoroutinesApi::class)
class NutriFitViewModel(
    private val repository: NutriFitRepository,
    private val aiRepository: AiNutritionRepository,
    val currentUserId: String,
    val currentUserEmail: String,
    val currentUserName: String
) : ViewModel() {

    private fun <T> Flow<T>.toSafeStateFlow(initialValue: T, fallbackOnError: T, label: String): StateFlow<T> =
        this.catch { error ->
            val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            Log.w(VM_TAG, "Error observing $label", fsErr ?: error)
            emit(fallbackOnError)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), initialValue)

    val profileState: StateFlow<UiState<UserProfile?>> = repository.observeProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            val root = fsErr ?: error
            Log.w(VM_TAG, "Error observing profile", root)
            emit(UiState.Error(root.message ?: "Failed to load user profile"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val dietPlans: StateFlow<List<DietPlanRecord>> =
        repository.observeDietPlans(currentUserId).toSafeStateFlow(emptyList(), emptyList(), "dietPlans")

    val dailyLogs: StateFlow<List<DailyLog>> =
        repository.observeDailyLogs(currentUserId).toSafeStateFlow(emptyList(), emptyList(), "dailyLogs")

    val weightLogs: StateFlow<List<WeightLog>> =
        repository.observeWeightLogs(currentUserId).toSafeStateFlow(emptyList(), emptyList(), "weightLogs")

    val chatMessages: StateFlow<List<ChatMessage>> =
        repository.observeChatMessages(currentUserId).toSafeStateFlow(emptyList(), emptyList(), "chatMessages")

    val foodCatalog: StateFlow<List<FoodItem>> =
        repository.observeFoodCatalog(currentUserId).toSafeStateFlow(emptyList(), emptyList(), "foodCatalog")

    val publicRecipes: StateFlow<List<PublicRecipe>> =
        repository.observePublicRecipes(currentUserId).toSafeStateFlow(emptyList(), emptyList(), "publicRecipes")

    private val _isAdmin = MutableStateFlow(false)
    val isAdmin: StateFlow<Boolean> = _isAdmin.asStateFlow()

    private val _adminUserCount = MutableStateFlow(0)
    val adminUserCount: StateFlow<Int> = _adminUserCount.asStateFlow()

    val reports: StateFlow<List<ReportedAiResponse>> = _isAdmin
        .flatMapLatest { admin -> repository.observeReports(currentUserId, admin) }
        .toSafeStateFlow(emptyList(), emptyList(), "reports")

    private val _planGenState = MutableStateFlow<AsyncActionState>(AsyncActionState.Idle)
    val planGenState: StateFlow<AsyncActionState> = _planGenState.asStateFlow()

    private val _swapMealState = MutableStateFlow<AsyncActionState>(AsyncActionState.Idle)
    val swapMealState: StateFlow<AsyncActionState> = _swapMealState.asStateFlow()

    private val _coachState = MutableStateFlow<CoachStreamState>(CoachStreamState.Idle)
    val coachState: StateFlow<CoachStreamState> = _coachState.asStateFlow()

    private val _foodScanState = MutableStateFlow<FoodScanUiState>(FoodScanUiState.Idle)
    val foodScanState: StateFlow<FoodScanUiState> = _foodScanState.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    init {
        viewModelScope.launch {
            val admin = repository.checkAndEnsureAdmin(currentUserId)
            _isAdmin.value = admin
            if (admin) {
                _adminUserCount.value = repository.fetchAdminUserCount()
            }
        }
    }

    fun todayDateKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    fun todayDayCode(): String = SimpleDateFormat("EEE", Locale.US).format(Date()).uppercase().take(3)

    fun showToast(msg: String) {
        _toastMessage.value = msg
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    private fun formatAiError(e: Exception, fallback: String): String {
        val causeDetail = if (e is UnknownException && e.cause != null) {
            val root = generateSequence<Throwable>(e.cause) { it.cause }.lastOrNull() ?: e.cause!!
            "${root.javaClass.simpleName}: ${root.localizedMessage ?: root.message ?: fallback}"
        } else {
            e.localizedMessage ?: e.message ?: fallback
        }
        return causeDetail.ifBlank { fallback }
    }

    fun saveOnboardingProfile(draft: UserProfile, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            val targets = NutritionEngine.calculateTargets(draft)
            val fullProfile = draft.copy(
                userId = currentUserId,
                email = currentUserEmail,
                displayName = draft.displayName.ifBlank { currentUserName.ifBlank { "Athlete" } },
                onboardingCompleted = true,
                dailyCalorieTarget = targets.dailyCalories,
                proteinTargetG = targets.proteinG,
                carbsTargetG = targets.carbsG,
                fatTargetG = targets.fatG,
                waterTargetMl = targets.waterMl
            )
            repository.saveProfile(fullProfile)
                .onSuccess {
                    // Seed initial weight log if empty
                    if (weightLogs.value.isEmpty()) {
                        repository.addWeightLog(currentUserId, todayDateKey(), fullProfile.currentWeightKg, "Initial check-in")
                    }
                    showToast("Profile & targets saved (${targets.dailyCalories} kcal/day)")
                    onSuccess()
                }
                .onFailure { showToast(it.localizedMessage ?: "Failed to save profile") }
        }
    }

    fun syncThemeAndLanguage(themePref: String, langCode: String) {
        viewModelScope.launch {
            repository.updateThemeAndLanguage(currentUserId, themePref, langCode)
        }
    }

    fun updateReminders(meal: Boolean, water: Boolean, workout: Boolean) {
        viewModelScope.launch {
            repository.updateReminderSettings(currentUserId, meal, water, workout)
                .onSuccess { showToast("Reminder preferences updated") }
                .onFailure { showToast(it.localizedMessage ?: "Failed to update reminders") }
        }
    }

    fun generateSevenDayPlan(profile: UserProfile) {
        viewModelScope.launch {
            _planGenState.value = AsyncActionState.Loading("Preparing personalized nutrition profile...")
            try {
                val catalog = foodCatalog.value
                val generated = aiRepository.generateSevenDayPlan(profile, catalog) { progress ->
                    _planGenState.value = AsyncActionState.Loading(progress)
                }
                repository.saveDietPlan(currentUserId, generated)
                    .onSuccess {
                        _planGenState.value = AsyncActionState.Idle
                        showToast("7-Day Diet Plan validated & saved!")
                    }
                    .onFailure { err ->
                        _planGenState.value = AsyncActionState.Error(err.localizedMessage ?: "Failed to save diet plan")
                    }
            } catch (e: TimeoutCancellationException) {
                _planGenState.value = AsyncActionState.Error("Plan generation timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = formatAiError(e, "Failed to generate diet plan.")
                Log.e(VM_TAG, "Diet plan generation failed: $msg", e)
                _planGenState.value = AsyncActionState.Error(msg)
            }
        }
    }

    fun swapMeal(
        profile: UserProfile,
        plan: DietPlanRecord,
        dayIndex: Int,
        mealIndex: Int,
        preferenceNote: String
    ) {
        viewModelScope.launch {
            val days = plan.parsedDays().toMutableList()
            val day = days.getOrNull(dayIndex) ?: return@launch
            val oldMeal = day.meals.getOrNull(mealIndex) ?: return@launch
            _swapMealState.value = AsyncActionState.Loading("Finding replacement for ${oldMeal.slot}...")
            try {
                val newMeal = aiRepository.swapSingleMeal(
                    profile = profile,
                    dayCode = day.dayCode,
                    currentMeal = oldMeal,
                    reasonOrPreference = preferenceNote,
                    catalog = foodCatalog.value
                )
                val updatedMeals = day.meals.toMutableList().apply { set(mealIndex, newMeal) }
                days[dayIndex] = NutritionEngine.recomputeDay(day.copy(meals = updatedMeals))
                val avgCal = if (days.isEmpty()) plan.dailyCalorieTarget else days.sumOf { it.totalCalories } / days.size
                val weeklyCost = days.sumOf { it.estimatedCostInr }
                repository.updateDietPlanDays(currentUserId, plan.id, days, avgCal, weeklyCost)
                    .onSuccess {
                        _swapMealState.value = AsyncActionState.Idle
                        showToast("Swapped to ${newMeal.foodName} (${newMeal.calories} kcal)")
                    }
                    .onFailure { err ->
                        _swapMealState.value = AsyncActionState.Error(err.localizedMessage ?: "Failed to update meal")
                    }
            } catch (e: TimeoutCancellationException) {
                _swapMealState.value = AsyncActionState.Error("Meal swap timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = formatAiError(e, "Failed to swap meal.")
                Log.e(VM_TAG, "Meal swap failed: $msg", e)
                _swapMealState.value = AsyncActionState.Error(msg)
            }
        }
    }

    fun setActivePlan(planId: String) {
        viewModelScope.launch {
            repository.setActiveDietPlan(currentUserId, planId)
                .onSuccess { showToast("Active diet plan switched") }
                .onFailure { showToast(it.localizedMessage ?: "Could not switch plan") }
        }
    }

    fun addWater(deltaMl: Int) {
        viewModelScope.launch {
            repository.upsertDailyLog(currentUserId, todayDateKey()) { log ->
                log.copy(waterMl = (log.waterMl + deltaMl).coerceIn(0, 15000))
            }.onFailure { showToast(it.localizedMessage ?: "Failed to update water") }
        }
    }

    fun toggleMealCompleted(meal: PlannedMeal) {
        viewModelScope.launch {
            repository.upsertDailyLog(currentUserId, todayDateKey()) { log ->
                val wasCompleted = meal.mealId in log.completedMealIds
                val newCompleted = if (wasCompleted) log.completedMealIds - meal.mealId else (log.completedMealIds + meal.mealId).distinct()
                val newSkipped = log.skippedMealIds - meal.mealId
                val deltaSign = if (wasCompleted) -1 else 1
                log.copy(
                    completedMealIds = newCompleted,
                    skippedMealIds = newSkipped,
                    caloriesConsumed = (log.caloriesConsumed + deltaSign * meal.calories).coerceAtLeast(0),
                    proteinConsumedG = (log.proteinConsumedG + deltaSign * meal.proteinG).coerceAtLeast(0.0),
                    carbsConsumedG = (log.carbsConsumedG + deltaSign * meal.carbsG).coerceAtLeast(0.0),
                    fatConsumedG = (log.fatConsumedG + deltaSign * meal.fatG).coerceAtLeast(0.0)
                )
            }.onFailure { showToast(it.localizedMessage ?: "Failed to log meal") }
        }
    }

    fun toggleMealSkipped(meal: PlannedMeal) {
        viewModelScope.launch {
            repository.upsertDailyLog(currentUserId, todayDateKey()) { log ->
                val wasCompleted = meal.mealId in log.completedMealIds
                val wasSkipped = meal.mealId in log.skippedMealIds
                val newSkipped = if (wasSkipped) log.skippedMealIds - meal.mealId else (log.skippedMealIds + meal.mealId).distinct()
                val newCompleted = log.completedMealIds - meal.mealId
                log.copy(
                    completedMealIds = newCompleted,
                    skippedMealIds = newSkipped,
                    caloriesConsumed = if (wasCompleted) (log.caloriesConsumed - meal.calories).coerceAtLeast(0) else log.caloriesConsumed,
                    proteinConsumedG = if (wasCompleted) (log.proteinConsumedG - meal.proteinG).coerceAtLeast(0.0) else log.proteinConsumedG,
                    carbsConsumedG = if (wasCompleted) (log.carbsConsumedG - meal.carbsG).coerceAtLeast(0.0) else log.carbsConsumedG,
                    fatConsumedG = if (wasCompleted) (log.fatConsumedG - meal.fatG).coerceAtLeast(0.0) else log.fatConsumedG
                )
            }
        }
    }

    fun toggleWorkoutCompleted(minutes: Int, workoutType: String) {
        viewModelScope.launch {
            repository.upsertDailyLog(currentUserId, todayDateKey()) { log ->
                val nextDone = !log.workoutCompleted
                log.copy(
                    workoutCompleted = nextDone,
                    workoutMinutes = if (nextDone) minutes.coerceIn(0, 600) else 0,
                    workoutType = workoutType.take(80)
                )
            }
        }
    }

    fun logExtraFoods(items: List<DetectedFoodItem>) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            val totalCal = items.sumOf { it.calories }
            val totalP = items.sumOf { it.proteinG }
            val totalC = items.sumOf { it.carbsG }
            val totalF = items.sumOf { it.fatG }
            val newEntries = items.map {
                mapOf(
                    "name" to it.name,
                    "grams" to it.estimatedGrams,
                    "calories" to it.calories,
                    "proteinG" to it.proteinG,
                    "verified" to it.verified
                )
            }
            repository.upsertDailyLog(currentUserId, todayDateKey()) { log ->
                log.copy(
                    caloriesConsumed = (log.caloriesConsumed + totalCal).coerceIn(0, 15000),
                    proteinConsumedG = (log.proteinConsumedG + totalP).coerceIn(0.0, 1000.0),
                    carbsConsumedG = (log.carbsConsumedG + totalC).coerceIn(0.0, 2000.0),
                    fatConsumedG = (log.fatConsumedG + totalF).coerceIn(0.0, 1000.0),
                    loggedEntries = (log.loggedEntries + newEntries).take(50)
                )
            }.onSuccess {
                _foodScanState.value = FoodScanUiState.Idle
                showToast("Added $totalCal kcal to today's tracker!")
            }.onFailure {
                showToast(it.localizedMessage ?: "Failed to log scanned meal")
            }
        }
    }

    fun logWeight(weightKg: Double, note: String) {
        viewModelScope.launch {
            repository.addWeightLog(currentUserId, todayDateKey(), weightKg, note)
                .onSuccess { showToast("Weight logged (${(weightKg * 10.0).roundToInt() / 10.0} kg)") }
                .onFailure { showToast(it.localizedMessage ?: "Failed to log weight") }
        }
    }

    fun sendCoachMessage(profile: UserProfile, activePlan: DietPlanRecord?, question: String) {
        val trimmed = question.trim()
        if (trimmed.isBlank()) return
        viewModelScope.launch {
            _coachState.value = CoachStreamState.Loading
            repository.addChatMessage(currentUserId, "user", trimmed)
            try {
                val reply = aiRepository.sendCoachMessage(
                    profile = profile,
                    activePlan = activePlan,
                    history = chatMessages.value,
                    userQuestion = trimmed
                ) { partial ->
                    _coachState.value = CoachStreamState.Streaming(partial)
                }
                repository.addChatMessage(currentUserId, "model", reply.text, reply.citations)
                _coachState.value = CoachStreamState.Idle
            } catch (e: TimeoutCancellationException) {
                _coachState.value = CoachStreamState.Error("Coach response timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = formatAiError(e, "AI Coach failed to respond.")
                Log.e(VM_TAG, "Coach inference failed: $msg", e)
                _coachState.value = CoachStreamState.Error(msg)
            }
        }
    }

    fun analyzeFoodBitmap(bitmap: Bitmap, profile: UserProfile) {
        viewModelScope.launch {
            _foodScanState.value = FoodScanUiState.Analyzing
            try {
                val result = aiRepository.analyzeFoodPhoto(bitmap, profile, foodCatalog.value)
                _foodScanState.value = FoodScanUiState.ResultReady(result)
            } catch (e: TimeoutCancellationException) {
                _foodScanState.value = FoodScanUiState.Error("Photo analysis timed out. Try a clearer image.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = formatAiError(e, "Failed to analyze food photo.")
                Log.e(VM_TAG, "Food photo scan failed: $msg", e)
                _foodScanState.value = FoodScanUiState.Error(msg)
            }
        }
    }

    fun updateScannedItemGrams(index: Int, newGrams: Double) {
        val current = (_foodScanState.value as? FoodScanUiState.ResultReady)?.result ?: return
        val item = current.items.getOrNull(index) ?: return
        val safeGrams = newGrams.coerceIn(5.0, 2000.0)
        val updatedItem = if (item.matchedFood != null) {
            val ing = NutritionEngine.computeIngredientFromDb(item.matchedFood, safeGrams)
            item.copy(
                estimatedGrams = safeGrams,
                calories = ing.calories.roundToInt(),
                proteinG = ing.proteinG,
                carbsG = ing.carbsG,
                fatG = ing.fatG
            )
        } else {
            val ratio = safeGrams / item.estimatedGrams.coerceAtLeast(1.0)
            item.copy(
                estimatedGrams = safeGrams,
                calories = (item.calories * ratio).roundToInt(),
                proteinG = (item.proteinG * ratio * 10.0).roundToInt() / 10.0,
                carbsG = (item.carbsG * ratio * 10.0).roundToInt() / 10.0,
                fatG = (item.fatG * ratio * 10.0).roundToInt() / 10.0
            )
        }
        val updatedList = current.items.toMutableList().apply { set(index, updatedItem) }
        _foodScanState.value = FoodScanUiState.ResultReady(current.copy(items = updatedList))
    }

    fun clearScanState() {
        _foodScanState.value = FoodScanUiState.Idle
    }

    fun reportAiMessage(msg: ChatMessage, reason: String) {
        viewModelScope.launch {
            repository.flagChatMessage(currentUserId, msg.id)
            repository.submitReport(
                uid = currentUserId,
                reportType = "AI_RESPONSE",
                prompt = "",
                responseText = msg.text,
                reason = reason
            ).onSuccess { showToast("Response flagged for admin review") }
                .onFailure { showToast(it.localizedMessage ?: "Failed to report response") }
        }
    }

    fun flagUnverifiedFoodForAdmin(foodName: String) {
        viewModelScope.launch {
            repository.submitReport(
                uid = currentUserId,
                reportType = "FOOD_VERIFICATION",
                prompt = foodName,
                responseText = "Unverified food ingredient: $foodName",
                reason = "Missing from IFCT/USDA catalog; requested verification"
            ).onSuccess { showToast("Sent '$foodName' to admin verification queue") }
                .onFailure { showToast(it.localizedMessage ?: "Failed to submit verification request") }
        }
    }

    // --- ADMIN ACTIONS ---
    fun adminUpsertFood(food: FoodItem) {
        viewModelScope.launch {
            repository.upsertFoodItem(food)
                .onSuccess { showToast("Saved food '${food.name}'") }
                .onFailure { showToast(it.localizedMessage ?: "Failed to save food") }
        }
    }

    fun adminDeleteFood(foodId: String) {
        viewModelScope.launch {
            repository.deleteFoodItem(foodId)
                .onSuccess { showToast("Food record removed") }
                .onFailure { showToast(it.localizedMessage ?: "Failed to delete food") }
        }
    }

    fun adminSyncSeedCatalog() {
        viewModelScope.launch {
            repository.syncSeedCatalogToFirestore()
                .onSuccess { count -> showToast("Synced $count IFCT/USDA records to Firestore") }
                .onFailure { showToast(it.localizedMessage ?: "Sync failed") }
        }
    }

    fun adminUpsertRecipe(recipe: PublicRecipe) {
        viewModelScope.launch {
            repository.upsertPublicRecipe(recipe)
                .onSuccess { showToast("Saved recipe '${recipe.title}'") }
                .onFailure { showToast(it.localizedMessage ?: "Failed to save recipe") }
        }
    }

    fun adminDeleteRecipe(id: String) {
        viewModelScope.launch {
            repository.deletePublicRecipe(id)
                .onSuccess { showToast("Recipe removed") }
                .onFailure { showToast(it.localizedMessage ?: "Failed to delete recipe") }
        }
    }

    fun adminUpdateReport(reportId: String, status: String, note: String) {
        viewModelScope.launch {
            repository.updateReportStatus(reportId, status, note)
                .onSuccess { showToast("Report marked $status") }
                .onFailure { showToast(it.localizedMessage ?: "Failed to update report") }
        }
    }

    fun deleteAccount(onDeleted: () -> Unit) {
        viewModelScope.launch {
            repository.deleteAccountAndData(currentUserId)
                .onSuccess { onDeleted() }
                .onFailure { showToast(it.localizedMessage ?: "Re-sign in recently to delete account.") }
        }
    }
}
