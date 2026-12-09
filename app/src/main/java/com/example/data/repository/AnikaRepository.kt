package com.example.data.repository

import com.example.data.local.AiChatMessageEntity
import com.example.data.local.AnikaDatabase
import com.example.data.local.AssetEntity
import com.example.data.local.AuditLogEntity
import com.example.data.local.FinanceBudgetEntity
import com.example.data.local.FinanceInvoiceEntity
import com.example.data.local.FinanceLedgerEntryEntity
import com.example.data.local.PhoneDispatchLogEntity
import com.example.data.local.RpcHealthMetricEntity
import com.example.data.local.SolidityContractEntity
import com.example.data.local.TrackedTransactionEntity
import com.example.data.local.VerificationLogEntity
import com.example.data.local.WorkspaceProjectEntity
import com.example.domain.AnikaConstants
import com.example.domain.AssetDigestUtils
import com.example.domain.AssetPreFlightValidator
import com.example.domain.AssetValidationItem
import com.example.domain.AssetValidationScanner
import com.example.domain.FinanceDepartmentEngine
import com.example.domain.FinanceEntryStatus
import com.example.domain.FinanceEntryType
import com.example.domain.FinanceInvoiceStatus
import com.example.domain.BaseBlockSummary
import com.example.domain.BaseExecuteLedgerEntry
import com.example.domain.BaseExecuteToLedgerHandler
import com.example.domain.BaseNetworkEnvironment
import com.example.domain.BatchAddressAuditItem
import com.example.domain.BulkCatalogImportResult
import com.example.domain.BytecodeAnalysisReport
import com.example.domain.DoubleEntryJournalPlan
import com.example.domain.Erc20InspectionSnapshot
import com.example.domain.FounderSovereignPresets
import com.example.domain.SunoCatalogBulkImporter
import com.example.domain.TxHashValidator
import com.example.network.BaseMainnetRpcClient
import com.example.network.ContractInspectionResult
import com.example.network.NetworkStatusSnapshot
import com.example.network.WalletChainSnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import java.math.BigDecimal

