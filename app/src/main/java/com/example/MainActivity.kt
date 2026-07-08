package com.example

import android.app.Application
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocalPharmacy
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LocalPharmacy
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.example.data.AppDatabase
import com.example.data.PrescriptionRepository
import com.example.ui.*
import com.example.ui.theme.MyApplicationTheme
import java.util.Locale

class MainActivity : ComponentActivity(), TextToSpeech.OnInitListener {

    private val TAG = "MainActivity"
    private var tts: TextToSpeech? = null
    private var isTtsReady = false

    // Initialize Database and Repositories
    private val database by lazy { AppDatabase.getDatabase(this) }
    private val repository by lazy { PrescriptionRepository(database.prescriptionDao()) }

    // ViewModel injection via custom factory
    private val viewModel: MediGuideViewModel by viewModels {
        ViewModelFactory(application, repository)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Initialize Text-To-Speech
        tts = TextToSpeech(this, this)

        setContent {
            val isHighContrast by viewModel.isHighContrast.collectAsState()
            val preferredLanguage by viewModel.preferredLanguage.collectAsState()

            // Dynamic bottom nav tab index state
            var selectedTab by remember { mutableIntStateOf(0) }

            // Apply selected language to TTS engine
            LaunchedEffect(preferredLanguage) {
                if (isTtsReady) {
                    configureTtsLanguage(preferredLanguage)
                }
            }

            MyApplicationTheme {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    bottomBar = {
                        NavigationBar(
                            containerColor = if (isHighContrast) Color.Black else MaterialTheme.colorScheme.surface,
                            tonalElevation = NavigationBarDefaults.Elevation
                        ) {
                            // Tab 1: Dashboard
                            NavigationBarItem(
                                selected = selectedTab == 0,
                                onClick = { selectedTab = 0 },
                                label = { Text("Dashboard", style = MaterialTheme.typography.labelSmall) },
                                icon = {
                                    Icon(
                                        imageVector = if (selectedTab == 0) Icons.Filled.Dashboard else Icons.Outlined.Dashboard,
                                        contentDescription = "Dashboard"
                                    )
                                }
                            )

                            // Tab 2: Safe Report
                            NavigationBarItem(
                                selected = selectedTab == 1,
                                onClick = { selectedTab = 1 },
                                label = { Text("Active Report", style = MaterialTheme.typography.labelSmall) },
                                icon = {
                                    Icon(
                                        imageVector = if (selectedTab == 1) Icons.Filled.Analytics else Icons.Outlined.Analytics,
                                        contentDescription = "Active Report"
                                    )
                                }
                            )

                            // Tab 3: Safe Library
                            NavigationBarItem(
                                selected = selectedTab == 2,
                                onClick = { selectedTab = 2 },
                                label = { Text("Library", style = MaterialTheme.typography.labelSmall) },
                                icon = {
                                    Icon(
                                        imageVector = if (selectedTab == 2) Icons.Filled.LocalPharmacy else Icons.Outlined.LocalPharmacy,
                                        contentDescription = "Medicine Library"
                                    )
                                }
                            )

                            // Tab 4: Safety Profile
                            NavigationBarItem(
                                selected = selectedTab == 3,
                                onClick = { selectedTab = 3 },
                                label = { Text("Profile", style = MaterialTheme.typography.labelSmall) },
                                icon = {
                                    Icon(
                                        imageVector = if (selectedTab == 3) Icons.Filled.Person else Icons.Outlined.Person,
                                        contentDescription = "Safety Profile"
                                    )
                                }
                            )
                        }
                    }
                ) { innerPadding ->
                    Box(modifier = Modifier.padding(innerPadding)) {
                        when (selectedTab) {
                            0 -> DashboardScreen(
                                viewModel = viewModel,
                                onNavigateToReport = { selectedTab = 1 },
                                onSpeak = { text -> speak(text) }
                            )
                            1 -> ActiveReportScreen(
                                viewModel = viewModel,
                                onNavigateToDashboard = { selectedTab = 0 },
                                onSpeak = { text -> speak(text) }
                            )
                            2 -> LibraryScreen(
                                viewModel = viewModel,
                                onSpeak = { text -> speak(text) }
                            )
                            3 -> ProfileScreen(viewModel = viewModel)
                        }
                    }
                }
            }
        }
    }

    // --- TTS Lifecycle & Management ---
    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            isTtsReady = true
            // Default to Preferred Language in Profile SharedPreferences
            val savedLanguage = getSharedPreferences("mediguide_prefs", MODE_PRIVATE)
                .getString("profile_language", "English") ?: "English"
            configureTtsLanguage(savedLanguage)
            Log.d(TAG, "TTS Engine Initialized successfully")
        } else {
            isTtsReady = false
            Log.e(TAG, "Failed to initialize TTS engine")
        }
    }

    private fun configureTtsLanguage(language: String) {
        val locale = when (language.lowercase().trim()) {
            "spanish" -> Locale("es", "ES")
            "hindi" -> Locale("hi", "IN")
            "urdu" -> Locale("ur", "PK")
            "arabic" -> Locale("ar")
            else -> Locale.US
        }
        
        val result = tts?.setLanguage(locale)
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            Log.e(TAG, "Language $language is not supported on this device. Falling back to English.")
            tts?.language = Locale.US
        }
    }

    private fun speak(text: String) {
        if (isTtsReady && tts != null) {
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "MediGuideTTS")
        } else {
            Toast.makeText(this, "Voice Assistant is preparing. Please try again in a moment.", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onPause() {
        super.onPause()
        // Stop speech when app is paused
        if (tts?.isSpeaking == true) {
            tts?.stop()
        }
    }

    override fun onDestroy() {
        // Shutdown TTS cleanly to prevent memory leaks
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}
