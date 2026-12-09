package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface FinancialInstrumentDao {
    @Query("SELECT * FROM financial_instruments ORDER BY updatedAtMs DESC")
    fun observeAll(): Flow<List<FinancialInstrumentEntity>>

    @Query("SELECT * FROM financial_instruments ORDER BY updatedAtMs DESC")
    suspend fun getAllOnce(): List<FinancialInstrumentEntity>

    @Query("SELECT * FROM financial_instruments WHERE instrumentId = :instrumentId LIMIT 1")
    suspend fun getById(instrumentId: String): FinancialInstrumentEntity?

    @Query("SELECT * FROM financial_instruments WHERE contentFingerprint = :fingerprint LIMIT 1")
    suspend fun findByFingerprint(fingerprint: String): FinancialInstrumentEntity?

    @Query("SELECT * FROM financial_instruments WHERE isCollateralPledged = 1 ORDER BY updatedAtMs DESC")
    suspend fun getPledgedInstruments(): List<FinancialInstrumentEntity>

    @Query(
        "SELECT * FROM financial_instruments " +
            "WHERE collateralRefId = :collateralRefId " +
            "AND isCollateralPledged = 1 " +
            "AND lifecycleState NOT IN ('SETTLED', 'DISCHARGED', 'CANCELLED') " +
            "AND instrumentId != :excludeInstrumentId " +
            "LIMIT 1"
    )
    suspend fun findActivePledgeByCollateralRef(
        collateralRefId: String,
        excludeInstrumentId: String = ""
    ): FinancialInstrumentEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: FinancialInstrumentEntity)

    @Update
    suspend fun update(entity: FinancialInstrumentEntity)

    @Query("DELETE FROM financial_instruments WHERE instrumentId = :instrumentId")
    suspend fun deleteById(instrumentId: String)
}

@Dao
interface InstrumentTransferDao {
    @Query("SELECT * FROM instrument_transfers ORDER BY timestampMs DESC LIMIT 200")
    fun observeAll(): Flow<List<InstrumentTransferEntity>>

    @Query("SELECT * FROM instrument_transfers WHERE instrumentId = :instrumentId ORDER BY timestampMs DESC")
    suspend fun getForInstrument(instrumentId: String): List<InstrumentTransferEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: InstrumentTransferEntity): Long
}

@Dao
interface UniversalVaultDao {
    @Query("SELECT * FROM universal_vault_accounts ORDER BY vaultType ASC")
    fun observeAll(): Flow<List<UniversalVaultAccountEntity>>

    @Query("SELECT * FROM universal_vault_accounts ORDER BY vaultType ASC")
    suspend fun getAllOnce(): List<UniversalVaultAccountEntity>

    @Query("SELECT * FROM universal_vault_accounts WHERE vaultType = :vaultType LIMIT 1")
    suspend fun getByType(vaultType: String): UniversalVaultAccountEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(vault: UniversalVaultAccountEntity)

    @Update
    suspend fun update(vault: UniversalVaultAccountEntity)
}

@Dao
interface VaultLedgerPostingDao {
    @Query("SELECT * FROM vault_ledger_postings ORDER BY timestampMs DESC, id DESC LIMIT 250")
    fun observeRecent(): Flow<List<VaultLedgerPostingEntity>>

    @Query("SELECT * FROM vault_ledger_postings ORDER BY id ASC")
    suspend fun getAllOnce(): List<VaultLedgerPostingEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(posting: VaultLedgerPostingEntity): Long
}

@Dao
interface WithdrawalRequestDao {
    @Query(
        "SELECT * FROM withdrawal_requests " +
            "ORDER BY CASE status " +
            "WHEN 'PENDING_APPROVAL' THEN 0 " +
            "WHEN 'APPROVED_READY' THEN 1 " +
            "WHEN 'AWAITING_ONCHAIN_CONFIRMATION' THEN 2 " +
            "ELSE 3 END ASC, createdAtMs DESC"
    )
    fun observeAll(): Flow<List<WithdrawalRequestEntity>>

    @Query("SELECT * FROM withdrawal_requests WHERE withdrawalId = :id LIMIT 1")
    suspend fun getById(id: String): WithdrawalRequestEntity?

    @Query("SELECT idempotencyKey FROM withdrawal_requests")
    suspend fun getAllIdempotencyKeys(): List<String>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(request: WithdrawalRequestEntity)

    @Update
    suspend fun update(request: WithdrawalRequestEntity)
}

@Dao
interface InstrumentAuditLogDao {
    @Query("SELECT * FROM instrument_audit_logs ORDER BY id DESC LIMIT 250")
    fun observeRecent(): Flow<List<InstrumentAuditLogEntity>>

    @Query("SELECT * FROM instrument_audit_logs ORDER BY id ASC")
    suspend fun getAllChronological(): List<InstrumentAuditLogEntity>

    @Query("SELECT auditDigest FROM instrument_audit_logs ORDER BY id DESC LIMIT 1")
    suspend fun getLatestDigest(): String?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entry: InstrumentAuditLogEntity): Long
}
