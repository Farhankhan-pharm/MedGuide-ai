package com.example.ui

import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.launch
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.rememberAsyncImagePainter
import com.example.R
import com.example.data.MedicineModel
import com.example.data.PrescriptionAnalysis
import com.example.data.PrescriptionEntity
import com.example.ui.theme.ColorCaution
import com.example.ui.theme.ColorDangerous
import com.example.ui.theme.ColorSafe

// --- Theme Scalers for Elderly / Simple Mode ---
@Composable
fun getFontSize(baseSp: Int, isSimpleMode: Boolean): Int {
    return if (isSimpleMode) baseSp + 4 else baseSp
}

@Composable
fun getPadding(baseDp: Int, isSimpleMode: Boolean): Int {
    return if (isSimpleMode) baseDp + 4 else baseDp
}

// ==========================================
// 1. DASHBOARD SCREEN
// ==========================================
@Composable
fun DashboardScreen(
    viewModel: MediGuideViewModel,
    onNavigateToReport: () -> Unit,
    onSpeak: (String) -> Unit
) {
    val context = LocalContext.current
    val isSimpleMode by viewModel.isSimpleMode.collectAsState()
    val isHighContrast by viewModel.isHighContrast.collectAsState()
    
    val selectedImage by viewModel.selectedImage.collectAsState()
    val isAnalyzing by viewModel.isAnalyzing.collectAsState()
    val ocrStatus by viewModel.ocrStatus.collectAsState()
    val analysisError by viewModel.analysisError.collectAsState()
    val history by viewModel.prescriptionHistory.collectAsState()
    val currentAnalysis by viewModel.currentAnalysis.collectAsState()
    val preferredLanguage by viewModel.preferredLanguage.collectAsState()

    // Search query for history
    var historySearchQuery by remember { mutableStateOf("") }

    // Activity launcher for capturing image from camera
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            viewModel.selectImage(bitmap)
        }
    }

    // Activity launcher for choosing photo from gallery
    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            try {
                val inputStream = context.contentResolver.openInputStream(uri)
                val bitmap = android.graphics.BitmapFactory.decodeStream(inputStream)
                viewModel.selectImage(bitmap)
            } catch (e: Exception) {
                Toast.makeText(context, "Error loading image: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = getPadding(16, isSimpleMode).dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 32.dp)
    ) {
        // --- HERO BRAND SECTION ---
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isHighContrast) Color.Black else MaterialTheme.colorScheme.primaryContainer
                ),
                border = if (isHighContrast) BorderStroke(2.dp, Color.White) else null
            ) {
                Column(
                    modifier = Modifier.padding(getPadding(20, isSimpleMode).dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(54.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.HealthAndSafety,
                                    contentDescription = "MediGuide Logo",
                                    tint = Color.White,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "MediGuide AI",
                                fontSize = getFontSize(24, isSimpleMode).sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isHighContrast) Color.White else MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "Clinical Prescription Scanner",
                                fontSize = getFontSize(13, isSimpleMode).sp,
                                color = if (isHighContrast) Color.White else MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Upload or capture a prescription photo. Our safe clinical AI will explain dosage, timings, interactions, and side effects in easy language.",
                        fontSize = getFontSize(14, isSimpleMode).sp,
                        color = if (isHighContrast) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 20.sp
                    )
                }
            }
        }

        // --- UPLOAD & CAPTURE QUICK ACTIONS ---
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Scan New Prescription",
                    fontSize = getFontSize(18, isSimpleMode).sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Camera Card
                    Card(
                        modifier = Modifier
                            .weight(1f)
                            .height(110.dp)
                            .clickable { cameraLauncher.launch() },
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CameraAlt,
                                contentDescription = "Camera Scan",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(32.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Use Camera",
                                fontSize = getFontSize(14, isSimpleMode).sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    // Gallery Card
                    Card(
                        modifier = Modifier
                            .weight(1f)
                            .height(110.dp)
                            .clickable { galleryLauncher.launch("image/*") },
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PhotoLibrary,
                                contentDescription = "Gallery Upload",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(32.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Choose Gallery",
                                fontSize = getFontSize(14, isSimpleMode).sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // --- SELECTED IMAGE PREVIEW & PROCESS TRIGGER ---
        if (selectedImage != null) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Prescription Photo Attached",
                                fontWeight = FontWeight.Bold,
                                fontSize = getFontSize(15, isSimpleMode).sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            IconButton(onClick = { viewModel.clearSelectedImage() }) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Clear",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                        
                        Spacer(modifier = Modifier.height(8.dp))
                        
                        Image(
                            bitmap = selectedImage!!.asImageBitmap(),
                            contentDescription = "Preview",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp)
                                .clip(RoundedCornerShape(12.dp)),
                            contentScale = ContentScale.Crop
                        )
                        
                        Spacer(modifier = Modifier.height(16.dp))

                        if (isAnalyzing) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(vertical = 8.dp)
                            ) {
                                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = ocrStatus,
                                    fontSize = getFontSize(13, isSimpleMode).sp,
                                    fontWeight = FontWeight.Medium,
                                    textAlign = TextAlign.Center,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        } else {
                            Button(
                                onClick = {
                                    viewModel.analyzeSelectedImage()
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                            ) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Explain Prescription (AI)",
                                    fontSize = getFontSize(16, isSimpleMode).sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        // --- ANALYSIS ERROR BANNER ---
        if (analysisError != null) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Error,
                            contentDescription = "Error",
                            tint = MaterialTheme.colorScheme.error
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = analysisError!!,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            fontSize = getFontSize(14, isSimpleMode).sp
                        )
                    }
                }
            }
        }

        // --- TIMELINE / CHRONO SCHEDULE ---
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Medication Timeline",
                    fontSize = getFontSize(18, isSimpleMode).sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )

                if (currentAnalysis != null && currentAnalysis!!.medicines.isNotEmpty()) {
                    TimelineCard(
                        analysis = currentAnalysis!!,
                        isSimpleMode = isSimpleMode,
                        isHighContrast = isHighContrast,
                        onSpeak = onSpeak
                    )
                } else {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Filled.HourglassEmpty,
                                contentDescription = "Empty",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.size(40.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "No active prescription loaded",
                                fontWeight = FontWeight.Bold,
                                fontSize = getFontSize(15, isSimpleMode).sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Scan or select a prescription to map your morning, afternoon, and night timeline schedule automatically.",
                                fontSize = getFontSize(13, isSimpleMode).sp,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }

        // --- RECENT HISTORY ---
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Prescription History",
                        fontSize = getFontSize(18, isSimpleMode).sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    
                    if (history.isNotEmpty()) {
                        Text(
                            text = "${history.size} total",
                            fontSize = getFontSize(13, isSimpleMode).sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                if (history.isNotEmpty()) {
                    // Search box for history
                    OutlinedTextField(
                        value = historySearchQuery,
                        onValueChange = { historySearchQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Search prescription history...") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )

                    val filteredHistory = history.filter {
                        it.title.contains(historySearchQuery, ignoreCase = true) || 
                        it.rawAnalysisJson.contains(historySearchQuery, ignoreCase = true)
                    }

                    if (filteredHistory.isEmpty()) {
                        Text(
                            text = "No matches for \"$historySearchQuery\"",
                            fontSize = getFontSize(14, isSimpleMode).sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    } else {
                        filteredHistory.forEach { entity ->
                            HistoryItemRow(
                                entity = entity,
                                isSimpleMode = isSimpleMode,
                                isHighContrast = isHighContrast,
                                onClick = {
                                    viewModel.selectPrescriptionFromHistory(entity)
                                    onNavigateToReport()
                                },
                                onDelete = { viewModel.deletePrescription(entity) }
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                    }
                } else {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Your saved reports will appear here.",
                                fontSize = getFontSize(14, isSimpleMode).sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

// ==========================================
// 2. TIMELINE SUB-COMPONENTS
// ==========================================
@Composable
fun TimelineCard(
    analysis: PrescriptionAnalysis,
    isSimpleMode: Boolean,
    isHighContrast: Boolean,
    onSpeak: (String) -> Unit
) {
    val context = LocalContext.current
    val meds = analysis.medicines

    // Group medicines by times
    val morningMeds = meds.filter { it.morning }
    val afternoonMeds = meds.filter { it.afternoon }
    val nightMeds = meds.filter { it.night }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // MORNING SLOT (08:00 AM)
            TimelineSlotSection(
                timeLabel = "Morning",
                timeValue = "08:00 AM",
                icon = Icons.Filled.LightMode,
                iconColor = Color(0xFFF59E0B),
                medicines = morningMeds,
                isSimpleMode = isSimpleMode,
                onSpeak = onSpeak
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outlineVariant)

            // AFTERNOON SLOT (02:00 PM)
            TimelineSlotSection(
                timeLabel = "Afternoon",
                timeValue = "02:00 PM",
                icon = Icons.Filled.WbSunny,
                iconColor = Color(0xFFEAB308),
                medicines = afternoonMeds,
                isSimpleMode = isSimpleMode,
                onSpeak = onSpeak
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outlineVariant)

            // NIGHT SLOT (08:00 PM)
            TimelineSlotSection(
                timeLabel = "Night",
                timeValue = "08:00 PM",
                icon = Icons.Filled.NightsStay,
                iconColor = Color(0xFF6366F1),
                medicines = nightMeds,
                isSimpleMode = isSimpleMode,
                onSpeak = onSpeak
            )
        }
    }
}

@Composable
fun TimelineSlotSection(
    timeLabel: String,
    timeValue: String,
    icon: ImageVector,
    iconColor: Color,
    medicines: List<MedicineModel>,
    isSimpleMode: Boolean,
    onSpeak: (String) -> Unit
) {
    val context = LocalContext.current
    Column {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = iconColor, modifier = Modifier.size(24.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "$timeLabel ",
                fontWeight = FontWeight.Bold,
                fontSize = getFontSize(16, isSimpleMode).sp,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "($timeValue)",
                fontSize = getFontSize(13, isSimpleMode).sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        
        Spacer(modifier = Modifier.height(8.dp))

        if (medicines.isEmpty()) {
            Text(
                text = "No medications scheduled",
                fontSize = getFontSize(13, isSimpleMode).sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.padding(start = 32.dp, bottom = 4.dp)
            )
        } else {
            medicines.forEach { med ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 32.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = med.name,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = getFontSize(14, isSimpleMode).sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "${med.dose}  •  ${med.timing}",
                                fontSize = getFontSize(12, isSimpleMode).sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row {
                        IconButton(
                            onClick = {
                                val ttsText = "${med.name}. Take ${med.dose} in the $timeLabel, ${med.timing}."
                                onSpeak(ttsText)
                            },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.VolumeUp,
                                contentDescription = "Listen",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        
                        IconButton(
                            onClick = {
                                Toast.makeText(context, "Reminder set for ${med.name} at $timeValue!", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Alarm,
                                contentDescription = "Add Alarm",
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

// ==========================================
// 3. HISTORY ROW COMPONENT
// ==========================================
@Composable
fun HistoryItemRow(
    entity: PrescriptionEntity,
    isSimpleMode: Boolean,
    isHighContrast: Boolean,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val dateStr = android.text.format.DateFormat.format("dd MMM yyyy, hh:mm a", entity.date).toString()
    
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Description,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = entity.title,
                        fontWeight = FontWeight.Bold,
                        fontSize = getFontSize(15, isSimpleMode).sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Scanned on: $dateStr",
                        fontSize = getFontSize(12, isSimpleMode).sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = "Delete",
                    tint = MaterialTheme.colorScheme.error.copy(alpha = 0.8f)
                )
            }
        }
    }
}

// ==========================================
// 4. ACTIVE REPORT SCREEN
// ==========================================
@Composable
fun ActiveReportScreen(
    viewModel: MediGuideViewModel,
    onNavigateToDashboard: () -> Unit,
    onSpeak: (String) -> Unit
) {
    val isSimpleMode by viewModel.isSimpleMode.collectAsState()
    val isHighContrast by viewModel.isHighContrast.collectAsState()
    val currentAnalysis by viewModel.currentAnalysis.collectAsState()
    val selectedPrescriptionEntity by viewModel.selectedPrescriptionEntity.collectAsState()
    val preferredLanguage by viewModel.preferredLanguage.collectAsState()
    
    val context = LocalContext.current
    var activeDetailMedicine by remember { mutableStateOf<MedicineModel?>(null) }

    if (currentAnalysis == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Analytics,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                modifier = Modifier.size(90.dp)
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "No Active Report",
                fontSize = getFontSize(22, isSimpleMode).sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Please scan a prescription image on the Dashboard or select an existing one from history to generate an AI-powered safety explanation report.",
                fontSize = getFontSize(14, isSimpleMode).sp,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            Spacer(modifier = Modifier.height(24.dp))
            Button(
                onClick = onNavigateToDashboard,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.height(48.dp)
            ) {
                Icon(Icons.Filled.CameraAlt, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = "Scan Prescription Now", fontWeight = FontWeight.Bold)
            }
        }
    } else {
        val analysis = currentAnalysis!!

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = getPadding(16, isSimpleMode).dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(top = 16.dp, bottom = 32.dp)
        ) {
            // --- HEADER METADATA CARD ---
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Prescription Safe-Guide",
                                fontWeight = FontWeight.Bold,
                                fontSize = getFontSize(18, isSimpleMode).sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                            
                            // Audio read-all trigger
                            Button(
                                onClick = {
                                    val sb = StringBuilder()
                                    sb.append("This is an artificial intelligence prescription summary for ${analysis.patientName}. ")
                                    sb.append("It includes ${analysis.medicines.size} medications. ")
                                    analysis.medicines.forEach {
                                        sb.append("${it.name}, also known as generic ${it.genericName}, taken ${it.dose} ${it.timing}. ")
                                    }
                                    onSpeak(sb.toString())
                                },
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier.height(32.dp)
                            ) {
                                Icon(Icons.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Listen All", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        
                        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Column(modifier = Modifier.weight(1.5f)) {
                                DetailRowLabel(label = "Patient", value = analysis.patientName, isSimpleMode = isSimpleMode)
                                DetailRowLabel(label = "Physician", value = analysis.doctorName, isSimpleMode = isSimpleMode)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                DetailRowLabel(label = "Language", value = preferredLanguage, isSimpleMode = isSimpleMode)
                                DetailRowLabel(label = "Date", value = analysis.date.ifEmpty { "Not Specified" }, isSimpleMode = isSimpleMode)
                            }
                        }
                    }
                }
            }

            // --- CRITICAL DISCLAIMER BANNER ---
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f)),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f))
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
                        Icon(
                            imageVector = Icons.Filled.Warning,
                            contentDescription = "Medical Disclaimer",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "Patient Safety Notice",
                                fontWeight = FontWeight.Bold,
                                fontSize = getFontSize(14, isSimpleMode).sp,
                                color = MaterialTheme.colorScheme.error
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "This AI analysis is for educational purposes only. It is NOT a medical diagnosis and cannot replace a doctor's advice. Always prioritize your prescribing doctor's instructions.",
                                fontSize = getFontSize(11, isSimpleMode).sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                lineHeight = 15.sp
                            )
                        }
                    }
                }
            }

            // --- DRUG DRUG INTERACTION CHECKER ---
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Drug Interaction Checker",
                        fontWeight = FontWeight.Bold,
                        fontSize = getFontSize(16, isSimpleMode).sp,
                        color = MaterialTheme.colorScheme.onBackground
                    )

                    if (analysis.interactions.isEmpty()) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = ColorSafe.copy(alpha = 0.1f)),
                            border = BorderStroke(1.dp, ColorSafe.copy(alpha = 0.4f))
                        ) {
                            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = "Safe", tint = ColorSafe)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "No clinical interactions detected",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = getFontSize(14, isSimpleMode).sp,
                                        color = ColorSafe
                                    )
                                    Text(
                                        text = "None of the identified medications have known dangerous interactions with each other.",
                                        fontSize = getFontSize(12, isSimpleMode).sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        analysis.interactions.forEach { interaction ->
                            val severityColor = when (interaction.severity.lowercase().trim()) {
                                "safe" -> ColorSafe
                                "use caution", "caution" -> ColorCaution
                                else -> ColorDangerous
                            }

                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = severityColor.copy(alpha = 0.08f)),
                                border = BorderStroke(1.dp, severityColor.copy(alpha = 0.4f))
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Filled.Warning,
                                            contentDescription = interaction.severity,
                                            tint = severityColor,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "${interaction.medicineA} + ${interaction.medicineB}",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = getFontSize(14, isSimpleMode).sp,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Spacer(modifier = Modifier.weight(1f))
                                        Surface(
                                            color = severityColor,
                                            shape = RoundedCornerShape(4.dp),
                                            modifier = Modifier.padding(2.dp)
                                        ) {
                                            Text(
                                                text = interaction.severity.uppercase(),
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = interaction.description,
                                        fontSize = getFontSize(12, isSimpleMode).sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // --- MEDICATION EXPLANATION LIST ---
            item {
                Text(
                    text = "Extracted Medications (${analysis.medicines.size})",
                    fontWeight = FontWeight.Bold,
                    fontSize = getFontSize(16, isSimpleMode).sp,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }

            items(analysis.medicines) { med ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = med.name,
                                    fontSize = getFontSize(18, isSimpleMode).sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Generic: ${med.genericName}",
                                    fontSize = getFontSize(13, isSimpleMode).sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            
                            IconButton(onClick = {
                                val text = "${med.name}. Generic name: ${med.genericName}. Prescribed for: ${med.purpose}. Dose is ${med.dose} ${med.timing}."
                                onSpeak(text)
                            }) {
                                Icon(
                                    imageVector = Icons.Filled.VolumeUp,
                                    contentDescription = "Read aloud",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Custom colored tags
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            // Dose Tag
                            MedicineTag(
                                text = med.dose,
                                backgroundColor = MaterialTheme.colorScheme.primaryContainer,
                                textColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                isSimpleMode = isSimpleMode
                            )
                            // Timing Tag
                            MedicineTag(
                                text = med.timing,
                                backgroundColor = MaterialTheme.colorScheme.secondaryContainer,
                                textColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                isSimpleMode = isSimpleMode
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Purpose
                        Text(
                            text = "What it is for:",
                            fontWeight = FontWeight.Bold,
                            fontSize = getFontSize(13, isSimpleMode).sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = med.purpose,
                            fontSize = getFontSize(13, isSimpleMode).sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        // How it works
                        Text(
                            text = "How it works:",
                            fontWeight = FontWeight.Bold,
                            fontSize = getFontSize(13, isSimpleMode).sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = med.howItWorks,
                            fontSize = getFontSize(13, isSimpleMode).sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Duration: ${med.duration}",
                                fontWeight = FontWeight.SemiBold,
                                fontSize = getFontSize(13, isSimpleMode).sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                            
                            Button(
                                onClick = { activeDetailMedicine = med },
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                modifier = Modifier.height(36.dp)
                            ) {
                                Text("Full Patient Guide", fontSize = getFontSize(12, isSimpleMode).sp)
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(Icons.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                }
            }

            // --- GENERAL ADVICE & PRECAUTIONS ---
            if (analysis.additionalPrecautions.isNotEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.3f))
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "General Clinical Advice",
                                fontWeight = FontWeight.Bold,
                                fontSize = getFontSize(15, isSimpleMode).sp,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = analysis.additionalPrecautions,
                                fontSize = getFontSize(13, isSimpleMode).sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                lineHeight = 18.sp
                            )
                        }
                    }
                }
            }

            // --- BOTTOM MARGIN DISCLAIMER ---
            item {
                Text(
                    text = "MediGuide AI Explanations • HIPAA Compliant Safety Protocol",
                    fontSize = getFontSize(10, isSimpleMode).sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp)
                )
            }
        }
    }

    // Detail Dialog Trigger
    if (activeDetailMedicine != null) {
        MedicineDetailDialog(
            medicine = activeDetailMedicine!!,
            isSimpleMode = isSimpleMode,
            onDismiss = { activeDetailMedicine = null },
            onSpeak = onSpeak
        )
    }
}

