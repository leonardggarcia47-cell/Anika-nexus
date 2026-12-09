package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface LegalSourceDao {
    @Query("SELECT * FROM legal_sources ORDER BY jurisdiction ASC, name ASC")
    fun observeAll(): Flow<List<LegalSourceEntity>>

    @Query("SELECT COUNT(*) FROM legal_sources")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(items: List<LegalSourceEntity>)
}

@Dao
interface LegalArticleDao {
    @Query("SELECT * FROM legal_articles ORDER BY articleCode ASC")
    fun observeAll(): Flow<List<LegalArticleEntity>>

    @Query("SELECT COUNT(*) FROM legal_articles")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(items: List<LegalArticleEntity>)
}

@Dao
interface LegalJurisdictionDao {
    @Query("SELECT * FROM legal_jurisdictions ORDER BY CASE WHEN stateCode = 'WA' THEN 0 ELSE 1 END, stateName ASC")
    fun observeAll(): Flow<List<LegalJurisdictionEntity>>

    @Query("SELECT COUNT(*) FROM legal_jurisdictions")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(items: List<LegalJurisdictionEntity>)
}

@Dao
interface LegalCaseDao {
    @Query("SELECT * FROM legal_cases ORDER BY savedAtMs DESC")
    fun observeAll(): Flow<List<LegalCaseEntity>>

    @Query("SELECT * FROM legal_cases ORDER BY savedAtMs DESC")
    suspend fun getAllOnce(): List<LegalCaseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: LegalCaseEntity)

    @Query("UPDATE legal_cases SET treatmentStatus = :status, attorneyReviewNote = :note WHERE caseId = :caseId")
    suspend fun updateTreatment(caseId: String, status: String, note: String)
}

@Dao
interface LegalCitationDao {
    @Query("SELECT * FROM legal_citations ORDER BY verifiedAtMs DESC LIMIT 100")
    fun observeRecent(): Flow<List<LegalCitationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: LegalCitationEntity): Long
}

@Dao
interface KnowledgeDocumentDao {
    @Query("SELECT * FROM knowledge_documents ORDER BY updatedAtMs DESC")
    fun observeAll(): Flow<List<KnowledgeDocumentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: KnowledgeDocumentEntity)
}

@Dao
interface LearningModuleDao {
    @Query("SELECT * FROM learning_modules ORDER BY moduleId ASC")
    fun observeAll(): Flow<List<LearningModuleEntity>>

    @Query("SELECT * FROM learning_modules WHERE moduleId = :moduleId LIMIT 1")
    suspend fun getById(moduleId: String): LearningModuleEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(items: List<LearningModuleEntity>)

    @Update
    suspend fun update(item: LearningModuleEntity)
}

@Dao
interface LearningAssessmentDao {
    @Query("SELECT * FROM learning_assessments ORDER BY timestampMs DESC LIMIT 100")
    fun observeRecent(): Flow<List<LearningAssessmentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: LearningAssessmentEntity): Long
}

@Dao
interface BusinessEntityDao {
    @Query("SELECT * FROM business_entities ORDER BY legalName ASC")
    fun observeAll(): Flow<List<BusinessEntityRecord>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: BusinessEntityRecord)
}

@Dao
interface BusinessMetricDao {
    @Query("SELECT * FROM business_metrics ORDER BY recordedAtMs DESC LIMIT 100")
    fun observeRecent(): Flow<List<BusinessMetricEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: BusinessMetricEntity): Long
}

@Dao
interface CollateralAssignmentDao {
    @Query("SELECT * FROM collateral_assignments ORDER BY createdAtMs DESC")
    fun observeAll(): Flow<List<CollateralAssignmentEntity>>

    @Query("SELECT * FROM collateral_assignments WHERE assignmentId = :id LIMIT 1")
    suspend fun getById(id: String): CollateralAssignmentEntity?

    @Query("SELECT * FROM collateral_assignments WHERE LOWER(assetRefId) = LOWER(:assetRefId) AND status = 'ACTIVE'")
    suspend fun findActiveByAssetRef(assetRefId: String): List<CollateralAssignmentEntity>

    @Query("SELECT * FROM collateral_assignments WHERE status = 'ACTIVE' ORDER BY createdAtMs DESC")
    suspend fun getAllActiveOnce(): List<CollateralAssignmentEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(item: CollateralAssignmentEntity)

    @Update
    suspend fun update(item: CollateralAssignmentEntity)
}

@Dao
interface SecurityInterestDao {
    @Query("SELECT * FROM security_interests ORDER BY createdAtMs DESC")
    fun observeAll(): Flow<List<SecurityInterestEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: SecurityInterestEntity)
}

@Dao
interface LienRecordDao {
    @Query("SELECT * FROM lien_records ORDER BY searchedAtMs DESC")
    fun observeAll(): Flow<List<LienRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: LienRecordEntity)
}

@Dao
interface ComplianceCheckDao {
    @Query("SELECT * FROM compliance_checks ORDER BY timestampMs DESC LIMIT 100")
    fun observeRecent(): Flow<List<ComplianceCheckEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: ComplianceCheckEntity)
}

@Dao
interface AuthorizationRecordDao {
    @Query("SELECT * FROM authorization_records ORDER BY timestampMs DESC LIMIT 100")
    fun observeRecent(): Flow<List<AuthorizationRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: AuthorizationRecordEntity)
}

@Dao
interface AutonomousTaskDao {
    @Query("SELECT * FROM autonomous_tasks ORDER BY createdAtMs DESC")
    fun observeAll(): Flow<List<AutonomousTaskEntity>>

    @Query("SELECT * FROM autonomous_tasks WHERE taskId = :taskId LIMIT 1")
    suspend fun getById(taskId: String): AutonomousTaskEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: AutonomousTaskEntity)

    @Update
    suspend fun update(item: AutonomousTaskEntity)
}
