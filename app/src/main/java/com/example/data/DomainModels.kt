package com.example.data

import org.json.JSONArray
import org.json.JSONObject

data class MedicineModel(
    val name: String,
    val genericName: String,
    val purpose: String,
    val howItWorks: String,
    val dose: String,
    val duration: String,
    val timing: String, // Before/After food, etc.
    val morning: Boolean,
    val afternoon: Boolean,
    val night: Boolean,
    val morningTime: String = "08:00 AM",
    val afternoonTime: String = "02:00 PM",
    val nightTime: String = "08:00 PM",
    val morningDose: String = "",
    val afternoonDose: String = "",
    val nightDose: String = "",
    val takeWithWater: String = "Yes",
    val canBeCrushed: String = "Yes",
    val commonSideEffects: List<String>,
    val seriousSideEffects: List<String>,
    val foodInteractions: String,
    val alcoholWarning: String,
    val pregnancyWarning: String,
    val drivingWarning: String = "Be cautious if feeling dizzy.",
    val missedDose: String,
    val storage: String,
    val warnings: List<String> = emptyList()
)

data class InteractionModel(
    val medicineA: String,
    val medicineB: String,
    val severity: String, // "Safe", "Use Caution", "Potentially Dangerous" (or "Green", "Yellow", "Red")
    val description: String
)

data class PrescriptionAnalysis(
    val doctorName: String = "Unknown Doctor",
    val patientName: String = "Unknown Patient",
    val date: String = "",
    val medicines: List<MedicineModel> = emptyList(),
    val interactions: List<InteractionModel> = emptyList(),
    val additionalPrecautions: String = ""
)

object AnalysisParser {
    fun parseJson(jsonStr: String): PrescriptionAnalysis {
        return try {
            val cleanJson = sanitizeJsonString(jsonStr)
            val json = JSONObject(cleanJson)
            
            // Extract core properties
            val doctorName = json.optString("doctorName", "Unknown Doctor")
            val patientName = json.optString("patientName", "Unknown Patient")
            val date = json.optString("date", "")
            val additionalPrecautions = json.optString("additionalPrecautions", "")
            
            // Parse medicines
            val medicines = mutableListOf<MedicineModel>()
            val medsArray = json.optJSONArray("medicines")
            if (medsArray != null) {
                for (i in 0 until medsArray.length()) {
                    val medObj = medsArray.optJSONObject(i) ?: continue
                    
                    // Parse side effects lists
                    val commonSideEffects = parseStringList(medObj.optJSONArray("commonSideEffects"))
                    val seriousSideEffects = parseStringList(medObj.optJSONArray("seriousSideEffects"))
                    val warnings = parseStringList(medObj.optJSONArray("warnings"))
                    
                    medicines.add(
                        MedicineModel(
                            name = medObj.optString("name", "Unknown Medicine"),
                            genericName = medObj.optString("genericName", "Not Specified"),
                            purpose = medObj.optString("purpose", "Not Specified"),
                            howItWorks = medObj.optString("howItWorks", "Not Specified"),
                            dose = medObj.optString("dose", "1 Tablet"),
                            duration = medObj.optString("duration", "As needed"),
                            timing = medObj.optString("timing", "After food"),
                            morning = medObj.optBoolean("morning", false) || medObj.optString("morning", "").lowercase() == "yes",
                            afternoon = medObj.optBoolean("afternoon", false) || medObj.optString("afternoon", "").lowercase() == "yes",
                            night = medObj.optBoolean("night", false) || medObj.optString("night", "").lowercase() == "yes",
                            morningTime = medObj.optString("morningTime", "08:00 AM"),
                            afternoonTime = medObj.optString("afternoonTime", "02:00 PM"),
                            nightTime = medObj.optString("nightTime", "08:00 PM"),
                            morningDose = medObj.optString("morningDose", "1 tab"),
                            afternoonDose = medObj.optString("afternoonDose", "1 tab"),
                            nightDose = medObj.optString("nightDose", "1 tab"),
                            takeWithWater = medObj.optString("takeWithWater", "Yes"),
                            canBeCrushed = medObj.optString("canBeCrushed", "Yes"),
                            commonSideEffects = commonSideEffects,
                            seriousSideEffects = seriousSideEffects,
                            foodInteractions = medObj.optString("foodInteractions", "None known"),
                            alcoholWarning = medObj.optString("alcoholWarning", "Avoid or limit alcohol"),
                            pregnancyWarning = medObj.optString("pregnancyWarning", "Consult your physician before use"),
                            drivingWarning = medObj.optString("drivingWarning", "Avoid driving if feeling dizzy"),
                            missedDose = medObj.optString("missedDose", "Take as soon as you remember. Skip if near next dose."),
                            storage = medObj.optString("storage", "Store in a cool, dry place away from direct sunlight"),
                            warnings = warnings
                        )
                    )
                }
            }
            
            // Parse interactions
            val interactions = mutableListOf<InteractionModel>()
            val interArray = json.optJSONArray("interactions")
            if (interArray != null) {
                for (i in 0 until interArray.length()) {
                    val intObj = interArray.optJSONObject(i) ?: continue
                    interactions.add(
                        InteractionModel(
                            medicineA = intObj.optString("medicineA", ""),
                            medicineB = intObj.optString("medicineB", ""),
                            severity = intObj.optString("severity", "Safe"),
                            description = intObj.optString("description", "")
                        )
                    )
                }
            }
            
            PrescriptionAnalysis(
                doctorName = doctorName,
                patientName = patientName,
                date = date,
                medicines = medicines,
                interactions = interactions,
                additionalPrecautions = additionalPrecautions
            )
        } catch (e: Exception) {
            e.printStackTrace()
            // Return fallback analysis containing parsing error context
            PrescriptionAnalysis(
                doctorName = "Error Parsing Prescription",
                patientName = "N/A",
                medicines = emptyList(),
                interactions = emptyList(),
                additionalPrecautions = "Could not parse prescription analysis: ${e.message}"
            )
        }
    }
    
    private fun parseStringList(array: JSONArray?): List<String> {
        if (array == null) return emptyList()
        val list = mutableListOf<String>()
        for (i in 0 until array.length()) {
            val str = array.optString(i, "")
            if (str.isNotEmpty()) {
                list.add(str)
            }
        }
        return list
    }
    
    private fun sanitizeJsonString(raw: String): String {
        var clean = raw.trim()
        if (clean.startsWith("```json")) {
            clean = clean.removePrefix("```json")
        } else if (clean.startsWith("```")) {
            clean = clean.removePrefix("```")
        }
        if (clean.endsWith("```")) {
            clean = clean.removeSuffix("```")
        }
        return clean.trim()
    }
}
