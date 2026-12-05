package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AssetDao {
    @Query("SELECT * FROM assets ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<AssetEntity>>

    @Query("SELECT * FROM assets ORDER BY createdAt DESC")
    suspend fun getAllOnce(): List<AssetEntity>

    @Query("SELECT * FROM assets WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): AssetEntity?

    @Query(
        "UPDATE assets SET tokenSymbol = :tokenSymbol, tokenSupply = :tokenSupply, " +
            "tokenUnitPriceUsd = :tokenUnitPriceUsd, tokenValueUsd = :tokenValueUsd, " +
            "sha256Digest = :sha256Digest WHERE id = :id"
    )
    suspend fun updateTokenValuation(
        id: Long,
        tokenSymbol: String,
        tokenSupply: Double,
        tokenUnitPriceUsd: Double,
        tokenValueUsd: Double,
        sha256Digest: String
    )

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(asset: AssetEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(assets: List<AssetEntity>)

    @Query(
        "UPDATE assets SET isAnchored = 1, anchorTxHash = :txHash, receiptBlock = :blockNumber " +
            "WHERE id = :assetId"
    )
    suspend fun markAnchored(assetId: Long, txHash: String, blockNumber: Long?)

    @Query(
        "UPDATE assets SET isAnchored = 1, anchorTxHash = :txHash, receiptBlock = :blockNumber, " +
            "onChainTxHash = :txHash, confirmedBlockNumber = :blockNumber, signerAddress = :signerAddress, ownerValuationWei = :valuationWei " +
            "WHERE id = :id"
    )
    suspend fun updateOnChainAnchor(id: Long, valuationWei: String, txHash: String, blockNumber: Long?, signerAddress: String?)

    @Query(
        "UPDATE assets SET isAnchored = 1, anchorTxHash = :txHash, receiptBlock = :blockNumber " +
            "WHERE isAnchored = 0"
    )
    suspend fun markAllPendingAnchored(txHash: String, blockNumber: Long?)

    @Query("DELETE FROM assets WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface TrackedTransactionDao {
    @Query("SELECT * FROM tracked_transactions ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<TrackedTransactionEntity>>

    @Query("SELECT * FROM tracked_transactions WHERE id = :id")
    suspend fun getById(id: Long): TrackedTransactionEntity?

    @Query("SELECT * FROM tracked_transactions ORDER BY createdAt DESC")
    suspend fun getAllOnce(): List<TrackedTransactionEntity>

    @Query(
        "SELECT * FROM tracked_transactions " +
            "WHERE LOWER(txHash) = LOWER(:txHash) " +
            "AND ((:assetId IS NULL AND assetId IS NULL) OR assetId = :assetId) " +
            "LIMIT 1"
    )
    suspend fun findByHashAndAsset(txHash: String, assetId: Long?): TrackedTransactionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(tx: TrackedTransactionEntity): Long

    @Update
    suspend fun update(tx: TrackedTransactionEntity)

    @Query("UPDATE tracked_transactions SET status = :status, receiptBlock = :receiptBlock WHERE id = :id")
    suspend fun updateReceiptStatus(id: Long, status: String, receiptBlock: Long?)
}

@Dao
interface VerificationLogDao {
    @Query("SELECT * FROM verification_logs ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<VerificationLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: VerificationLogEntity): Long

    @Query("DELETE FROM verification_logs")
    suspend fun clearAll()
}

@Dao
interface RpcHealthMetricDao {
    @Query("SELECT * FROM rpc_health_metrics ORDER BY endpointName ASC")
    fun observeAll(): Flow<List<RpcHealthMetricEntity>>

    @Query("SELECT * FROM rpc_health_metrics WHERE endpointUrl = :url")
    suspend fun getByUrl(url: String): RpcHealthMetricEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(metric: RpcHealthMetricEntity)
}

@Dao
interface PhoneDispatchLogDao {
    @Query("SELECT * FROM phone_dispatch_logs ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<PhoneDispatchLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: PhoneDispatchLogEntity): Long

    @Query("DELETE FROM phone_dispatch_logs WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM phone_dispatch_logs")
    suspend fun clearAll()
}

@Dao
interface AiChatMessageDao {
    @Query("SELECT * FROM ai_chat_messages ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<AiChatMessageEntity>>

    @Query("SELECT * FROM ai_chat_messages ORDER BY timestamp ASC")
    suspend fun getAllChronological(): List<AiChatMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(msg: AiChatMessageEntity): Long

    @Query("DELETE FROM ai_chat_messages")
    suspend fun clearAll()
}

@Dao
interface WorkspaceProjectDao {
    @Query("SELECT * FROM workspace_projects ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<WorkspaceProjectEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(project: WorkspaceProjectEntity): Long

    @Query("DELETE FROM workspace_projects WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface SolidityContractDao {
    @Query("SELECT * FROM solidity_contracts ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<SolidityContractEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(contract: SolidityContractEntity): Long

    @Query("DELETE FROM solidity_contracts WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface AuditLogDao {
    @Query("SELECT * FROM audit_logs ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<AuditLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: AuditLogEntity): Long

    @Query("DELETE FROM audit_logs")
    suspend fun clearAll()
}

@Dao
interface FinanceLedgerDao {
    @Query("SELECT * FROM finance_ledger_entries ORDER BY entryDateMillis DESC, id DESC")
    fun observeAll(): Flow<List<FinanceLedgerEntryEntity>>

    @Query("SELECT * FROM finance_ledger_entries ORDER BY entryDateMillis DESC, id DESC")
    suspend fun getAllOnce(): List<FinanceLedgerEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: FinanceLedgerEntryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<FinanceLedgerEntryEntity>)

    @Query("UPDATE finance_ledger_entries SET status = :status WHERE id = :id")
    suspend fun updateStatus(id: Long, status: String)

    @Query("DELETE FROM finance_ledger_entries WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface FinanceInvoiceDao {
    @Query("SELECT * FROM finance_invoices ORDER BY issuedAt DESC, id DESC")
    fun observeAll(): Flow<List<FinanceInvoiceEntity>>

    @Query("SELECT * FROM finance_invoices ORDER BY issuedAt DESC, id DESC")
    suspend fun getAllOnce(): List<FinanceInvoiceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(invoice: FinanceInvoiceEntity): Long

    @Query("UPDATE finance_invoices SET status = :status WHERE id = :id")
    suspend fun updateStatus(id: Long, status: String)

    @Query("DELETE FROM finance_invoices WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface FinanceBudgetDao {
    @Query("SELECT * FROM finance_budgets ORDER BY department ASC")
    fun observeAll(): Flow<List<FinanceBudgetEntity>>

    @Query("SELECT * FROM finance_budgets ORDER BY department ASC")
    suspend fun getAllOnce(): List<FinanceBudgetEntity>

    @Query("SELECT * FROM finance_budgets WHERE department = :department LIMIT 1")
    suspend fun getByDepartment(department: String): FinanceBudgetEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(budget: FinanceBudgetEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(budgets: List<FinanceBudgetEntity>)

    @Query("DELETE FROM finance_budgets WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface MuseTaskDao {
    @Query("SELECT * FROM muse_tasks ORDER BY CASE priority WHEN 'CRITICAL' THEN 1 WHEN 'HIGH' THEN 2 WHEN 'NORMAL' THEN 3 ELSE 4 END ASC, createdAtMs DESC")
    fun observeAll(): Flow<List<MuseTaskEntity>>

    @Query("SELECT * FROM muse_tasks ORDER BY createdAtMs DESC")
    suspend fun getAllOnce(): List<MuseTaskEntity>

    @Query("SELECT * FROM muse_tasks WHERE id = :id")
    suspend fun getById(id: Long): MuseTaskEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(task: MuseTaskEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(tasks: List<MuseTaskEntity>)

    @Update
    suspend fun update(task: MuseTaskEntity)

    @Query("UPDATE muse_tasks SET status = :status, evidenceNote = :evidenceNote, updatedAtMs = :updatedAtMs WHERE id = :id")
    suspend fun updateStatus(id: Long, status: String, evidenceNote: String, updatedAtMs: Long = System.currentTimeMillis())

    @Query("UPDATE muse_tasks SET approvedByHuman = :approved, approverIdentity = :approver, updatedAtMs = :updatedAtMs WHERE id = :id")
    suspend fun updateApproval(id: Long, approved: Boolean, approver: String?, updatedAtMs: Long = System.currentTimeMillis())

    @Query("DELETE FROM muse_tasks WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM muse_tasks WHERE status IN ('VERIFIED', 'COMPLETED')")
    suspend fun clearCompleted()
}

@Dao
interface MuseMemoryDao {
    @Query("SELECT * FROM muse_memory ORDER BY updatedAtMs DESC")
    fun observeAll(): Flow<List<MuseMemoryEntity>>

    @Query("SELECT * FROM muse_memory WHERE namespace = :namespace ORDER BY updatedAtMs DESC")
    fun observeByNamespace(namespace: String): Flow<List<MuseMemoryEntity>>

    @Query("SELECT * FROM muse_memory WHERE `key` = :key LIMIT 1")
    suspend fun getByKey(key: String): MuseMemoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdate(item: MuseMemoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<MuseMemoryEntity>)

    @Query("DELETE FROM muse_memory WHERE `key` = :key")
    suspend fun deleteByKey(key: String)
}

@Dao
interface MuseGovernanceGateDao {
    @Query("SELECT * FROM muse_governance_gates ORDER BY gateName ASC")
    fun observeAll(): Flow<List<MuseGovernanceGateEntity>>

    @Query("SELECT * FROM muse_governance_gates WHERE gateKey = :gateKey LIMIT 1")
    suspend fun getByGateKey(gateKey: String): MuseGovernanceGateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdate(gate: MuseGovernanceGateEntity)

    @Query("UPDATE muse_governance_gates SET isPaused = :isPaused, approvedBy = :approver, approvalRationale = :rationale, lastUpdatedAtMs = :updatedAtMs WHERE gateKey = :gateKey")
    suspend fun updatePauseState(gateKey: String, isPaused: Boolean, approver: String?, rationale: String?, updatedAtMs: Long = System.currentTimeMillis())
}

@Dao
interface ExternalAppRegistryDao {
    @Query("SELECT * FROM external_app_registry ORDER BY updatedAtMs DESC")
    fun observeAll(): Flow<List<ExternalAppRegistryEntity>>

    @Query("SELECT * FROM external_app_registry ORDER BY updatedAtMs DESC")
    suspend fun getAllOnce(): List<ExternalAppRegistryEntity>

    @Query("SELECT * FROM external_app_registry WHERE applicationId = :applicationId LIMIT 1")
    suspend fun getById(applicationId: String): ExternalAppRegistryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(app: ExternalAppRegistryEntity)

    @Query("UPDATE external_app_registry SET buildStatus = :buildStatus, applicationUrl = :appUrl, updatedAtMs = :updatedAtMs WHERE applicationId = :applicationId")
    suspend fun updateDeploymentStatus(applicationId: String, buildStatus: String, appUrl: String, updatedAtMs: Long = System.currentTimeMillis())

    @Query("DELETE FROM external_app_registry WHERE applicationId = :applicationId")
    suspend fun deleteById(applicationId: String)
}

@Dao
interface ExternalAppSyncLogDao {
    @Query("SELECT * FROM external_app_sync_logs ORDER BY timestampMs DESC LIMIT 200")
    fun observeRecent(): Flow<List<ExternalAppSyncLogEntity>>

    @Query("SELECT auditDigest FROM external_app_sync_logs ORDER BY id DESC LIMIT 1")
    suspend fun getLatestDigest(): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: ExternalAppSyncLogEntity): Long

    @Query("DELETE FROM external_app_sync_logs")
    suspend fun clearAll()
}

@Dao
interface ExternalAppApprovalDao {
    @Query("SELECT * FROM external_app_approvals ORDER BY CASE decisionStatus WHEN 'PENDING_HUMAN_REVIEW' THEN 0 ELSE 1 END ASC, createdAtMs DESC")
    fun observeAll(): Flow<List<ExternalAppApprovalEntity>>

    @Query("SELECT * FROM external_app_approvals WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ExternalAppApprovalEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(approval: ExternalAppApprovalEntity): Long

    @Query("UPDATE external_app_approvals SET decisionStatus = :status, approverName = :approver, decisionRationale = :rationale, auditDigest = :digest, decidedAtMs = :decidedAtMs WHERE id = :id")
    suspend fun recordDecision(
        id: Long,
        status: String,
        approver: String,
        rationale: String,
        digest: String,
        decidedAtMs: Long = System.currentTimeMillis()
    )

    @Query("DELETE FROM external_app_approvals WHERE id = :id")
    suspend fun deleteById(id: Long)
}

