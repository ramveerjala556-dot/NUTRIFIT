package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.core.LocalAppStrings
import com.example.model.AppLanguage
import com.example.model.ChatMessage
import com.example.model.DetectedFoodItem
import com.example.model.DietPlanRecord
import com.example.model.UserProfile
import com.example.service.VoiceAssistantController
import com.example.viewmodel.CoachStreamState
import com.example.viewmodel.FoodScanUiState
import java.io.File
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AssistantScreen(
    profile: UserProfile,
    activePlan: DietPlanRecord?,
    chatMessages: List<ChatMessage>,
    coachState: CoachStreamState,
    foodScanState: FoodScanUiState,
    onSendCoachMessage: (String) -> Unit,
    onReportMessage: (ChatMessage, String) -> Unit,
    onAnalyzeBitmap: (Bitmap) -> Unit,
    onUpdateScannedGrams: (Int, Double) -> Unit,
    onLogScannedFoods: (List<DetectedFoodItem>) -> Unit,
    onFlagUnverifiedFood: (String) -> Unit,
    onClearScan: () -> Unit,
    onShowToast: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val language = AppLanguage.fromRaw(profile.preferredLanguage)

    var selectedTab by remember { mutableIntStateOf(0) }
    val voiceController = remember(context) { VoiceAssistantController(context) }
    DisposableEffect(voiceController) {
        onDispose { voiceController.release() }
    }

    val isListening by voiceController.isListening.collectAsState()
    val isSpeaking by voiceController.isSpeaking.collectAsState()
    val voiceError by voiceController.voiceError.collectAsState()

    LaunchedEffect(voiceError) {
        voiceError?.let {
            onShowToast(it)
            voiceController.clearError()
        }
    }

    var inputQuestion by remember { mutableStateOf("") }
    var reportTarget by remember { mutableStateOf<ChatMessage?>(null) }
    var reportReason by remember { mutableStateOf("") }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            voiceController.startListening(language) { recognized ->
                inputQuestion = recognized
            }
        } else {
            onShowToast("Microphone permission is required for voice coaching.")
        }
    }

    var capturedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val bmp = decodeScaledBitmap(context, uri)
            if (bmp != null) {
                capturedBitmap = bmp
                onAnalyzeBitmap(bmp)
            } else {
                onShowToast("Could not decode the selected image.")
            }
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            val bmp = decodeScaledBitmap(context, uri)
            if (bmp != null) {
                capturedBitmap = bmp
                onAnalyzeBitmap(bmp)
            } else {
                onShowToast("Could not read captured photo.")
            }
        }
    }

    val listState = rememberLazyListState()
    LaunchedEffect(chatMessages.size, coachState) {
        if (selectedTab == 0 && chatMessages.isNotEmpty()) {
            listState.animateScrollToItem(chatMessages.lastIndex)
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    modifier = Modifier.testTag("tab_ai_coach")
                ) {
                    Text(strings.coachTitle)
                }
                SegmentedButton(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    modifier = Modifier.testTag("tab_food_scanner")
                ) {
                    Text(strings.foodScannerTitle)
                }
            }

            if (selectedTab == 0) {
                // --- AI COACH + VOICE + GOOGLE SEARCH CITATIONS ---
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 12.dp)
                ) {
                    if (chatMessages.isEmpty() && coachState is CoachStreamState.Idle) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                shape = MaterialTheme.shapes.large
                            ) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        Text("NutriFit AI Coach (${language.nativeLabel})", style = MaterialTheme.typography.titleMedium)
                                    }
                                    Text(
                                        "Ask about Indian meal swaps, protein goals, pre/post-workout fuel, or nutrition facts grounded in Google Search.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        listOf(
                                            "High-protein vegetarian dinner under ₹80?",
                                            "Swap evening tea snack for fat loss",
                                            "Best pre-workout Indian breakfast?"
                                        ).forEach { prompt ->
                                            AssistChip(
                                                onClick = { onSendCoachMessage(prompt) },
                                                label = { Text(prompt, style = MaterialTheme.typography.labelSmall) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    items(chatMessages, key = { it.id.ifBlank { "${it.role}_${it.text.hashCode()}" } }) { msg ->
                        val isUser = msg.role == "user"
                        val citations = msg.parsedCitations()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
                        ) {
                            Card(
                                modifier = Modifier.widthIn(max = 520.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isUser) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surface
                                ),
                                shape = MaterialTheme.shapes.medium
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = msg.text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (isUser) MaterialTheme.colorScheme.onPrimaryContainer
                                        else MaterialTheme.colorScheme.onSurface
                                    )
                                    if (!isUser && citations.isNotEmpty()) {
                                        Text(
                                            text = strings.sourcesLabel,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            citations.forEach { cite ->
                                                AssistChip(
                                                    onClick = {
                                                        if (cite.uri.startsWith("http")) {
                                                            runCatching { uriHandler.openUri(cite.uri) }
                                                        }
                                                    },
                                                    label = { Text(cite.title.take(36)) },
                                                    leadingIcon = {
                                                        Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    }
                                                )
                                            }
                                        }
                                    }
                                    if (!isUser) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            TextButton(
                                                onClick = {
                                                    if (isSpeaking) voiceController.stopSpeaking()
                                                    else voiceController.speak(msg.text, language)
                                                },
                                                modifier = Modifier.testTag("tts_button_${msg.id}")
                                            ) {
                                                Icon(
                                                    if (isSpeaking) Icons.Outlined.Pause else Icons.AutoMirrored.Outlined.VolumeUp,
                                                    contentDescription = strings.playAudio,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(Modifier.width(4.dp))
                                                Text(if (isSpeaking) strings.pauseAudio else strings.playAudio)
                                            }
                                            TextButton(
                                                onClick = { reportTarget = msg },
                                                enabled = !msg.flagged,
                                                modifier = Modifier.testTag("report_button_${msg.id}")
                                            ) {
                                                Icon(Icons.Outlined.Flag, contentDescription = strings.reportResponse, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text(if (msg.flagged) "Reported" else strings.reportResponse)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (coachState is CoachStreamState.Loading || coachState is CoachStreamState.Streaming) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                shape = MaterialTheme.shapes.medium
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    Text(
                                        text = (coachState as? CoachStreamState.Streaming)?.partialText?.ifBlank { "Thinking..." } ?: "Thinking...",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                        }
                    }

                    if (coachState is CoachStreamState.Error) {
                        item {
                            Surface(color = MaterialTheme.colorScheme.errorContainer, shape = MaterialTheme.shapes.small) {
                                Text(
                                    coachState.message,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }
                }

                // Composer Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = {
                            if (isListening) voiceController.stopListening()
                            else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        },
                        modifier = Modifier.size(48.dp).testTag("voice_input_button")
                    ) {
                        Icon(
                            imageVector = if (isListening) Icons.Filled.Stop else Icons.Filled.Mic,
                            contentDescription = if (isListening) strings.listening else strings.speakNow,
                            tint = if (isListening) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                        )
                    }
                    OutlinedTextField(
                        value = inputQuestion,
                        onValueChange = { inputQuestion = it },
                        placeholder = { Text(if (isListening) strings.listening else strings.askPlaceholder, maxLines = 1) },
                        modifier = Modifier.weight(1f).testTag("coach_input_field"),
                        maxLines = 3
                    )
                    IconButton(
                        onClick = {
                            val q = inputQuestion.trim()
                            if (q.isNotBlank()) {
                                inputQuestion = ""
                                onSendCoachMessage(q)
                            }
                        },
                        enabled = inputQuestion.isNotBlank() && coachState !is CoachStreamState.Loading && coachState !is CoachStreamState.Streaming,
                        modifier = Modifier.size(48.dp).testTag("send_coach_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = strings.send, tint = MaterialTheme.colorScheme.primary)
                    }
                }
            } else {
                // --- FOOD PHOTO SCANNER ---
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 32.dp)
                ) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = MaterialTheme.shapes.large
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(strings.foodScannerTitle, style = MaterialTheme.typography.titleMedium)
                                Surface(color = MaterialTheme.colorScheme.tertiaryContainer, shape = MaterialTheme.shapes.small) {
                                    Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer, modifier = Modifier.size(18.dp))
                                        Text(strings.scanCaveat, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onTertiaryContainer)
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                    Button(
                                        onClick = {
                                            photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                        },
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("pick_food_photo_button")
                                    ) {
                                        Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(strings.pickPhoto)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            val uri = createTempPhotoUri(context)
                                            pendingCameraUri = uri
                                            takePictureLauncher.launch(uri)
                                        },
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("take_food_photo_button")
                                    ) {
                                        Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(strings.takePhoto)
                                    }
                                }
                            }
                        }
                    }

                    capturedBitmap?.let { bmp ->
                        item {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Selected meal photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(200.dp)
                                    .clip(MaterialTheme.shapes.large)
                            )
                        }
                    }

                    when (val state = foodScanState) {
                        is FoodScanUiState.Idle -> Unit
                        is FoodScanUiState.Analyzing -> {
                            item {
                                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                                    Row(modifier = Modifier.fillMaxWidth().padding(18.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                                        Text(strings.analyzingPhoto, style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                        }
                        is FoodScanUiState.Error -> {
                            item {
                                Surface(color = MaterialTheme.colorScheme.errorContainer, shape = MaterialTheme.shapes.medium) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(state.message, color = MaterialTheme.colorScheme.onErrorContainer)
                                        TextButton(onClick = onClearScan) { Text("Dismiss") }
                                    }
                                }
                            }
                        }
                        is FoodScanUiState.ResultReady -> {
                            item {
                                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(state.result.summary, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                        Text(state.result.overallConfidenceNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                    }
                                }
                            }
                            itemsIndexed(state.result.items) { idx, item ->
                                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Text(item.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                            Surface(
                                                color = if (item.verified) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.tertiaryContainer,
                                                shape = MaterialTheme.shapes.small
                                            ) {
                                                Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    Icon(
                                                        if (item.verified) Icons.Outlined.Verified else Icons.Outlined.WarningAmber,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                    Text(if (item.verified) strings.verifiedBadge else "${strings.estimatedBadge} • ${item.confidence}", style = MaterialTheme.typography.labelSmall)
                                                }
                                            }
                                        }
                                        Text(
                                            "${item.estimatedGrams.roundToInt()}g • ${item.calories} kcal • P ${item.proteinG}g / C ${item.carbsG}g / F ${item.fatG}g",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Slider(
                                            value = item.estimatedGrams.toFloat().coerceIn(20f, 600f),
                                            onValueChange = { onUpdateScannedGrams(idx, it.toDouble()) },
                                            valueRange = 20f..600f
                                        )
                                        if (!item.verified) {
                                            TextButton(onClick = { onFlagUnverifiedFood(item.name) }) {
                                                Icon(Icons.Outlined.Flag, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Send to admin catalog queue")
                                            }
                                        }
                                    }
                                }
                            }
                            item {
                                val totalCal = state.result.items.sumOf { it.calories }
                                Button(
                                    onClick = { onLogScannedFoods(state.result.items) },
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("log_scanned_meal_button")
                                ) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("${strings.addToTracker} ($totalCal kcal)")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    reportTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { reportTarget = null },
            title = { Text(strings.reportResponse) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Flag this AI response for admin quality review:")
                    OutlinedTextField(
                        value = reportReason,
                        onValueChange = { reportReason = it },
                        label = { Text("Reason (e.g., inaccurate macros, allergy concern)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onReportMessage(target, reportReason.ifBlank { "User flagged response" })
                    reportReason = ""
                    reportTarget = null
                }) { Text("Submit") }
            },
            dismissButton = {
                TextButton(onClick = { reportTarget = null }) { Text(strings.cancel) }
            }
        )
    }
}

private fun createTempPhotoUri(context: Context): Uri {
    val dir = File(context.cacheDir, "images").apply { mkdirs() }
    val file = File(dir, "scan_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}

private fun decodeScaledBitmap(context: Context, uri: Uri): Bitmap? = try {
    val raw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
            decoder.isMutableRequired = true
        }
    } else {
        @Suppress("DEPRECATION")
        MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
    }
    val maxDim = 1200
    val scale = minOf(maxDim.toFloat() / raw.width, maxDim.toFloat() / raw.height, 1f)
    if (scale < 1f) {
        Bitmap.createScaledBitmap(raw, (raw.width * scale).roundToInt(), (raw.height * scale).roundToInt(), true)
    } else {
        raw
    }
} catch (_: Exception) {
    null
}
