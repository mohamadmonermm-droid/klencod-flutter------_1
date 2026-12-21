package com.example.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface WeldDao {

    @Query("SELECT * FROM weld_samples ORDER BY updatedAt DESC")
    fun observeAllSamples(): Flow<List<WeldSampleEntity>>

    @Query("SELECT * FROM weld_samples ORDER BY updatedAt DESC")
    suspend fun getAllSamplesOnce(): List<WeldSampleEntity>

    @Query("SELECT * FROM weld_samples WHERE id = :id LIMIT 1")
    fun observeSampleById(id: Long): Flow<WeldSampleEntity?>

    @Query("SELECT * FROM weld_samples WHERE id = :id LIMIT 1")
    suspend fun getSampleById(id: Long): WeldSampleEntity?

    @Query("SELECT * FROM weld_samples WHERE cylinderCode = :code LIMIT 1")
    suspend fun getSampleByCode(code: String): WeldSampleEntity?

    @Query("SELECT * FROM weld_samples WHERE isReferenceSample = 1")
    suspend fun getReferenceSamples(): List<WeldSampleEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSample(sample: WeldSampleEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSample(sample: WeldSampleEntity): Long

    @Update
    suspend fun updateSample(sample: WeldSampleEntity)

    @Delete
    suspend fun deleteSample(sample: WeldSampleEntity)

    @Query("DELETE FROM weld_samples")
    suspend fun clearAllSamples()

    @Query("SELECT * FROM inspection_history ORDER BY timestamp DESC LIMIT 300")
    fun observeAllHistory(): Flow<List<InspectionHistoryEntity>>

    @Query("SELECT * FROM inspection_history WHERE sampleId = :sampleId ORDER BY timestamp DESC")
    fun observeHistoryForSample(sampleId: Long): Flow<List<InspectionHistoryEntity>>

    @Query("SELECT * FROM inspection_history ORDER BY timestamp DESC")
    suspend fun getAllHistoryOnce(): List<InspectionHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistory(entry: InspectionHistoryEntity): Long

    @Query("DELETE FROM inspection_history")
    suspend fun clearAllHistory()

    @Query("SELECT * FROM model_metadata ORDER BY importedAt DESC")
    fun observeAllModels(): Flow<List<ModelMetadataEntity>>

    @Query("SELECT * FROM model_metadata WHERE isActive = 1 ORDER BY importedAt DESC LIMIT 1")
    fun observeActiveModel(): Flow<ModelMetadataEntity?>

    @Query("SELECT * FROM model_metadata WHERE isActive = 1 ORDER BY importedAt DESC LIMIT 1")
    suspend fun getActiveModelOnce(): ModelMetadataEntity?

    @Query("UPDATE model_metadata SET isActive = 0")
    suspend fun deactivateAllModels()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertModel(model: ModelMetadataEntity): Long

    @Query("DELETE FROM model_metadata WHERE id = :id")
    suspend fun deleteModelById(id: Long)

    @Query("DELETE FROM model_metadata")
    suspend fun clearAllModels()
}
