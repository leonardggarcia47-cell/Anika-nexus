package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        AssetEntity::class,
        TrackedTransactionEntity::class,
        VerificationLogEntity::class,
        RpcHealthMetricEntity::class,
        PhoneDispatchLogEntity::class,
        AiChatMessageEntity::class,
        WorkspaceProjectEntity::class,
        SolidityContractEntity::class,
        AuditLogEntity::class,
        FinanceLedgerEntryEntity::class,
        FinanceInvoiceEntity::class,
        FinanceBudgetEntity::class,
        MuseTaskEntity::class,
        MuseMemoryEntity::class,
        MuseGovernanceGateEntity::class
    ],
    version = 6,
    exportSchema = false
)
abstract class AnikaDatabase : RoomDatabase() {
    abstract fun assetDao(): AssetDao
    abstract fun trackedTransactionDao(): TrackedTransactionDao
    abstract fun verificationLogDao(): VerificationLogDao
    abstract fun rpcHealthMetricDao(): RpcHealthMetricDao
    abstract fun phoneDispatchLogDao(): PhoneDispatchLogDao
    abstract fun aiChatMessageDao(): AiChatMessageDao
    abstract fun workspaceProjectDao(): WorkspaceProjectDao
    abstract fun solidityContractDao(): SolidityContractDao
    abstract fun auditLogDao(): AuditLogDao
    abstract fun financeLedgerDao(): FinanceLedgerDao
    abstract fun financeInvoiceDao(): FinanceInvoiceDao
    abstract fun financeBudgetDao(): FinanceBudgetDao
    abstract fun museTaskDao(): MuseTaskDao
    abstract fun museMemoryDao(): MuseMemoryDao
    abstract fun museGovernanceGateDao(): MuseGovernanceGateDao

    companion object {
        @Volatile
        private var INSTANCE: AnikaDatabase? = null

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `muse_tasks` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `domainModule` TEXT NOT NULL,
                        `targetRoute` TEXT NOT NULL,
                        `priority` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `requiresSentinelApproval` INTEGER NOT NULL,
                        `approvedByHuman` INTEGER NOT NULL,
                        `approverIdentity` TEXT,
                        `evidenceNote` TEXT NOT NULL,
                        `createdAtMs` INTEGER NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `muse_memory` (
                        `key` TEXT NOT NULL PRIMARY KEY,
                        `namespace` TEXT NOT NULL,
                        `value` TEXT NOT NULL,
                        `sourceModule` TEXT NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `muse_governance_gates` (
                        `gateKey` TEXT NOT NULL PRIMARY KEY,
                        `gateName` TEXT NOT NULL,
                        `isPaused` INTEGER NOT NULL,
                        `reasonPaused` TEXT NOT NULL,
                        `approvedBy` TEXT,
                        `approvalRationale` TEXT,
                        `lastUpdatedAtMs` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): AnikaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AnikaDatabase::class.java,
                    "anika_nexus.db"
                )
                    .addMigrations(MIGRATION_5_6)
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
