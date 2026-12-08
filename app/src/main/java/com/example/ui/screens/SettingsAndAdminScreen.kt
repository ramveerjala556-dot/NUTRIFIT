package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.LocalAppStrings
import com.example.model.AppLanguage
import com.example.model.FoodCategory
import com.example.model.FoodItem
import com.example.model.PublicRecipe
import com.example.model.ReportedAiResponse
import com.example.model.UserProfile
import com.example.model.VerificationStatus
import com.example.service.ReminderScheduler
import com.example.ui.theme.ThemePreference
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    profile: UserProfile,
    themePreference: ThemePreference,
    language: AppLanguage,
    isAdmin: Boolean,
    onChangeTheme: (ThemePreference) -> Unit,
    onChangeLanguage: (AppLanguage) -> Unit,
    onUpdateReminders: (Boolean, Boolean, Boolean) -> Unit,
    onEditProfile: () -> Unit,
    onOpenAdminConsole: () -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit,
    onShowToast: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    var showDeleteDialog by remember { mutableStateOf(false) }
    var pendingReminderAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            pendingReminderAction?.invoke()
        } else {
            onShowToast("Notification permission is required for reminders.")
        }
        pendingReminderAction = null
    }

    fun applyReminders(meal: Boolean, water: Boolean, workout: Boolean) {
        val enablingAny = (meal || water || workout)
        if (enablingAny && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pendingReminderAction = {
                onUpdateReminders(meal, water, workout)
                ReminderScheduler.syncReminders(context, meal, water, workout)
            }
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            onUpdateReminders(meal, water, workout)
            ReminderScheduler.syncReminders(context, meal, water, workout)
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().widthIn(max = 680.dp),
            contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Profile Summary
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = MaterialTheme.shapes.large) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(profile.displayName, style = MaterialTheme.typography.titleLarge)
                        Text(profile.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            "${profile.dailyCalorieTarget} kcal • P ${profile.proteinTargetG}g / C ${profile.carbsTargetG}g / F ${profile.fatTargetG}g • ₹${profile.dailyBudgetInr}/day",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        OutlinedButton(
                            onClick = onEditProfile,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("edit_profile_button")
                        ) {
                            Icon(Icons.Outlined.Edit, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(strings.editProfile)
                        }
                    }
                }
            }

            // Theme Switcher
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = MaterialTheme.shapes.large) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(strings.themeSetting, style = MaterialTheme.typography.titleMedium)
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            ThemePreference.entries.forEachIndexed { idx, pref ->
                                SegmentedButton(
                                    selected = themePreference == pref,
                                    onClick = { onChangeTheme(pref) },
                                    shape = SegmentedButtonDefaults.itemShape(idx, ThemePreference.entries.size),
                                    modifier = Modifier.testTag("theme_option_${pref.name.lowercase()}")
                                ) {
                                    Text(pref.name.lowercase().replaceFirstChar { it.uppercase() })
                                }
                            }
                        }
                    }
                }
            }

            // Language Switcher
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = MaterialTheme.shapes.large) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(strings.languageSetting, style = MaterialTheme.typography.titleMedium)
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            AppLanguage.entries.forEachIndexed { idx, lang ->
                                SegmentedButton(
                                    selected = language == lang,
                                    onClick = { onChangeLanguage(lang) },
                                    shape = SegmentedButtonDefaults.itemShape(idx, AppLanguage.entries.size),
                                    modifier = Modifier.testTag("language_option_${lang.code.lowercase()}")
                                ) {
                                    Text(lang.nativeLabel)
                                }
                            }
                        }
                    }
                }
            }

            // Reminders
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = MaterialTheme.shapes.large) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(strings.remindersSetting, style = MaterialTheme.typography.titleMedium)
                        ReminderToggleRow(strings.mealReminders, profile.mealRemindersEnabled, "toggle_meal_reminders") {
                            applyReminders(it, profile.waterRemindersEnabled, profile.workoutRemindersEnabled)
                        }
                        ReminderToggleRow(strings.waterReminders, profile.waterRemindersEnabled, "toggle_water_reminders") {
                            applyReminders(profile.mealRemindersEnabled, it, profile.workoutRemindersEnabled)
                        }
                        ReminderToggleRow(strings.workoutReminders, profile.workoutRemindersEnabled, "toggle_workout_reminders") {
                            applyReminders(profile.mealRemindersEnabled, profile.waterRemindersEnabled, it)
                        }
                    }
                }
            }

            // Admin Console (Visible strictly for role-verified Admins)
            if (isAdmin) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer), shape = MaterialTheme.shapes.large) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Outlined.AdminPanelSettings, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                                Text(strings.adminConsole, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                            Text(
                                "Manage IFCT/USDA foods, public recipes, and review reported AI responses.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Button(
                                onClick = onOpenAdminConsole,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("open_admin_console_button")
                            ) {
                                Text("Open ${strings.adminConsole}")
                            }
                        }
                    }
                }
            }

            // Account Actions
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = MaterialTheme.shapes.large) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = onSignOut,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("sign_out_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(strings.signOut)
                        }
                        Button(
                            onClick = { showDeleteDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("delete_account_button")
                        ) {
                            Icon(Icons.Outlined.DeleteForever, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(strings.deleteAccount)
                        }
                    }
                }
            }
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(strings.deleteConfirmTitle) },
            text = { Text(strings.deleteConfirmBody) },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteDialog = false
                        onDeleteAccount()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text(strings.confirm) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
