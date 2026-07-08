package com.example.data

import android.graphics.Bitmap
import android.util.Base64
import android.util.Log
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit

object GeminiService {
    private const val TAG = "GeminiService"
    private const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash:generateContent"

    private val client = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    /**
     * Converts a Bitmap to a Base64-encoded string for Gemini's inlineData.
     */
    fun bitmapToBase64(bitmap: Bitmap): String {
        val outputStream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 80, outputStream)
        return Base64.encodeToString(outputStream.toByteArray(), Base64.NO_WRAP)
    }

    /**
     * Sends an OCR analysis request to Gemini with an optional prescription image.
     */
    suspend fun analyzePrescription(
        imageBytesBase64: String?,
        language: String = "English"
    ): String = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            Log.e(TAG, "Gemini API Key is missing or default!")
            return@withContext "{\"error\": \"Gemini API key is not configured. Please add your GEMINI_API_KEY in the Secrets Panel in AI Studio.\"}"
        }

        val promptText = """
            You are an expert clinical pharmacist.
            Analyze this prescription image (if provided) or text. Extract all medicines and prescription details.
            Explain everything in very simple English suitable for a 12-year-old, or translated entirely to $language if requested.
            
            You must return a raw JSON object strictly conforming to the following structure. Do not wrap it in ```json blocks or include any extra text outside the JSON:
            {
              "doctorName": "Doctor's Name",
              "patientName": "Patient's Name",
              "date": "Prescription Date",
              "medicines": [
                {
                  "name": "Medicine Name",
                  "genericName": "Generic / Chemical Name",
                  "purpose": "What this medicine is for in simple words",
                  "howItWorks": "How it works in simple words",
                  "dose": "Dosage (e.g. 500mg, 1 tablet)",
                  "duration": "Duration (e.g. 5 days)",
                  "timing": "Before food or After food",
                  "morning": true,
                  "afternoon": false,
                  "night": true,
                  "morningTime": "08:00 AM",
                  "afternoonTime": "02:00 PM",
                  "nightTime": "08:00 PM",
                  "morningDose": "1 Tablet",
                  "afternoonDose": "None",
                  "nightDose": "1 Tablet",
                  "takeWithWater": "Yes",
                  "canBeCrushed": "Yes/No/Avoid",
                  "commonSideEffects": ["Side effect 1 explained simply", "Side effect 2 explained simply"],
                  "seriousSideEffects": ["Serious warning 1", "Serious warning 2"],
                  "foodInteractions": "Foods to avoid with this medicine",
                  "alcoholWarning": "Alcohol interaction warning",
                  "pregnancyWarning": "Pregnancy use warning",
                  "drivingWarning": "Driving warning",
                  "missedDose": "Missed dose instructions in simple English",
                  "storage": "Storage instructions",
                  "warnings": ["Precautions and general warnings"]
                }
              ],
              "interactions": [
                {
                  "medicineA": "Medicine Name A",
                  "medicineB": "Medicine Name B",
                  "severity": "Safe OR Use Caution OR Potentially Dangerous",
                  "description": "Explanation of interaction"
                }
              ],
              "additionalPrecautions": "Any general advice, warnings, or precautions."
            }

            Rule 1: The language of the response values must be: $language.
            Rule 2: Never diagnose diseases.
            Rule 3: Never recommend changing dosage.
            Rule 4: Always advise following the prescribing doctor's instructions.
            Rule 5: For interaction severity, strictly use only "Safe", "Use Caution", or "Potentially Dangerous".
            Rule 6: Translate medical jargon into plain explanation. For example: "Dizziness" means "You may feel light-headed. Avoid driving until you know how this medicine affects you."
        """.trimIndent()

        try {
            // Build contents payload
            val partsArray = JSONArray()
            partsArray.put(JSONObject().put("text", promptText))

            if (!imageBytesBase64.isNullOrEmpty()) {
                val inlineDataObj = JSONObject()
                    .put("mimeType", "image/jpeg")
                    .put("data", imageBytesBase64)
                partsArray.put(JSONObject().put("inlineData", inlineDataObj))
            }

            val contentsArray = JSONArray().put(
                JSONObject().put("parts", partsArray)
            )

            // Configuration for JSON response
            val responseFormatObj = JSONObject()
                .put("type", "OBJECT") // We can also just set text/response_mime_type to application/json
            val responseFormatTextObj = JSONObject()
                .put("mimeType", "application/json")

            val generationConfig = JSONObject()
                .put("responseFormat", responseFormatObj)
                .put("responseMimeType", "application/json")
                .put("temperature", 0.2) // Low temperature for high adherence to structure

            val requestBodyJson = JSONObject()
                .put("contents", contentsArray)
                .put("generationConfig", generationConfig)

            val mediaType = "application/json; charset=utf-8".toMediaType()
            val requestBody = requestBodyJson.toString().toRequestBody(mediaType)

            val request = Request.Builder()
                .url("$BASE_URL?key=$apiKey")
                .post(requestBody)
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val errorBody = response.body?.string() ?: ""
                    Log.e(TAG, "Request failed: code=${response.code}, body=$errorBody")
                    return@withContext "{\"error\": \"Gemini API Error: Code ${response.code}. Please ensure your API key is correct and try again.\"}"
                }

                val responseBodyStr = response.body?.string() ?: ""
                Log.d(TAG, "Response: $responseBodyStr")

                // Extract text from Gemini's response payload
                val responseJson = JSONObject(responseBodyStr)
                val candidates = responseJson.optJSONArray("candidates")
                if (candidates != null && candidates.length() > 0) {
                    val contentObj = candidates.getJSONObject(0).optJSONObject("content")
                    val parts = contentObj?.optJSONArray("parts")
                    if (parts != null && parts.length() > 0) {
                        return@withContext parts.getJSONObject(0).optString("text", "")
                    }
                }
                return@withContext "{\"error\": \"Empty response from Gemini AI. Please try again.\"}"
            }
        } catch (e: Exception) {
            Log.e(TAG, "Exception during prescription analysis: ${e.message}", e)
            return@withContext "{\"error\": \"Network error: ${e.message}. Please check your connection and try again.\"}"
        }
    }

    /**
     * Queries details of a single medicine for the Medicine Library.
     */
    suspend fun queryMedicineDetails(medicineName: String, language: String = "English"): String = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            return@withContext "{\"error\": \"Gemini API key is not configured. Please configure it in the Secrets Panel.\"}"
        }

        val promptText = """
            You are an expert clinical pharmacist.
            Provide detailed, patient-friendly information for the medicine: "$medicineName".
            Explain everything simply as if talking to a 12-year-old, translated to $language if requested.
            
            You must return a raw JSON object strictly conforming to the following structure. Do not wrap it in ```json blocks or include any extra text:
            {
              "name": "$medicineName",
              "genericName": "Generic/Chemical Name",
              "purpose": "What this medicine is for in simple terms",
              "howItWorks": "How it works in simple terms",
              "dose": "Standard adult dose",
              "duration": "Typical duration",
              "timing": "Before food or After food",
              "morning": true,
              "afternoon": false,
              "night": true,
              "takeWithWater": "Yes",
              "canBeCrushed": "Yes/No/Avoid",
              "commonSideEffects": ["Side effect 1 explained simply", "Side effect 2 explained simply"],
              "seriousSideEffects": ["Serious warning 1", "Serious warning 2"],
              "foodInteractions": "Foods or drinks to avoid",
              "alcoholWarning": "Alcohol warnings",
              "pregnancyWarning": "Pregnancy warnings",
              "drivingWarning": "Driving safety warnings",
              "missedDose": "What to do if a dose is missed",
              "storage": "How to store this medicine safely",
              "warnings": ["Important precautions"]
            }
            
            Rule: Respond strictly in $language. Translate medical jargon into plain explanation.
        """.trimIndent()

        try {
            val partsArray = JSONArray().put(JSONObject().put("text", promptText))
            val contentsArray = JSONArray().put(JSONObject().put("parts", partsArray))
            
            val generationConfig = JSONObject()
                .put("responseMimeType", "application/json")
                .put("temperature", 0.1)

            val requestBodyJson = JSONObject()
                .put("contents", contentsArray)
                .put("generationConfig", generationConfig)

            val mediaType = "application/json; charset=utf-8".toMediaType()
            val requestBody = requestBodyJson.toString().toRequestBody(mediaType)

            val request = Request.Builder()
                .url("$BASE_URL?key=$apiKey")
                .post(requestBody)
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext "{\"error\": \"Gemini API Error: Code ${response.code}\"}"
                }
                val responseBodyStr = response.body?.string() ?: ""
                val responseJson = JSONObject(responseBodyStr)
                val candidates = responseJson.optJSONArray("candidates")
                if (candidates != null && candidates.length() > 0) {
                    val contentObj = candidates.getJSONObject(0).optJSONObject("content")
                    val parts = contentObj?.optJSONArray("parts")
                    if (parts != null && parts.length() > 0) {
                        return@withContext parts.getJSONObject(0).optString("text", "")
                    }
                }
                return@withContext "{\"error\": \"No results found.\"}"
            }
        } catch (e: Exception) {
            return@withContext "{\"error\": \"Error: ${e.message}\"}"
        }
    }
}
