package com.example.data

import android.content.Context
import com.example.R
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.model.ChatMessage
import com.example.model.DatingMatch
import com.example.model.DatingProfile
import com.example.model.LikeSignal
import com.example.model.SwipeRecord
import com.example.model.UserPreferences
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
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
import java.util.UUID

class OrbitRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun handleStreamError(error: Throwable, uid: String, op: OperationType, path: String): Nothing {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
        throw error
    }

    fun observeOwnProfile(userId: String): Flow<DatingProfile?> = flow {
        require(userId.isNotBlank()) { "User ID cannot be blank" }
        val path = "profiles/$userId"
        emitAll(
            db.collection("profiles").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(DatingProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error -> handleStreamError(error, userId, OperationType.GET, path) }
        )
    }

    fun observeDiscoverableProfiles(userId: String): Flow<List<DatingProfile>> = flow {
        require(userId.isNotBlank()) { "User ID cannot be blank" }
        val path = "profiles"
        emitAll(
            db.collection(path)
                .whereEqualTo("discoveryActive", true)
                .limit(50)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(DatingProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error -> handleStreamError(error, userId, OperationType.LIST, path) }
        )
    }

    fun observeUserPreferences(userId: String): Flow<UserPreferences?> = flow {
        require(userId.isNotBlank()) { "User ID cannot be blank" }
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(UserPreferences::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error -> handleStreamError(error, userId, OperationType.GET, path) }
        )
    }

    fun observeSwipes(userId: String): Flow<List<SwipeRecord>> = flow {
        require(userId.isNotBlank()) { "User ID cannot be blank" }
        val path = "users/$userId/swipes"
        emitAll(
            db.collection("users").document(userId).collection("swipes")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(SwipeRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error -> handleStreamError(error, userId, OperationType.LIST, path) }
        )
    }

    fun observeBlockedIds(userId: String): Flow<Set<String>> = flow {
        require(userId.isNotBlank()) { "User ID cannot be blank" }
        val path = "users/$userId/blocked"
        emitAll(
            db.collection("users").document(userId).collection("blocked")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { it.getString("targetId") ?: it.id }.toSet()
                }
                .catch { error -> handleStreamError(error, userId, OperationType.LIST, path) }
        )
    }

    fun observeIncomingLikes(userId: String): Flow<List<LikeSignal>> = flow {
        require(userId.isNotBlank()) { "User ID cannot be blank" }
        val path = "likes"
        emitAll(
            db.collection(path)
                .whereEqualTo("toUid", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(LikeSignal::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error -> handleStreamError(error, userId, OperationType.LIST, path) }
        )
    }

    fun observeMatches(userId: String): Flow<List<DatingMatch>> = flow {
        require(userId.isNotBlank()) { "User ID cannot be blank" }
        val path = "matches"
        emitAll(
            db.collection(path)
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(DatingMatch::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.lastMessageAt ?: it.createdAt }
                }
                .catch { error -> handleStreamError(error, userId, OperationType.LIST, path) }
        )
    }

    fun observeMessages(matchId: String, userId: String): Flow<List<ChatMessage>> = flow {
        require(userId.isNotBlank()) { "User ID cannot be blank" }
        require(matchId.isNotBlank()) { "Match ID cannot be blank" }
        val path = "matches/$matchId/messages"
        emitAll(
            db.collection("matches").document(matchId).collection("messages")
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .catch { error -> handleStreamError(error, userId, OperationType.LIST, path) }
        )
    }

    suspend fun saveProfile(profile: DatingProfile, existsAlready: Boolean): Result<Unit> {
        var docPath = "profiles/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val cleanName = profile.displayName.trim().take(40)
            require(cleanName.length >= 2) { "Display name must be at least 2 characters." }
            require(profile.age in 18..99) { "Members must be 18 or older." }
            val cleanCity = profile.city.trim().take(40)
            require(cleanCity.length >= 2) { "Please select a Brevard County city." }
            val cleanBio = profile.bio.trim().take(400)
            val cleanOccupation = profile.occupation.trim().take(80)
            val cleanLookingFor = profile.lookingFor.trim().ifBlank { "Long-term" }.take(40)
            val cleanInterests = profile.interests.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(20)
            val cleanCustom = profile.customInterests.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(15)
            val cleanAvatar = profile.avatarPreset.trim().ifBlank { "cocoa_surf" }.take(40)
            val cleanPhoto = profile.photoBase64?.takeIf { it.length <= 150000 }

            val docRef = db.collection("profiles").document(uid)
            docPath = docRef.path

            if (existsAlready) {
                val updates = mutableMapOf<String, Any>(
                    "displayName" to cleanName,
                    "age" to profile.age,
                    "city" to cleanCity,
                    "bio" to cleanBio,
                    "occupation" to cleanOccupation,
                    "lookingFor" to cleanLookingFor,
                    "interests" to cleanInterests,
                    "customInterests" to cleanCustom,
                    "avatarPreset" to cleanAvatar,
                    "discoveryActive" to profile.discoveryActive,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanPhoto != null) {
                    updates["photoBase64"] = cleanPhoto
                }
                docRef.update(updates).await()
            } else {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to cleanName,
                    "age" to profile.age,
                    "city" to cleanCity,
                    "bio" to cleanBio,
                    "occupation" to cleanOccupation,
                    "lookingFor" to cleanLookingFor,
                    "interests" to cleanInterests,
                    "customInterests" to cleanCustom,
                    "avatarPreset" to cleanAvatar,
                    "photoBase64" to cleanPhoto,
                    "discoveryActive" to profile.discoveryActive,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (existsAlready) OperationType.UPDATE else OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun savePreferences(prefs: UserPreferences, existsAlready: Boolean): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val minA = prefs.minAge.coerceIn(18L, 99L)
            val maxA = prefs.maxAge.coerceIn(minA, 99L)
            val cleanSelected = prefs.selectedFilterInterests.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(25)
            val cleanCustom = prefs.customInterests.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(20)
            val cleanCities = prefs.selectedCities.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(15)

            val docRef = db.collection("users").document(uid)
            docPath = docRef.path

            if (existsAlready) {
                docRef.update(
                    mapOf(
                        "selectedFilterInterests" to cleanSelected,
                        "customInterests" to cleanCustom,
                        "selectedCities" to cleanCities,
                        "filterMatchAll" to prefs.filterMatchAll,
                        "minAge" to minA,
                        "maxAge" to maxA,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "selectedFilterInterests" to cleanSelected,
                        "customInterests" to cleanCustom,
                        "selectedCities" to cleanCities,
                        "filterMatchAll" to prefs.filterMatchAll,
                        "minAge" to minA,
                        "maxAge" to maxA,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (existsAlready) OperationType.UPDATE else OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun recordSwipeAndMaybeMatch(
        myProfile: DatingProfile,
        targetProfile: DatingProfile,
        decision: String,
        incomingLikeUids: Set<String>
    ): Result<DatingMatch?> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/swipes/${targetProfile.userId}"
        return try {
            val uid = requireUserId()
            val targetUid = targetProfile.userId
            require(targetUid.isNotBlank() && targetUid != uid) { "Invalid target profile." }
            require(decision in listOf("LIKE", "PASS", "SPARK")) { "Invalid swipe decision." }

            // 1. Record swipe decision privately
            val swipeRef = db.collection("users").document(uid).collection("swipes").document(targetUid)
            docPath = swipeRef.path
            swipeRef.set(
                mapOf(
                    "targetId" to targetUid,
                    "decision" to decision,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            var createdMatch: DatingMatch? = null

            // 2. If LIKE or SPARK, emit like signal & check for mutual match
            if (decision == "LIKE" || decision == "SPARK") {
                val likeId = "${uid}_${targetUid}"
                val likeRef = db.collection("likes").document(likeId)
                docPath = likeRef.path
                likeRef.set(
                    mapOf(
                        "fromUid" to uid,
                        "toUid" to targetUid,
                        "type" to decision,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()

                // Check incoming likes set OR direct lookup of reverse like
                val reverseLikeDocPath = "likes/${targetUid}_${uid}"
                val hasReverseLike = if (targetUid in incomingLikeUids) {
                    true
                } else {
                    db.collection("likes").document("${targetUid}_${uid}").get().await().exists()
                }

                if (hasReverseLike) {
                    val (firstUid, secondUid) = if (uid < targetUid) uid to targetUid else targetUid to uid
                    val (firstProf, secondProf) = if (uid < targetUid) myProfile to targetProfile else targetProfile to myProfile
                    val matchId = "${firstUid}_${secondUid}"
                    val matchRef = db.collection("matches").document(matchId)
                    docPath = matchRef.path

                    val shared = myProfile.allInterests()
                        .filter { myTag -> targetProfile.allInterests().any { it.equals(myTag, ignoreCase = true) } }
                        .take(20)

                    val welcomePreview = if (decision == "SPARK") {
                        "Sent a Space Coast Spark!"
                    } else {
                        "You matched on Orbit 321!"
                    }

                    val existingMatch = matchRef.get().await()
                    if (!existingMatch.exists()) {
                        matchRef.set(
                            mapOf(
                                "memberUids" to listOf(firstUid, secondUid),
                                "uidA" to firstUid,
                                "uidB" to secondUid,
                                "userAName" to firstProf.displayName.take(40),
                                "userBName" to secondProf.displayName.take(40),
                                "userACity" to firstProf.city.take(40),
                                "userBCity" to secondProf.city.take(40),
                                "userAAvatar" to firstProf.avatarPreset.take(40),
                                "userBAvatar" to secondProf.avatarPreset.take(40),
                                "sharedInterests" to shared,
                                "lastMessage" to welcomePreview,
                                "lastMessageAt" to FieldValue.serverTimestamp(),
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                    createdMatch = DatingMatch(
                        id = matchId,
                        memberUids = listOf(firstUid, secondUid),
                        uidA = firstUid,
                        uidB = secondUid,
                        userAName = firstProf.displayName,
                        userBName = secondProf.displayName,
                        userACity = firstProf.city,
                        userBCity = secondProf.city,
                        userAAvatar = firstProf.avatarPreset,
                        userBAvatar = secondProf.avatarPreset,
                        sharedInterests = shared,
                        lastMessage = welcomePreview
                    )
                }
            }
            Result.success(createdMatch)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun clearPassSwipes(passTargetIds: List<String>): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/swipes"
        return try {
            val uid = requireUserId()
            val batch = db.batch()
            passTargetIds.forEach { targetId ->
                if (targetId.isNotBlank()) {
                    val ref = db.collection("users").document(uid).collection("swipes").document(targetId)
                    batch.delete(ref)
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun sendMessage(match: DatingMatch, text: String): Result<Unit> {
        var docPath = "matches/${match.id}/messages"
        return try {
            val uid = requireUserId()
            val cleanText = text.trim()
            require(cleanText.isNotEmpty() && cleanText.length <= 1000) {
                "Message must be between 1 and 1000 characters."
            }
            require(uid in match.memberUids && match.memberUids.size == 2) {
                "You are not a member of this match."
            }
            val msgRef = db.collection("matches").document(match.id).collection("messages").document()
            docPath = msgRef.path
            msgRef.set(
                mapOf(
                    "senderId" to uid,
                    "memberUids" to match.memberUids,
                    "text" to cleanText,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val matchRef = db.collection("matches").document(match.id)
            docPath = matchRef.path
            matchRef.update(
                mapOf(
                    "lastMessage" to cleanText.take(500),
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun unmatch(matchId: String): Result<Unit> {
        var docPath = "matches/$matchId"
        return try {
            requireUserId()
            require(matchId.isNotBlank()) { "Match ID cannot be blank." }
            db.collection("matches").document(matchId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun blockAndMaybeReport(
        targetUid: String,
        matchId: String?,
        reason: String,
        details: String,
        submitReport: Boolean
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/blocked/$targetUid"
        return try {
            val uid = requireUserId()
            require(targetUid.isNotBlank() && targetUid != uid) { "Invalid user to block." }

            db.collection("users").document(uid).collection("blocked").document(targetUid)
                .set(
                    mapOf(
                        "targetId" to targetUid,
                        "reason" to reason.take(200),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()

            if (!matchId.isNullOrBlank()) {
                docPath = "matches/$matchId"
                db.collection("matches").document(matchId).delete().await()
            }

            if (submitReport) {
                val reportId = "rep_${UUID.randomUUID().toString().replace("-", "").take(16)}"
                val reportRef = db.collection("reports").document(reportId)
                docPath = reportRef.path
                reportRef.set(
                    mapOf(
                        "reporterId" to uid,
                        "reportedUserId" to targetUid,
                        "reason" to reason.trim().ifBlank { "Safety concern" }.take(80),
                        "details" to details.trim().take(500),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteAccountAndData(): Result<Unit> {
        var docPath = "profiles/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val user = auth.currentUser
                ?: throw IllegalStateException("User must be signed in before deleting account.")
            val uid = user.uid

            // 1. Delete user's swipes and blocked subcollections
            val swipesSnap = db.collection("users").document(uid).collection("swipes").get().await()
            swipesSnap.documents.forEach { it.reference.delete().await() }

            val blockedSnap = db.collection("users").document(uid).collection("blocked").get().await()
            blockedSnap.documents.forEach { it.reference.delete().await() }

            // 2. Delete outgoing likes and matches
            docPath = "likes"
            val likesSnap = db.collection("likes").whereEqualTo("fromUid", uid).get().await()
            likesSnap.documents.forEach { it.reference.delete().await() }

            docPath = "matches"
            val matchesSnap = db.collection("matches").whereArrayContains("memberUids", uid).get().await()
            matchesSnap.documents.forEach { it.reference.delete().await() }

            // 3. Delete profile and private user preferences
            docPath = "profiles/$uid"
            db.collection("profiles").document(uid).delete().await()

            docPath = "users/$uid"
            db.collection("users").document(uid).delete().await()

            // 4. Delete Firebase Auth account (may require recent login)
            user.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