private fun ReminderToggleRow(label: String, checked: Boolean, tag: String, onCheckedChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onCheckedChange, modifier = Modifier.testTag(tag))
    }
}

@Composable
fun AdminConsoleScreen(
    adminUserCount: Int,
    foodCatalog: List<FoodItem>,
    publicRecipes: List<PublicRecipe>,
    reports: List<ReportedAiResponse>,
    onUpsertFood: (FoodItem) -> Unit,
    onDeleteFood: (String) -> Unit,
    onSyncSeedCatalog: () -> Unit,
    onUpsertRecipe: (PublicRecipe) -> Unit,
    onDeleteRecipe: (String) -> Unit,
    onUpdateReport: (String, String, String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    var tab by remember { mutableIntStateOf(0) }
    var showFoodDialog by remember { mutableStateOf(false) }
    var editingFood by remember { mutableStateOf<FoodItem?>(null) }
    var showRecipeDialog by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(modifier = Modifier.fillMaxSize().widthIn(max = 720.dp).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("admin_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    Text("Admin Console", style = MaterialTheme.typography.titleLarge)
                }
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                listOf("Stats", "Foods", "Recipes", "Review").forEachIndexed { idx, title ->
                    SegmentedButton(
                        selected = tab == idx,
                        onClick = { tab = idx },
                        shape = SegmentedButtonDefaults.itemShape(idx, 4),
                        modifier = Modifier.testTag("admin_tab_$idx")
                    ) {
                        Text(title, maxLines = 1)
                    }
                }
            }

            when (tab) {
                0 -> {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Platform Overview", style = MaterialTheme.typography.titleMedium)
                                Text("Registered Users: $adminUserCount", style = MaterialTheme.typography.bodyLarge)
                                Text("Foods in Catalog: ${foodCatalog.size}", style = MaterialTheme.typography.bodyLarge)
                                Text("Public Recipes: ${publicRecipes.size}", style = MaterialTheme.typography.bodyLarge)
                                Text("Open Review Items: ${reports.count { it.status == "OPEN" }}", style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                        Button(onClick = onSyncSeedCatalog, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                            Icon(Icons.Outlined.Sync, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Sync IFCT/USDA Seed Catalog to Firestore")
                        }
                    }
                }
                1 -> {
                    Column(modifier = Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = { editingFood = null; showFoodDialog = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                            Icon(Icons.Filled.Add, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Add Verified Food")
                        }
                        LazyColumn(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            contentPadding = PaddingValues(bottom = 28.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(foodCatalog, key = { it.id }) { item ->
                                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                    Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(item.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                            Text("${item.dataSource} • ${item.caloriesPer100g.roundToInt()} kcal/100g • ₹${item.estimatedCostInrPer100g}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        IconButton(onClick = { editingFood = item; showFoodDialog = true }) {
                                            Icon(Icons.Outlined.Edit, contentDescription = "Edit Food")
                                        }
                                        IconButton(onClick = { onDeleteFood(item.id) }) {
                                            Icon(Icons.Filled.Delete, contentDescription = "Delete Food", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                2 -> {
                    Column(modifier = Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = { showRecipeDialog = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                            Icon(Icons.Filled.Add, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Add Public Recipe")
                        }
                        LazyColumn(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            contentPadding = PaddingValues(bottom = 28.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(publicRecipes, key = { it.id }) { rec ->
                                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                    Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(rec.title, style = MaterialTheme.typography.titleSmall)
                                            Text("${rec.culture} • ${rec.calories} kcal • ${rec.proteinG}g P", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        IconButton(onClick = { onDeleteRecipe(rec.id) }) {
                                            Icon(Icons.Filled.Delete, contentDescription = "Delete Recipe", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentPadding = PaddingValues(bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (reports.isEmpty()) {
                            item {
                                Text("No flagged AI responses or unverified food submissions.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        items(reports, key = { it.id }) { rep ->
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(rep.reportType, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                        Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.small) {
                                            Text(rep.status, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                                        }
                                    }
                                    Text(rep.reason, style = MaterialTheme.typography.titleSmall)
                                    Text(rep.responseText.take(240), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (rep.status == "OPEN") {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(onClick = { onUpdateReport(rep.id, "REVIEWED", "Verified by admin") }) {
                                                Icon(Icons.Outlined.CheckCircle, contentDescription = null)
                                                Spacer(Modifier.width(4.dp))
                                                Text("Mark Reviewed")
                                            }
                                            OutlinedButton(onClick = { onUpdateReport(rep.id, "DISMISSED", "Dismissed") }) {
                                                Text("Dismiss")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showFoodDialog) {
        FoodEditDialog(
            initial = editingFood,
            onDismiss = { showFoodDialog = false },
            onSave = { onUpsertFood(it); showFoodDialog = false }
        )
    }
    if (showRecipeDialog) {
        RecipeCreateDialog(
            onDismiss = { showRecipeDialog = false },
            onSave = { onUpsertRecipe(it); showRecipeDialog = false }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FoodEditDialog(initial: FoodItem?, onDismiss: () -> Unit, onSave: (FoodItem) -> Unit) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var cal by remember { mutableStateOf((initial?.caloriesPer100g ?: 120.0).toString()) }
    var prot by remember { mutableStateOf((initial?.proteinPer100g ?: 8.0).toString()) }
    var carbs by remember { mutableStateOf((initial?.carbsPer100g ?: 18.0).toString()) }
    var fat by remember { mutableStateOf((initial?.fatPer100g ?: 2.0).toString()) }
    var cost by remember { mutableStateOf((initial?.estimatedCostInrPer100g ?: 15.0).toString()) }
    var category by remember { mutableStateOf(FoodCategory.fromRaw(initial?.category)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Food" else "Edit Food") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") })
                OutlinedTextField(value = cal, onValueChange = { cal = it }, label = { Text("Calories / 100g") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = prot, onValueChange = { prot = it }, label = { Text("Protein") }, modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    OutlinedTextField(value = carbs, onValueChange = { carbs = it }, label = { Text("Carbs") }, modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    OutlinedTextField(value = fat, onValueChange = { fat = it }, label = { Text("Fat") }, modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                }
                OutlinedTextField(value = cost, onValueChange = { cost = it }, label = { Text("Est. ₹ / 100g") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(FoodCategory.GRAINS, FoodCategory.PROTEIN, FoodCategory.DAIRY, FoodCategory.VEGETABLES).forEach { cat ->
                        FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat.labelEn.take(6)) })
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                if (name.isNotBlank()) {
                    onSave(
                        (initial ?: FoodItem()).copy(
                            name = name.trim(),
                            category = category.name,
                            caloriesPer100g = cal.toDoubleOrNull() ?: 100.0,
                            proteinPer100g = prot.toDoubleOrNull() ?: 5.0,
                            carbsPer100g = carbs.toDoubleOrNull() ?: 15.0,
                            fatPer100g = fat.toDoubleOrNull() ?: 2.0,
                            estimatedCostInrPer100g = cost.toDoubleOrNull() ?: 15.0,
                            verificationStatus = VerificationStatus.VERIFIED.name,
                            dataSource = initial?.dataSource ?: "IFCT"
                        )
                    )
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun RecipeCreateDialog(onDismiss: () -> Unit, onSave: (PublicRecipe) -> Unit) {
    var title by remember { mutableStateOf("") }
    var culture by remember { mutableStateOf("South Indian") }
    var summary by remember { mutableStateOf("") }
    var cal by remember { mutableStateOf("380") }
    var prot by remember { mutableStateOf("24") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Public Recipe") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") })
                OutlinedTextField(value = culture, onValueChange = { culture = it }, label = { Text("Cuisine") })
                OutlinedTextField(value = summary, onValueChange = { summary = it }, label = { Text("Prep summary & ingredients") })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = cal, onValueChange = { cal = it }, label = { Text("Calories") }, modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    OutlinedTextField(value = prot, onValueChange = { prot = it }, label = { Text("Protein (g)") }, modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                if (title.isNotBlank()) {
                    onSave(
                        PublicRecipe(
                            title = title.trim(),
                            culture = culture.trim(),
                            summary = summary.trim(),
                            calories = cal.toIntOrNull() ?: 350,
                            proteinG = prot.toDoubleOrNull() ?: 20.0
                        )
                    )
                }
            }) { Text("Publish") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
