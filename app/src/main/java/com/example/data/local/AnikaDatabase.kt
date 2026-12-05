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
        ExternalAppApprovalEntity::class,
        FinancialInstrumentEntity::class,
        InstrumentTransferEntity::class,
        UniversalVaultAccountEntity::class,
        VaultLedgerPostingEntity::class,
        WithdrawalRequestEntity::class,
        InstrumentAuditLogEntity::class,
        LegalSourceEntity::class,
        LegalArticleEntity::class,
        LegalJurisdictionEntity::class,
        LegalCaseEntity::class,
        LegalCitationEntity::class,
        KnowledgeDocumentEntity::class,
        LearningModuleEntity::class,
        LearningAssessmentEntity::class,
        BusinessEntityRecord::class,
        BusinessMetricEntity::class,
        CollateralAssignmentEntity::class,
        SecurityInterestEntity::class,
        LienRecordEntity::class,
        ComplianceCheckEntity::class,
        AuthorizationRecordEntity::class,
        AutonomousTaskEntity::class,
        RevProductEntity::class,
        RevCustomerEntity::class,
        RevLeadEntity::class,
        RevAppointmentEntity::class,
        RevOrderEntity::class,
        RevSubscriptionEntity::class,
        RevPaymentEntity::class,
        RevRefundEntity::class,
        RevSupportTicketEntity::class,
        RevWebhookEventEntity::class
    ],
    version = 10,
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
    abstract fun financialInstrumentDao(): FinancialInstrumentDao
    abstract fun instrumentTransferDao(): InstrumentTransferDao
    abstract fun universalVaultDao(): UniversalVaultDao
    abstract fun vaultLedgerPostingDao(): VaultLedgerPostingDao
    abstract fun withdrawalRequestDao(): WithdrawalRequestDao
    abstract fun instrumentAuditLogDao(): InstrumentAuditLogDao
    abstract fun legalSourceDao(): LegalSourceDao
    abstract fun legalArticleDao(): LegalArticleDao
    abstract fun legalJurisdictionDao(): LegalJurisdictionDao
    abstract fun legalCaseDao(): LegalCaseDao
    abstract fun legalCitationDao(): LegalCitationDao
    abstract fun knowledgeDocumentDao(): KnowledgeDocumentDao
    abstract fun learningModuleDao(): LearningModuleDao
    abstract fun learningAssessmentDao(): LearningAssessmentDao
    abstract fun businessEntityDao(): BusinessEntityDao
    abstract fun businessMetricDao(): BusinessMetricDao
    abstract fun collateralAssignmentDao(): CollateralAssignmentDao
    abstract fun securityInterestDao(): SecurityInterestDao
    abstract fun lienRecordDao(): LienRecordDao
    abstract fun complianceCheckDao(): ComplianceCheckDao
    abstract fun authorizationRecordDao(): AuthorizationRecordDao
    abstract fun autonomousTaskDao(): AutonomousTaskDao
    abstract fun revProductDao(): RevProductDao
    abstract fun revCustomerDao(): RevCustomerDao
    abstract fun revLeadDao(): RevLeadDao
    abstract fun revAppointmentDao(): RevAppointmentDao
    abstract fun revOrderDao(): RevOrderDao
    abstract fun revSubscriptionDao(): RevSubscriptionDao
    abstract fun revPaymentDao(): RevPaymentDao
    abstract fun revRefundDao(): RevRefundDao
    abstract fun revSupportTicketDao(): RevSupportTicketDao
    abstract fun revWebhookEventDao(): RevWebhookEventDao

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

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `financial_instruments` (
                        `instrumentId` TEXT NOT NULL PRIMARY KEY,
                        `contentFingerprint` TEXT NOT NULL,
                        `marketDivision` TEXT NOT NULL,
                        `instrumentFamily` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `lifecycleState` TEXT NOT NULL,
                        `legalClassification` TEXT NOT NULL,
                        `principalCents` INTEGER NOT NULL,
                        `paidPrincipalCents` INTEGER NOT NULL,
                        `accruedInterestCents` INTEGER NOT NULL,
                        `interestRateBps` INTEGER NOT NULL,
                        `currency` TEXT NOT NULL,
                        `paymentTerms` TEXT NOT NULL,
                        `issuerName` TEXT NOT NULL,
                        `issuerVerified` INTEGER NOT NULL,
                        `payeeName` TEXT NOT NULL,
                        `draweeName` TEXT NOT NULL,
                        `currentHolderName` TEXT NOT NULL,
                        `externalReference` TEXT NOT NULL,
                        `invoiceRef` TEXT NOT NULL,
                        `collateralRefId` TEXT NOT NULL,
                        `collateralDescription` TEXT NOT NULL,
                        `collateralValueCents` INTEGER NOT NULL,
                        `isCollateralPledged` INTEGER NOT NULL,
                        `hasSecurityAgreement` INTEGER NOT NULL,
                        `hasUcc1FilingRef` INTEGER NOT NULL,
                        `isUnconditional` INTEGER NOT NULL,
                        `isPayableToOrderOrBearer` INTEGER NOT NULL,
                        `hasNoExtraUndertaking` INTEGER NOT NULL,
                        `eSignatureHash` TEXT NOT NULL,
                        `kycAmlVerified` INTEGER NOT NULL,
                        `custodyVaultType` TEXT NOT NULL,
                        `baseChainId` INTEGER NOT NULL,
                        `baseContractAddress` TEXT NOT NULL,
                        `baseTokenId` TEXT NOT NULL,
                        `baseTxHash` TEXT NOT NULL,
                        `documentHash` TEXT NOT NULL,
                        `disputeReason` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `issueDateMs` INTEGER NOT NULL,
                        `maturityDateMs` INTEGER NOT NULL,
                        `acceptedAtMs` INTEGER,
                        `settledAtMs` INTEGER,
                        `createdAtMs` INTEGER NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_financial_instruments_contentFingerprint` ON `financial_instruments` (`contentFingerprint`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_financial_instruments_collateralRefId` ON `financial_instruments` (`collateralRefId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `instrument_transfers` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `instrumentId` TEXT NOT NULL,
                        `actionType` TEXT NOT NULL,
                        `fromParty` TEXT NOT NULL,
                        `toParty` TEXT NOT NULL,
                        `endorsementText` TEXT NOT NULL,
                        `eSignatureHash` TEXT NOT NULL,
                        `baseTxHash` TEXT NOT NULL,
                        `auditDigest` TEXT NOT NULL,
                        `timestampMs` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_instrument_transfers_instrumentId` ON `instrument_transfers` (`instrumentId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `universal_vault_accounts` (
                        `vaultType` TEXT NOT NULL PRIMARY KEY,
                        `displayName` TEXT NOT NULL,
                        `currency` TEXT NOT NULL,
                        `availableCents` INTEGER NOT NULL,
                        `pendingCents` INTEGER NOT NULL,
                        `restrictedCents` INTEGER NOT NULL,
                        `lockedCollateralCents` INTEGER NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `vault_ledger_postings` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `vaultType` TEXT NOT NULL,
                        `postingType` TEXT NOT NULL,
                        `balanceBucket` TEXT NOT NULL,
                        `deltaCents` INTEGER NOT NULL,
                        `resultingBalanceCents` INTEGER NOT NULL,
                        `relatedInstrumentId` TEXT NOT NULL,
                        `relatedWithdrawalId` TEXT NOT NULL,
                        `receiptReference` TEXT NOT NULL,
                        `memo` TEXT NOT NULL,
                        `auditDigest` TEXT NOT NULL,
                        `timestampMs` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_vault_ledger_postings_vaultType` ON `vault_ledger_postings` (`vaultType`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `withdrawal_requests` (
                        `withdrawalId` TEXT NOT NULL PRIMARY KEY,
                        `idempotencyKey` TEXT NOT NULL,
                        `sourceVaultType` TEXT NOT NULL,
                        `destinationType` TEXT NOT NULL,
                        `destinationVaultType` TEXT NOT NULL,
                        `destinationAddress` TEXT NOT NULL,
                        `assetSymbol` TEXT NOT NULL,
                        `amountCents` INTEGER NOT NULL,
                        `relatedInstrumentId` TEXT NOT NULL,
                        `requestedBy` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `gatesPassedCount` Int NOT NULL,
                        `gatesTotalCount` Int NOT NULL,
                        `simulationSummary` TEXT NOT NULL,
                        `simulatedCalldataHex` TEXT NOT NULL,
                        `targetContractAddress` TEXT NOT NULL,
                        `approverName` TEXT,
                        `approvalRationale` TEXT,
                        `externalTxHash` TEXT NOT NULL,
                        `receiptDigest` TEXT NOT NULL,
                        `createdAtMs` INTEGER NOT NULL,
                        `decidedAtMs` INTEGER,
                        `confirmedAtMs` INTEGER
                    )
                    """.replace("Int NOT NULL", "INTEGER NOT NULL").trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_withdrawal_requests_idempotencyKey` ON `withdrawal_requests` (`idempotencyKey`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `instrument_audit_logs` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `entityId` TEXT NOT NULL,
                        `serviceId` TEXT NOT NULL,
                        `action` TEXT NOT NULL,
                        `severity` TEXT NOT NULL,
                        `detail` TEXT NOT NULL,
                        `auditDigest` TEXT NOT NULL,
                        `previousDigest` TEXT NOT NULL,
                        `timestampMs` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `legal_sources` (`sourceId` TEXT NOT NULL PRIMARY KEY, `name` TEXT NOT NULL, `jurisdiction` TEXT NOT NULL, `sourceType` TEXT NOT NULL, `baseUrl` TEXT NOT NULL, `apiSupported` INTEGER NOT NULL, `reliabilityNote` TEXT NOT NULL, `versionTag` TEXT NOT NULL, `updatedAtMs` INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `legal_articles` (`articleCode` TEXT NOT NULL PRIMARY KEY, `title` TEXT NOT NULL, `waRcwChapter` TEXT NOT NULL, `officialStatus` TEXT NOT NULL, `effectiveDateNote` TEXT NOT NULL, `scopeSummary` TEXT NOT NULL, `officialCommentHighlights` TEXT NOT NULL, `waSpecificDifferences` TEXT NOT NULL, `officialSourceUrl` TEXT NOT NULL, `waSourceUrl` TEXT NOT NULL, `versionNumber` INTEGER NOT NULL, `updatedAtMs` INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `legal_jurisdictions` (`stateCode` TEXT NOT NULL PRIMARY KEY, `stateName` TEXT NOT NULL, `statutoryCodification` TEXT NOT NULL, `ucc1FilingOffice` TEXT NOT NULL, `article6Status` TEXT NOT NULL, `article12Status` TEXT NOT NULL, `article12EffectiveDate` TEXT NOT NULL, `uetaAdopted` INTEGER NOT NULL, `keyVariations` TEXT NOT NULL, `primaryLegislatureUrl` TEXT NOT NULL, `updatedAtMs` INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `legal_cases` (`caseId` TEXT NOT NULL PRIMARY KEY, `sourceName` TEXT NOT NULL, `title` TEXT NOT NULL, `citation` TEXT NOT NULL, `jurisdiction` TEXT NOT NULL, `datePublished` TEXT NOT NULL, `excerpt` TEXT NOT NULL, `canonicalUrl` TEXT NOT NULL, `authorityTier` TEXT NOT NULL, `treatmentStatus` TEXT NOT NULL, `attorneyReviewNote` TEXT NOT NULL, `savedAtMs` INTEGER NOT NULL)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_legal_cases_canonicalUrl` ON `legal_cases` (`canonicalUrl`)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `legal_citations` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `citationText` TEXT NOT NULL, `sourceUrl` TEXT NOT NULL, `authorityTier` TEXT NOT NULL, `isHttps` INTEGER NOT NULL, `isAuthoritativeHost` INTEGER NOT NULL, `linkedCaseOrArticleId` TEXT NOT NULL, `verificationNote` TEXT NOT NULL, `verifiedAtMs` INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `knowledge_documents` (`docId` TEXT NOT NULL PRIMARY KEY, `subject` TEXT NOT NULL, `jurisdiction` TEXT NOT NULL, `title` TEXT NOT NULL, `contentSummary` TEXT NOT NULL, `sourceUrl` TEXT NOT NULL, `authorityTier` TEXT NOT NULL, `sha256Hash` TEXT NOT NULL, `versionNumber` INTEGER NOT NULL, `updatedAtMs` INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `learning_modules` (`moduleId` TEXT NOT NULL PRIMARY KEY, `subject` TEXT NOT NULL, `title` TEXT NOT NULL, `jurisdiction` TEXT NOT NULL, `caseStudySummary` TEXT NOT NULL, `practicalExercise` TEXT NOT NULL, `sourceCitation` TEXT NOT NULL, `sourceUrl` TEXT NOT NULL, `versionNumber` INTEGER NOT NULL, `bestScorePercent` INTEGER NOT NULL, `attemptsCount` INTEGER NOT NULL, `completed` INTEGER NOT NULL, `lastAttemptAtMs` INTEGER)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `learning_assessments` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `moduleId` TEXT NOT NULL, `scorePercent` INTEGER NOT NULL, `correctCount` INTEGER NOT NULL, `totalCount` INTEGER NOT NULL, `passed` INTEGER NOT NULL, `disclaimerAcknowledged` INTEGER NOT NULL, `timestampMs` INTEGER NOT NULL)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_learning_assessments_moduleId` ON `learning_assessments` (`moduleId`)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `business_entities` (`entityId` TEXT NOT NULL PRIMARY KEY, `legalName` TEXT NOT NULL, `entityType` TEXT NOT NULL, `jurisdictionState` TEXT NOT NULL, `registrationRef` TEXT NOT NULL, `status` TEXT NOT NULL, `notes` TEXT NOT NULL, `updatedAtMs` INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `business_metrics` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `entityId` TEXT NOT NULL, `metricCategory` TEXT NOT NULL, `metricLabel` TEXT NOT NULL, `valueCents` INTEGER NOT NULL, `isProjected` INTEGER NOT NULL, `periodLabel` TEXT NOT NULL, `evidenceNote` TEXT NOT NULL, `recordedAtMs` INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `collateral_assignments` (`assignmentId` TEXT NOT NULL PRIMARY KEY, `assetRefId` TEXT NOT NULL, `assetDescription` TEXT NOT NULL, `ownerName` TEXT NOT NULL, `ownershipEvidenceRef` TEXT NOT NULL, `securedPartyName` TEXT NOT NULL, `linkedInstrumentId` TEXT NOT NULL, `encumberedValueCents` INTEGER NOT NULL, `priorityRank` INTEGER NOT NULL, `juniorLienDisclosed` INTEGER NOT NULL, `jurisdictionState` TEXT NOT NULL, `status` TEXT NOT NULL, `releaseApprover` TEXT, `releaseRationale` TEXT, `auditDigest` TEXT NOT NULL, `createdAtMs` INTEGER NOT NULL, `updatedAtMs` INTEGER NOT NULL)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_collateral_assignments_assetRefId` ON `collateral_assignments` (`assetRefId`)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `security_interests` (`interestId` TEXT NOT NULL PRIMARY KEY, `assignmentId` TEXT NOT NULL, `debtorLegalName` TEXT NOT NULL, `securedPartyName` TEXT NOT NULL, `debtorLocationState` TEXT NOT NULL, `collateralDescription` TEXT NOT NULL, `debtorAuthorizationRef` TEXT NOT NULL, `securityAgreementSigned` INTEGER NOT NULL, `perfectionMethod` TEXT NOT NULL, `externalFilingNumber` TEXT NOT NULL, `isLegallyPerfectedExternal` INTEGER NOT NULL, `filedAtMs` INTEGER, `lapseDateMs` INTEGER, `noticeText` TEXT NOT NULL, `createdAtMs` INTEGER NOT NULL)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_security_interests_assignmentId` ON `security_interests` (`assignmentId`)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `lien_records` (`lienId` TEXT NOT NULL PRIMARY KEY, `assetRefId` TEXT NOT NULL, `jurisdictionState` TEXT NOT NULL, `searchOffice` TEXT NOT NULL, `filingNumber` TEXT NOT NULL, `claimantName` TEXT NOT NULL, `claimAmountCents` INTEGER NOT NULL, `priorityNote` TEXT NOT NULL, `status` TEXT NOT NULL, `verifiedBy` TEXT NOT NULL, `searchedAtMs` INTEGER NOT NULL)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_lien_records_assetRefId` ON `lien_records` (`assetRefId`)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `compliance_checks` (`checkId` TEXT NOT NULL PRIMARY KEY, `targetLabel` TEXT NOT NULL, `jurisdictionState` TEXT NOT NULL, `overallDecision` TEXT NOT NULL, `passCount` INTEGER NOT NULL, `warnCount` INTEGER NOT NULL, `blockCount` INTEGER NOT NULL, `summaryDetail` TEXT NOT NULL, `auditDigest` TEXT NOT NULL, `timestampMs` INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `authorization_records` (`authId` TEXT NOT NULL PRIMARY KEY, `targetType` TEXT NOT NULL, `targetId` TEXT NOT NULL, `decision` TEXT NOT NULL, `approverName` TEXT NOT NULL, `rationale` TEXT NOT NULL, `auditDigest` TEXT NOT NULL, `timestampMs` INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `autonomous_tasks` (`taskId` TEXT NOT NULL PRIMARY KEY, `title` TEXT NOT NULL, `actionClass` TEXT NOT NULL, `targetSystem` TEXT NOT NULL, `summary` TEXT NOT NULL, `requiresHumanApproval` INTEGER NOT NULL, `approvalStatus` TEXT NOT NULL, `executionStatus` TEXT NOT NULL, `approverName` TEXT, `approvalRationale` TEXT, `outputEvidence` TEXT NOT NULL, `createdAtMs` INTEGER NOT NULL, `updatedAtMs` INTEGER NOT NULL)")
            }
        }

        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `rev_products` (`productId` TEXT NOT NULL PRIMARY KEY, `sku` TEXT NOT NULL, `businessUnit` TEXT NOT NULL, `name` TEXT NOT NULL, `tierLabel` TEXT NOT NULL, `verticalFocus` TEXT NOT NULL, `billingInterval` TEXT NOT NULL, `priceCents` INTEGER NOT NULL, `setupFeeCents` INTEGER NOT NULL, `summary` TEXT NOT NULL, `deliverablesPipe` TEXT NOT NULL, `isActive` INTEGER NOT NULL, `createdAtMs` INTEGER NOT NULL, `updatedAtMs` INTEGER NOT NULL)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_rev_products_sku` ON `rev_products` (`sku`)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `rev_customers` (`customerId` TEXT NOT NULL PRIMARY KEY, `businessName` TEXT NOT NULL, `contactName` TEXT NOT NULL, `email` TEXT NOT NULL, `phone` TEXT NOT NULL, `vertical` TEXT NOT NULL, `cityState` TEXT NOT NULL, `status` TEXT NOT NULL, `notes` TEXT NOT NULL, `createdAtMs` INTEGER NOT NULL, `updatedAtMs` INTEGER NOT NULL)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_rev_customers_email` ON `rev_customers` (`email`)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `rev_leads` (`leadId` TEXT NOT NULL PRIMARY KEY, `businessName` TEXT NOT NULL, `contactName` TEXT NOT NULL, `email` TEXT NOT NULL, `phone` TEXT NOT NULL, `vertical` TEXT NOT NULL, `sourceChannel` TEXT NOT NULL, `interestedSku` TEXT NOT NULL, `estimatedValueCents` INTEGER NOT NULL, `stage` TEXT NOT NULL, `lastAiResponseDraft` TEXT NOT NULL, `followUpCount` INTEGER NOT NULL, `nextFollowUpAtMs` INTEGER, `convertedCustomerId` TEXT, `notes` TEXT NOT NULL, `createdAtMs` INTEGER NOT NULL, `updatedAtMs` INTEGER NOT NULL)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_rev_leads_stage` ON `rev_leads` (`stage`)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `rev_appointments` (`appointmentId` TEXT NOT NULL PRIMARY KEY, `leadOrCustomerId` TEXT NOT NULL, `businessName` TEXT NOT NULL, `contactName` TEXT NOT NULL, `topic` TEXT NOT NULL, `scheduledLabel` TEXT NOT NULL, `scheduledAtMs` INTEGER NOT NULL, `status` TEXT NOT NULL, `reminderSent` INTEGER NOT NULL, `notes` TEXT NOT NULL, `createdAtMs` INTEGER NOT NULL)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_rev_appointments_leadOrCustomerId` ON `rev_appointments` (`leadOrCustomerId`)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `rev_orders` (`orderId` TEXT NOT NULL PRIMARY KEY, `idempotencyKey` TEXT NOT NULL, `invoiceNumber` TEXT NOT NULL, `linkedFinanceInvoiceId` INTEGER NOT NULL, `customerId` TEXT NOT NULL, `customerName` TEXT NOT NULL, `customerEmail` TEXT NOT NULL, `productId` TEXT NOT NULL, `productName` TEXT NOT NULL, `quantity` INTEGER NOT NULL, `subtotalCents` INTEGER NOT NULL, `setupFeeCents` INTEGER NOT NULL, `totalCents` INTEGER NOT NULL, `currency` TEXT NOT NULL, `paymentMode` TEXT NOT NULL, `status` TEXT NOT NULL, `checkoutUrl` TEXT NOT NULL, `createdAtMs` INTEGER NOT NULL, `paidAtMs` INTEGER)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_rev_orders_idempotencyKey` ON `rev_orders` (`idempotencyKey`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_rev_orders_customerId` ON `rev_orders` (`customerId`)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `rev_subscriptions` (`subscriptionId` TEXT NOT NULL PRIMARY KEY, `customerId` TEXT NOT NULL, `customerName` TEXT NOT NULL, `productId` TEXT NOT NULL, `productName` TEXT NOT NULL, `billingInterval` TEXT NOT NULL, `priceCents` INTEGER NOT NULL, `paymentMode` TEXT NOT NULL, `status` TEXT NOT NULL, `externalSubRef` TEXT NOT NULL, `nextBillingAtMs` INTEGER NOT NULL, `createdAtMs` INTEGER NOT NULL, `updatedAtMs` INTEGER NOT NULL)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_rev_subscriptions_customerId` ON `rev_subscriptions` (`customerId`)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `rev_payments` (`paymentId` TEXT NOT NULL PRIMARY KEY, `receiptNumber` TEXT NOT NULL, `orderId` TEXT NOT NULL, `customerId` TEXT NOT NULL, `customerName` TEXT NOT NULL, `providerType` TEXT NOT NULL, `providerTxRef` TEXT NOT NULL, `webhookEventId` TEXT NOT NULL, `paymentMode` TEXT NOT NULL, `grossAmountCents` INTEGER NOT NULL, `processingFeeCents` INTEGER NOT NULL, `netAmountCents` INTEGER NOT NULL, `currency` TEXT NOT NULL, `status` TEXT NOT NULL, `postedToVault` INTEGER NOT NULL, `approverName` TEXT NOT NULL, `receiptDigestSha256` TEXT NOT NULL, `receiptBody` TEXT NOT NULL, `capturedAtMs` INTEGER NOT NULL)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_rev_payments_webhookEventId` ON `rev_payments` (`webhookEventId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_rev_payments_orderId` ON `rev_payments` (`orderId`)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `rev_refunds` (`refundId` TEXT NOT NULL PRIMARY KEY, `paymentId` TEXT NOT NULL, `orderId` TEXT NOT NULL, `amountCents` INTEGER NOT NULL, `paymentMode` TEXT NOT NULL, `reason` TEXT NOT NULL, `status` TEXT NOT NULL, `approverName` TEXT, `approvalRationale` TEXT, `auditDigest` TEXT NOT NULL, `createdAtMs` INTEGER NOT NULL, `decidedAtMs` INTEGER)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_rev_refunds_paymentId` ON `rev_refunds` (`paymentId`)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `rev_support_tickets` (`ticketId` TEXT NOT NULL PRIMARY KEY, `customerId` TEXT NOT NULL, `customerName` TEXT NOT NULL, `subject` TEXT NOT NULL, `description` TEXT NOT NULL, `priority` TEXT NOT NULL, `status` TEXT NOT NULL, `resolutionNote` TEXT NOT NULL, `createdAtMs` INTEGER NOT NULL, `updatedAtMs` INTEGER NOT NULL)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_rev_support_tickets_customerId` ON `rev_support_tickets` (`customerId`)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `rev_webhook_events` (`eventId` TEXT NOT NULL PRIMARY KEY, `provider` TEXT NOT NULL, `eventType` TEXT NOT NULL, `signatureVerified` INTEGER NOT NULL, `payloadSha256` TEXT NOT NULL, `processingResult` TEXT NOT NULL, `receivedAtMs` INTEGER NOT NULL)")
            }
        }

        fun getInstance(context: Context): AnikaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AnikaDatabase::class.java,
                    "anika_nexus.db"
                )
                    .addMigrations(MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10)
                    .fallbackToDestructiveMigration(dropAllTables = false)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
