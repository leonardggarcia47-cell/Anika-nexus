package com.example.data.firestore

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FirestoreRepository(
    private val db: FirebaseFirestore
) {
    // CRITICAL: Always initialize with R.string.firestore_database_id
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    fun getCurrentUserId(): String? = auth.currentUser?.uid

    fun isUserSignedIn(): Boolean = auth.currentUser != null

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    // 1. Observe Vault Assets for authenticated user
    fun observeVaultAssets(): Flow<List<FirestoreVaultAsset>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/vault_assets"
        emitAll(
            db.collection("users").document(uid).collection("vault_assets")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(FirestoreVaultAsset::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    // 2. Add or Update Vault Asset
    suspend fun saveVaultAsset(asset: FirestoreVaultAsset): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/vault_assets/${asset.id}"
        return try {
            val uid = requireUserId()
            val docId = asset.id.ifBlank { "asset_${System.currentTimeMillis()}" }
            val docRef = db.collection("users").document(uid).collection("vault_assets").document(docId)
            docPath = docRef.path

            val exists = try { docRef.get().await().exists() } catch (_: Exception) { false }
            if (exists) {
                docRef.update(asset.toUpdateMap()).await()
            } else {
                val fullPayload = asset.copy(id = docId, userId = uid).toCreateMap()
                docRef.set(fullPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    // 3. Observe Transactions
    fun observeTransactions(): Flow<List<FirestoreTransactionRecord>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/transactions"
        emitAll(
            db.collection("users").document(uid).collection("transactions")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(FirestoreTransactionRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    // 4. Record Transaction (Immutable write)
    suspend fun recordTransaction(tx: FirestoreTransactionRecord): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/transactions/${tx.id}"
        return try {
            val uid = requireUserId()
            val docId = tx.id.ifBlank { "tx_${System.currentTimeMillis()}" }
            val docRef = db.collection("users").document(uid).collection("transactions").document(docId)
            docPath = docRef.path
            val payload = tx.copy(id = docId, userId = uid).toCreateMap()
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    // 5. User Profile
    fun observeUserProfile(): Flow<FirestoreUserProfile?> = flow {
        val uid = requireUserId()
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(FirestoreUserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveUserProfile(profile: FirestoreUserProfile): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val exists = try { docRef.get().await().exists() } catch (_: Exception) { false }
            if (exists) {
                docRef.update(profile.toUpdateMap()).await()
            } else {
                val payload = profile.copy(userId = uid).toCreateMap()
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    // 6. Save or Update Split Agreement (/users/{userId}/split_agreements/{agreementId})
    suspend fun saveSplitAgreement(agreement: FirestoreSplitAgreement): Result<Unit> {
        val safeId = agreement.id.ifBlank { "tier_${agreement.tierId}" }
            .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            .take(128)
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/split_agreements/$safeId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("split_agreements").document(safeId)
            docPath = docRef.path
            val exists = try { docRef.get().await().exists() } catch (_: Exception) { false }
            if (exists) {
                val updateMap = mapOf(
                    "tierId" to agreement.tierId,
                    "tierName" to agreement.tierName,
                    "leonardSplitPct" to agreement.leonardSplitPct,
                    "anikaSplitPct" to agreement.anikaSplitPct,
                    "googleSplitPct" to agreement.googleSplitPct,
                    "leonardTag" to agreement.leonardTag,
                    "updatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.update(updateMap).await()
            } else {
                val payload = agreement.copy(id = safeId, userId = uid).toCreateMap()
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    // 7. Pull live Cloud Ledger Snapshot for Backend Inspector
    suspend fun fetchCloudLedgerSnapshot(): Result<FirestoreCloudSnapshot> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Sign in with Google first to inspect live Firestore documents."))
        return try {
            val userDoc = db.collection("users").document(uid).get().await()
            val assetsSnap = db.collection("users").document(uid).collection("vault_assets").get().await()
            val txsSnap = db.collection("users").document(uid).collection("transactions").get().await()
            val splitsSnap = db.collection("users").document(uid).collection("split_agreements").get().await()

            val profile = if (userDoc.exists()) {
                userDoc.toObject(FirestoreUserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else null
            val assets = assetsSnap.toObjects(FirestoreVaultAsset::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            val txs = txsSnap.toObjects(FirestoreTransactionRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            val splits = splitsSnap.toObjects(FirestoreSplitAgreement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)

            Result.success(
                FirestoreCloudSnapshot(
                    userId = uid,
                    profilePresent = profile != null,
                    profileDisplayName = profile?.displayName,
                    profileWalletAddress = profile?.walletAddress,
                    vaultAssets = assets,
                    transactions = txs,
                    splitAgreements = splits,
                    fetchedAtMs = System.currentTimeMillis()
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "users/$uid")
            Result.failure(e)
        }
    }

    // 8. Save Workspace Project (/users/{userId}/workspace_projects/{projectId})
    suspend fun saveWorkspaceProject(project: FirestoreWorkspaceProject): Result<Unit> {
        val safeId = project.id.ifBlank { "proj_${System.currentTimeMillis()}" }
            .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            .take(128)
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/workspace_projects/$safeId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("workspace_projects").document(safeId)
            docPath = docRef.path
            val exists = try { docRef.get().await().exists() } catch (_: Exception) { false }
            if (exists) {
                docRef.update(project.toUpdateMap()).await()
            } else {
                docRef.set(project.copy(id = safeId, userId = uid).toCreateMap()).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    // 9. Append Immutable Audit Log (/users/{userId}/audit_logs/{logId})
    suspend fun recordAuditLog(log: FirestoreAuditLog): Result<Unit> {
        val safeId = log.id.ifBlank { "audit_${System.currentTimeMillis()}" }
            .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            .take(128)
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/audit_logs/$safeId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("audit_logs").document(safeId)
            docPath = docRef.path
            docRef.set(log.copy(id = safeId, userId = uid).toCreateMap()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }
}

data class FirestoreCloudSnapshot(
    val userId: String,
    val profilePresent: Boolean,
    val profileDisplayName: String?,
    val profileWalletAddress: String?,
    val vaultAssets: List<FirestoreVaultAsset>,
    val transactions: List<FirestoreTransactionRecord>,
    val splitAgreements: List<FirestoreSplitAgreement>,
    val fetchedAtMs: Long
)