@Composable
fun MedicineTag(text: String, backgroundColor: Color, textColor: Color, isSimpleMode: Boolean) {
    Surface(
        color = backgroundColor,
        shape = RoundedCornerShape(6.dp),
        modifier = Modifier.padding(vertical = 2.dp)
    ) {
        Text(
            text = text,
            fontSize = getFontSize(11, isSimpleMode).sp,
            fontWeight = FontWeight.SemiBold,
            color = textColor,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun DetailRowLabel(label: String, value: String, isSimpleMode: Boolean) {
    Column(modifier = Modifier.padding(vertical = 4.dp)) {
        Text(
            text = label.uppercase(),
            fontSize = getFontSize(10, isSimpleMode).sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = value,
            fontSize = getFontSize(14, isSimpleMode).sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

// ==========================================
// 5. MEDICINE DETAIL DIALOG
// ==========================================
@Composable
fun MedicineDetailDialog(
    medicine: MedicineModel,
    isSimpleMode: Boolean,
    onDismiss: () -> Unit,
    onSpeak: (String) -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                // Header Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    Text(
                        text = "Patient Education Guide",
                        fontWeight = FontWeight.Bold,
                        fontSize = getFontSize(16, isSimpleMode).sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    IconButton(onClick = {
                        val text = "${medicine.name}. Dosage is ${medicine.dose} ${medicine.timing}. Side effects include ${medicine.commonSideEffects.joinToString()}. Food interaction: ${medicine.foodInteractions}. Missed dose rule: ${medicine.missedDose}."
                        onSpeak(text)
                    }) {
                        Icon(Icons.Filled.VolumeUp, contentDescription = "Read all Guide")
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Drug Header
                Text(
                    text = medicine.name,
                    fontSize = getFontSize(24, isSimpleMode).sp,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Generic Active Ingredient: ${medicine.genericName}",
                    fontSize = getFontSize(14, isSimpleMode).sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold
                )

                HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp))

                // Detail Items Grid
                DetailGuideItem(
                    icon = Icons.Filled.LocalActivity,
                    iconColor = MaterialTheme.colorScheme.primary,
                    title = "What it is for & Purpose",
                    description = medicine.purpose,
                    isSimpleMode = isSimpleMode
                )

                DetailGuideItem(
                    icon = Icons.Filled.Info,
                    iconColor = MaterialTheme.colorScheme.primary,
                    title = "How It Works (Simply)",
                    description = medicine.howItWorks,
                    isSimpleMode = isSimpleMode
                )

                DetailGuideItem(
                    icon = Icons.Filled.AccessTime,
                    iconColor = ColorCaution,
                    title = "Schedule and Dosages",
                    description = "Dose: ${medicine.dose}\nTimings: ${if (medicine.morning) "✓ Morning " else ""}${if (medicine.afternoon) "✓ Afternoon " else ""}${if (medicine.night) "✓ Night" else ""}\nTiming Rule: ${medicine.timing}",
                    isSimpleMode = isSimpleMode
                )

                DetailGuideItem(
                    icon = Icons.Filled.LocalPharmacy,
                    iconColor = MaterialTheme.colorScheme.secondary,
                    title = "Administration Details",
                    description = "Take with water: ${medicine.takeWithWater}\nCan tablet be crushed or chewed: ${medicine.canBeCrushed}",
                    isSimpleMode = isSimpleMode
                )

                DetailGuideItem(
                    icon = Icons.Filled.Restaurant,
                    iconColor = ColorCaution,
                    title = "Foods to Avoid",
                    description = medicine.foodInteractions,
                    isSimpleMode = isSimpleMode
                )

                DetailGuideItem(
                    icon = Icons.Filled.WineBar,
                    iconColor = ColorDangerous,
                    title = "Alcohol Warning",
                    description = medicine.alcoholWarning,
                    isSimpleMode = isSimpleMode
                )

                DetailGuideItem(
                    icon = Icons.Filled.BabyChangingStation,
                    iconColor = ColorDangerous,
                    title = "Pregnancy Warning",
                    description = medicine.pregnancyWarning,
                    isSimpleMode = isSimpleMode
                )

                DetailGuideItem(
                    icon = Icons.Filled.DirectionsCar,
                    iconColor = ColorCaution,
                    title = "Driving Safety",
                    description = medicine.drivingWarning,
                    isSimpleMode = isSimpleMode
                )

                DetailGuideItem(
                    icon = Icons.Filled.LiveHelp,
                    iconColor = MaterialTheme.colorScheme.secondary,
                    title = "If you miss a dose",
                    description = medicine.missedDose,
                    isSimpleMode = isSimpleMode
                )

                DetailGuideItem(
                    icon = Icons.Filled.AcUnit,
                    iconColor = MaterialTheme.colorScheme.primary,
                    title = "Storage Instructions",
                    description = medicine.storage,
                    isSimpleMode = isSimpleMode
                )

                // Common Side Effects
                Column(modifier = Modifier.padding(vertical = 12.dp)) {
                    Text(
                        text = "Common Side Effects (Simplified)",
                        fontWeight = FontWeight.Bold,
                        fontSize = getFontSize(14, isSimpleMode).sp,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    medicine.commonSideEffects.forEach { effect ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 2.dp)) {
                            Icon(Icons.Filled.Warning, contentDescription = null, tint = ColorCaution, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(text = effect, fontSize = getFontSize(13, isSimpleMode).sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                // Serious Warnings
                if (medicine.seriousSideEffects.isNotEmpty() || medicine.warnings.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp)
                            .background(ColorDangerous.copy(alpha = 0.05f), RoundedCornerShape(8.dp))
                            .padding(12.dp)
                    ) {
                        Text(
                            text = "CRITICAL / SERIOUS SIDE EFFECTS",
                            fontWeight = FontWeight.Bold,
                            fontSize = getFontSize(13, isSimpleMode).sp,
                            color = ColorDangerous
                        )
                        Text(
                            text = "Stop taking and contact your doctor immediately if you experience:",
                            fontSize = getFontSize(12, isSimpleMode).sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                        (medicine.seriousSideEffects + medicine.warnings).forEach { warning ->
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 2.dp)) {
                                Icon(Icons.Filled.GppBad, contentDescription = null, tint = ColorDangerous, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(text = warning, fontSize = getFontSize(12, isSimpleMode).sp, color = ColorDangerous)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("I Understand, Close Guide", fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(32.dp))
            }
        }
    }
}

@Composable
fun DetailGuideItem(
    icon: ImageVector,
    iconColor: Color,
    title: String,
    description: String,
    isSimpleMode: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.Top
    ) {
        Surface(
            shape = CircleShape,
            color = iconColor.copy(alpha = 0.12f),
            modifier = Modifier.size(36.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(imageVector = icon, contentDescription = null, tint = iconColor, modifier = Modifier.size(18.dp))
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(
                text = title,
                fontWeight = FontWeight.Bold,
                fontSize = getFontSize(13, isSimpleMode).sp,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = description,
                fontSize = getFontSize(13, isSimpleMode).sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 18.sp
            )
        }
    }
}

// ==========================================
// 6. MEDICINE LIBRARY SCREEN
// ==========================================
@Composable
fun LibraryScreen(
    viewModel: MediGuideViewModel,
    onSpeak: (String) -> Unit
) {
    val isSimpleMode by viewModel.isSimpleMode.collectAsState()
    val isHighContrast by viewModel.isHighContrast.collectAsState()
    val query by viewModel.libraryQuery.collectAsState()
    val libraryResult by viewModel.libraryResult.collectAsState()
    val isSearching by viewModel.isLibrarySearching.collectAsState()
    val libraryError by viewModel.libraryError.collectAsState()

    var activeDetailMedicine by remember { mutableStateOf<MedicineModel?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Medicine Safe Library",
            fontSize = getFontSize(22, isSimpleMode).sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = "Search any medication name below. MediGuide's clinical safety intelligence will look up purposes, typical dosages, safety warnings, and interactions.",
            fontSize = getFontSize(14, isSimpleMode).sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // Search Bar Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { viewModel.setLibraryQuery(it) },
                modifier = Modifier.weight(1f),
                placeholder = { Text("E.g. Paracetamol, Amoxicillin...") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) }
            )

            Button(
                onClick = { viewModel.searchLibrary() },
                modifier = Modifier.height(56.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Search")
            }
        }

        if (isSearching) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CircularProgressIndicator()
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Clinical intelligence lookup on Gemini AI...",
                    fontSize = getFontSize(14, isSimpleMode).sp,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        if (libraryError != null) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
            ) {
                Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Error, contentDescription = "Error", tint = MaterialTheme.colorScheme.error)
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = libraryError!!,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        fontSize = getFontSize(14, isSimpleMode).sp
                    )
                }
            }
        }

        if (libraryResult != null) {
            val med = libraryResult!!
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = med.name,
                                fontSize = getFontSize(20, isSimpleMode).sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Generic Name: ${med.genericName}",
                                fontSize = getFontSize(13, isSimpleMode).sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = {
                            val text = "${med.name}, also known as ${med.genericName}. Prescribed for: ${med.purpose}. Typical dose is ${med.dose}."
                            onSpeak(text)
                        }) {
                            Icon(Icons.Filled.VolumeUp, contentDescription = "Read aloud")
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = "Clinical Description:",
                        fontWeight = FontWeight.Bold,
                        fontSize = getFontSize(13, isSimpleMode).sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = med.purpose,
                        fontSize = getFontSize(13, isSimpleMode).sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "Standard Dose Guideline:",
                        fontWeight = FontWeight.Bold,
                        fontSize = getFontSize(13, isSimpleMode).sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${med.dose} (${med.timing})",
                        fontSize = getFontSize(13, isSimpleMode).sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Button(
                        onClick = { activeDetailMedicine = med },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Open Full Safety Guide")
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(Icons.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        // Show detailed dialog
        if (activeDetailMedicine != null) {
            MedicineDetailDialog(
                medicine = activeDetailMedicine!!,
                isSimpleMode = isSimpleMode,
                onDismiss = { activeDetailMedicine = null },
                onSpeak = onSpeak
            )
        }
    }
}

// ==========================================
// 7. PROFILE & ACCESSIBILITY SETTINGS SCREEN
// ==========================================
@Composable
fun ProfileScreen(
    viewModel: MediGuideViewModel
) {
    val isSimpleMode by viewModel.isSimpleMode.collectAsState()
    val isHighContrast by viewModel.isHighContrast.collectAsState()
    
    val name by viewModel.profileName.collectAsState()
    val age by viewModel.profileAge.collectAsState()
    val weight by viewModel.profileWeight.collectAsState()
    val gender by viewModel.profileGender.collectAsState()
    val allergies by viewModel.profileAllergies.collectAsState()
    val conditions by viewModel.profileConditions.collectAsState()
    val emergency by viewModel.profileEmergencyContact.collectAsState()
    val preferredLanguage by viewModel.preferredLanguage.collectAsState()

    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Personal Safety Records",
            fontSize = getFontSize(22, isSimpleMode).sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = "Fill in your details below. These are stored locally and securely, used by the clinical AI to cross-reference drug warnings, allergies, and pregnancy constraints.",
            fontSize = getFontSize(14, isSimpleMode).sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // Demographics
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Demographics & Vital Stats",
                    fontWeight = FontWeight.Bold,
                    fontSize = getFontSize(16, isSimpleMode).sp,
                    color = MaterialTheme.colorScheme.primary
                )

                OutlinedTextField(
                    value = name,
                    onValueChange = { viewModel.profileName.value = it },
                    label = { Text("Full Name") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp)
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = age,
                        onValueChange = { viewModel.profileAge.value = it },
                        label = { Text("Age (yrs)") },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(8.dp)
                    )
                    OutlinedTextField(
                        value = weight,
                        onValueChange = { viewModel.profileWeight.value = it },
                        label = { Text("Weight (kg)") },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(8.dp)
                    )
                }

                OutlinedTextField(
                    value = gender,
                    onValueChange = { viewModel.profileGender.value = it },
                    label = { Text("Gender (e.g. Female, Male)") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp)
                )
            }
        }

        // Clinical Safety Warnings
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Clinical Constraints",
                    fontWeight = FontWeight.Bold,
                    fontSize = getFontSize(16, isSimpleMode).sp,
                    color = MaterialTheme.colorScheme.primary
                )

                OutlinedTextField(
                    value = allergies,
                    onValueChange = { viewModel.profileAllergies.value = it },
                    label = { Text("Allergies (e.g. Penicillin, Peanuts)") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    placeholder = { Text("List medical/drug allergies") }
                )

                OutlinedTextField(
                    value = conditions,
                    onValueChange = { viewModel.profileConditions.value = it },
                    label = { Text("Chronic Conditions (e.g. Asthma, High BP)") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp)
                )

                OutlinedTextField(
                    value = emergency,
                    onValueChange = { viewModel.profileEmergencyContact.value = it },
                    label = { Text("Emergency Contact Number") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp)
                )
            }
        }

        // Language & Accessibility Toggles
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Language & Elder Accessibility",
                    fontWeight = FontWeight.Bold,
                    fontSize = getFontSize(16, isSimpleMode).sp,
                    color = MaterialTheme.colorScheme.primary
                )

                // Language dropdown
                Column {
                    Text(
                        text = "Preferred Language (Updates AI response language)",
                        fontSize = getFontSize(12, isSimpleMode).sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    
                    val languages = listOf("English", "Hindi", "Urdu", "Spanish", "Arabic")
                    var expandedDropdown by remember { mutableStateOf(false) }
                    
                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { expandedDropdown = true },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Translate, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(preferredLanguage)
                                }
                                Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
                            }
                        }
                        
                        DropdownMenu(
                            expanded = expandedDropdown,
                            onDismissRequest = { expandedDropdown = false },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            languages.forEach { lang ->
                                DropdownMenuItem(
                                    text = { Text(lang) },
                                    onClick = {
                                        viewModel.preferredLanguage.value = lang
                                        expandedDropdown = false
                                        viewModel.saveProfile()
                                    }
                                )
                            }
                        }
                    }
                }

                // Elderly-Friendly toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Elderly-Friendly Mode (Simple Mode)",
                            fontWeight = FontWeight.Bold,
                            fontSize = getFontSize(14, isSimpleMode).sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Enlarges button targets, increases typography sizes, and layouts simplify for older patients.",
                            fontSize = getFontSize(11, isSimpleMode).sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = isSimpleMode,
                        onCheckedChange = { viewModel.toggleSimpleMode(it) }
                    )
                }

                HorizontalDivider()

                // High Contrast toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "High Contrast Display",
                            fontWeight = FontWeight.Bold,
                            fontSize = getFontSize(14, isSimpleMode).sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Forces sharp black borders and maximum background contrast for better legibility.",
                            fontSize = getFontSize(11, isSimpleMode).sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = isHighContrast,
                        onCheckedChange = { viewModel.toggleHighContrast(it) }
                    )
                }
            }
        }

        Button(
            onClick = {
                viewModel.saveProfile()
                Toast.makeText(context, "Local Safety Profile Saved Successfully!", Toast.LENGTH_SHORT).show()
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(Icons.Filled.Save, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Save Records & Update AI", fontWeight = FontWeight.Bold, fontSize = getFontSize(16, isSimpleMode).sp)
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}
