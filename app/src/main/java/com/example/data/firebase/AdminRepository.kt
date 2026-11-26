package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.model.AccountStatus
import com.example.data.model.AdminInvite
import com.example.data.model.AdminPermission
import com.example.data.model.AdminRole
import com.example.data.model.AdminStatus
import com.example.data.model.AdminUser
import com.example.data.model.AuditLog
import com.example.data.model.BackupRecord
import com.example.data.model.GamePlayer
import com.example.data.model.ModerationEntry
import com.example.data.model.PlayerActivity
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

class AdminRepository(
    val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    companion object {
        const val MASTER_ADMIN_EMAIL = "deya62137@gmail.com"
    }

    internal fun requireUid(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Admin must be signed in with Google.")

    internal suspend fun writeAuditLog(
        actor: AdminUser,
        action: String,
        targetType: String,
        targetId: String,
        details: String,
    ) {
        val logRef = db.collection("audit_logs").document()
        val payload = mapOf(
            "actorUid" to actor.uid,
            "actorEmail" to actor.email,
            "actorRole" to actor.role,
            "action" to action.take(80),
            "targetType" to targetType.take(60),
            "targetId" to targetId.take(128),
            "details" to details.take(500),
            "createdAt" to FieldValue.serverTimestamp(),
        )
        logRef.set(payload).await()
    }

    suspend fun bootstrapAdminSession(user: FirebaseUser): Result<AdminUser?> {
        val uid = user.uid
        val email = (user.email ?: "").trim().lowercase()
        val displayName = (user.displayName ?: email.substringBefore("@").ifBlank { "Admin" }).take(80)
        return try {
            val adminRef = db.collection("admins").document(uid)
            val existingSnap = adminRef.get().await()
            if (existingSnap.exists()) {
                val existingAdmin = existingSnap.toObject(
                    AdminUser::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                if (existingAdmin != null) {
                    adminRef.update(
                        mapOf(
                            "lastLoginAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                    if (existingAdmin.roleEnum == AdminRole.MASTER_ADMIN) {
                        ensureStarterDataSeeded(existingAdmin)
                    }
                    return Result.success(existingAdmin)
                }
            }

            if (email == MASTER_ADMIN_EMAIL && user.isEmailVerified) {
                val allPerms = AdminPermission.allKeys()
                val payload = mapOf(
                    "uid" to uid,
                    "email" to email,
                    "displayName" to displayName,
                    "role" to AdminRole.MASTER_ADMIN.name,
                    "permissions" to allPerms,
                    "status" to AdminStatus.ACTIVE.name,
                    "createdBy" to uid,
                    "lastLoginAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                adminRef.set(payload).await()
                val master = AdminUser(
                    id = uid,
                    uid = uid,
                    email = email,
                    displayName = displayName,
                    role = AdminRole.MASTER_ADMIN.name,
                    permissions = allPerms,
                    status = AdminStatus.ACTIVE.name,
                    createdBy = uid,
                )
                writeAuditLog(
                    actor = master,
                    action = "MASTER_ADMIN_LOGIN",
                    targetType = "ADMIN",
                    targetId = uid,
                    details = "Master Admin console session authenticated ($email)."
                )
                ensureStarterDataSeeded(master)
                return Result.success(master)
            }

            if (email.isNotBlank() && user.isEmailVerified) {
                val inviteRef = db.collection("admin_invites").document(email)
                val inviteSnap = inviteRef.get().await()
                if (inviteSnap.exists()) {
                    val invite = inviteSnap.toObject(AdminInvite::class.java)
                    if (invite != null && invite.status == "PENDING") {
                        val batch = db.batch()
                        val adminPayload = mapOf(
                            "uid" to uid,
                            "email" to email,
                            "displayName" to invite.displayName.ifBlank { displayName },
                            "role" to invite.role,
                            "permissions" to invite.permissions,
                            "status" to AdminStatus.ACTIVE.name,
                            "actionPinHash" to invite.actionPinHash,
                            "createdBy" to invite.invitedBy,
                            "lastLoginAt" to FieldValue.serverTimestamp(),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ).filterValues { it != null }
                        batch.set(adminRef, adminPayload)
                        batch.update(
                            inviteRef,
                            mapOf(
                                "status" to "CLAIMED",
                                "updatedAt" to FieldValue.serverTimestamp(),
                            )
                        )
                        batch.commit().await()
                        val claimed = AdminUser(
                            id = uid,
                            uid = uid,
                            email = email,
                            displayName = invite.displayName.ifBlank { displayName },
                            role = invite.role,
                            permissions = invite.permissions,
                            status = AdminStatus.ACTIVE.name,
                            actionPinHash = invite.actionPinHash,
                            createdBy = invite.invitedBy,
                        )
                        writeAuditLog(
                            actor = claimed,
                            action = "STAFF_INVITE_CLAIMED",
                            targetType = "ADMIN",
                            targetId = uid,
                            details = "Invited ${invite.role} claimed access ($email)."
                        )
                        return Result.success(claimed)
                    }
                }
            }

            Result.success(null)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "admins/$uid")
            Result.failure(e)
        }
    }

    fun observeCurrentAdmin(uid: String): Flow<AdminUser?> = flow {
        if (uid.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "admins/$uid"
        emitAll(
            db.collection("admins").document(uid)
                .snapshots()
                .map { snap ->
                    snap.toObject(AdminUser::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val unwrapped = unwrapFirestoreError(error)
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(unwrapped, OperationType.GET, path)
                    }
                    throw unwrapped
                }
        )
    }

    fun observePlayers(): Flow<List<GamePlayer>> = flow {
        val uid = requireUid()
        val path = "players"
        emitAll(
            db.collection(path)
                .orderBy("registeredAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(GamePlayer::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val unwrapped = unwrapFirestoreError(error)
                    if (auth.currentUser?.uid == uid) handleFirestoreError(unwrapped, OperationType.LIST, path)
                    throw unwrapped
                }
        )
    }

    fun observePlayerModerationHistory(playerId: String): Flow<List<ModerationEntry>> = flow {
        val uid = requireUid()
        val path = "players/$playerId/moderation_history"
        emitAll(
            db.collection("players").document(playerId).collection("moderation_history")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ModerationEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val unwrapped = unwrapFirestoreError(error)
                    if (auth.currentUser?.uid == uid) handleFirestoreError(unwrapped, OperationType.LIST, path)
                    throw unwrapped
                }
        )
    }

    fun observePlayerActivities(playerId: String): Flow<List<PlayerActivity>> = flow {
        val uid = requireUid()
        val path = "players/$playerId/activity_logs"
        emitAll(
            db.collection("players").document(playerId).collection("activity_logs")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(PlayerActivity::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val unwrapped = unwrapFirestoreError(error)
                    if (auth.currentUser?.uid == uid) handleFirestoreError(unwrapped, OperationType.LIST, path)
                    throw unwrapped
                }
        )
    }

    suspend fun createPlayer(
        playerName: String,
        username: String,
        mobileNumber: String?,
        city: String?,
        initialCoins: Long,
        actor: AdminUser,
    ): Result<Unit> {
        val cleanName = playerName.trim()
        val cleanUsername = username.trim()
        if (cleanName.isBlank() || cleanUsername.length < 2) {
            return Result.failure(IllegalArgumentException("Enter a valid player name and username."))
        }
        val docRef = db.collection("players").document()
        val codeSuffix = docRef.id.takeLast(4).uppercase()
        val playerCode = "IOW-PLR-$codeSuffix"
        return try {
            requireUid()
            val payload = mapOf(
                "playerCode" to playerCode,
                "playerName" to cleanName.take(80),
                "username" to cleanUsername.take(40),
                "mobileNumber" to mobileNumber?.trim()?.takeIf { it.isNotBlank() }?.take(24),
                "city" to city?.trim()?.takeIf { it.isNotBlank() }?.take(60),
                "online" to false,
                "accountStatus" to AccountStatus.ACTIVE.name,
                "canLogin" to true,
                "multiplayerAllowed" to true,
                "coinBalance" to initialCoins.coerceAtLeast(0L),
                "ownedVehiclesCount" to 0L,
                "ownedVehicles" to emptyList<String>(),
                "ownedItems" to listOf("Starter Kurta Outfit"),
                "riskScore" to 0L,
                "flaggedForCheat" to false,
                "registeredAt" to FieldValue.serverTimestamp(),
                "lastActiveAt" to FieldValue.serverTimestamp(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            docRef.set(payload).await()
            writeAuditLog(actor, "CREATE_PLAYER", "PLAYER", docRef.id, "Registered $cleanName ($playerCode)")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun suspendPlayer(
        player: GamePlayer,
        reason: String,
        actor: AdminUser,
    ): Result<Unit> {
        val cleanReason = reason.trim()
        if (cleanReason.length < 3) {
            return Result.failure(IllegalArgumentException("Suspension reason must be at least 3 characters."))
        }
        val playerRef = db.collection("players").document(player.id)
        return try {
            val uid = requireUid()
            val batch = db.batch()
            batch.update(
                playerRef,
                mapOf(
                    "online" to false,
                    "accountStatus" to AccountStatus.SUSPENDED.name,
                    "canLogin" to false,
                    "multiplayerAllowed" to false,
                    "suspensionReason" to cleanReason.take(300),
                    "suspendedBy" to uid,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            val modRef = playerRef.collection("moderation_history").document()
            batch.set(
                modRef,
                mapOf(
                    "playerId" to player.id,
                    "action" to "SUSPENDED",
                    "reason" to cleanReason.take(300),
                    "performedByUid" to uid,
                    "performedByEmail" to actor.email,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            val logRef = db.collection("audit_logs").document()
            batch.set(
                logRef,
                mapOf(
                    "actorUid" to uid,
                    "actorEmail" to actor.email,
                    "actorRole" to actor.role,
                    "action" to "SUSPEND_PLAYER",
                    "targetType" to "PLAYER",
                    "targetId" to player.playerCode.ifBlank { player.id },
                    "details" to "Suspended ${player.playerName} (${player.playerCode}): $cleanReason",
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, playerRef.path)
            Result.failure(e)
        }
    }

    suspend fun reactivatePlayer(
        player: GamePlayer,
        reason: String,
        actor: AdminUser,
    ): Result<Unit> {
        val cleanReason = reason.trim().ifBlank { "Account reviewed and reactivated by Admin." }
        val playerRef = db.collection("players").document(player.id)
        return try {
            val uid = requireUid()
            val batch = db.batch()
            batch.update(
                playerRef,
                mapOf(
                    "accountStatus" to AccountStatus.REACTIVATED.name,
                    "canLogin" to true,
                    "multiplayerAllowed" to true,
                    "suspensionReason" to "",
                    "flaggedForCheat" to false,
                    "riskScore" to 0L,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            val modRef = playerRef.collection("moderation_history").document()
            batch.set(
                modRef,
                mapOf(
                    "playerId" to player.id,
                    "action" to "REACTIVATED",
                    "reason" to cleanReason.take(300),
                    "performedByUid" to uid,
                    "performedByEmail" to actor.email,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            val logRef = db.collection("audit_logs").document()
            batch.set(
                logRef,
                mapOf(
                    "actorUid" to uid,
                    "actorEmail" to actor.email,
                    "actorRole" to actor.role,
                    "action" to "REACTIVATE_PLAYER",
                    "targetType" to "PLAYER",
                    "targetId" to player.playerCode.ifBlank { player.id },
                    "details" to "Reactivated ${player.playerName} (${player.playerCode}): $cleanReason",
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, playerRef.path)
            Result.failure(e)
        }
    }

    suspend fun togglePlayerCheatFlag(
        player: GamePlayer,
        flagged: Boolean,
        reason: String,
        actor: AdminUser,
    ): Result<Unit> {
        val playerRef = db.collection("players").document(player.id)
        return try {
            val uid = requireUid()
            val batch = db.batch()
            batch.update(
                playerRef,
                mapOf(
                    "flaggedForCheat" to flagged,
                    "riskScore" to if (flagged) maxOf(player.riskScore, 85L) else 0L,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            val modRef = playerRef.collection("moderation_history").document()
            batch.set(
                modRef,
                mapOf(
                    "playerId" to player.id,
                    "action" to if (flagged) "FLAGGED" else "CLEARED",
                    "reason" to reason.trim().ifBlank { if (flagged) "Anti-cheat telemetry alert" else "Cleared after verification" }.take(300),
                    "performedByUid" to uid,
                    "performedByEmail" to actor.email,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            writeAuditLog(
                actor,
                if (flagged) "FLAG_CHEAT" else "CLEAR_CHEAT_FLAG",
                "PLAYER",
                player.playerCode,
                reason
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, playerRef.path)
            Result.failure(e)
        }
    }

    fun observeAuditLogs(): Flow<List<AuditLog>> = flow {
        val uid = requireUid()
        val path = "audit_logs"
        emitAll(
            db.collection(path)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(100)
                .snapshots()
                .map { snap ->
                    snap.toObjects(AuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val unwrapped = unwrapFirestoreError(error)
                    if (auth.currentUser?.uid == uid) handleFirestoreError(unwrapped, OperationType.LIST, path)
                    throw unwrapped
                }
        )
    }

    fun observeBackups(): Flow<List<BackupRecord>> = flow {
        val uid = requireUid()
        val path = "backups"
        emitAll(
            db.collection(path)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(20)
                .snapshots()
                .map { snap ->
                    snap.toObjects(BackupRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val unwrapped = unwrapFirestoreError(error)
                    if (auth.currentUser?.uid == uid) handleFirestoreError(unwrapped, OperationType.LIST, path)
                    throw unwrapped
                }
        )
    }

    suspend fun createBackupSnapshotJson(label: String, actor: AdminUser): Result<String> {
        val collections = listOf(
            "players", "vehicles", "coin_packages", "transactions",
            "rewards", "game_content", "map_locations", "multiplayer_groups",
            "reports", "game_updates", "system_config"
        )
        return try {
            val uid = requireUid()
            val root = JSONObject()
            val collectionsJson = JSONObject()
            var totalRecords = 0
            for (col in collections) {
                val snap = db.collection(col).get().await()
                val arr = JSONArray()
                for (doc in snap.documents) {
                    val docObj = JSONObject()
                    docObj.put("_docId", doc.id)
                    docObj.put("data", mapToJsonObject(doc.data ?: emptyMap()))
                    arr.put(docObj)
                    totalRecords++
                }
                collectionsJson.put(col, arr)
            }
            root.put("app", "India3D Admin")
            root.put("exportedAtMillis", System.currentTimeMillis())
            root.put("exportedBy", actor.email)
            root.put("collections", collectionsJson)

            val jsonString = root.toString(2)
            val checksum = sha256Hex(jsonString)
            val backupRef = db.collection("backups").document()
            backupRef.set(
                mapOf(
                    "label" to label.trim().ifBlank { "Manual Backup" }.take(120),
                    "createdByUid" to uid,
                    "createdByEmail" to actor.email,
                    "recordCount" to totalRecords.toLong(),
                    "collectionsIncluded" to collections,
                    "checksumSha256" to checksum,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            writeAuditLog(
                actor,
                "CREATE_BACKUP",
                "BACKUP",
                backupRef.id,
                "Backed up $totalRecords records across ${collections.size} collections (SHA-256: ${checksum.take(12)}...)"
            )
            Result.success(jsonString)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "backups")
            Result.failure(e)
        }
    }

    suspend fun restoreFromBackupJson(jsonString: String, actor: AdminUser): Result<Int> {
        return try {
            requireUid()
            val root = JSONObject(jsonString)
            val collectionsJson = root.getJSONObject("collections")
            val allowedCols = setOf(
                "vehicles", "coin_packages", "rewards", "game_content", "map_locations", "system_config"
            )
            var restored = 0
            val batch = db.batch()
            val keys = collectionsJson.keys()
            while (keys.hasNext()) {
                val col = keys.next()
                if (col !in allowedCols) continue
                val arr = collectionsJson.getJSONArray(col)
                for (i in 0 until arr.length()) {
                    val item = arr.getJSONObject(i)
                    val docId = item.getString("_docId")
                    val rawData = jsonObjectToMap(item.getJSONObject("data")).toMutableMap()
                    rawData["updatedAt"] = FieldValue.serverTimestamp()
                    if (!rawData.containsKey("createdAt")) {
                        rawData["createdAt"] = FieldValue.serverTimestamp()
                    }
                    batch.set(db.collection(col).document(docId), rawData)
                    restored++
                }
            }
            if (restored > 0) {
                batch.commit().await()
            }
            writeAuditLog(
                actor,
                "RESTORE_BACKUP",
                "SYSTEM",
                "restore",
                "Restored $restored catalog & config documents from verified JSON backup."
            )
            Result.success(restored)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "restore")
            Result.failure(e)
        }
    }

    private fun mapToJsonObject(map: Map<String, Any?>): JSONObject {
        val obj = JSONObject()
        for ((k, v) in map) {
            when (v) {
                null -> Unit
                is Timestamp -> obj.put(k, v.seconds * 1000L)
                is Map<*, *> -> {
                    @Suppress("UNCHECKED_CAST")
                    obj.put(k, mapToJsonObject(v as Map<String, Any?>))
                }
                is List<*> -> obj.put(k, JSONArray(v))
                else -> obj.put(k, v)
            }
        }
        return obj
    }

    private fun jsonObjectToMap(obj: JSONObject): Map<String, Any> {
        val result = mutableMapOf<String, Any>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            if (k == "createdAt" || k == "updatedAt" || k == "registeredAt" || k == "lastActiveAt") continue
            val v = obj.get(k)
            when (v) {
                is JSONArray -> {
                    val list = mutableListOf<Any>()
                    for (i in 0 until v.length()) list.add(v.get(i))
                    result[k] = list
                }
                is JSONObject -> result[k] = jsonObjectToMap(v)
                else -> result[k] = v
            }
        }
        return result
    }

    suspend fun ensureStarterDataSeeded(actor: AdminUser) {
        val configRef = db.collection("system_config").document("global")
        val configSnap = configRef.get().await()
        if (configSnap.exists()) return

        val batch = db.batch()
        val now = FieldValue.serverTimestamp()

        batch.set(
            configRef,
            mapOf(
                "latestContentVersion" to "v2.4.0-ota",
                "minEngineVersion" to "2.1.0",
                "maintenanceMode" to false,
                "maintenanceMessage" to "Scheduled highway server upgrade in progress. Back shortly!",
                "antiCheatEnabled" to true,
                "maxAllowedSpeedKmh" to 380L,
                "dailyCoinEarnCap" to 25000L,
                "globalAnnouncement" to "Monsoon Drift Championship live in Mumbai & Goa!",
                "bootstrapCompleted" to true,
                "updatedByUid" to actor.uid,
                "createdAt" to now,
                "updatedAt" to now,
            )
        )

        val starterPlayers = listOf(
            "plr_1001" to mapOf(
                "playerCode" to "IOW-PLR-1001", "playerName" to "Aarav Deshmukh", "username" to "aarav_drift",
                "mobileNumber" to "+91 98201 44120", "city" to "Mumbai", "online" to true,
                "accountStatus" to "ACTIVE", "canLogin" to true, "multiplayerAllowed" to true,
                "coinBalance" to 14500L, "ownedVehiclesCount" to 3L,
                "ownedVehicles" to listOf("Royal Enfield 650 GT", "Mahindra Thar 4x4", "Tata Nexon EV"),
                "ownedItems" to listOf("Carbon Racing Helmet", "Mumbai Taxi Livery"),
                "riskScore" to 6L, "flaggedForCheat" to false, "lastIpRegion" to "IN-MH",
                "registeredAt" to now, "lastActiveAt" to now, "createdAt" to now, "updatedAt" to now
            ),
            "plr_1002" to mapOf(
                "playerCode" to "IOW-PLR-1002", "playerName" to "Priya Nair", "username" to "priya_blr",
                "mobileNumber" to "+91 99002 77315", "city" to "Bengaluru", "online" to true,
                "accountStatus" to "ACTIVE", "canLogin" to true, "multiplayerAllowed" to true,
                "coinBalance" to 28900L, "ownedVehiclesCount" to 4L,
                "ownedVehicles" to listOf("Bajaj Pulsar NS400", "Hyundai Creta Turbo", "Royal Enfield 650 GT", "Bajaj Auto RE"),
                "ownedItems" to listOf("Neon Visor", "Electronic City Garage Pass"),
                "riskScore" to 2L, "flaggedForCheat" to false, "lastIpRegion" to "IN-KA",
                "registeredAt" to now, "lastActiveAt" to now, "createdAt" to now, "updatedAt" to now
            ),
            "plr_1003" to mapOf(
                "playerCode" to "IOW-PLR-1003", "playerName" to "Vikram Rathore", "username" to "vikram_modz",
                "mobileNumber" to "+91 94140 88211", "city" to "Jaipur", "online" to false,
                "accountStatus" to "SUSPENDED", "canLogin" to false, "multiplayerAllowed" to false,
                "suspensionReason" to "Speed multiplier hack (495 km/h in 180 km/h zone)", "suspendedBy" to actor.uid,
                "coinBalance" to 1200L, "ownedVehiclesCount" to 1L,
                "ownedVehicles" to listOf("Bajaj Pulsar NS400"), "ownedItems" to listOf("Desert Rider Jacket"),
                "riskScore" to 92L, "flaggedForCheat" to true, "lastIpRegion" to "IN-RJ",
                "registeredAt" to now, "lastActiveAt" to now, "createdAt" to now, "updatedAt" to now
            ),
            "plr_1004" to mapOf(
                "playerCode" to "IOW-PLR-1004", "playerName" to "Rohan Verma", "username" to "rohan_del",
                "mobileNumber" to "+91 98112 55390", "city" to "New Delhi", "online" to true,
                "accountStatus" to "REACTIVATED", "canLogin" to true, "multiplayerAllowed" to true,
                "coinBalance" to 6400L, "ownedVehiclesCount" to 2L,
                "ownedVehicles" to listOf("Mahindra Scorpio-N", "TVS Apache RR310"), "ownedItems" to listOf("India Gate Emblem"),
                "riskScore" to 12L, "flaggedForCheat" to false, "lastIpRegion" to "IN-DL",
                "registeredAt" to now, "lastActiveAt" to now, "createdAt" to now, "updatedAt" to now
            ),
            "plr_1005" to mapOf(
                "playerCode" to "IOW-PLR-1005", "playerName" to "Ananya Kulkarni", "username" to "ananya_goa",
                "city" to "Panaji", "online" to false,
                "accountStatus" to "ACTIVE", "canLogin" to true, "multiplayerAllowed" to true,
                "coinBalance" to 9800L, "ownedVehiclesCount" to 2L,
                "ownedVehicles" to listOf("Vespa SXL Coastal", "Mahindra Thar 4x4"), "ownedItems" to listOf("Konkan Sunset Decal"),
                "riskScore" to 0L, "flaggedForCheat" to false, "lastIpRegion" to "IN-GA",
                "registeredAt" to now, "lastActiveAt" to now, "createdAt" to now, "updatedAt" to now
            )
        )
        starterPlayers.forEach { (id, data) -> batch.set(db.collection("players").document(id), data) }

        batch.set(
            db.collection("players").document("plr_1001").collection("activity_logs").document("act_1"),
            mapOf("playerId" to "plr_1001", "eventType" to "LOGIN", "summary" to "Logged into IN-MUM-01 free roam", "city" to "Mumbai", "deviceInfo" to "OnePlus 13R", "createdAt" to now)
        )
        batch.set(
            db.collection("players").document("plr_1001").collection("activity_logs").document("act_2"),
            mapOf("playerId" to "plr_1001", "eventType" to "RACE_COMPLETE", "summary" to "Won Bandra-Worli Sea Link Sprint (+450 coins)", "city" to "Mumbai", "deviceInfo" to "OnePlus 13R", "createdAt" to now)
        )
        batch.set(
            db.collection("players").document("plr_1003").collection("moderation_history").document("mod_1"),
            mapOf("playerId" to "plr_1003", "action" to "SUSPENDED", "reason" to "Speed multiplier hack (495 km/h in 180 km/h zone)", "performedByUid" to actor.uid, "performedByEmail" to actor.email, "createdAt" to now)
        )
        batch.set(
            db.collection("players").document("plr_1004").collection("moderation_history").document("mod_2"),
            mapOf("playerId" to "plr_1004", "action" to "REACTIVATED", "reason" to "False-positive lag spike cleared on review", "performedByUid" to actor.uid, "performedByEmail" to actor.email, "createdAt" to now)
        )

        val starterVehicles = listOf(
            "veh_re650" to mapOf("name" to "Royal Enfield 650 GT", "category" to "BIKE", "description" to "Iconic Indian cafe racer tuned for coastal expressways.", "topSpeedKmh" to 178L, "acceleration" to 80L, "handling" to 89L, "engineSpec" to "648cc Parallel Twin", "seats" to 2L, "coinPrice" to 4200L, "modelAssetUrl" to "assets/models/bikes/re_650_gt.glb", "availability" to "AVAILABLE", "published" to true, "createdAt" to now, "updatedAt" to now),
            "veh_thar" to mapOf("name" to "Mahindra Thar 4x4", "category" to "SUV", "description" to "Rugged off-road Indian 4x4 built for Ladakh trails and dunes.", "topSpeedKmh" to 165L, "acceleration" to 74L, "handling" to 85L, "engineSpec" to "2.0L mStallion Turbo", "seats" to 4L, "coinPrice" to 6800L, "modelAssetUrl" to "assets/models/suv/thar_4x4.glb", "availability" to "AVAILABLE", "published" to true, "createdAt" to now, "updatedAt" to now),
            "veh_nexon_ev" to mapOf("name" to "Tata Nexon EV Racer", "category" to "CAR", "description" to "Instant-torque electric crossover tuned for metro street circuits.", "topSpeedKmh" to 192L, "acceleration" to 88L, "handling" to 91L, "engineSpec" to "Dual Motor 145kW EV", "seats" to 5L, "coinPrice" to 5900L, "modelAssetUrl" to "assets/models/cars/nexon_ev.glb", "availability" to "AVAILABLE", "published" to true, "createdAt" to now, "updatedAt" to now),
            "veh_ns400" to mapOf("name" to "Bajaj Pulsar NS400Z", "category" to "BIKE", "description" to "Agile streetfighter bike popular in city drift events.", "topSpeedKmh" to 162L, "acceleration" to 84L, "handling" to 92L, "engineSpec" to "373cc Liquid Cooled", "seats" to 2L, "coinPrice" to 2600L, "modelAssetUrl" to "assets/models/bikes/pulsar_ns400.glb", "availability" to "AVAILABLE", "published" to true, "createdAt" to now, "updatedAt" to now),
            "veh_auto" to mapOf("name" to "Bajaj Auto RE Turbo", "category" to "COMMERCIAL", "description" to "Classic yellow-black Indian three-wheeler with nitrous career mode.", "topSpeedKmh" to 118L, "acceleration" to 70L, "handling" to 95L, "engineSpec" to "236cc Turbo CNG", "seats" to 4L, "coinPrice" to 1200L, "modelAssetUrl" to "assets/models/commercial/auto_re.glb", "availability" to "AVAILABLE", "published" to true, "createdAt" to now, "updatedAt" to now)
        )
        starterVehicles.forEach { (id, data) -> batch.set(db.collection("vehicles").document(id), data) }

        val starterPackages = listOf(
            "pkg_starter" to mapOf("title" to "Mumbai Starter Pouch", "coins" to 1000L, "bonusCoins" to 100L, "priceInr" to 79L, "tag" to "POPULAR", "enabled" to true, "createdAt" to now, "updatedAt" to now),
            "pkg_highway" to mapOf("title" to "Expressway Pack", "coins" to 5000L, "bonusCoins" to 750L, "priceInr" to 349L, "tag" to "BEST VALUE", "enabled" to true, "createdAt" to now, "updatedAt" to now),
            "pkg_maharaja" to mapOf("title" to "Maharaja Garage Chest", "coins" to 15000L, "bonusCoins" to 3500L, "priceInr" to 899L, "tag" to "PRO", "enabled" to true, "createdAt" to now, "updatedAt" to now)
        )
        starterPackages.forEach { (id, data) -> batch.set(db.collection("coin_packages").document(id), data) }

        val starterTransactions = listOf(
            "tx_101" to mapOf("playerId" to "plr_1001", "playerName" to "Aarav Deshmukh", "packageId" to "pkg_highway", "type" to "GATEWAY_PURCHASE", "coinsDelta" to 5750L, "amountInr" to 349L, "gatewayName" to "Razorpay UPI", "gatewayRef" to "RZP_IN_884120", "paymentStatus" to "VERIFIED", "coinsCredited" to true, "verifiedByUid" to actor.uid, "createdAt" to now, "updatedAt" to now),
            "tx_102" to mapOf("playerId" to "plr_1002", "playerName" to "Priya Nair", "packageId" to "pkg_maharaja", "type" to "GATEWAY_PURCHASE", "coinsDelta" to 18500L, "amountInr" to 899L, "gatewayName" to "Google Play Billing", "gatewayRef" to "GPA.3318-9921-4012", "paymentStatus" to "VERIFIED", "coinsCredited" to true, "verifiedByUid" to actor.uid, "createdAt" to now, "updatedAt" to now),
            "tx_103" to mapOf("playerId" to "plr_1004", "playerName" to "Rohan Verma", "packageId" to "pkg_starter", "type" to "GATEWAY_PURCHASE", "coinsDelta" to 1100L, "amountInr" to 79L, "gatewayName" to "Razorpay UPI", "gatewayRef" to "RZP_IN_990214", "paymentStatus" to "PENDING_VERIFICATION", "coinsCredited" to false, "note" to "Awaiting admin gateway webhook confirmation", "createdAt" to now, "updatedAt" to now),
            "tx_104" to mapOf("playerId" to "plr_1005", "playerName" to "Ananya Kulkarni", "packageId" to "pkg_highway", "type" to "GATEWAY_PURCHASE", "coinsDelta" to 5750L, "amountInr" to 349L, "gatewayName" to "Paytm Gateway", "gatewayRef" to "PTM_7721093", "paymentStatus" to "PENDING_VERIFICATION", "coinsCredited" to false, "note" to "UPI callback queued for verification", "createdAt" to now, "updatedAt" to now)
        )
        starterTransactions.forEach { (id, data) -> batch.set(db.collection("transactions").document(id), data) }

        val starterRewards = listOf(
            "rew_day1" to mapOf("title" to "Day 1 Welcome Bonus", "rewardType" to "DAILY_LOGIN", "dayIndex" to 1L, "coinAmount" to 250L, "cooldownHours" to 24L, "enabled" to true, "createdAt" to now, "updatedAt" to now),
            "rew_day7" to mapOf("title" to "Day 7 Royal Streak", "rewardType" to "STREAK_BONUS", "dayIndex" to 7L, "coinAmount" to 2000L, "cooldownHours" to 168L, "bonusItem" to "Golden Ashoka Helmet", "enabled" to true, "createdAt" to now, "updatedAt" to now),
            "rew_drift" to mapOf("title" to "Marine Drive Drift Bonus", "rewardType" to "DRIFT_CHALLENGE", "dayIndex" to 0L, "coinAmount" to 500L, "cooldownHours" to 6L, "enabled" to true, "createdAt" to now, "updatedAt" to now),
            "rew_mission" to mapOf("title" to "Mumbai Taxi Career Payout", "rewardType" to "GAMEPLAY_MISSION", "dayIndex" to 0L, "coinAmount" to 350L, "cooldownHours" to 1L, "enabled" to true, "createdAt" to now, "updatedAt" to now)
        )
        starterRewards.forEach { (id, data) -> batch.set(db.collection("rewards").document(id), data) }

        batch.set(
            db.collection("reward_history").document("rh_1"),
            mapOf("playerId" to "plr_1001", "playerName" to "Aarav Deshmukh", "rewardId" to "rew_drift", "rewardTitle" to "Marine Drive Drift Bonus", "coinsAwarded" to 500L, "createdAt" to now)
        )

        val starterContent = listOf(
            "cnt_mode_roam" to mapOf("kind" to "MODE", "title" to "All-India Free Roam 64P", "description" to "Seamless cross-city multiplayer cruising across Mumbai, Delhi, and Goa.", "cityOrScope" to "All India", "rewardCoins" to 0L, "difficultyOrTier" to "OPEN", "enabled" to true, "published" to true, "createdAt" to now, "updatedAt" to now),
            "cnt_mission_sealink" to mapOf("kind" to "MISSION", "title" to "Bandra-Worli Midnight Run", "description" to "Deliver VIP cargo across the Sea Link before the monsoon timer expires.", "cityOrScope" to "Mumbai", "rewardCoins" to 900L, "difficultyOrTier" to "HARD", "enabled" to true, "published" to true, "createdAt" to now, "updatedAt" to now),
            "cnt_feat_voice" to mapOf("kind" to "FEATURE", "title" to "Spatial Proximity Voice Chat", "description" to "Low-latency crew & proximity audio in multiplayer lobbies.", "cityOrScope" to "Global", "rewardCoins" to 0L, "difficultyOrTier" to "CORE", "enabled" to true, "published" to true, "createdAt" to now, "updatedAt" to now),
            "cnt_char_arjun" to mapOf("kind" to "CHARACTER_ITEM", "title" to "Inspector Arjun Uniform", "description" to "Unlockable highway patrol character skin and siren horn kit.", "cityOrScope" to "Garage Store", "rewardCoins" to 1500L, "difficultyOrTier" to "EPIC", "enabled" to true, "published" to true, "createdAt" to now, "updatedAt" to now),
            "cnt_event_monsoon" to mapOf("kind" to "EVENT", "title" to "Konkan Monsoon Rally", "description" to "Limited-time wet-tarmac time trial along Goa coastal roads.", "cityOrScope" to "Goa", "rewardCoins" to 3000L, "difficultyOrTier" to "SEASONAL", "enabled" to true, "published" to true, "createdAt" to now, "updatedAt" to now)
        )
        starterContent.forEach { (id, data) -> batch.set(db.collection("game_content").document(id), data) }

        val starterMaps = listOf(
            "map_mum" to mapOf("cityName" to "Mumbai", "stateName" to "Maharashtra", "zoneTitle" to "Marine Drive & Sea Link", "zoneType" to "METRO_CITY", "coordX" to 18.9432, "coordY" to 12.0, "coordZ" to 72.8235, "maxPlayers" to 64L, "searchableInGame" to true, "searchKeywords" to "mumbai marine drive bandra sea link", "mapVersion" to "v2.4", "published" to true, "createdAt" to now, "updatedAt" to now),
            "map_del" to mapOf("cityName" to "New Delhi", "stateName" to "Delhi NCR", "zoneTitle" to "Kartavya Path & India Gate", "zoneType" to "LANDMARK", "coordX" to 28.6129, "coordY" to 216.0, "coordZ" to 77.2295, "maxPlayers" to 64L, "searchableInGame" to true, "searchKeywords" to "delhi india gate connaught place", "mapVersion" to "v2.4", "published" to true, "createdAt" to now, "updatedAt" to now),
            "map_blr" to mapOf("cityName" to "Bengaluru", "stateName" to "Karnataka", "zoneTitle" to "NICE Expressway Tech Loop", "zoneType" to "HIGHWAY", "coordX" to 12.9716, "coordY" to 920.0, "coordZ" to 77.5946, "maxPlayers" to 48L, "searchableInGame" to true, "searchKeywords" to "bangalore bengaluru expressway", "mapVersion" to "v2.4", "published" to true, "createdAt" to now, "updatedAt" to now),
            "map_goa" to mapOf("cityName" to "Panaji", "stateName" to "Goa", "zoneTitle" to "Konkan Coastal Circuit", "zoneType" to "RACING_CIRCUIT", "coordX" to 15.4909, "coordY" to 8.0, "coordZ" to 73.8278, "maxPlayers" to 32L, "searchableInGame" to true, "searchKeywords" to "goa beach coastal drift", "mapVersion" to "v2.4", "published" to true, "createdAt" to now, "updatedAt" to now)
        )
        starterMaps.forEach { (id, data) -> batch.set(db.collection("map_locations").document(id), data) }

        val starterGroups = listOf(
            "grp_mumbai_kings" to mapOf("groupName" to "Mumbai Midnight Kings", "cityZone" to "Marine Drive & Sea Link", "serverRegion" to "IN-MUM-01", "leaderPlayerId" to "plr_1001", "memberIds" to listOf("plr_1001", "plr_1002", "plr_1004"), "maxMembers" to 12L, "status" to "ACTIVE", "createdAt" to now, "updatedAt" to now),
            "grp_deccan_riders" to mapOf("groupName" to "Deccan Highway Riders", "cityZone" to "NICE Expressway Tech Loop", "serverRegion" to "IN-BLR-01", "leaderPlayerId" to "plr_1002", "memberIds" to listOf("plr_1002", "plr_1005"), "maxMembers" to 8L, "status" to "ACTIVE", "createdAt" to now, "updatedAt" to now)
        )
        starterGroups.forEach { (id, data) -> batch.set(db.collection("multiplayer_groups").document(id), data) }

        val starterReports = listOf(
            "rep_1" to mapOf("reporterPlayerId" to "plr_1002", "targetPlayerId" to "plr_1003", "targetPlayerName" to "Vikram Rathore", "category" to "CHEATING", "description" to "Vehicle exceeded 490 km/h on Pink City ring road without boost pad.", "status" to "ACTION_TAKEN", "resolutionNote" to "Account suspended for telemetry tampering", "resolvedByUid" to actor.uid, "createdAt" to now, "updatedAt" to now),
            "rep_2" to mapOf("reporterPlayerId" to "plr_1001", "targetPlayerId" to "plr_1004", "targetPlayerName" to "Rohan Verma", "category" to "GRIEFING", "description" to "Repeatedly blocking Sea Link toll plaza spawn zone.", "status" to "OPEN", "createdAt" to now, "updatedAt" to now)
        )
        starterReports.forEach { (id, data) -> batch.set(db.collection("reports").document(id), data) }

        batch.set(
            db.collection("game_updates").document("upd_240"),
            mapOf("versionName" to "v2.4.0-ota", "buildNumber" to 240L, "updateType" to "CONTENT_OTA", "title" to "Monsoon Coastal Update & EV Garage", "releaseNotes" to "Adds Tata Nexon EV Racer, Goa Coastal Circuit, and Monsoon Drift Event without app store rebuild.", "assetBundleUrl" to "cdn/india3d/ota/v2.4.0/manifest.json", "notifyPlayers" to true, "published" to true, "publishedByUid" to actor.uid, "createdAt" to now, "updatedAt" to now)
        )

        batch.commit().await()
    }
}