class AnikaRepository(
    database: AnikaDatabase,
    private val rpcClient: BaseMainnetRpcClient = BaseMainnetRpcClient(database.rpcHealthMetricDao()),
    private val pollBackoffMs: List<Long> = AnikaConstants.RECEIPT_POLL_BACKOFF_MS,
    private val onAuditFileAppend: ((category: String, action: String, detail: String, severity: String) -> Unit)? = null
) {
    private val assetDao = database.assetDao()
    private val txDao = database.trackedTransactionDao()
    private val logDao = database.verificationLogDao()
    private val rpcHealthDao = database.rpcHealthMetricDao()
    private val phoneDao = database.phoneDispatchLogDao()
    private val aiChatDao = database.aiChatMessageDao()
    private val projectDao = database.workspaceProjectDao()
    private val contractDao = database.solidityContractDao()
    private val auditLogDao = database.auditLogDao()
    private val financeLedgerDao = database.financeLedgerDao()
    private val financeInvoiceDao = database.financeInvoiceDao()
    private val financeBudgetDao = database.financeBudgetDao()

    val assets: Flow<List<AssetEntity>> = assetDao.observeAll()
    val transactions: Flow<List<TrackedTransactionEntity>> = txDao.observeAll()
    val verificationLogs: Flow<List<VerificationLogEntity>> = logDao.observeAll()
    val rpcHealthMetrics: Flow<List<RpcHealthMetricEntity>> = rpcHealthDao.observeAll()
    val phoneDispatchLogs: Flow<List<PhoneDispatchLogEntity>> = phoneDao.observeAll()
    val aiChatMessages: Flow<List<AiChatMessageEntity>> = aiChatDao.observeAll()
    val workspaceProjects: Flow<List<WorkspaceProjectEntity>> = projectDao.observeAll()
    val solidityContracts: Flow<List<SolidityContractEntity>> = contractDao.observeAll()
    val auditLogs: Flow<List<AuditLogEntity>> = auditLogDao.observeAll()
    val financeLedgerEntries: Flow<List<FinanceLedgerEntryEntity>> = financeLedgerDao.observeAll()
    val financeInvoices: Flow<List<FinanceInvoiceEntity>> = financeInvoiceDao.observeAll()
    val financeBudgets: Flow<List<FinanceBudgetEntity>> = financeBudgetDao.observeAll()

    suspend fun registerAsset(
        title: String,
        category: String,
        valuationUsd: Double,
        tokenSymbol: String,
        tokenSupply: Double,
        tokenUnitPriceUsd: Double
    ): Result<Long> {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) {
            return Result.failure(IllegalArgumentException("Asset title cannot be blank."))
        }
        if (!valuationUsd.isFinite() || valuationUsd < 0.0) {
            return Result.failure(IllegalArgumentException("Valuation USD must be a finite number >= 0."))
        }
        if (!tokenSupply.isFinite() || tokenSupply < 0.0) {
            return Result.failure(IllegalArgumentException("tokenSupply must be a finite number >= 0."))
        }
        if (!tokenUnitPriceUsd.isFinite() || tokenUnitPriceUsd < 0.0) {
            return Result.failure(IllegalArgumentException("tokenUnitPriceUSD must be a finite number >= 0."))
        }
        val cleanSymbol = tokenSymbol.trim().uppercase()
        val tokenValueUsd = tokenSupply * tokenUnitPriceUsd
        val digest = AssetDigestUtils.computeAssetDigest(
            title = cleanTitle,
            tokenSymbol = cleanSymbol,
            tokenSupply = tokenSupply,
            tokenUnitPriceUsd = tokenUnitPriceUsd,
            valuationUsd = valuationUsd
        )
        val entity = AssetEntity(
            title = cleanTitle,
            category = category.trim().ifBlank { "Intellectual Property" },
            valuationUsd = valuationUsd,
            tokenSymbol = cleanSymbol,
            tokenSupply = tokenSupply,
            tokenUnitPriceUsd = tokenUnitPriceUsd,
            tokenValueUsd = tokenValueUsd,
            sha256Digest = digest,
            isAnchored = false
        )
        return Result.success(assetDao.insert(entity))
    }

    suspend fun loadFounderPresetsIfEmpty(): Int {
        val existing = assetDao.getAllOnce()
        if (existing.isNotEmpty()) return 0
        val presets = FounderSovereignPresets.buildPresetAssets()
        assetDao.insertAll(presets)
        return presets.size
    }

    suspend fun deleteAsset(id: Long) {
        assetDao.deleteById(id)
    }

    /**
     * Read-only advisory metadata inspection for a registered asset.
     * Never blocks Base Mainnet transaction submission, receipt capture, or confirmation.
     */
    suspend fun inspectAssetMetadataAdvisory(assetId: Long): Result<AssetValidationItem> {
        val asset = assetDao.getById(assetId)
            ?: return Result.failure(IllegalArgumentException("Asset #$assetId not found in registry."))
        return Result.success(AssetValidationScanner.assessAdvisory(asset))
    }

    suspend fun estimateRegisterAssetGas(
        calldata: String,
        targetContractAddress: String = AnikaConstants.GARCIA_CONTRACT_ADDRESS,
        fromAddress: String? = null
    ): Result<Long> {
        return rpcClient.estimateCallGas(
            toAddress = targetContractAddress,
            dataHex = calldata,
            fromAddress = fromAddress
        )
    }

    suspend fun updateAssetTokenValuation(
        assetId: Long,
        tokenSymbol: String,
        tokenSupply: Double,
        tokenUnitPriceUsd: Double
    ): Result<AssetEntity> {
        val existing = assetDao.getById(assetId)
            ?: return Result.failure(IllegalArgumentException("Asset #$assetId not found."))
        if (!tokenSupply.isFinite() || tokenSupply < 0.0) {
            return Result.failure(IllegalArgumentException("tokenSupply must be a finite number >= 0."))
        }
        if (!tokenUnitPriceUsd.isFinite() || tokenUnitPriceUsd < 0.0) {
            return Result.failure(IllegalArgumentException("tokenUnitPriceUSD must be a finite number >= 0."))
        }
        val cleanSymbol = tokenSymbol.trim().uppercase()
        val tokenValueUsd = tokenSupply * tokenUnitPriceUsd
        val digest = AssetDigestUtils.computeAssetDigest(
            title = existing.title,
            tokenSymbol = cleanSymbol,
            tokenSupply = tokenSupply,
            tokenUnitPriceUsd = tokenUnitPriceUsd,
            valuationUsd = existing.valuationUsd
        )
        assetDao.updateTokenValuation(
            id = assetId,
            tokenSymbol = cleanSymbol,
            tokenSupply = tokenSupply,
            tokenUnitPriceUsd = tokenUnitPriceUsd,
            tokenValueUsd = tokenValueUsd,
            sha256Digest = digest
        )
        return Result.success(
            existing.copy(
                tokenSymbol = cleanSymbol,
                tokenSupply = tokenSupply,
                tokenUnitPriceUsd = tokenUnitPriceUsd,
                tokenValueUsd = tokenValueUsd,
                sha256Digest = digest
            )
        )
    }

    /**
     * Captures a send-time tx hash immediately into Room (never re-derived later).
     * Keeps Coinbase UUIDs separate from Base 0x hashes.
     * If send-time hash is missing, flags it explicitly as "hash missing at capture".
     */
    suspend fun captureTransactionAndPoll(
        sendTimeTxHash: String?,
        coinbaseTxId: String?,
        targetAddress: String,
        assetId: Long?,
        note: String,
        pollingScope: CoroutineScope
    ): TrackedTransactionEntity {
        val cleanHash = sendTimeTxHash?.trim().orEmpty()
        val cleanCoinbaseId = coinbaseTxId?.trim()?.takeIf { it.isNotEmpty() }
        val hasValidHash = TxHashValidator.isValidBaseTxHash(cleanHash)

        // Duplicate transaction protection: reuse existing row for the same Base 0x hash + assetId.
        if (hasValidHash) {
            val existing = txDao.findByHashAndAsset(cleanHash, assetId)
            if (existing != null) {
                logDao.insert(
                    VerificationLogEntity(
                        inputHash = cleanHash,
                        rpcEndpoint = "local://duplicate-tx-guard",
                        rawResponse = "{\"duplicate\":true,\"existingTxId\":${existing.id},\"status\":\"${existing.status}\"}",
                        missReason = "Duplicate transaction hash already recorded (status=${existing.status}); returning existing entry.",
                        isSuccess = true
                    )
                )
                if (existing.status == "PENDING") {
                    pollingScope.launch {
                        pollReceiptWithBackoff(existing)
                    }
                }
                return existing
            }
        }

        val storedHash = if (hasValidHash) cleanHash else AnikaConstants.HASH_MISSING_SENTINEL
        val initialStatus = if (hasValidHash) "PENDING" else "HASH_MISSING"

        val entity = TrackedTransactionEntity(
            txHash = storedHash,
            coinbaseTxId = cleanCoinbaseId,
            chainId = AnikaConstants.BASE_CHAIN_ID,
            targetAddress = targetAddress.trim().ifBlank { AnikaConstants.FOUNDER_WALLET_ADDRESS },
            assetId = assetId,
            note = note.trim(),
            status = initialStatus,
            receiptBlock = null
        )
        val rowId = txDao.insert(entity)
        val saved = entity.copy(id = rowId)

        if (hasValidHash) {
            pollingScope.launch {
                pollReceiptWithBackoff(saved)
            }
        } else {
            logDao.insert(
                VerificationLogEntity(
                    inputHash = cleanHash.ifBlank { "<empty>" },
                    rpcEndpoint = "local://capture-guard",
                    rawResponse = "{\"error\":\"${AnikaConstants.HASH_MISSING_SENTINEL}\"}",
                    missReason = AnikaConstants.HASH_MISSING_SENTINEL,
                    isSuccess = false
                )
            )
        }
        return saved
    }

    suspend fun pollReceiptWithBackoff(tx: TrackedTransactionEntity) {
        for (delayMs in pollBackoffMs) {
            val call = rpcClient.fetchTransactionReceipt(tx.txHash)
            val parsed = rpcClient.parseReceipt(tx.txHash, call)
            val missReason = when {
                parsed != null -> null
                call.missReason != null -> call.missReason
                else -> "Receipt null (pending in Base L2 mempool)"
            }
            logDao.insert(
                VerificationLogEntity(
                    inputHash = tx.txHash,
                    rpcEndpoint = call.endpointUrl,
                    rawResponse = call.rawResponse,
                    missReason = missReason,
                    isSuccess = parsed != null
                )
            )

            if (parsed != null) {
                val finalStatus = when (parsed.statusHex) {
                    "0x1" -> "CONFIRMED"
                    "0x0" -> "REVERTED"
                    else -> "CONFIRMED"
                }
                txDao.updateReceiptStatus(tx.id, finalStatus, parsed.blockNumber)
                if (finalStatus == "CONFIRMED") {
                    if (tx.assetId != null) {
                        // On-chain confirmation (0x1) always records the anchor; metadata validation is advisory only.
                        assetDao.markAnchored(tx.assetId, tx.txHash, parsed.blockNumber)
                        val anchoredAsset = assetDao.getById(tx.assetId)
                        if (anchoredAsset != null) {
                            val advisory = AssetValidationScanner.assessAdvisory(anchoredAsset)
                            if (!advisory.isMetadataComplete) {
                                logDao.insert(
                                    VerificationLogEntity(
                                        inputHash = tx.txHash,
                                        rpcEndpoint = "local://advisory-metadata-audit",
                                        rawResponse = "{\"advisory\":true,\"anchored\":true,\"assetId\":${tx.assetId},\"missingFields\":\"${advisory.missingOrInvalidFields.joinToString(",")}\"}",
                                        missReason = "Advisory: asset anchored on Base 8453 with incomplete metadata (${advisory.missingOrInvalidFields.joinToString(", ")}).",
                                        isSuccess = true
                                    )
                                )
                            }
                        }
                    } else if (tx.note.contains("batch", ignoreCase = true)) {
                        val pending = assetDao.getAllOnce().filter { !it.isAnchored }
                        val warnedCount = pending.count { !AssetValidationScanner.assessAdvisory(it).isMetadataComplete }
                        pending.forEach { candidate ->
                            assetDao.markAnchored(candidate.id, tx.txHash, parsed.blockNumber)
                        }
                        if (warnedCount > 0) {
                            logDao.insert(
                                VerificationLogEntity(
                                    inputHash = tx.txHash,
                                    rpcEndpoint = "local://advisory-metadata-audit",
                                    rawResponse = "{\"advisory\":true,\"anchoredBatchCount\":${pending.size},\"withMetadataWarnings\":$warnedCount}",
                                    missReason = "Advisory: batch receipt anchored ${pending.size} asset(s); $warnedCount have incomplete token metadata.",
                                    isSuccess = true
                                )
                            )
                        }
                    }
                }
                return
            }
            delay(delayMs)
        }
    }

    /**
     * Strict verify_base_transaction implementation:
     * Rejects anything not 66 chars starting with 0x, naming the bad input,
     * and logs every verification call (success or failure) to Room.
     */
    suspend fun verifyBaseTransaction(rawInput: String): Result<VerificationLogEntity> {
        val validated = TxHashValidator.validateForVerification(rawInput)
        if (validated.isFailure) {
            val errorMsg = validated.exceptionOrNull()?.message
                ?: "Invalid Base transaction hash '$rawInput'"
            val entry = VerificationLogEntity(
                inputHash = rawInput.trim().ifEmpty { "<empty>" },
                rpcEndpoint = "local://strict-validator",
                rawResponse = "{\"validationError\":\"$errorMsg\"}",
                missReason = errorMsg,
                isSuccess = false
            )
            val id = logDao.insert(entry)
            return Result.failure(IllegalArgumentException(errorMsg))
        }

        val txHash = validated.getOrThrow()
        val receiptCall = rpcClient.fetchTransactionReceipt(txHash)
        val parsedReceipt = rpcClient.parseReceipt(txHash, receiptCall)

        if (parsedReceipt != null) {
            val statusLabel = if (parsedReceipt.statusHex == "0x0") "REVERTED" else "CONFIRMED"
            val entry = VerificationLogEntity(
                inputHash = txHash,
                rpcEndpoint = parsedReceipt.endpointUsed,
                rawResponse = parsedReceipt.rawResponse,
                missReason = if (statusLabel == "REVERTED") "Receipt status 0x0 (Reverted)" else null,
                isSuccess = statusLabel == "CONFIRMED"
            )
            val id = logDao.insert(entry)
            return Result.success(entry.copy(id = id))
        }

        val txCall = rpcClient.fetchTransactionByHash(txHash)
        val mempoolObj = txCall.jsonResult?.optJSONObject("result")
        val miss = if (mempoolObj != null) {
            "Indexed in mempool, awaiting block receipt"
        } else {
            txCall.missReason ?: "Not indexed on public Base Mainnet RPC"
        }
        val entry = VerificationLogEntity(
            inputHash = txHash,
            rpcEndpoint = txCall.endpointUrl,
            rawResponse = txCall.rawResponse,
            missReason = miss,
            isSuccess = false
        )
        val id = logDao.insert(entry)
        return Result.success(entry.copy(id = id))
    }

    suspend fun clearVerificationLogs() {
        logDao.clearAll()
    }

    suspend fun pingAllRpcNodes(): List<RpcHealthMetricEntity> =
        rpcClient.pingAllEndpointsAndPersist()

    suspend fun fetchWalletSnapshot(address: String): Result<WalletChainSnapshot> =
        rpcClient.fetchWalletSnapshot(address)

    suspend fun inspectContract(label: String, address: String): Result<ContractInspectionResult> =
        rpcClient.inspectContractCode(label, address)

    suspend fun estimateFactoryDeployment(fromAddress: String) =
        rpcClient.estimateFactoryDeployment(fromAddress)

    suspend fun recordPhoneDispatch(
        dialedNumber: String,
        extensionLabel: String,
        actionType: String,
        notes: String = "",
        aiRoutingSummary: String? = null,
        priority: String = "STANDARD"
    ): Long {
        return phoneDao.insert(
            PhoneDispatchLogEntity(
                dialedNumber = dialedNumber.trim(),
                extensionLabel = extensionLabel.trim(),
                actionType = actionType,
                notes = notes.trim(),
                aiRoutingSummary = aiRoutingSummary,
                priority = priority
            )
        )
    }

    suspend fun clearPhoneDispatches() {
        phoneDao.clearAll()
    }

    /**
     * Single-pass append for normalized `base_execute_to_ledger` outputs.
     * No spend caps and no timer/polling loops.
     */
    suspend fun appendSinglePassLedgerEntry(entry: BaseExecuteLedgerEntry): TrackedTransactionEntity {
        val entity = BaseExecuteToLedgerHandler.toTrackedTransactionEntity(entry)
        val rowId = txDao.insert(entity)
        return entity.copy(id = rowId)
    }

    suspend fun executeEthCall(
        toAddress: String,
        dataHex: String,
        fromAddress: String? = null
    ): Result<Pair<String, String>> = rpcClient.executeEthCall(toAddress, dataHex, fromAddress)

    suspend fun estimateCallGas(
        toAddress: String,
        dataHex: String,
        fromAddress: String? = null
    ): Result<Long> = rpcClient.estimateCallGas(toAddress, dataHex, fromAddress)

    suspend fun inspectErc20Token(
        contractAddress: String,
        holderAddress: String
    ): Result<Erc20InspectionSnapshot> = rpcClient.inspectErc20Token(contractAddress, holderAddress)

    suspend fun fetchLatestBaseBlockSummary(): Result<BaseBlockSummary> =
        rpcClient.fetchLatestBaseBlockSummary()

    suspend fun fetchRawContractBytecode(address: String): Result<BytecodeAnalysisReport> =
        rpcClient.fetchRawContractBytecode(address)

    suspend fun auditBatchAddressesAndTxHashes(inputs: List<String>): List<BatchAddressAuditItem> =
        rpcClient.auditBatchAddressesAndTxHashes(inputs)

    suspend fun restoreAssetsFromBackup(
        records: List<com.example.domain.RoomBackupAssetRecord>
    ): Int {
        if (records.isEmpty()) return 0
        val existing = assetDao.getAllOnce()
        val existingKeys = existing.map { "${it.tokenSymbol.uppercase()}:${it.sha256Digest}" }.toSet()
        var restored = 0
        for (rec in records) {
            val symbol = rec.tokenSymbol.trim().uppercase()
            if (symbol.isEmpty() || rec.title.isBlank()) continue
            val key = "$symbol:${rec.sha256Digest}"
            if (key !in existingKeys) {
                assetDao.insert(
                    AssetEntity(
                        title = rec.title.trim(),
                        category = rec.category.ifBlank { "Intellectual Property" },
                        valuationUsd = rec.valuationUsd.coerceAtLeast(0.0),
                        tokenSymbol = symbol,
                        tokenSupply = rec.tokenSupply.coerceAtLeast(1.0),
                        tokenUnitPriceUsd = rec.tokenUnitPriceUsd.coerceAtLeast(0.01),
                        tokenValueUsd = rec.tokenSupply.coerceAtLeast(1.0) * rec.tokenUnitPriceUsd.coerceAtLeast(0.01),
                        sha256Digest = rec.sha256Digest.ifBlank {
                            AssetDigestUtils.computeAssetDigest(
                                title = rec.title,
                                tokenSymbol = symbol,
                                tokenSupply = rec.tokenSupply,
                                tokenUnitPriceUsd = rec.tokenUnitPriceUsd,
                                valuationUsd = rec.valuationUsd
                            )
                        },
                        isAnchored = rec.isAnchored,
                        anchorTxHash = rec.anchorTxHash
                    )
                )
                restored++
            }
        }
        return restored
    }

    suspend fun getAiChatHistoryChronological(): List<AiChatMessageEntity> =
        aiChatDao.getAllChronological()

    suspend fun saveAiChatMessage(
        modeId: String,
        modeLabel: String,
        role: String,
        content: String,
        modelUsed: String
    ): Long = aiChatDao.insert(
        AiChatMessageEntity(
            modeId = modeId,
            modeLabel = modeLabel,
            role = role,
            content = content,
            modelUsed = modelUsed
        )
    )

    suspend fun clearAiChatHistory() {
        aiChatDao.clearAll()
    }

    suspend fun saveWorkspaceProject(
        name: String,
        moduleType: String,
        targetNetwork: String,
        notes: String
    ): Long = projectDao.insert(
        WorkspaceProjectEntity(
            name = name.trim(),
            moduleType = moduleType.trim(),
            targetNetwork = targetNetwork.trim(),
            notes = notes.trim()
        )
    )

    suspend fun deleteWorkspaceProject(id: Long) {
        projectDao.deleteById(id)
    }

    suspend fun saveSolidityContractDraft(
        name: String,
        chainId: Long,
        sourceCode: String,
        abiJson: String
    ): Long = contractDao.insert(
        SolidityContractEntity(
            name = name.trim(),
            networkChainId = chainId,
            sourceCode = sourceCode,
            abiJson = abiJson
        )
    )

    suspend fun deleteSolidityContractDraft(id: Long) {
        contractDao.deleteById(id)
    }

    suspend fun logAuditEvent(
        category: String,
        action: String,
        detail: String,
        severity: String = "INFO"
    ): Long {
        onAuditFileAppend?.invoke(category, action, detail, severity)
        return auditLogDao.insert(
            AuditLogEntity(
                category = category,
                action = action,
                detail = detail,
                severity = severity
            )
        )
    }

    suspend fun clearAuditLogs() {
        auditLogDao.clearAll()
    }

    suspend fun fetchNetworkStatus(network: BaseNetworkEnvironment): Result<NetworkStatusSnapshot> =
        rpcClient.fetchNetworkStatus(network)

    suspend fun inspectContractOnNetwork(
        network: BaseNetworkEnvironment,
        address: String
    ): Result<ContractInspectionResult> =
        rpcClient.inspectContractOnNetwork(network, address)

    suspend fun executeEthCallOnNetwork(
        network: BaseNetworkEnvironment,
        toAddress: String,
        dataHex: String,
        fromAddress: String? = null
    ): Result<Pair<String, String>> =
        rpcClient.executeEthCallOnNetwork(network, toAddress, dataHex, fromAddress)

    suspend fun estimateDeployGasOnNetwork(
        network: BaseNetworkEnvironment,
        bytecodeHex: String,
        fromAddress: String? = null
    ): Result<Pair<Long, BigDecimal>> =
        rpcClient.estimateDeployGasOnNetwork(network, bytecodeHex, fromAddress)

    suspend fun seedBaselineFinanceIfEmpty(): Pair<Int, Int> {
        val existingBudgets = financeBudgetDao.getAllOnce()
        val existingEntries = financeLedgerDao.getAllOnce()
        var seededBudgets = 0
        var seededEntries = 0
        if (existingBudgets.isEmpty()) {
            val budgets = FinanceDepartmentEngine.buildBaselineBudgets()
            financeBudgetDao.insertAll(budgets)
            seededBudgets = budgets.size
        }
        if (existingEntries.isEmpty()) {
            val entries = FinanceDepartmentEngine.buildBaselineLedgerEntries()
            financeLedgerDao.insertAll(entries)
            seededEntries = entries.size
        }
        if (seededBudgets > 0 || seededEntries > 0) {
            logAuditEvent(
                category = "FINANCE",
                action = "SEED_BASELINE_FINANCE",
                detail = "Initialized $seededBudgets corporate budgets and $seededEntries baseline general ledger entries"
            )
        }
        return seededBudgets to seededEntries
    }

    suspend fun addFinanceLedgerEntry(
        entryType: FinanceEntryType,
        accountCode: String,
        accountName: String,
        department: String,
        counterparty: String,
        amountUsd: Double,
        memo: String,
        referenceCode: String,
        status: FinanceEntryStatus = FinanceEntryStatus.POSTED
    ): Result<Long> {
        if (amountUsd <= 0.0 || amountUsd.isNaN() || amountUsd.isInfinite()) {
            return Result.failure(IllegalArgumentException("Amount must be greater than $0.00"))
        }
        val cleanCounterparty = counterparty.trim()
        if (cleanCounterparty.isBlank()) {
            return Result.failure(IllegalArgumentException("Counterparty / payee name is required"))
        }
        val rowId = financeLedgerDao.insert(
            FinanceLedgerEntryEntity(
                entryType = entryType.name,
                accountCode = accountCode.trim().ifBlank { "5200" },
                accountName = accountName.trim().ifBlank { "Corporate Operating Entry" },
                department = department.trim().ifBlank { "Executive & G&A Treasury" },
                counterparty = cleanCounterparty,
                amountUsd = amountUsd,
                memo = memo.trim(),
                referenceCode = referenceCode.trim(),
                status = status.name
            )
        )
        logAuditEvent(
            category = "FINANCE",
            action = "LEDGER_${entryType.name}",
            detail = "$cleanCounterparty · ${entryType.name} $${String.format(java.util.Locale.US, "%.2f", amountUsd)} [$department]"
        )
        return Result.success(rowId)
    }

    suspend fun updateFinanceLedgerStatus(id: Long, status: FinanceEntryStatus) {
        financeLedgerDao.updateStatus(id, status.name)
        logAuditEvent(
            category = "FINANCE",
            action = "LEDGER_STATUS",
            detail = "Ledger entry #$id updated to ${status.name}"
        )
    }

    suspend fun deleteFinanceLedgerEntry(id: Long) {
        financeLedgerDao.deleteById(id)
        logAuditEvent(
            category = "FINANCE",
            action = "LEDGER_DELETE",
            detail = "Deleted general ledger entry #$id",
            severity = "WARN"
        )
    }

    suspend fun createFinanceInvoice(
        clientName: String,
        clientEmail: String,
        department: String,
        lineItemDescription: String,
        subtotalUsd: Double,
        taxRatePct: Double,
        paymentTerms: String
    ): Result<FinanceInvoiceEntity> {
        val cleanClient = clientName.trim()
        val cleanDesc = lineItemDescription.trim()
        if (cleanClient.isBlank()) {
            return Result.failure(IllegalArgumentException("Client name is required"))
        }
        if (cleanDesc.isBlank()) {
            return Result.failure(IllegalArgumentException("Line item description is required"))
        }
        if (subtotalUsd <= 0.0 || subtotalUsd.isNaN() || subtotalUsd.isInfinite()) {
            return Result.failure(IllegalArgumentException("Invoice subtotal must be greater than $0.00"))
        }
        val safeTaxPct = taxRatePct.coerceIn(0.0, 25.0)
        val total = subtotalUsd * (1.0 + safeTaxPct / 100.0)
        val existing = financeInvoiceDao.getAllOnce()
        val invNum = FinanceDepartmentEngine.generateInvoiceNumber(existing.size)
        val termsDays = when {
            paymentTerms.contains("15") -> 15L
            paymentTerms.contains("60") -> 60L
            else -> 30L
        }
        val now = System.currentTimeMillis()
        val invoice = FinanceInvoiceEntity(
            invoiceNumber = invNum,
            clientName = cleanClient,
            clientEmail = clientEmail.trim(),
            department = department.trim().ifBlank { "Garcia Sounds Audio" },
            lineItemDescription = cleanDesc,
            subtotalUsd = subtotalUsd,
            taxRatePct = safeTaxPct,
            totalUsd = total,
            paymentTerms = paymentTerms.trim().ifBlank { "Net 30" },
            status = FinanceInvoiceStatus.DRAFT.name,
            issuedAt = now,
            dueAt = now + termsDays * 24L * 60L * 60L * 1000L
        )
        val insertedId = financeInvoiceDao.insert(invoice)
        logAuditEvent(
            category = "FINANCE",
            action = "INVOICE_CREATED",
            detail = "$invNum for $cleanClient · $${String.format(java.util.Locale.US, "%.2f", total)}"
        )
        return Result.success(invoice.copy(id = insertedId))
    }

    suspend fun updateFinanceInvoiceStatus(invoice: FinanceInvoiceEntity, newStatus: FinanceInvoiceStatus) {
        financeInvoiceDao.updateStatus(invoice.id, newStatus.name)
        if (newStatus == FinanceInvoiceStatus.PAID && !invoice.status.equals(FinanceInvoiceStatus.PAID.name, ignoreCase = true)) {
            financeLedgerDao.insert(
                FinanceLedgerEntryEntity(
                    entryType = FinanceEntryType.REVENUE.name,
                    accountCode = "4100",
                    accountName = "Invoiced Receivable Settlement",
                    department = invoice.department,
                    counterparty = invoice.clientName,
                    amountUsd = invoice.totalUsd,
                    memo = "Paid invoice ${invoice.invoiceNumber}: ${invoice.lineItemDescription}",
                    referenceCode = invoice.invoiceNumber,
                    status = FinanceEntryStatus.RECONCILED.name
                )
            )
        }
        logAuditEvent(
            category = "FINANCE",
            action = "INVOICE_${newStatus.name}",
            detail = "${invoice.invoiceNumber} (${invoice.clientName}) -> ${newStatus.name}"
        )
    }

    suspend fun deleteFinanceInvoice(id: Long) {
        financeInvoiceDao.deleteById(id)
        logAuditEvent(
            category = "FINANCE",
            action = "INVOICE_DELETE",
            detail = "Deleted invoice #$id",
            severity = "WARN"
        )
    }

    suspend fun upsertFinanceBudget(
        department: String,
        fiscalQuarter: String,
        allocatedUsd: Double,
        notes: String
    ): Result<Long> {
        if (allocatedUsd <= 0.0 || allocatedUsd.isNaN() || allocatedUsd.isInfinite()) {
            return Result.failure(IllegalArgumentException("Budget allocation must be greater than $0.00"))
        }
        val cleanDept = department.trim().ifBlank { "Executive & G&A Treasury" }
        val cleanQuarter = fiscalQuarter.trim().ifBlank { FinanceDepartmentEngine.DEFAULT_FISCAL_QUARTER }
        val existing = financeBudgetDao.getByDepartment(cleanDept)
        val entity = FinanceBudgetEntity(
            id = existing?.id ?: 0L,
            department = cleanDept,
            fiscalQuarter = cleanQuarter,
            allocatedUsd = allocatedUsd,
            notes = notes.trim(),
            updatedAt = System.currentTimeMillis()
        )
        val id = financeBudgetDao.insert(entity)
        logAuditEvent(
            category = "FINANCE",
            action = "BUDGET_UPSERT",
            detail = "$cleanDept [$cleanQuarter] allocated $${String.format(java.util.Locale.US, "%.2f", allocatedUsd)}"
        )
        return Result.success(id)
    }

    suspend fun syncPublicSunoCatalogToRegistry(
        defaultValuationUsd: Double = SunoCatalogBulkImporter.DEFAULT_TRACK_VALUATION_USD,
        ownerWallet: String = AnikaConstants.FOUNDER_WALLET_ADDRESS
    ): BulkCatalogImportResult {
        val existing = assetDao.getAllOnce()
        val batch = SunoCatalogBulkImporter.preparePublicSunoBatch(
            existingAssets = existing,
            defaultValuationUsd = defaultValuationUsd,
            ownerWallet = ownerWallet
        )
        if (batch.importedEntities.isNotEmpty()) {
            batch.importedEntities.chunked(250).forEach { chunk ->
                assetDao.insertAll(chunk)
            }
            logAuditEvent(
                category = "CATALOG",
                action = "SYNC_PUBLIC_SUNO_CATALOG",
                detail = "Imported ${batch.importedEntities.size} public Suno tracks (${batch.skippedDuplicateCount} duplicates skipped)"
            )
        }
        return batch
    }

    suspend fun bulkImportSunoCatalogFromText(
        rawPayload: String,
        defaultValuationUsd: Double = SunoCatalogBulkImporter.DEFAULT_TRACK_VALUATION_USD,
        ownerWallet: String = AnikaConstants.FOUNDER_WALLET_ADDRESS
    ): BulkCatalogImportResult {
        val existing = assetDao.getAllOnce()
        val batch = SunoCatalogBulkImporter.parseAndPrepareBatch(
            rawPayload = rawPayload,
            existingAssets = existing,
            defaultValuationUsd = defaultValuationUsd,
            ownerWallet = ownerWallet
        )
        if (batch.importedEntities.isNotEmpty()) {
            batch.importedEntities.chunked(250).forEach { chunk ->
                assetDao.insertAll(chunk)
            }
            logAuditEvent(
                category = "CATALOG",
                action = "BULK_IMPORT_${batch.formatDetected}",
                detail = "Imported ${batch.importedEntities.size} tracks (${batch.skippedDuplicateCount} duplicates, ${batch.skippedInvalidCount} invalid skipped)"
            )
        }
        return batch
    }

    suspend fun postDoubleEntryJournal(plan: DoubleEntryJournalPlan): Result<Int> {
        if (plan.legs.isEmpty()) {
            return Result.failure(IllegalArgumentException("Journal plan has no posting legs."))
        }
        if (!plan.isBalanced) {
            return Result.failure(
                IllegalStateException(
                    "Double-entry imbalance: debits=${plan.totalDebitsUsd} credits=${plan.totalCreditsUsd}"
                )
            )
        }
        val now = System.currentTimeMillis()
        val entities = plan.legs.mapIndexed { idx, leg ->
            val sideTag = if (leg.isDebit) "DR" else "CR"
            FinanceLedgerEntryEntity(
                entryType = leg.entryType.name,
                accountCode = leg.accountCode,
                accountName = leg.accountName,
                department = plan.department,
                counterparty = plan.counterparty,
                amountUsd = leg.amountUsd,
                memo = "[$sideTag] ${leg.memo}",
                referenceCode = "${plan.referenceCode}-$sideTag${idx + 1}",
                status = FinanceEntryStatus.POSTED.name,
                entryDateMillis = now,
                createdAt = now + idx
            )
        }
        financeLedgerDao.insertAll(entities)
        logAuditEvent(
            category = "IP_LIQUIDATOR",
            action = "JOURNAL_${plan.referenceCode}",
            detail = "Posted balanced ${entities.size}-leg double-entry journal ($${String.format(java.util.Locale.US, "%.2f", plan.totalDebitsUsd)} DR/CR) for ${plan.counterparty}"
        )
        return Result.success(entities.size)
    }

    suspend fun getAssetsOnce(): List<AssetEntity> = assetDao.getAllOnce()

    suspend fun getTrackedTransactionsOnce(): List<TrackedTransactionEntity> = txDao.getAllOnce()

    suspend fun insertTrackedTransactionsBatch(rows: List<TrackedTransactionEntity>): Int {
        if (rows.isEmpty()) return 0
        var inserted = 0
        rows.forEach { row ->
            txDao.insert(row)
            inserted++
        }
        return inserted
    }

    suspend fun recordVaultAuditEvent(
        action: String,
        detail: String,
        severity: String = "INFO"
    ) {
        logAuditEvent(
            category = "IP_LIQUIDATOR",
            action = action,
            detail = detail,
            severity = severity
        )
    }
}
