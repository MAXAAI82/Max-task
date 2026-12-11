package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.AdClaim
import com.example.data.model.AdminSecurityConfig
import com.example.data.model.Announcement
import com.example.data.model.AppSettings
import com.example.data.model.DEFAULT_UNITY_BANNER_PLACEMENT_ID
import com.example.data.model.DEFAULT_UNITY_GAME_ID
import com.example.data.model.DEFAULT_UNITY_INTERSTITIAL_PLACEMENT_ID
import com.example.data.model.DEFAULT_UNITY_REWARDED_PLACEMENT_ID
import com.example.data.model.PromoBanner
import com.example.data.model.RedeemCode
import com.example.data.model.RedeemRedemption
import com.example.data.model.ReferralRecord
import com.example.data.model.TaskItem
import com.example.data.model.TaskSubmission
import com.example.data.model.UserProfile
import com.example.data.model.WalletTransaction
import com.example.data.model.WithdrawalRequest
import com.example.data.security.AdminCrypto
import java.util.Date
import java.util.Locale
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

sealed interface AdminGateCheckResult {
    data object Unauthorized : AdminGateCheckResult
    data object NeedsInitialSetup : AdminGateCheckResult
    data class ReadyForPassword(val config: AdminSecurityConfig) : AdminGateCheckResult
    data class Error(val message: String) : AdminGateCheckResult
}

/**
 * Authoritative Administrator Repository.
 * All operations require Firebase Auth + Firestore Security Rules isAdmin() validation.
 * Zero credentials are ever stored in source code; admin password hashes are read and updated
 * exclusively in /admin_security/config using salted PBKDF2-HMAC-SHA256.
 */
class AdminRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireAdminUid(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Admin must be signed in.")
    }

    /**
     * Verifies whether the signed-in Google account has admin authorization in Firestore rules
     * by attempting to read /admin_security/config (strictly restricted to isAdmin()).
     */
    suspend fun checkAdminGate(): AdminGateCheckResult {
        val path = "admin_security/config"
        return try {
            requireAdminUid()
            val snap = db.collection("admin_security").document("config").get().await()
            if (!snap.exists()) {
                AdminGateCheckResult.NeedsInitialSetup
            } else {
                val cfg = snap.toObject(
                    AdminSecurityConfig::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                if (cfg == null || cfg.passwordHash.isBlank()) {
                    AdminGateCheckResult.NeedsInitialSetup
                } else {
                    AdminGateCheckResult.ReadyForPassword(cfg)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                AdminGateCheckResult.Unauthorized
            } else {
                handleFirestoreError(e, OperationType.GET, path)
                AdminGateCheckResult.Error(friendlyFirestoreMessage(e, "Failed to verify admin vault."))
            }
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            AdminGateCheckResult.Error(friendlyFirestoreMessage(e, "Failed to verify admin vault."))
        }
    }

    suspend fun saveAdminPassword(
        newPassword: String,
        mustChangeAfterLogin: Boolean
    ): Result<AdminSecurityConfig> {
        val path = "admin_security/config"
        return try {
            val uid = requireAdminUid()
            require(newPassword.length in 6..64) { "Admin password must be 6 to 64 characters." }
            val hashed = AdminCrypto.hashPassword(newPassword)
            val payload = mapOf(
                "passwordHash" to hashed.hashHex,
                "passwordSalt" to hashed.saltHex,
                "iterations" to hashed.iterations.toLong(),
                "mustChangePassword" to mustChangeAfterLogin,
                "updatedBy" to uid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("admin_security").document("config").set(payload).await()
            Result.success(
                AdminSecurityConfig(
                    passwordHash = hashed.hashHex,
                    passwordSalt = hashed.saltHex,
                    iterations = hashed.iterations.toLong(),
                    mustChangePassword = mustChangeAfterLogin,
                    updatedBy = uid
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- ADMIN REALTIME STREAMS ---

    /**
     * Fetches every document directly from Firestore `users` via addSnapshotListener with no
     * `createdAt` or `role` query filters so every registered user appears immediately.
     * Parses each document individually so partial/legacy docs never break the snapshot.
     */
    fun observeAllUsers(adminUid: String): Flow<List<UserProfile>> = callbackFlow {
        if (adminUid.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val registration = db.collection("users").addSnapshotListener { snap, error ->
            if (error != null) {
                if (auth.currentUser?.uid == adminUid) {
                    handleFirestoreError(error, OperationType.LIST, "users")
                }
                close(error)
                return@addSnapshotListener
            }
            val parsed = snap?.documents
                ?.map { doc -> doc.toSafeUserProfile() }
                ?.sortedByDescending { u -> u.createdAt ?: Timestamp(0, 0) }
                .orEmpty()
            trySend(parsed)
        }
        awaitClose { registration.remove() }
    }

    fun observeAllTasks(adminUid: String): Flow<List<TaskItem>> = observeAdminCollection(
        collection = "tasks",
        adminUid = adminUid,
        clazz = TaskItem::class.java
    ) { it.sortedByDescending { t -> t.createdAt ?: Timestamp(0, 0) } }

    fun observeAllSubmissions(adminUid: String): Flow<List<TaskSubmission>> = observeAdminCollection(
        collection = "task_submissions",
        adminUid = adminUid,
        clazz = TaskSubmission::class.java
    ) { it.sortedByDescending { s -> s.createdAt ?: Timestamp(0, 0) } }

    fun observeAllAdClaims(adminUid: String): Flow<List<AdClaim>> = observeAdminCollection(
        collection = "ad_claims",
        adminUid = adminUid,
        clazz = AdClaim::class.java
    ) { it.sortedByDescending { a -> a.createdAt ?: Timestamp(0, 0) } }

    fun observeAllReferrals(adminUid: String): Flow<List<ReferralRecord>> = observeAdminCollection(
        collection = "referrals",
        adminUid = adminUid,
        clazz = ReferralRecord::class.java
    ) { it.sortedByDescending { r -> r.createdAt ?: Timestamp(0, 0) } }

    /**
     * Observes both `payout_requests` and `withdrawals` directly via addSnapshotListener
     * with resilient per-document parsing, ordered newest first.
     */
    fun observeAllWithdrawals(adminUid: String): Flow<List<WithdrawalRequest>> {
        val payoutFlow = observeSafeWithdrawalCollection("payout_requests", adminUid)
        val legacyFlow = observeSafeWithdrawalCollection("withdrawals", adminUid)

        return combine(payoutFlow, legacyFlow) { payouts, legacy ->
            (payouts + legacy).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        }
    }

    private fun observeSafeWithdrawalCollection(
        collection: String,
        adminUid: String
    ): Flow<List<WithdrawalRequest>> = callbackFlow {
        if (adminUid.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val registration = db.collection(collection).addSnapshotListener { snap, error ->
            if (error != null) {
                if (auth.currentUser?.uid == adminUid) {
                    handleFirestoreError(error, OperationType.LIST, collection)
                }
                close(error)
                return@addSnapshotListener
            }
            val parsed = snap?.documents
                ?.map { doc -> doc.toSafeWithdrawalRequest(collection) }
                .orEmpty()
            trySend(parsed)
        }
        awaitClose { registration.remove() }
    }

    private fun DocumentSnapshot.toSafeUserProfile(): UserProfile {
        val estimate = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
        val docId = id
        val uid = getString("userId")?.takeIf { it.isNotBlank() } ?: docId
        val email = getString("email").orEmpty()
        val displayName = getString("displayName")?.takeIf { it.isNotBlank() }
            ?: getString("name")?.takeIf { it.isNotBlank() }
            ?: email.substringBefore("@").takeIf { it.isNotBlank() }
            ?: "User ${docId.take(6)}"
        val available = (get("availableBalance") as? Number)?.toLong()
            ?: (get("coins") as? Number)?.toLong()
            ?: 0L
        val reserved = (get("reservedBalance") as? Number)?.toLong() ?: 0L
        val earned = (get("totalEarned") as? Number)?.toLong() ?: 0L
        val refEarned = (get("totalReferralEarnings") as? Number)?.toLong() ?: 0L
        val adsTotal = (get("adsCompletedTotal") as? Number)?.toLong()
            ?: (get("totalAdsWatched") as? Number)?.toLong()
            ?: 0L
        return UserProfile(
            id = docId,
            userId = uid,
            displayName = displayName,
            email = email,
            photoUrl = getString("photoUrl"),
            referralCode = getString("referralCode").orEmpty(),
            referredByCode = getString("referredByCode"),
            availableBalance = available,
            reservedBalance = reserved,
            totalEarned = earned,
            totalReferralEarnings = refEarned,
            adsCompletedTotal = adsTotal,
            accountBlocked = getBoolean("accountBlocked") == true,
            activeWithdrawalId = getString("activeWithdrawalId"),
            lastRedeemCode = getString("lastRedeemCode"),
            lastAdClaimId = getString("lastAdClaimId"),
            createdAt = runCatching { getTimestamp("createdAt", estimate) }.getOrNull(),
            updatedAt = runCatching { getTimestamp("updatedAt", estimate) }.getOrNull()
        )
    }

    private fun DocumentSnapshot.toSafeWithdrawalRequest(sourceCollection: String): WithdrawalRequest {
        val estimate = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
        val coinsField = (get("coins") as? Number)?.toLong() ?: 0L
        val amountCoinsField = (get("amountCoins") as? Number)?.toLong() ?: coinsField
        val resolvedCoins = if (coinsField > 0L) coinsField else amountCoinsField
        val amountInrField = (get("amountInr") as? Number)?.toLong() ?: 0L
        val typeField = getString("type")?.takeIf { it.isNotBlank() } ?: "UPI"
        val tierLabelField = getString("tierLabel")?.takeIf { it.isNotBlank() }
            ?: if (amountInrField > 0L) "₹$amountInrField" else ""
        return WithdrawalRequest(
            id = id,
            userId = getString("userId").orEmpty(),
            userEmail = getString("userEmail").orEmpty(),
            userName = getString("userName")?.takeIf { it.isNotBlank() }
                ?: getString("userEmail")?.substringBefore("@")
                ?: "User",
            upiId = getString("upiId").orEmpty(),
            amountCoins = amountCoinsField,
            type = typeField,
            tierLabel = tierLabelField,
            amountInr = amountInrField,
            coins = resolvedCoins,
            deliveryContact = getString("deliveryContact"),
            redeemCode = getString("redeemCode"),
            status = getString("status")?.takeIf { it.isNotBlank() } ?: "PENDING",
            amountReserved = getBoolean("amountReserved") ?: true,
            reservedRefunded = getBoolean("reservedRefunded") == true,
            paymentReference = getString("paymentReference"),
            adminNote = getString("adminNote"),
            paidAt = runCatching { getTimestamp("paidAt", estimate) }.getOrNull(),
            createdAt = runCatching { getTimestamp("createdAt", estimate) }.getOrNull(),
            updatedAt = runCatching { getTimestamp("updatedAt", estimate) }.getOrNull(),
            sourceCollection = sourceCollection
        )
    }

    fun observeAllTransactions(adminUid: String): Flow<List<WalletTransaction>> = observeAdminCollection(
        collection = "transactions",
        adminUid = adminUid,
        clazz = WalletTransaction::class.java
    ) { it.sortedByDescending { tx -> tx.createdAt ?: Timestamp(0, 0) } }

    fun observeAllBanners(adminUid: String): Flow<List<PromoBanner>> = observeAdminCollection(
        collection = "banners",
        adminUid = adminUid,
        clazz = PromoBanner::class.java
    ) { it.sortedByDescending { b -> b.priority } }

    fun observeAllAnnouncements(adminUid: String): Flow<List<Announcement>> = observeAdminCollection(
        collection = "announcements",
        adminUid = adminUid,
        clazz = Announcement::class.java
    ) { it.sortedByDescending { a -> a.createdAt ?: Timestamp(0, 0) } }

    fun observeAllRedeemCodes(adminUid: String): Flow<List<RedeemCode>> = observeAdminCollection(
        collection = "redeem_codes",
        adminUid = adminUid,
        clazz = RedeemCode::class.java
    ) { it.sortedByDescending { c -> c.createdAt ?: Timestamp(0, 0) } }

    fun observeAllRedeemRedemptions(adminUid: String): Flow<List<RedeemRedemption>> = observeAdminCollection(
        collection = "redeem_redemptions",
        adminUid = adminUid,
        clazz = RedeemRedemption::class.java
    ) { it.sortedByDescending { r -> r.createdAt ?: Timestamp(0, 0) } }

    private fun <T : Any> observeAdminCollection(
        collection: String,
        adminUid: String,
        clazz: Class<T>,
        sorter: (List<T>) -> List<T>
    ): Flow<List<T>> = flow {
        emitAll(
            db.collection(collection)
                .snapshots()
                .map { snap ->
                    sorter(snap.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val ex = fsError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == adminUid) {
                        handleFirestoreError(ex, OperationType.LIST, collection)
                    }
                    throw error
                }
        )
    }

    // --- USER MANAGEMENT ---

    suspend fun setUserBlocked(userId: String, blocked: Boolean): Result<Unit> {
        val path = "users/$userId"
        return try {
            requireAdminUid()
            db.collection("users").document(userId).update(
                mapOf(
                    "accountBlocked" to blocked,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adjustUserWallet(
        userId: String,
        amountCoins: Long,
        credit: Boolean,
        reason: String
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            requireAdminUid()
            require(amountCoins >= 1L) { "Amount must be at least 1 coin." }
            val cleanReason = reason.trim().ifBlank {
                if (credit) "Admin added coins" else "Admin deducted coins"
            }.take(120)

            db.runTransaction { tx ->
                val userRef = db.collection("users").document(userId)
                val snap = tx.get(userRef)
                check(snap.exists()) { "User document not found." }
                val currentBalance = (snap.get("availableBalance") as? Number)?.toLong() ?: 0L
                if (!credit) {
                    require(currentBalance >= amountCoins) {
                        "User balance ($currentBalance coins) is lower than debit amount ($amountCoins)."
                    }
                }
                val updateMap = mutableMapOf<String, Any>(
                    "availableBalance" to FieldValue.increment(if (credit) amountCoins else -amountCoins),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (credit) {
                    updateMap["totalEarned"] = FieldValue.increment(amountCoins)
                }
                tx.update(userRef, updateMap)

                val txRef = db.collection("transactions").document()
                tx.set(
                    txRef,
                    mapOf(
                        "userId" to userId,
                        "type" to "ADMIN_ADJUSTMENT",
                        "direction" to if (credit) "CREDIT" else "DEBIT",
                        "amountCoins" to amountCoins,
                        "title" to cleanReason,
                        "referenceId" to txRef.id,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                val notifRef = userRef.collection("notifications").document()
                tx.set(
                    notifRef,
                    mapOf(
                        "title" to if (credit) "Wallet Credited" else "Wallet Adjusted",
                        "body" to "${if (credit) "+" else "-"}$amountCoins coins — $cleanReason",
                        "category" to "ANNOUNCEMENT",
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    /**
     * Permanently deletes the user's `notifications` subcollection and `users/{userId}` document.
     */
    suspend fun deleteUserAccountData(userId: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val adminUid = requireAdminUid()
            require(userId.isNotBlank()) { "Invalid user ID." }
            require(userId != adminUid) { "You cannot delete your own active admin account." }

            val userRef = db.collection("users").document(userId)
            val notifDocs = userRef.collection("notifications").get().await().documents
            notifDocs.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { doc -> batch.delete(doc.reference) }
                batch.commit().await()
            }
            userRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- TASK MANAGEMENT ---

    suspend fun saveTask(
        existingTaskId: String?,
        title: String,
        description: String,
        instructions: String,
        category: String,
        rewardCoins: Long,
        maxCompletions: Long,
        actionUrl: String?,
        active: Boolean
    ): Result<Unit> {
        var path = "tasks"
        return try {
            requireAdminUid()
            val cleanTitle = title.trim()
            val cleanDesc = description.trim()
            val cleanInstr = instructions.trim()
            require(cleanTitle.length in 3..100) { "Title must be 3–100 characters." }
            require(cleanDesc.length in 5..500) { "Description must be 5–500 characters." }
            require(cleanInstr.length in 5..1000) { "Instructions must be 5–1000 characters." }
            require(category in listOf("DAILY", "SOCIAL", "SPECIAL", "FEATURED")) { "Invalid category." }
            require(rewardCoins in 1..100_000) { "Reward must be 1–100,000 coins." }
            require(maxCompletions in 1..1_000_000) { "Max completions must be at least 1." }
            val cleanUrl = actionUrl?.trim()?.takeIf { it.isNotBlank() }?.take(500)

            if (existingTaskId.isNullOrBlank()) {
                val docRef = db.collection("tasks").document()
                path = docRef.path
                val payload = mapOf(
                    "title" to cleanTitle,
                    "description" to cleanDesc,
                    "instructions" to cleanInstr,
                    "category" to category,
                    "rewardCoins" to rewardCoins,
                    "maxCompletions" to maxCompletions,
                    "currentCompletions" to 0L,
                    "actionUrl" to cleanUrl,
                    "active" to active,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                path = "tasks/$existingTaskId"
                val updateMap = mutableMapOf<String, Any?>(
                    "title" to cleanTitle,
                    "description" to cleanDesc,
                    "instructions" to cleanInstr,
                    "category" to category,
                    "rewardCoins" to rewardCoins,
                    "maxCompletions" to maxCompletions,
                    "active" to active,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanUrl != null) {
                    updateMap["actionUrl"] = cleanUrl
                }
                db.collection("tasks").document(existingTaskId).update(updateMap).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleTaskActive(taskId: String, active: Boolean): Result<Unit> {
        val path = "tasks/$taskId"
        return try {
            requireAdminUid()
            db.collection("tasks").document(taskId).update(
                mapOf("active" to active, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTask(taskId: String): Result<Unit> {
        val path = "tasks/$taskId"
        return try {
            requireAdminUid()
            db.collection("tasks").document(taskId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- SUBMISSION APPROVAL / REJECTION ---

    suspend fun reviewTaskSubmission(
        submission: TaskSubmission,
        approve: Boolean,
        adminNote: String
    ): Result<Unit> {
        val path = "task_submissions/${submission.id}"
        return try {
            requireAdminUid()
            val cleanNote = adminNote.trim().take(300).ifBlank {
                if (approve) "Proof verified and reward credited" else "Submission did not meet task requirements"
            }

            db.runTransaction { tx ->
                val subRef = db.collection("task_submissions").document(submission.id)
                val subSnap = tx.get(subRef)
                val currentStatus = subSnap.getString("status") ?: "PENDING"
                check(currentStatus == "PENDING") { "Submission already reviewed ($currentStatus)." }

                val userRef = db.collection("users").document(submission.userId)
                val userSnap = tx.get(userRef)

                if (approve) {
                    val taskRef = db.collection("tasks").document(submission.taskId)
                    val taskSnap = tx.get(taskRef)
                    val balance = userSnap.getLong("availableBalance") ?: 0L
                    val total = userSnap.getLong("totalEarned") ?: 0L

                    tx.update(
                        userRef,
                        mapOf(
                            "availableBalance" to (balance + submission.rewardCoins),
                            "totalEarned" to (total + submission.rewardCoins),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    if (taskSnap.exists()) {
                        val comp = taskSnap.getLong("currentCompletions") ?: 0L
                        tx.update(
                            taskRef,
                            mapOf(
                                "currentCompletions" to (comp + 1L),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    val txRef = db.collection("transactions").document()
                    tx.set(
                        txRef,
                        mapOf(
                            "userId" to submission.userId,
                            "type" to "TASK_REWARD",
                            "direction" to "CREDIT",
                            "amountCoins" to submission.rewardCoins,
                            "title" to "Task: ${submission.taskTitle}".take(120),
                            "referenceId" to submission.id,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                tx.update(
                    subRef,
                    mapOf(
                        "status" to if (approve) "APPROVED" else "REJECTED",
                        "adminNote" to cleanNote,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                val notifRef = userRef.collection("notifications").document()
                tx.set(
                    notifRef,
                    mapOf(
                        "title" to if (approve) "Task Approved!" else "Task Rejected",
                        "body" to if (approve) {
                            "+${submission.rewardCoins} coins credited for ${submission.taskTitle}."
                        } else {
                            "${submission.taskTitle}: $cleanNote"
                        },
                        "category" to "TASK",
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- AD CLAIMS SETTLEMENT ---

    suspend fun reviewAdClaim(claim: AdClaim, credit: Boolean): Result<Unit> {
        val path = "ad_claims/${claim.id}"
        return try {
            requireAdminUid()
            db.runTransaction { tx ->
                val claimRef = db.collection("ad_claims").document(claim.id)
                val claimSnap = tx.get(claimRef)
                val status = claimSnap.getString("status") ?: "PENDING_VERIFICATION"
                check(status == "PENDING_VERIFICATION") { "Ad claim already processed." }

                val userRef = db.collection("users").document(claim.userId)
                val userSnap = tx.get(userRef)

                if (credit) {
                    val balance = userSnap.getLong("availableBalance") ?: 0L
                    val total = userSnap.getLong("totalEarned") ?: 0L
                    val adsCount = userSnap.getLong("adsCompletedTotal") ?: 0L
                    tx.update(
                        userRef,
                        mapOf(
                            "availableBalance" to (balance + claim.rewardCoins),
                            "totalEarned" to (total + claim.rewardCoins),
                            "adsCompletedTotal" to (adsCount + 1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    val txRef = db.collection("transactions").document()
                    tx.set(
                        txRef,
                        mapOf(
                            "userId" to claim.userId,
                            "type" to "AD_REWARD",
                            "direction" to "CREDIT",
                            "amountCoins" to claim.rewardCoins,
                            "title" to "Rewarded Ad #${claim.adIndex} (${claim.dateKey})",
                            "referenceId" to claim.id,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                tx.update(
                    claimRef,
                    mapOf(
                        "status" to if (credit) "CREDITED" else "REJECTED",
                        "verificationSource" to if (credit) "UNITY_ADS_ADMIN_VERIFIED" else claim.verificationSource,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                val notifRef = userRef.collection("notifications").document()
                tx.set(
                    notifRef,
                    mapOf(
                        "title" to if (credit) "Ad Reward Credited" else "Ad Claim Rejected",
                        "body" to if (credit) {
                            "+${claim.rewardCoins} coins verified from Daily Ad #${claim.adIndex}."
                        } else {
                            "Daily Ad #${claim.adIndex} could not be verified."
                        },
                        "category" to "AD",
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- REFERRAL APPROVAL / REJECTION ---

    suspend fun reviewReferral(
        referral: ReferralRecord,
        approve: Boolean,
        bonusCoinsOverride: Long
    ): Result<Unit> {
        val path = "referrals/${referral.id}"
        return try {
            requireAdminUid()
            val bonus = bonusCoinsOverride.coerceIn(0L, 100_000L)
            db.runTransaction { tx ->
                val refDoc = db.collection("referrals").document(referral.id)
                val snap = tx.get(refDoc)
                val status = snap.getString("status") ?: "PENDING"
                check(status == "PENDING") { "Referral already finalized." }

                val referrerRef = db.collection("users").document(referral.referrerUid)
                val referrerSnap = tx.get(referrerRef)

                if (approve && bonus > 0L) {
                    val balance = referrerSnap.getLong("availableBalance") ?: 0L
                    val total = referrerSnap.getLong("totalEarned") ?: 0L
                    val refTotal = referrerSnap.getLong("totalReferralEarnings") ?: 0L
                    tx.update(
                        referrerRef,
                        mapOf(
                            "availableBalance" to (balance + bonus),
                            "totalEarned" to (total + bonus),
                            "totalReferralEarnings" to (refTotal + bonus),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    val txRef = db.collection("transactions").document()
                    tx.set(
                        txRef,
                        mapOf(
                            "userId" to referral.referrerUid,
                            "type" to "REFERRAL_BONUS",
                            "direction" to "CREDIT",
                            "amountCoins" to bonus,
                            "title" to "Referral bonus: ${referral.referredUserName}".take(120),
                            "referenceId" to referral.id,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                tx.update(
                    refDoc,
                    mapOf(
                        "status" to if (approve) "CREDITED" else "REJECTED",
                        "bonusCoins" to bonus,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                val notifRef = referrerRef.collection("notifications").document()
                tx.set(
                    notifRef,
                    mapOf(
                        "title" to if (approve) "Referral Bonus Credited!" else "Referral Declined",
                        "body" to if (approve) {
                            "+$bonus coins earned for inviting ${referral.referredUserName}."
                        } else {
                            "Referral for ${referral.referredUserName} did not qualify."
                        },
                        "category" to "REFERRAL",
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- REDEEM CODE MANAGEMENT ---

    suspend fun createRedeemCode(
        codeInput: String,
        rewardCoins: Long,
        maxUses: Long,
        expiresAtDate: Date,
        note: String?,
        active: Boolean
    ): Result<Unit> {
        var path = "redeem_codes"
        return try {
            val adminUid = requireAdminUid()
            val cleanCode = codeInput.trim().uppercase(Locale.US)
            require(REDEEM_CODE_REGEX.matches(cleanCode)) {
                "Redeem code must be 3–24 uppercase letters, numbers, underscores, or hyphens."
            }
            require(rewardCoins in 1L..100_000L) { "Reward must be 1–100,000 coins." }
            require(maxUses in 1L..1_000_000L) { "Total usage limit must be at least 1." }
            require(expiresAtDate.after(Date())) { "Expiry date must be in the future." }

            path = "redeem_codes/$cleanCode"
            val docRef = db.collection("redeem_codes").document(cleanCode)
            if (docRef.get().await().exists()) {
                return Result.failure(IllegalStateException("Redeem code $cleanCode already exists."))
            }

            val cleanNote = note?.trim()?.takeIf { it.isNotBlank() }?.take(120)
            val payload = mapOf(
                "code" to cleanCode,
                "rewardCoins" to rewardCoins,
                "maxUses" to maxUses,
                "usedCount" to 0L,
                "expiresAt" to Timestamp(expiresAtDate),
                "active" to active,
                "note" to cleanNote,
                "createdBy" to adminUid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleRedeemCodeActive(code: String, active: Boolean): Result<Unit> {
        val path = "redeem_codes/$code"
        return try {
            requireAdminUid()
            db.collection("redeem_codes").document(code).update(
                mapOf(
                    "active" to active,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteRedeemCode(code: String): Result<Unit> {
        val path = "redeem_codes/$code"
        return try {
            requireAdminUid()
            db.collection("redeem_codes").document(code).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- MULTI-STAGE UPI WITHDRAWAL MANAGEMENT ---
    // Enforces: PENDING -> APPROVED -> PROCESSING -> PAID (manual verification only),
    // and exact-once atomic refund of reserved funds upon REJECTED.

    suspend fun updateWithdrawalStatus(
        request: WithdrawalRequest,
        nextStatus: String,
        adminNote: String,
        paymentReference: String? = null
    ): Result<Unit> {
        val path = "withdrawals/${request.id}"
        return try {
            requireAdminUid()
            require(nextStatus in listOf("APPROVED", "PROCESSING", "PAID", "REJECTED")) {
                "Unsupported withdrawal status: $nextStatus"
            }
            val cleanRef = paymentReference?.trim()?.takeIf { it.isNotBlank() }?.take(120)
            if (nextStatus == "PAID") {
                require(!cleanRef.isNullOrBlank() && cleanRef.length >= 4) {
                    "Enter the verified UPI UTR / transaction reference (min 4 chars) before marking as Paid."
                }
            }
            val cleanNote = adminNote.trim().take(300).ifBlank {
                when (nextStatus) {
                    "APPROVED" -> "Approved for UPI payout queue — awaiting transfer verification"
                    "PROCESSING" -> "UPI payout initiated via bank/payment provider"
                    "PAID" -> "UPI payment verified & completed (Ref: $cleanRef)"
                    else -> "Withdrawal request rejected"
                }
            }

            db.runTransaction { tx ->
                val wdRef = db.collection("withdrawals").document(request.id)
                val wdSnap = tx.get(wdRef)
                check(wdSnap.exists()) { "Withdrawal request not found." }

                val currentStatus = wdSnap.getString("status") ?: "PENDING"
                val amountCoins = wdSnap.getLong("amountCoins") ?: request.amountCoins
                val upiId = wdSnap.getString("upiId") ?: request.upiId
                val amountReserved = wdSnap.getBoolean("amountReserved") == true
                val reservedRefunded = wdSnap.getBoolean("reservedRefunded") == true

                val allowed = when (currentStatus) {
                    "PENDING" -> nextStatus in listOf("APPROVED", "REJECTED")
                    "APPROVED" -> nextStatus in listOf("PROCESSING", "PAID", "REJECTED")
                    "PROCESSING" -> nextStatus in listOf("PAID", "REJECTED")
                    else -> false
                }
                check(allowed) {
                    if (currentStatus == "PENDING" && nextStatus == "PAID") {
                        "Approve the withdrawal first before confirming manual UPI payment."
                    } else {
                        "Invalid status transition from $currentStatus to $nextStatus."
                    }
                }

                val userRef = db.collection("users").document(request.userId)
                val userSnap = tx.get(userRef)
                val currentBalance = userSnap.getLong("availableBalance") ?: 0L
                val currentReserved = userSnap.getLong("reservedBalance") ?: 0L
                val activeWdId = userSnap.getString("activeWithdrawalId")

                val wdUpdate = mutableMapOf<String, Any?>(
                    "status" to nextStatus,
                    "adminNote" to cleanNote,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanRef != null) {
                    wdUpdate["paymentReference"] = cleanRef
                }

                when (nextStatus) {
                    "PAID" -> {
                        wdUpdate["paidAt"] = FieldValue.serverTimestamp()
                        if (amountReserved) {
                            val userUpdate = mutableMapOf<String, Any?>(
                                "reservedBalance" to (currentReserved - amountCoins).coerceAtLeast(0L),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                            if (activeWdId == request.id) {
                                userUpdate["activeWithdrawalId"] = null
                            }
                            tx.update(userRef, userUpdate)
                        } else {
                            // Legacy pre-reservation withdrawal: debit on verified payout
                            check(currentBalance >= amountCoins) {
                                "User balance ($currentBalance) is lower than requested payout ($amountCoins)."
                            }
                            val userUpdate = mutableMapOf<String, Any?>(
                                "availableBalance" to (currentBalance - amountCoins),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                            if (activeWdId == request.id) {
                                userUpdate["activeWithdrawalId"] = null
                            }
                            tx.update(userRef, userUpdate)
                            val txRef = db.collection("transactions").document("wd_paid_${request.id}")
                            tx.set(
                                txRef,
                                mapOf(
                                    "userId" to request.userId,
                                    "type" to "WITHDRAWAL",
                                    "direction" to "DEBIT",
                                    "amountCoins" to amountCoins,
                                    "title" to "UPI Payout to $upiId (Ref: $cleanRef)".take(120),
                                    "referenceId" to request.id,
                                    "createdAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                    }

                    "REJECTED" -> {
                        if (amountReserved && !reservedRefunded) {
                            // Return reserved amount to availableBalance EXACTLY ONCE
                            wdUpdate["reservedRefunded"] = true
                            val userUpdate = mutableMapOf<String, Any?>(
                                "availableBalance" to (currentBalance + amountCoins),
                                "reservedBalance" to (currentReserved - amountCoins).coerceAtLeast(0L),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                            if (activeWdId == request.id) {
                                userUpdate["activeWithdrawalId"] = null
                            }
                            tx.update(userRef, userUpdate)

                            val refundTxRef = db.collection("transactions").document("wd_refund_${request.id}")
                            tx.set(
                                refundTxRef,
                                mapOf(
                                    "userId" to request.userId,
                                    "type" to "WITHDRAWAL_REFUND",
                                    "direction" to "CREDIT",
                                    "amountCoins" to amountCoins,
                                    "title" to "Withdrawal Refund ($upiId)".take(120),
                                    "referenceId" to request.id,
                                    "createdAt" to FieldValue.serverTimestamp()
                                )
                            )
                        } else if (activeWdId == request.id) {
                            tx.update(
                                userRef,
                                mapOf(
                                    "activeWithdrawalId" to null,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                    }
                }

                tx.update(wdRef, wdUpdate)

                val (notifTitle, notifBody) = when (nextStatus) {
                    "APPROVED" -> "Withdrawal Approved" to
                        "$amountCoins coins to $upiId approved. Payout is queued for UPI transfer."
                    "PROCESSING" -> "UPI Payout Processing" to
                        "$amountCoins coins to $upiId is currently being processed."
                    "PAID" -> "UPI Payout Paid!" to
                        "$amountCoins coins transferred to $upiId (Ref: $cleanRef)."
                    else -> "Withdrawal Rejected" to if (amountReserved && !reservedRefunded) {
                        "$amountCoins coins refunded to your available wallet. Note: $cleanNote"
                    } else {
                        "Withdrawal of $amountCoins coins rejected: $cleanNote"
                    }
                }
                val notifRef = userRef.collection("notifications").document()
                tx.set(
                    notifRef,
                    mapOf(
                        "title" to notifTitle,
                        "body" to notifBody.take(400),
                        "category" to "WITHDRAWAL",
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    /**
     * Fulfills or rejects a tiered /payout_requests document (Google Play Redeem Code or UPI Cash).
     * APPROVED/COMPLETED deducts reservedBalance cleanly, delivers redeemCode / paymentReference,
     * and saves lastRedeemCode on users/{userId};
     * REJECTED refunds reservedBalance -> availableBalance once with a WITHDRAWAL_REFUND ledger entry.
     */
    suspend fun fulfillPayoutRequest(
        request: WithdrawalRequest,
        nextStatus: String,
        redeemCode: String? = null,
        paymentReference: String? = null,
        adminNote: String = ""
    ): Result<Unit> {
        val collection = if (request.sourceCollection == "withdrawals") "withdrawals" else "payout_requests"
        val path = "$collection/${request.id}"
        return try {
            requireAdminUid()
            require(nextStatus in listOf("APPROVED", "COMPLETED", "REJECTED")) {
                "Unsupported payout status: $nextStatus"
            }
            val isApprove = nextStatus == "APPROVED" || nextStatus == "COMPLETED"
            val cleanCode = redeemCode?.trim()?.takeIf { it.isNotBlank() }?.take(64)
            val cleanRef = paymentReference?.trim()?.takeIf { it.isNotBlank() }?.take(120)
            if (isApprove && request.isRedeemCode) {
                require(!cleanCode.isNullOrBlank() && cleanCode.length >= 4) {
                    "Enter the Google Play Redeem Code before approving."
                }
            }
            val cleanNote = adminNote.trim().take(300).ifBlank {
                if (isApprove) {
                    if (request.isRedeemCode) "Google Play Redeem Code delivered" else "UPI Cash payout approved"
                } else {
                    "Payout request rejected — reserved coins refunded"
                }
            }

            db.runTransaction { tx ->
                val payoutRef = db.collection(collection).document(request.id)
                val snap = tx.get(payoutRef)
                check(snap.exists()) { "Payout request not found." }

                val currentStatus = snap.getString("status") ?: "PENDING"
                check(currentStatus == "PENDING") { "Payout request is already $currentStatus." }

                val coins = (snap.get("coins") as? Number)?.toLong()
                    ?: (snap.get("amountCoins") as? Number)?.toLong()
                    ?: request.effectiveCoins
                val amountReserved = snap.getBoolean("amountReserved") != false
                val reservedRefunded = snap.getBoolean("reservedRefunded") == true
                val isRedeem = (snap.getString("type") ?: request.type).equals("REDEEM_CODE", ignoreCase = true)
                val tierLabel = snap.getString("tierLabel")?.takeIf { it.isNotBlank() }
                    ?: request.tierLabel.ifBlank { "₹${request.amountInr}" }

                val userRef = db.collection("users").document(request.userId)
                val userSnap = tx.get(userRef)
                val userExists = userSnap.exists()
                val currentBalance = (userSnap.get("availableBalance") as? Number)?.toLong() ?: 0L
                val currentReserved = (userSnap.get("reservedBalance") as? Number)?.toLong() ?: 0L
                val activeWdId = userSnap.getString("activeWithdrawalId")

                val payoutUpdate = mutableMapOf<String, Any?>(
                    "status" to nextStatus,
                    "adminNote" to cleanNote,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanCode != null && collection == "payout_requests") {
                    payoutUpdate["redeemCode"] = cleanCode
                }
                if (cleanRef != null) {
                    payoutUpdate["paymentReference"] = cleanRef
                }

                if (isApprove) {
                    payoutUpdate["paidAt"] = FieldValue.serverTimestamp()
                    if (userExists) {
                        val userUpdate = mutableMapOf<String, Any?>(
                            "reservedBalance" to (currentReserved - coins).coerceAtLeast(0L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                        if (activeWdId == request.id) userUpdate["activeWithdrawalId"] = null
                        if (cleanCode != null) userUpdate["lastRedeemCode"] = cleanCode
                        tx.update(userRef, userUpdate)
                    }
                } else {
                    if (amountReserved && !reservedRefunded) {
                        payoutUpdate["reservedRefunded"] = true
                        if (userExists) {
                            val userUpdate = mutableMapOf<String, Any?>(
                                "availableBalance" to (currentBalance + coins),
                                "reservedBalance" to (currentReserved - coins).coerceAtLeast(0L),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                            if (activeWdId == request.id) userUpdate["activeWithdrawalId"] = null
                            tx.update(userRef, userUpdate)
                        }

                        val refundTxRef = db.collection("transactions").document("payout_refund_${request.id}")
                        tx.set(
                            refundTxRef,
                            mapOf(
                                "userId" to request.userId,
                                "type" to "WITHDRAWAL_REFUND",
                                "direction" to "CREDIT",
                                "amountCoins" to coins,
                                "title" to "$tierLabel Payout Refunded".take(120),
                                "referenceId" to request.id,
                                "createdAt" to FieldValue.serverTimestamp()
                            )
                        )
                    } else if (userExists && activeWdId == request.id) {
                        tx.update(
                            userRef,
                            mapOf(
                                "activeWithdrawalId" to null,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }

                tx.update(payoutRef, payoutUpdate)

                if (userExists) {
                    val (notifTitle, notifBody) = if (isApprove) {
                        if (isRedeem) {
                            "$tierLabel Play Redeem Code Ready!" to "Your Google Play Redeem Code ($cleanCode) is now ready in Wallet -> Payout History."
                        } else {
                            "$tierLabel UPI Cash Approved!" to "Your $tierLabel UPI payout has been approved.${if (cleanRef != null) " UTR: $cleanRef" else ""}"
                        }
                    } else {
                        "Payout Request Rejected" to "%,d reserved coins were refunded to your available wallet. Note: %s".format(coins, cleanNote)
                    }

                    val notifRef = userRef.collection("notifications").document()
                    tx.set(
                        notifRef,
                        mapOf(
                            "title" to notifTitle.take(100),
                            "body" to notifBody.take(400),
                            "category" to "WITHDRAWAL",
                            "read" to false,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun reviewWithdrawal(
        request: WithdrawalRequest,
        approve: Boolean,
        adminNote: String
    ): Result<Unit> = updateWithdrawalStatus(
        request = request,
        nextStatus = if (approve) "APPROVED" else "REJECTED",
        adminNote = adminNote
    )

    // --- BANNERS, ANNOUNCEMENTS & GLOBAL SETTINGS ---

    suspend fun saveBanner(
        existingId: String?,
        title: String,
        subtitle: String,
        badge: String,
        actionLabel: String,
        actionUrl: String?,
        bannerType: String,
        themeStyle: String,
        active: Boolean,
        priority: Long
    ): Result<Unit> {
        var path = "banners"
        return try {
            requireAdminUid()
            require(title.trim().length in 2..80) { "Banner title must be 2–80 chars." }
            require(subtitle.trim().length in 2..200) { "Banner subtitle must be 2–200 chars." }
            val cleanUrl = actionUrl?.trim()?.takeIf { it.isNotBlank() }?.take(500)

            if (existingId.isNullOrBlank()) {
                val docRef = db.collection("banners").document()
                path = docRef.path
                val payload = mapOf(
                    "title" to title.trim(),
                    "subtitle" to subtitle.trim(),
                    "badge" to badge.trim().ifBlank { "FEATURED" }.take(30),
                    "actionLabel" to actionLabel.trim().ifBlank { "Explore" }.take(30),
                    "actionUrl" to cleanUrl,
                    "bannerType" to if (bannerType in listOf("PROMO", "ANNOUNCEMENT")) bannerType else "PROMO",
                    "themeStyle" to if (themeStyle in listOf("VAULT", "REWARDS", "CYAN")) themeStyle else "VAULT",
                    "active" to active,
                    "priority" to priority.coerceIn(0L, 100L),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                path = "banners/$existingId"
                val update = mutableMapOf<String, Any?>(
                    "title" to title.trim(),
                    "subtitle" to subtitle.trim(),
                    "badge" to badge.trim().ifBlank { "FEATURED" }.take(30),
                    "actionLabel" to actionLabel.trim().ifBlank { "Explore" }.take(30),
                    "bannerType" to if (bannerType in listOf("PROMO", "ANNOUNCEMENT")) bannerType else "PROMO",
                    "themeStyle" to if (themeStyle in listOf("VAULT", "REWARDS", "CYAN")) themeStyle else "VAULT",
                    "active" to active,
                    "priority" to priority.coerceIn(0L, 100L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanUrl != null) update["actionUrl"] = cleanUrl
                db.collection("banners").document(existingId).update(update).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteBanner(bannerId: String): Result<Unit> {
        val path = "banners/$bannerId"
        return try {
            requireAdminUid()
            db.collection("banners").document(bannerId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun publishAnnouncement(
        title: String,
        body: String,
        category: String
    ): Result<Unit> {
        var path = "announcements"
        return try {
            requireAdminUid()
            require(title.trim().length in 2..100) { "Announcement title must be 2–100 chars." }
            require(body.trim().length in 2..500) { "Announcement message must be 2–500 chars." }
            val docRef = db.collection("announcements").document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "title" to title.trim(),
                    "body" to body.trim(),
                    "category" to if (category in listOf("ANNOUNCEMENT", "NEW_TASK", "PROMO")) category else "ANNOUNCEMENT",
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAnnouncement(announcementId: String): Result<Unit> {
        val path = "announcements/$announcementId"
        return try {
            requireAdminUid()
            db.collection("announcements").document(announcementId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveAppSettings(settings: AppSettings): Result<Unit> {
        val path = "app_settings/global"
        return try {
            requireAdminUid()
            val cleanGameId = settings.unityGameId.trim().ifBlank { DEFAULT_UNITY_GAME_ID }
            val cleanRewarded = settings.unityRewardedPlacementId.trim().ifBlank { DEFAULT_UNITY_REWARDED_PLACEMENT_ID }
            val cleanInterstitial = settings.unityInterstitialPlacementId.trim().ifBlank { DEFAULT_UNITY_INTERSTITIAL_PLACEMENT_ID }
            val cleanBanner = settings.unityBannerPlacementId.trim().ifBlank { DEFAULT_UNITY_BANNER_PLACEMENT_ID }

            require(UNITY_GAME_ID_REGEX.matches(cleanGameId)) {
                "Invalid Unity Android Game ID. Expected numeric ID (4–20 digits), e.g. $DEFAULT_UNITY_GAME_ID."
            }
            require(UNITY_PLACEMENT_REGEX.matches(cleanRewarded)) {
                "Invalid Unity Rewarded Placement ID. Expected e.g. $DEFAULT_UNITY_REWARDED_PLACEMENT_ID."
            }
            require(UNITY_PLACEMENT_REGEX.matches(cleanInterstitial)) {
                "Invalid Unity Interstitial Placement ID. Expected e.g. $DEFAULT_UNITY_INTERSTITIAL_PLACEMENT_ID."
            }
            require(UNITY_PLACEMENT_REGEX.matches(cleanBanner)) {
                "Invalid Unity Banner Placement ID. Expected e.g. $DEFAULT_UNITY_BANNER_PLACEMENT_ID."
            }

            val minWd = settings.minWithdrawalCoins.coerceIn(1L, 1_000_000L)
            val maxWd = settings.maxWithdrawalCoins.coerceIn(minWd, 10_000_000L)
            val payload = mapOf(
                "adsEnabled" to settings.adsEnabled,
                "interstitialAdsEnabled" to settings.interstitialAdsEnabled,
                "bannerAdsEnabled" to settings.bannerAdsEnabled,
                "dailyAdLimit" to settings.dailyAdLimit.coerceIn(0L, 100L),
                "rewardPerAd" to settings.rewardPerAd.coerceIn(0L, 10_000L),
                "adPlacement" to settings.adPlacement.trim().ifBlank { "DAILY_ADS_HUB" }.take(60),
                "adFrequencyMinutes" to settings.adFrequencyMinutes.coerceIn(0L, 1440L),
                "unityGameId" to cleanGameId.take(20),
                "unityRewardedPlacementId" to cleanRewarded.take(80),
                "unityInterstitialPlacementId" to cleanInterstitial.take(80),
                "unityBannerPlacementId" to cleanBanner.take(80),
                "unityTestMode" to settings.unityTestMode,
                "referralsEnabled" to settings.referralsEnabled,
                "referralBonusCoins" to settings.referralBonusCoins.coerceIn(0L, 100_000L),
                "referralConditionText" to settings.referralConditionText.trim().ifBlank { "Complete first approved task" }.take(240),
                "maxReferralRewards" to settings.maxReferralRewards.coerceIn(0L, 10_000L),
                "redeemEnabled" to settings.redeemEnabled,
                "defaultRedeemExpiryDays" to settings.defaultRedeemExpiryDays.coerceIn(1L, 365L),
                "maxRedeemRewardCoins" to settings.maxRedeemRewardCoins.coerceIn(1L, 100_000L),
                "minWithdrawalCoins" to minWd,
                "maxWithdrawalCoins" to maxWd,
                "withdrawalRulesText" to settings.withdrawalRulesText.trim().ifBlank {
                    "One active payout request at a time. Funds are reserved and paid after admin verification."
                }.take(400),
                "tasksEnabled" to settings.tasksEnabled,
                "withdrawalsEnabled" to settings.withdrawalsEnabled,
                "maintenanceMode" to settings.maintenanceMode,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            // Full overwrite ensures /app_settings/global contains only Unity Ads configuration fields
            db.collection("app_settings").document("global").set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private companion object {
        val UNITY_GAME_ID_REGEX = Regex("^[0-9]{4,20}$")
        val UNITY_PLACEMENT_REGEX = Regex("^[A-Za-z0-9_\\-]{2,80}$")
        val REDEEM_CODE_REGEX = Regex("^[A-Z0-9_\\-]{3,24}$")
    }
}
