package com.example.data

import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.domain.SeedFoodCatalog
import com.example.model.ChatCitation
import com.example.model.ChatMessage
import com.example.model.DailyLog
import com.example.model.DietDay
import com.example.model.DietPlanRecord
import com.example.model.FoodItem
import com.example.model.PublicRecipe
import com.example.model.ReportedAiResponse
import com.example.model.UserProfile
import com.example.model.WeightLog
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

class NutriFitRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    companion object {
        const val BOOTSTRAPPED_ADMIN_EMAIL = "ram.veerjala556@gmail.com"
    }

    private fun requireUserId(expectedUid: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        if (expectedUid != null) {
            check(uid == expectedUid) { "Signed-in user changed; refusing cross-user write." }
        }
        return uid
    }

    private fun <T> Flow<T>.guardFirestoreErrors(
        uid: String,
        operationType: OperationType,
        path: String
    ): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
        throw error
    }

    // --- USER PROFILE ---

    fun observeProfile(uid: String): Flow<UserProfile?> = flow {
        requireUserId(uid)
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .guardFirestoreErrors(uid, OperationType.GET, path)
        )
    }

    suspend fun saveProfile(profile: UserProfile): Result<Unit> {
        val path = "users/${profile.userId}"
        return try {
            val uid = requireUserId(profile.userId)
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val payload = profile.copy(userId = uid, createdAt = null).toCreateMap()
                docRef.set(payload).await()
            } else {
                val updateMap = profile.toCreateMap().toMutableMap()
                updateMap.remove("userId")
                updateMap.remove("createdAt")
                updateMap["updatedAt"] = FieldValue.serverTimestamp()
                docRef.update(updateMap).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateThemeAndLanguage(
        uid: String,
        themePreference: String,
        preferredLanguage: String
    ): Result<Unit> {
        val path = "users/$uid"
        return try {
            requireUserId(uid)
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "themePreference" to themePreference,
                        "preferredLanguage" to preferredLanguage,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateReminderSettings(
        uid: String,
        mealEnabled: Boolean,
        waterEnabled: Boolean,
        workoutEnabled: Boolean
    ): Result<Unit> {
        val path = "users/$uid"
        return try {
            requireUserId(uid)
            val docRef = db.collection("users").document(uid)
            if (docRef.get().await().exists()) {
                docRef.update(
                    mapOf(
                        "mealRemindersEnabled" to mealEnabled,
                        "waterRemindersEnabled" to waterEnabled,
                        "workoutRemindersEnabled" to workoutEnabled,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAccountAndData(uid: String): Result<Unit> {
        val path = "users/$uid"
        return try {
            requireUserId(uid)
            withContext(NonCancellable) {
                val userDoc = db.collection("users").document(uid)
                val subcollections = listOf("diet_plans", "daily_logs", "weight_logs", "chat_messages")
                for (sub in subcollections) {
                    val docs = userDoc.collection(sub).get().await().documents
                    docs.chunked(200).forEach { chunk ->
                        val batch = db.batch()
                        chunk.forEach { batch.delete(it.reference) }
                        batch.commit().await()
                    }
                }
                if (userDoc.get().await().exists()) {
                    userDoc.delete().await()
                }
                auth.currentUser?.delete()?.await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- DIET PLANS ---

    fun observeDietPlans(uid: String): Flow<List<DietPlanRecord>> = flow {
        requireUserId(uid)
        val path = "users/$uid/diet_plans"
        emitAll(
            db.collection("users").document(uid).collection("diet_plans")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(DietPlanRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .guardFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun saveDietPlan(uid: String, plan: DietPlanRecord): Result<String> {
        val path = "users/$uid/diet_plans"
        return try {
            requireUserId(uid)
            val col = db.collection("users").document(uid).collection("diet_plans")
            // Deactivate prior active plans first
            val priorActive = col.whereEqualTo("activePlan", true).get().await()
            for (doc in priorActive.documents) {
                doc.reference.update(
                    mapOf(
                        "activePlan" to false,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            val newDoc = col.document()
            newDoc.set(plan.copy(userId = uid, activePlan = true).toCreateMap()).await()
            Result.success(newDoc.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun setActiveDietPlan(uid: String, planId: String): Result<Unit> {
        val path = "users/$uid/diet_plans/$planId"
        return try {
            requireUserId(uid)
            val col = db.collection("users").document(uid).collection("diet_plans")
            val all = col.get().await().documents
            val batch = db.batch()
            all.forEach { doc ->
                batch.update(
                    doc.reference,
                    mapOf(
                        "activePlan" to (doc.id == planId),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateDietPlanDays(
        uid: String,
        planId: String,
        updatedDays: List<DietDay>,
        plannedAvgCalories: Int,
        estimatedWeeklyCostInr: Int
    ): Result<Unit> {
        val path = "users/$uid/diet_plans/$planId"
        return try {
            requireUserId(uid)
            db.collection("users").document(uid).collection("diet_plans").document(planId)
                .update(
                    mapOf(
                        "days" to updatedDays.map { it.toMap() },
                        "plannedAvgCalories" to plannedAvgCalories.coerceIn(0, 8000),
                        "estimatedWeeklyCostInr" to estimatedWeeklyCostInr.coerceIn(0, 50000),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- DAILY LOGS (CALORIES, WATER, MEALS, WORKOUTS) ---

    fun observeDailyLogs(uid: String): Flow<List<DailyLog>> = flow {
        requireUserId(uid)
        val path = "users/$uid/daily_logs"
        emitAll(
            db.collection("users").document(uid).collection("daily_logs")
                .orderBy("dateKey", Query.Direction.DESCENDING)
                .limit(14)
                .snapshots()
                .map { snap -> snap.toObjects(DailyLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .guardFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun upsertDailyLog(uid: String, dateKey: String, transform: (DailyLog) -> DailyLog): Result<Unit> {
        val path = "users/$uid/daily_logs/$dateKey"
        return try {
            requireUserId(uid)
            val docRef = db.collection("users").document(uid).collection("daily_logs").document(dateKey)
            val snap = docRef.get().await()
            val current = if (snap.exists()) {
                snap.toObject(DailyLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: DailyLog(userId = uid, dateKey = dateKey)
            } else {
                DailyLog(userId = uid, dateKey = dateKey)
            }
            val updated = transform(current).copy(userId = uid, dateKey = dateKey)
            if (!snap.exists()) {
                docRef.set(updated.toCreateMap()).await()
            } else {
                val updateMap = updated.toCreateMap().toMutableMap()
                updateMap.remove("userId")
                updateMap.remove("dateKey")
                updateMap.remove("createdAt")
                updateMap["updatedAt"] = FieldValue.serverTimestamp()
                docRef.update(updateMap).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- WEIGHT LOGS ---

    fun observeWeightLogs(uid: String): Flow<List<WeightLog>> = flow {
        requireUserId(uid)
        val path = "users/$uid/weight_logs"
        emitAll(
            db.collection("users").document(uid).collection("weight_logs")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .limit(60)
                .snapshots()
                .map { snap -> snap.toObjects(WeightLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .guardFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun addWeightLog(uid: String, dateKey: String, weightKg: Double, note: String): Result<Unit> {
        val path = "users/$uid/weight_logs"
        return try {
            requireUserId(uid)
            val safeWeight = weightKg.coerceIn(20.0, 300.0)
            db.collection("users").document(uid).collection("weight_logs").document()
                .set(
                    mapOf(
                        "userId" to uid,
                        "dateKey" to dateKey.take(20),
                        "weightKg" to safeWeight,
                        "note" to note.take(200),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- CHAT MESSAGES ---

    fun observeChatMessages(uid: String): Flow<List<ChatMessage>> = flow {
        requireUserId(uid)
        val path = "users/$uid/chat_messages"
        emitAll(
            db.collection("users").document(uid).collection("chat_messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .limit(80)
                .snapshots()
                .map { snap -> snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .guardFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun addChatMessage(
        uid: String,
        role: String,
        text: String,
        citations: List<ChatCitation> = emptyList()
    ): Result<String> {
        val path = "users/$uid/chat_messages"
        return try {
            requireUserId(uid)
            val docRef = db.collection("users").document(uid).collection("chat_messages").document()
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "role" to role,
                    "text" to text.take(12000).ifBlank { " " },
                    "citations" to citations.take(15).map { it.toMap() },
                    "flagged" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun flagChatMessage(uid: String, messageId: String): Result<Unit> {
        val path = "users/$uid/chat_messages/$messageId"
        return try {
            requireUserId(uid)
            db.collection("users").document(uid).collection("chat_messages").document(messageId)
                .update(mapOf("flagged" to true, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- FOOD CATALOG (IFCT / USDA + ADMIN FIRESTORE) ---

    fun observeFoodCatalog(uid: String): Flow<List<FoodItem>> = flow {
        requireUserId(uid)
        val path = "food_items"
        emitAll(
            db.collection("food_items")
                .snapshots()
                .map { snap ->
                    val remote = snap.toObjects(FoodItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    val remoteById = remote.associateBy { it.id }
                    val merged = SeedFoodCatalog.items.map { seed -> remoteById[seed.id] ?: seed } +
                        remote.filter { r -> SeedFoodCatalog.items.none { it.id == r.id } }
                    merged.sortedBy { it.name }
                }
                .guardFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun upsertFoodItem(foodItem: FoodItem): Result<Unit> {
        val isCreate = foodItem.id.isBlank()
        val path = if (isCreate) "food_items" else "food_items/${foodItem.id}"
        return try {
            val uid = requireUserId()
            val col = db.collection("food_items")
            if (isCreate) {
                col.document().set(foodItem.toFirestoreMap(isCreate = true, creatorUid = uid)).await()
            } else {
                val docRef = col.document(foodItem.id)
                val exists = docRef.get().await().exists()
                if (exists) {
                    docRef.update(foodItem.toFirestoreMap(isCreate = false, creatorUid = uid)).await()
                } else {
                    docRef.set(foodItem.toFirestoreMap(isCreate = true, creatorUid = uid)).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteFoodItem(foodId: String): Result<Unit> {
        val path = "food_items/$foodId"
        return try {
            requireUserId()
            db.collection("food_items").document(foodId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- PUBLIC RECIPES (ADMIN MANAGED) ---

    fun observePublicRecipes(uid: String): Flow<List<PublicRecipe>> = flow {
        requireUserId(uid)
        val path = "recipes"
        emitAll(
            db.collection("recipes")
                .snapshots()
                .map { snap -> snap.toObjects(PublicRecipe::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .guardFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun upsertPublicRecipe(recipe: PublicRecipe): Result<Unit> {
        val isCreate = recipe.id.isBlank()
        val path = if (isCreate) "recipes" else "recipes/${recipe.id}"
        return try {
            val uid = requireUserId()
            val col = db.collection("recipes")
            if (isCreate) {
                col.document().set(
                    mapOf(
                        "title" to recipe.title.take(120).ifBlank { "Healthy Recipe" },
                        "culture" to recipe.culture.take(60).ifBlank { "Indian" },
                        "summary" to recipe.summary.take(1000).ifBlank { "Balanced nutritious meal." },
                        "calories" to recipe.calories.coerceIn(0, 5000),
                        "proteinG" to recipe.proteinG.coerceIn(0.0, 300.0),
                        "createdBy" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                col.document(recipe.id).update(
                    mapOf(
                        "title" to recipe.title.take(120).ifBlank { "Healthy Recipe" },
                        "culture" to recipe.culture.take(60).ifBlank { "Indian" },
                        "summary" to recipe.summary.take(1000).ifBlank { "Balanced nutritious meal." },
                        "calories" to recipe.calories.coerceIn(0, 5000),
                        "proteinG" to recipe.proteinG.coerceIn(0.0, 300.0),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePublicRecipe(recipeId: String): Result<Unit> {
        val path = "recipes/$recipeId"
        return try {
            requireUserId()
            db.collection("recipes").document(recipeId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- REPORTS & UNVERIFIED FOOD FLAGS ---

    fun observeReports(uid: String, isAdmin: Boolean): Flow<List<ReportedAiResponse>> = flow {
        requireUserId(uid)
        val path = "reported_ai_responses"
        val query = if (isAdmin) {
            db.collection("reported_ai_responses")
        } else {
            db.collection("reported_ai_responses").whereEqualTo("userId", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap -> snap.toObjects(ReportedAiResponse::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .guardFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun submitReport(
        uid: String,
        reportType: String,
        prompt: String,
        responseText: String,
        reason: String
    ): Result<Unit> {
        val path = "reported_ai_responses"
        return try {
            requireUserId(uid)
            db.collection("reported_ai_responses").document().set(
                mapOf(
                    "userId" to uid,
                    "reportType" to reportType,
                    "prompt" to prompt.take(1000),
                    "responseText" to responseText.take(5000).ifBlank { "Flagged item" },
                    "reason" to reason.take(500).ifBlank { "User requested review" },
                    "status" to "OPEN",
                    "adminNote" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateReportStatus(reportId: String, status: String, adminNote: String): Result<Unit> {
        val path = "reported_ai_responses/$reportId"
        return try {
            requireUserId()
            db.collection("reported_ai_responses").document(reportId).update(
                mapOf(
                    "status" to status,
                    "adminNote" to adminNote.take(500),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- ADMIN RBAC & ANALYTICS ---

    suspend fun checkAndEnsureAdmin(uid: String): Boolean {
        return try {
            val user = auth.currentUser ?: return false
            val isBootstrapped = user.isEmailVerified && user.email.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)
            val adminDocRef = db.collection("admins").document(uid)
            val exists = adminDocRef.get().await().exists()
            if (isBootstrapped && !exists) {
                adminDocRef.set(
                    mapOf(
                        "email" to (user.email ?: BOOTSTRAPPED_ADMIN_EMAIL),
                        "role" to "ADMIN",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                return true
            }
            isBootstrapped || exists
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "admins/$uid")
            false
        }
    }

    suspend fun fetchAdminUserCount(): Int {
        return try {
            requireUserId()
            db.collection("users").get().await().size()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "users")
            0
        }
    }

    suspend fun syncSeedCatalogToFirestore(): Result<Int> {
        val path = "food_items"
        return try {
            val uid = requireUserId()
            var added = 0
            val existingIds = db.collection("food_items").get().await().documents.map { it.id }.toSet()
            val missing = SeedFoodCatalog.items.filter { it.id !in existingIds }
            missing.chunked(200).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { item ->
                    val ref = db.collection("food_items").document(item.id)
                    batch.set(ref, item.toFirestoreMap(isCreate = true, creatorUid = uid))
                    added++
                }
                batch.commit().await()
            }
            Result.success(added)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }
}
