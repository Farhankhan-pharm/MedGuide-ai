package com.example.data

import kotlinx.coroutines.flow.Flow

class PrescriptionRepository(private val prescriptionDao: PrescriptionDao) {
    val allPrescriptions: Flow<List<PrescriptionEntity>> = prescriptionDao.getAllPrescriptions()

    fun getPrescriptionById(id: Int): Flow<PrescriptionEntity?> {
        return prescriptionDao.getPrescriptionById(id)
    }

    suspend fun insert(prescription: PrescriptionEntity): Long {
        return prescriptionDao.insertPrescription(prescription)
    }

    suspend fun delete(prescription: PrescriptionEntity) {
        prescriptionDao.deletePrescription(prescription)
    }

    suspend fun deleteById(id: Int) {
        prescriptionDao.deletePrescriptionById(id)
    }
}
