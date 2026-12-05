package com.example.data.firestore

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class FirestoreUserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String? = null,
    val email: String? = null,
    val cashAppTag: String? = "\$leonardgg100",
    val walletAddress: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any?> = mapOf(
        "userId" to userId,
        "displayName" to displayName,
        "email" to email,
        "cashAppTag" to cashAppTag,
        "walletAddress" to walletAddress,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }

    fun toUpdateMap(): Map<String, Any?> = mapOf(
        "displayName" to displayName,
        "email" to email,
        "cashAppTag" to cashAppTag,
        "walletAddress" to walletAddress,
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }
}

@Keep
@IgnoreExtraProperties
data class FirestoreVaultAsset(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val artist: String? = null,
    val category: String = "Intellectual Property",
    val valuationUsd: Double = 0.0,
    val tokenSupply: Double? = null,
    val tokenUnitPriceUSD: Double? = null,
    val tokenSymbol: String? = null,
    val qualityRating: String? = null,
    val syncLicensingUpsideUsd: Double? = null,
    val status: String? = "REGISTERED",
    val txHash: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any?> = mapOf(
        "userId" to userId,
        "title" to title,
        "artist" to artist,
        "category" to category,
        "valuationUsd" to valuationUsd,
        "tokenSupply" to tokenSupply,
        "tokenUnitPriceUSD" to tokenUnitPriceUSD,
        "tokenSymbol" to tokenSymbol,
        "qualityRating" to qualityRating,
        "syncLicensingUpsideUsd" to syncLicensingUpsideUsd,
        "status" to status,
        "txHash" to txHash,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }

    fun toUpdateMap(): Map<String, Any?> = mapOf(
        "title" to title,
        "artist" to artist,
        "category" to category,
        "valuationUsd" to valuationUsd,
        "tokenSupply" to tokenSupply,
        "tokenUnitPriceUSD" to tokenUnitPriceUSD,
        "tokenSymbol" to tokenSymbol,
        "qualityRating" to qualityRating,
        "syncLicensingUpsideUsd" to syncLicensingUpsideUsd,
        "status" to status,
        "txHash" to txHash,
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }
}

@Keep
@IgnoreExtraProperties
data class FirestoreTransactionRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val txHash: String = "",
    val status: String = "CONFIRMED",
    val assetId: String? = null,
    val network: String? = "Base Mainnet (8453)",
    val amountUsd: Double? = 0.0,
    val memo: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any?> = mapOf(
        "userId" to userId,
        "txHash" to txHash,
        "status" to status,
        "assetId" to assetId,
        "network" to network,
        "amountUsd" to amountUsd,
        "memo" to memo,
        "createdAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }
}

@Keep
@IgnoreExtraProperties
data class FirestoreSplitAgreement(
    @DocumentId val id: String = "",
    val userId: String = "",
    val tierId: String = "google_nexus",
    val tierName: String? = "Google Anika Nexus (50 / 40 / 10)",
    val leonardSplitPct: Double = 50.0,
    val anikaSplitPct: Double? = 40.0,
    val googleSplitPct: Double? = 10.0,
    val leonardTag: String? = "\$leonardgg100",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any?> = mapOf(
        "userId" to userId,
        "tierId" to tierId,
        "tierName" to tierName,
        "leonardSplitPct" to leonardSplitPct,
        "anikaSplitPct" to anikaSplitPct,
        "googleSplitPct" to googleSplitPct,
        "leonardTag" to leonardTag,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }
}

@Keep
@IgnoreExtraProperties
data class FirestoreWorkspaceProject(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val moduleType: String = "Android 16 Studio",
    val targetNetwork: String = "Base Sepolia (84532)",
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any?> = mapOf(
        "userId" to userId,
        "name" to name,
        "moduleType" to moduleType,
        "targetNetwork" to targetNetwork,
        "notes" to notes,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }

    fun toUpdateMap(): Map<String, Any?> = mapOf(
        "name" to name,
        "moduleType" to moduleType,
        "targetNetwork" to targetNetwork,
        "notes" to notes,
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }
}

@Keep
@IgnoreExtraProperties
data class FirestoreAuditLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val category: String = "",
    val action: String = "",
    val detail: String = "",
    val severity: String = "INFO",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any?> = mapOf(
        "userId" to userId,
        "category" to category,
        "action" to action,
        "detail" to detail,
        "severity" to severity,
        "createdAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }
}

