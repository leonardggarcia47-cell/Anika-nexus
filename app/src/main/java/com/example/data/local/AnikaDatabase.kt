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
        MuseGovernanceGateEntity::class,
        ExternalAppRegistryEntity::class,
        ExternalAppSyncLogEntity::class,
        ExternalAppApprovalEntity::class
    ],
    version = 7,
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
    abstract fun externalAppRegistryDao(): ExternalAppRegistryDao
    abstract fun externalAppSyncLogDao(): ExternalAppSyncLogDao
    abstract fun externalAppApprovalDao(): ExternalAppApprovalDao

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

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `external_app_registry` (
                        `applicationId` TEXT NOT NULL PRIMARY KEY,
                        `applicationName` TEXT NOT NULL,
                        `platformOrigin` TEXT NOT NULL,
                        `workspaceId` TEXT NOT NULL,
                        `projectId` TEXT NOT NULL,
                        `repositoryUrl` TEXT NOT NULL,
                        `primaryLanguage` TEXT NOT NULL,
                        `frontendFramework` TEXT NOT NULL,
                        `backendFramework` TEXT NOT NULL,
                        `databaseTechnology` TEXT NOT NULL,
                        `authProvider` TEXT NOT NULL,
                        `deploymentProvider` TEXT NOT NULL,
                        `applicationUrl` TEXT NOT NULL,
                        `lastSyncedCommit` TEXT NOT NULL,
                        `lastInspectionDateMs` INTEGER NOT NULL,
                        `buildStatus` TEXT NOT NULL,
                        `testStatus` TEXT NOT NULL,
                        `securityStatus` TEXT NOT NULL,
                        `ownershipPermissions` TEXT NOT NULL,
                        `defaultBranch` TEXT NOT NULL,
                        `healthScore` Int NOT NULL,
                        `backendCompletenessScore` Int NOT NULL,
                        `detectionSignals` TEXT NOT NULL,
                        `sourceOfTruthNote` TEXT NOT NULL,
                        `isOriginalPreserved` INTEGER NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL
                    )
                    """.replace("Int NOT NULL", "INTEGER NOT NULL").trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `external_app_sync_logs` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `applicationId` TEXT NOT NULL,
                        `serviceId` TEXT NOT NULL,
                        `platform` TEXT NOT NULL,
                        `action` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `commitSha` TEXT NOT NULL,
                        `detail` TEXT NOT NULL,
                        `auditDigest` TEXT NOT NULL,
                        `previousDigest` TEXT NOT NULL,
                        `timestampMs` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `external_app_approvals` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `applicationId` TEXT NOT NULL,
                        `applicationName` TEXT NOT NULL,
                        `actionType` TEXT NOT NULL,
                        `sourcePlatform` TEXT NOT NULL,
                        `targetPlatform` TEXT NOT NULL,
                        `branchName` TEXT NOT NULL,
                        `summary` TEXT NOT NULL,
                        `riskLevel` TEXT NOT NULL,
                        `decisionStatus` TEXT NOT NULL,
                        `approverName` TEXT,
                        `decisionRationale` TEXT,
                        `auditDigest` TEXT NOT NULL,
                        `createdAtMs` INTEGER NOT NULL,
                        `decidedAtMs` INTEGER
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
                    .addMigrations(MIGRATION_5_6, MIGRATION_6_7)
                    .fallbackToDestructiveMigration(dropAllTables = false)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
