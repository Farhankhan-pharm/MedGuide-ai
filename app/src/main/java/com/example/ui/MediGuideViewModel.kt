package com.example.ui

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import org.json.JSONObject
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.AnalysisParser
import com.example.data.AppDatabase
import com.example.data.GeminiService
import com.example.data.MedicineModel
import com.example.data.PrescriptionAnalysis
import com.example.data.PrescriptionEntity
import com.example.data.PrescriptionRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MediGuideViewModel(
    application: Application,
    private val repository: PrescriptionRepository
) : AndroidViewModel(application) {

    private val TAG = "MediGuideViewModel"
    private val sharedPrefs = application.getSharedPreferences("mediguide_prefs", Context.MODE_PRIVATE)

    // --- DB History Stream ---
    val prescriptionHistory: StateFlow<List<PrescriptionEntity>> = repository.allPrescriptions
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // --- UI State: Upload & Analysis ---
    private val _selectedImage = MutableStateFlow<Bitmap?>(null)
    val selectedImage: StateFlow<Bitmap?> = _selectedImage.asStateFlow()

    private val _isAnalyzing = MutableStateFlow(false)
    val isAnalyzing: StateFlow<Boolean> = _isAnalyzing.asStateFlow()

    private val _ocrStatus = MutableStateFlow("")
    val ocrStatus: StateFlow<String> = _ocrStatus.asStateFlow()

    private val _analysisError = MutableStateFlow<String?>(null)
    val analysisError: StateFlow<String?> = _analysisError.asStateFlow()

    private val _currentAnalysis = MutableStateFlow<PrescriptionAnalysis?>(null)
    val currentAnalysis: StateFlow<PrescriptionAnalysis?> = _currentAnalysis.asStateFlow()

    private val _selectedPrescriptionEntity = MutableStateFlow<PrescriptionEntity?>(null)
    val selectedPrescriptionEntity: StateFlow<PrescriptionEntity?> = _selectedPrescriptionEntity.asStateFlow()

    // --- UI State: Medicine Library ---
    private val _libraryQuery = MutableStateFlow("")
    val libraryQuery: StateFlow<String> = _libraryQuery.asStateFlow()

    private val _libraryResult = MutableStateFlow<MedicineModel?>(null)
    val libraryResult: StateFlow<MedicineModel?> = _libraryResult.asStateFlow()

    private val _isLibrarySearching = MutableStateFlow(false)
    val isLibrarySearching: StateFlow<Boolean> = _isLibrarySearching.asStateFlow()

    private val _libraryError = MutableStateFlow<String?>(null)
    val libraryError: StateFlow<String?> = _libraryError.asStateFlow()

    // --- Accessibility & UI Preferences ---
    private val _isSimpleMode = MutableStateFlow(sharedPrefs.getBoolean("pref_simple_mode", false))
    val isSimpleMode: StateFlow<Boolean> = _isSimpleMode.asStateFlow()

    private val _isHighContrast = MutableStateFlow(sharedPrefs.getBoolean("pref_high_contrast", false))
    val isHighContrast: StateFlow<Boolean> = _isHighContrast.asStateFlow()

    // --- Profile State ---
    val profileName = MutableStateFlow(sharedPrefs.getString("profile_name", "") ?: "")
    val profileAge = MutableStateFlow(sharedPrefs.getString("profile_age", "") ?: "")
    val profileWeight = MutableStateFlow(sharedPrefs.getString("profile_weight", "") ?: "")
    val profileGender = MutableStateFlow(sharedPrefs.getString("profile_gender", "") ?: "")
    val profileAllergies = MutableStateFlow(sharedPrefs.getString("profile_allergies", "") ?: "")
    val profileConditions = MutableStateFlow(sharedPrefs.getString("profile_conditions", "") ?: "")
    val profileEmergencyContact = MutableStateFlow(sharedPrefs.getString("profile_emergency", "") ?: "")
    val preferredLanguage = MutableStateFlow(sharedPrefs.getString("profile_language", "English") ?: "English")

    // --- Active Medicine Detail Modal ---
    private val _selectedMedicineDetail = MutableStateFlow<MedicineModel?>(null)
    val selectedMedicineDetail: StateFlow<MedicineModel?> = _selectedMedicineDetail.asStateFlow()

    init {
        // Log setup
        Log.d(TAG, "ViewModel initialized")
    }

    // --- Image Handling ---
    fun selectImage(bitmap: Bitmap?) {
        _selectedImage.value = bitmap
        // Reset current analysis when selecting a new image to prevent confusing state
        _currentAnalysis.value = null
        _selectedPrescriptionEntity.value = null
        _analysisError.value = null
    }

    fun clearSelectedImage() {
        _selectedImage.value = null
        _currentAnalysis.value = null
        _selectedPrescriptionEntity.value = null
        _analysisError.value = null
    }

    // --- Analysis Operations ---
    fun analyzeSelectedImage() {
        val bitmap = _selectedImage.value ?: return
        
        viewModelScope.launch {
            _isAnalyzing.value = true
            _analysisError.value = null
            _ocrStatus.value = "Reading Prescription (OCR)..."
            
            try {
                // Convert bitmap to Base64
                val base64Image = GeminiService.bitmapToBase64(bitmap)
                
                _ocrStatus.value = "Analyzing Prescription & Verifying HIPAA Safety Guidelines..."
                
                // Call Gemini
                val rawResponse = GeminiService.analyzePrescription(
                    imageBytesBase64 = base64Image,
                    language = preferredLanguage.value
                )

                _ocrStatus.value = "Structuring Clinical Explanations..."
                
                // Parse the response
                val parsedAnalysis = AnalysisParser.parseJson(rawResponse)
                
                _currentAnalysis.value = parsedAnalysis

                // Save to Database History
                if (parsedAnalysis.medicines.isNotEmpty()) {
                    val entity = PrescriptionEntity(
                        title = "Prescription - ${parsedAnalysis.medicines.firstOrNull()?.name ?: "Analysis"} (${preferredLanguage.value})",
                        rawAnalysisJson = rawResponse,
                        language = preferredLanguage.value
                    )
                    val insertedId = repository.insert(entity)
                    _selectedPrescriptionEntity.value = entity.copy(id = insertedId.toInt())
                } else if (rawResponse.contains("error")) {
                    // It had an error message inside JSON
                    val jsonObj = JSONObject(rawResponse)
                    _analysisError.value = jsonObj.optString("error", "Failed to analyze prescription. Please check image quality.")
                } else {
                    _analysisError.value = "No medicines could be identified in this image. Please try a clearer, well-lit photo."
                }

            } catch (e: Exception) {
                Log.e(TAG, "Analysis error", e)
                _analysisError.value = "Could not connect to Gemini AI: ${e.localizedMessage}. Please try again."
            } finally {
                _isAnalyzing.value = false
                _ocrStatus.value = ""
            }
        }
    }

    fun analyzeRawText(textInput: String) {
        if (textInput.trim().isEmpty()) return
        viewModelScope.launch {
            _isAnalyzing.value = true
            _analysisError.value = null
            _ocrStatus.value = "Analyzing Medical Text..."
            
            try {
                val rawResponse = GeminiService.analyzePrescription(
                    imageBytesBase64 = null, // No image, just text input
                    language = preferredLanguage.value
                )
                
                val parsedAnalysis = AnalysisParser.parseJson(rawResponse)
                _currentAnalysis.value = parsedAnalysis

                // Save to Database History
                if (parsedAnalysis.medicines.isNotEmpty()) {
                    val entity = PrescriptionEntity(
                        title = "Details - ${parsedAnalysis.medicines.firstOrNull()?.name ?: "Manual"} (${preferredLanguage.value})",
                        rawAnalysisJson = rawResponse,
                        language = preferredLanguage.value
                    )
                    val insertedId = repository.insert(entity)
                    _selectedPrescriptionEntity.value = entity.copy(id = insertedId.toInt())
                } else {
                    _analysisError.value = "Could not parse details. Try typing specific medicine names or copy-pasting prescription text."
                }
            } catch (e: Exception) {
                _analysisError.value = "Network error: ${e.message}"
            } finally {
                _isAnalyzing.value = false
                _ocrStatus.value = ""
            }
        }
    }

    // --- History Operations ---
    fun selectPrescriptionFromHistory(entity: PrescriptionEntity) {
        _selectedPrescriptionEntity.value = entity
        _currentAnalysis.value = AnalysisParser.parseJson(entity.rawAnalysisJson)
        _analysisError.value = null
        _selectedImage.value = null // Hide new image preview to focus on historical record
    }

    fun deletePrescription(entity: PrescriptionEntity) {
        viewModelScope.launch {
            repository.delete(entity)
            if (_selectedPrescriptionEntity.value?.id == entity.id) {
                _selectedPrescriptionEntity.value = null
                _currentAnalysis.value = null
            }
        }
    }

    // --- Library Operations ---
    fun setLibraryQuery(query: String) {
        _libraryQuery.value = query
        if (query.isEmpty()) {
            _libraryResult.value = null
            _libraryError.value = null
        }
    }

    fun searchLibrary() {
        val query = _libraryQuery.value.trim()
        if (query.isEmpty()) return

        viewModelScope.launch {
            _isLibrarySearching.value = true
            _libraryError.value = null
            _libraryResult.value = null

            try {
                val responseStr = GeminiService.queryMedicineDetails(query, preferredLanguage.value)
                if (responseStr.contains("error")) {
                    val errorObj = JSONObject(responseStr)
                    _libraryError.value = errorObj.optString("error", "Error searching library.")
                } else {
                    val parsed = AnalysisParser.parseJson(responseStr)
                    if (parsed.medicines.isNotEmpty()) {
                        _libraryResult.value = parsed.medicines.first()
                    } else {
                        // Sometimes Gemini responds with medicine fields directly at top level:
                        val jsonObj = JSONObject(responseStr)
                        if (jsonObj.has("name")) {
                            // Parse standard single model
                            val sideEffects = mutableListOf<String>()
                            val commonArr = jsonObj.optJSONArray("commonSideEffects")
                            if (commonArr != null) {
                                for (i in 0 until commonArr.length()) sideEffects.add(commonArr.optString(i))
                            }
                            _libraryResult.value = MedicineModel(
                                name = jsonObj.optString("name", query),
                                genericName = jsonObj.optString("genericName", ""),
                                purpose = jsonObj.optString("purpose", ""),
                                howItWorks = jsonObj.optString("howItWorks", ""),
                                dose = jsonObj.optString("dose", ""),
                                duration = jsonObj.optString("duration", ""),
                                timing = jsonObj.optString("timing", ""),
                                morning = jsonObj.optBoolean("morning", true),
                                afternoon = jsonObj.optBoolean("afternoon", false),
                                night = jsonObj.optBoolean("night", true),
                                commonSideEffects = sideEffects,
                                seriousSideEffects = emptyList(),
                                foodInteractions = jsonObj.optString("foodInteractions", ""),
                                alcoholWarning = jsonObj.optString("alcoholWarning", ""),
                                pregnancyWarning = jsonObj.optString("pregnancyWarning", ""),
                                missedDose = jsonObj.optString("missedDose", ""),
                                storage = jsonObj.optString("storage", "")
                            )
                        } else {
                            _libraryError.value = "No direct medicine details found for \"$query\". Please double-check spelling."
                        }
                    }
                }
            } catch (e: Exception) {
                _libraryError.value = "Failed to search: ${e.message}"
            } finally {
                _isLibrarySearching.value = false
            }
        }
    }

    // --- Profile & Preferences Operations ---
    fun saveProfile() {
        sharedPrefs.edit().apply {
            putString("profile_name", profileName.value)
            putString("profile_age", profileAge.value)
            putString("profile_weight", profileWeight.value)
            putString("profile_gender", profileGender.value)
            putString("profile_allergies", profileAllergies.value)
            putString("profile_conditions", profileConditions.value)
            putString("profile_emergency", profileEmergencyContact.value)
            putString("profile_language", preferredLanguage.value)
            apply()
        }
    }

    fun toggleSimpleMode(enabled: Boolean) {
        _isSimpleMode.value = enabled
        sharedPrefs.edit().putBoolean("pref_simple_mode", enabled).apply()
    }

    fun toggleHighContrast(enabled: Boolean) {
        _isHighContrast.value = enabled
        sharedPrefs.edit().putBoolean("pref_high_contrast", enabled).apply()
    }

    // --- Detail Modal Operations ---
    fun showMedicineDetail(medicine: MedicineModel?) {
        _selectedMedicineDetail.value = medicine
    }
}

class ViewModelFactory(
    private val application: Application,
    private val repository: PrescriptionRepository
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(MediGuideViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return MediGuideViewModel(application, repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
