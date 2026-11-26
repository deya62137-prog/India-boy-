package com.example.data.firebase

import com.example.data.model.AdminInvite
import com.example.data.model.AdminRole
import com.example.data.model.AdminStatus
import com.example.data.model.AdminUser
import com.example.data.model.CoinPackage
import com.example.data.model.CoinTransaction
import com.example.data.model.GameContent
import com.example.data.model.GameUpdate
import com.example.data.model.MapLocation
import com.example.data.model.MultiplayerGroup
import com.example.data.model.PaymentStatus
import com.example.data.model.PlayerReport
import com.example.data.model.ReportStatus
import com.example.data.model.RewardHistory
import com.example.data.model.RewardRule
import com.example.data.model.SystemConfig
import com.example.data.model.TransactionType
import com.example.data.model.Vehicle
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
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

class CatalogAndEconomyRepository(
    private val adminRepo: AdminRepository,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private val db: FirebaseFirestore get() = adminRepo.db
    private fun requireUid(): String = adminRepo.requireUid()

    private inline fun <reified T : Any> observeCollection(
        path: String,
        orderByField: String = "createdAt",
        descending: Boolean = true,
    ): Flow<List<T>> = flow {
        val uid = requireUid()
        val direction = if (descending) Query.Direction.DESCENDING else Query.Direction.ASCENDING
        emitAll(
            db.collection(path)
                .orderBy(orderByField, direction)
                .snapshots()
                .map { snap -> snap.toObjects(T::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val unwrapped = unwrapFirestoreError(error)
                    if (auth.currentUser?.uid == uid) handleFirestoreError(unwrapped, OperationType.LIST, path)
                    throw unwrapped
                }
        )
    }

    // --- VEHICLES ---
    fun observeVehicles(): Flow<List<Vehicle>> = observeCollection("vehicles")

    suspend fun saveVehicle(vehicle: Vehicle, actor: AdminUser): Result<Unit> {
        val name = vehicle.name.trim()
        if (name.length < 2 || vehicle.description.trim().isEmpty()) {
            return Result.failure(IllegalArgumentException("Vehicle name and description are required."))
        }
        val isNew = vehicle.id.isBlank()
        val docRef = if (isNew) db.collection("vehicles").document() else db.collection("vehicles").document(vehicle.id)
        return try {
            requireUid()
            val fields = mutableMapOf<String, Any>(
                "name" to name.take(80),
                "category" to vehicle.category,
                "description" to vehicle.description.trim().take(500),
                "topSpeedKmh" to vehicle.topSpeedKmh.coerceIn(10L, 600L),
                "acceleration" to vehicle.acceleration.coerceIn(1L, 100L),
                "handling" to vehicle.handling.coerceIn(1L, 100L),
                "engineSpec" to vehicle.engineSpec.trim().ifBlank { "Standard Spec" }.take(80),
                "seats" to vehicle.seats.coerceIn(1L, 20L),
                "coinPrice" to vehicle.coinPrice.coerceAtLeast(0L),
                "availability" to vehicle.availability,
                "published" to vehicle.published,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            vehicle.modelAssetUrl?.trim()?.takeIf { it.isNotBlank() }?.let { fields["modelAssetUrl"] = it.take(500) }
            vehicle.imageUrl?.trim()?.takeIf { it.isNotBlank() }?.let { fields["imageUrl"] = it.take(500) }

            if (isNew) {
                fields["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(fields).await()
            } else {
                docRef.update(fields).await()
            }
            adminRepo.writeAuditLog(
                actor,
                if (isNew) "ADD_VEHICLE" else "UPDATE_VEHICLE",
                "VEHICLE",
                docRef.id,
                "${if (isNew) "Added" else "Updated"} $name (${vehicle.coinPrice} coins, published=${vehicle.published})"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun toggleVehiclePublish(vehicle: Vehicle, published: Boolean, actor: AdminUser): Result<Unit> {
        val docRef = db.collection("vehicles").document(vehicle.id)
        return try {
            requireUid()
            docRef.update(mapOf("published" to published, "updatedAt" to FieldValue.serverTimestamp())).await()
            adminRepo.writeAuditLog(actor, "TOGGLE_VEHICLE_PUBLISH", "VEHICLE", vehicle.id, "${vehicle.name} published=$published")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteVehicle(vehicle: Vehicle, actor: AdminUser): Result<Unit> {
        val docRef = db.collection("vehicles").document(vehicle.id)
        return try {
            requireUid()
            docRef.delete().await()
            adminRepo.writeAuditLog(actor, "DELETE_VEHICLE", "VEHICLE", vehicle.id, "Deleted vehicle ${vehicle.name}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    // --- COIN PACKAGES & TRANSACTIONS ---
    fun observeCoinPackages(): Flow<List<CoinPackage>> = observeCollection("coin_packages")
    fun observeTransactions(): Flow<List<CoinTransaction>> = observeCollection("transactions")

    suspend fun saveCoinPackage(pkg: CoinPackage, actor: AdminUser): Result<Unit> {
        if (pkg.title.trim().length < 2 || pkg.coins <= 0 || pkg.priceInr <= 0) {
            return Result.failure(IllegalArgumentException("Package title, positive coins, and INR price are required."))
        }
        val isNew = pkg.id.isBlank()
        val docRef = if (isNew) db.collection("coin_packages").document() else db.collection("coin_packages").document(pkg.id)
        return try {
            requireUid()
            val fields = mutableMapOf<String, Any>(
                "title" to pkg.title.trim().take(80),
                "coins" to pkg.coins,
                "bonusCoins" to pkg.bonusCoins.coerceAtLeast(0L),
                "priceInr" to pkg.priceInr,
                "enabled" to pkg.enabled,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            pkg.tag?.trim()?.takeIf { it.isNotBlank() }?.let { fields["tag"] = it.take(40) }
            if (isNew) {
                fields["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(fields).await()
            } else {
                docRef.update(fields).await()
            }
            adminRepo.writeAuditLog(actor, if (isNew) "CREATE_COIN_PACKAGE" else "UPDATE_COIN_PACKAGE", "COIN_PACKAGE", docRef.id, "${pkg.title}: ${pkg.coins}+${pkg.bonusCoins} coins @ ₹${pkg.priceInr}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteCoinPackage(pkg: CoinPackage, actor: AdminUser): Result<Unit> {
        val docRef = db.collection("coin_packages").document(pkg.id)
        return try {
            requireUid()
            docRef.delete().await()
            adminRepo.writeAuditLog(actor, "DELETE_COIN_PACKAGE", "COIN_PACKAGE", pkg.id, "Removed package ${pkg.title}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun createPendingGatewayPurchase(
        playerId: String,
        playerName: String,
        pkg: CoinPackage,
        gatewayName: String,
        gatewayRef: String,
        actor: AdminUser,
    ): Result<Unit> {
        val cleanRef = gatewayRef.trim()
        if (cleanRef.isBlank()) return Result.failure(IllegalArgumentException("Gateway reference ID is required."))
        val txRef = db.collection("transactions").document()
        return try {
            requireUid()
            txRef.set(
                mapOf(
                    "playerId" to playerId,
                    "playerName" to playerName.take(80),
                    "packageId" to pkg.id,
                    "type" to TransactionType.GATEWAY_PURCHASE.name,
                    "coinsDelta" to (pkg.coins + pkg.bonusCoins),
                    "amountInr" to pkg.priceInr,
                    "gatewayName" to gatewayName.trim().take(60),
                    "gatewayRef" to cleanRef.take(120),
                    "paymentStatus" to PaymentStatus.PENDING_VERIFICATION.name,
                    "coinsCredited" to false,
                    "note" to "Pending gateway verification before coin credit",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            adminRepo.writeAuditLog(actor, "RECORD_PENDING_PAYMENT", "TRANSACTION", txRef.id, "Pending ${pkg.coins + pkg.bonusCoins} coins for $playerName ($cleanRef)")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, txRef.path)
            Result.failure(e)
        }
    }

    suspend fun verifyPaymentAndCreditCoins(
        tx: CoinTransaction,
        confirmedGatewayRef: String,
        note: String,
        actor: AdminUser,
    ): Result<Unit> {
        if (tx.coinsCredited || tx.paymentStatusEnum == PaymentStatus.VERIFIED) {
            return Result.failure(IllegalStateException("Payment is already verified and credited."))
        }
        val cleanRef = confirmedGatewayRef.trim()
        if (cleanRef.length < 3) {
            return Result.failure(IllegalArgumentException("Enter valid gateway reference ID to confirm payment."))
        }
        val txRef = db.collection("transactions").document(tx.id)
        val playerRef = db.collection("players").document(tx.playerId)
        return try {
            val uid = requireUid()
            db.runTransaction { transaction ->
                val txSnap = transaction.get(txRef)
                val playerSnap = transaction.get(playerRef)
                check(txSnap.exists() && playerSnap.exists()) { "Transaction or player record not found." }
                val alreadyCredited = txSnap.getBoolean("coinsCredited") ?: false
                check(!alreadyCredited) { "Coins already credited for this payment." }
                val currentBalance = playerSnap.getLong("coinBalance") ?: 0L
                val newBalance = (currentBalance + tx.coinsDelta).coerceAtLeast(0L)

                transaction.update(
                    txRef,
                    mapOf(
                        "paymentStatus" to PaymentStatus.VERIFIED.name,
                        "coinsCredited" to true,
                        "gatewayRef" to cleanRef.take(120),
                        "note" to note.trim().ifBlank { "Verified via gateway console" }.take(300),
                        "verifiedByUid" to uid,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                transaction.update(
                    playerRef,
                    mapOf(
                        "coinBalance" to newBalance,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }.await()
            adminRepo.writeAuditLog(
                actor,
                "VERIFY_PAYMENT_CREDIT",
                "TRANSACTION",
                tx.id,
                "Verified ${tx.gatewayName} ($cleanRef) and credited +${tx.coinsDelta} coins to ${tx.playerName}"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, txRef.path)
            Result.failure(e)
        }
    }

    suspend fun rejectPayment(tx: CoinTransaction, reason: String, actor: AdminUser): Result<Unit> {
        val cleanReason = reason.trim().ifBlank { "Gateway verification failed" }
        val txRef = db.collection("transactions").document(tx.id)
        return try {
            val uid = requireUid()
            txRef.update(
                mapOf(
                    "paymentStatus" to PaymentStatus.REJECTED.name,
                    "coinsCredited" to false,
                    "note" to cleanReason.take(300),
                    "verifiedByUid" to uid,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            adminRepo.writeAuditLog(actor, "REJECT_PAYMENT", "TRANSACTION", tx.id, "Rejected ${tx.gatewayRef}: $cleanReason")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, txRef.path)
            Result.failure(e)
        }
    }

    suspend fun adjustPlayerCoins(
        playerId: String,
        playerName: String,
        delta: Long,
        reason: String,
        actor: AdminUser,
    ): Result<Unit> {
        if (delta == 0L || reason.trim().length < 3) {
            return Result.failure(IllegalArgumentException("Provide a non-zero coin amount and reason."))
        }
        val playerRef = db.collection("players").document(playerId)
        val txRef = db.collection("transactions").document()
        return try {
            val uid = requireUid()
            db.runTransaction { transaction ->
                val snap = transaction.get(playerRef)
                check(snap.exists()) { "Player not found." }
                val current = snap.getLong("coinBalance") ?: 0L
                val next = current + delta
                check(next >= 0L) { "Cannot deduct more coins than player's current balance ($current)." }

                transaction.update(
                    playerRef,
                    mapOf("coinBalance" to next, "updatedAt" to FieldValue.serverTimestamp())
                )
                transaction.set(
                    txRef,
                    mapOf(
                        "playerId" to playerId,
                        "playerName" to playerName.take(80),
                        "type" to if (delta > 0) TransactionType.ADMIN_CREDIT.name else TransactionType.ADMIN_DEDUCT.name,
                        "coinsDelta" to delta,
                        "amountInr" to 0L,
                        "gatewayName" to "Admin Console",
                        "gatewayRef" to "ADM_${System.currentTimeMillis()}",
                        "paymentStatus" to PaymentStatus.VERIFIED.name,
                        "coinsCredited" to true,
                        "note" to reason.trim().take(300),
                        "verifiedByUid" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }.await()
            adminRepo.writeAuditLog(
                actor,
                if (delta > 0) "ADMIN_CREDIT_COINS" else "ADMIN_DEDUCT_COINS",
                "PLAYER",
                playerId,
                "Adjusted $playerName by ${if (delta > 0) "+$delta" else delta} coins: $reason"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, playerRef.path)
            Result.failure(e)
        }
    }

    // --- REWARDS ---
    fun observeRewards(): Flow<List<RewardRule>> = observeCollection("rewards")
    fun observeRewardHistory(): Flow<List<RewardHistory>> = observeCollection("reward_history")

    suspend fun saveRewardRule(rule: RewardRule, actor: AdminUser): Result<Unit> {
        if (rule.title.trim().length < 2) {
            return Result.failure(IllegalArgumentException("Reward title is required."))
        }
        val isNew = rule.id.isBlank()
        val docRef = if (isNew) db.collection("rewards").document() else db.collection("rewards").document(rule.id)
        return try {
            requireUid()
            val fields = mutableMapOf<String, Any>(
                "title" to rule.title.trim().take(80),
                "rewardType" to rule.rewardType,
                "dayIndex" to rule.dayIndex.coerceIn(0L, 30L),
                "coinAmount" to rule.coinAmount.coerceAtLeast(0L),
                "cooldownHours" to rule.cooldownHours.coerceIn(0L, 720L),
                "enabled" to rule.enabled,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            rule.bonusItem?.trim()?.takeIf { it.isNotBlank() }?.let { fields["bonusItem"] = it.take(80) }
            if (isNew) {
                fields["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(fields).await()
            } else {
                docRef.update(fields).await()
            }
            adminRepo.writeAuditLog(actor, if (isNew) "CREATE_REWARD" else "UPDATE_REWARD", "REWARD", docRef.id, "${rule.title}: ${rule.coinAmount} coins / ${rule.cooldownHours}h")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun toggleRewardEnabled(rule: RewardRule, enabled: Boolean, actor: AdminUser): Result<Unit> {
        val docRef = db.collection("rewards").document(rule.id)
        return try {
            requireUid()
            docRef.update(mapOf("enabled" to enabled, "updatedAt" to FieldValue.serverTimestamp())).await()
            adminRepo.writeAuditLog(actor, "TOGGLE_REWARD", "REWARD", rule.id, "${rule.title} enabled=$enabled")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    // --- GAME CONTENT (FEATURES, MODES, MISSIONS, CHARACTERS/ITEMS, EVENTS) ---
    fun observeGameContent(): Flow<List<GameContent>> = observeCollection("game_content")

    suspend fun saveGameContent(item: GameContent, actor: AdminUser): Result<Unit> {
        if (item.title.trim().length < 2 || item.description.trim().isEmpty()) {
            return Result.failure(IllegalArgumentException("Title and description are required."))
        }
        val isNew = item.id.isBlank()
        val docRef = if (isNew) db.collection("game_content").document() else db.collection("game_content").document(item.id)
        return try {
            requireUid()
            val fields = mutableMapOf<String, Any>(
                "kind" to item.kind,
                "title" to item.title.trim().take(100),
                "description" to item.description.trim().take(500),
                "rewardCoins" to item.rewardCoins.coerceAtLeast(0L),
                "enabled" to item.enabled,
                "published" to item.published,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            item.cityOrScope?.trim()?.takeIf { it.isNotBlank() }?.let { fields["cityOrScope"] = it.take(80) }
            item.difficultyOrTier?.trim()?.takeIf { it.isNotBlank() }?.let { fields["difficultyOrTier"] = it.take(40) }
            if (isNew) {
                fields["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(fields).await()
            } else {
                docRef.update(fields).await()
            }
            adminRepo.writeAuditLog(actor, if (isNew) "CREATE_GAME_CONTENT" else "UPDATE_GAME_CONTENT", item.kind, docRef.id, "${item.title} (enabled=${item.enabled}, published=${item.published})")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun toggleGameContentEnabled(item: GameContent, enabled: Boolean, actor: AdminUser): Result<Unit> {
        val docRef = db.collection("game_content").document(item.id)
        return try {
            requireUid()
            docRef.update(mapOf("enabled" to enabled, "updatedAt" to FieldValue.serverTimestamp())).await()
            adminRepo.writeAuditLog(actor, "TOGGLE_CONTENT", item.kind, item.id, "${item.title} enabled=$enabled")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteGameContent(item: GameContent, actor: AdminUser): Result<Unit> {
        val docRef = db.collection("game_content").document(item.id)
        return try {
            requireUid()
            docRef.delete().await()
            adminRepo.writeAuditLog(actor, "DELETE_CONTENT", item.kind, item.id, "Deleted ${item.title}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    // --- MAPS ---
    fun observeMapLocations(): Flow<List<MapLocation>> = observeCollection("map_locations")

    suspend fun saveMapLocation(loc: MapLocation, actor: AdminUser): Result<Unit> {
        if (loc.cityName.trim().length < 2 || loc.zoneTitle.trim().length < 2) {
            return Result.failure(IllegalArgumentException("City name and zone title are required."))
        }
        val isNew = loc.id.isBlank()
        val docRef = if (isNew) db.collection("map_locations").document() else db.collection("map_locations").document(loc.id)
        return try {
            requireUid()
            val fields = mutableMapOf<String, Any>(
                "cityName" to loc.cityName.trim().take(80),
                "stateName" to loc.stateName.trim().ifBlank { "India" }.take(80),
                "zoneTitle" to loc.zoneTitle.trim().take(100),
                "zoneType" to loc.zoneType,
                "coordX" to loc.coordX,
                "coordY" to loc.coordY,
                "coordZ" to loc.coordZ,
                "maxPlayers" to loc.maxPlayers.coerceIn(1L, 500L),
                "searchableInGame" to loc.searchableInGame,
                "mapVersion" to loc.mapVersion.trim().ifBlank { "v2.4" }.take(30),
                "published" to loc.published,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            loc.searchKeywords?.trim()?.takeIf { it.isNotBlank() }?.let { fields["searchKeywords"] = it.take(200) }
            if (isNew) {
                fields["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(fields).await()
            } else {
                docRef.update(fields).await()
            }
            adminRepo.writeAuditLog(actor, if (isNew) "ADD_MAP_ZONE" else "UPDATE_MAP_ZONE", "MAP", docRef.id, "${loc.cityName} - ${loc.zoneTitle} (${loc.mapVersion})")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun toggleMapLocationPublish(loc: MapLocation, published: Boolean, actor: AdminUser): Result<Unit> {
        val docRef = db.collection("map_locations").document(loc.id)
        return try {
            requireUid()
            docRef.update(mapOf("published" to published, "updatedAt" to FieldValue.serverTimestamp())).await()
            adminRepo.writeAuditLog(actor, "PUBLISH_MAP_UPDATE", "MAP", loc.id, "${loc.zoneTitle} published=$published")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    // --- MULTIPLAYER GROUPS & REPORTS ---
    fun observeMultiplayerGroups(): Flow<List<MultiplayerGroup>> = observeCollection("multiplayer_groups")
    fun observeReports(): Flow<List<PlayerReport>> = observeCollection("reports")

    suspend fun removeMemberFromGroup(
        group: MultiplayerGroup,
        playerId: String,
        reason: String,
        actor: AdminUser,
    ): Result<Unit> {
        val docRef = db.collection("multiplayer_groups").document(group.id)
        return try {
            requireUid()
            val updatedMembers = group.memberIds.filterNot { it == playerId }
            docRef.update(
                mapOf(
                    "memberIds" to updatedMembers,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            adminRepo.writeAuditLog(
                actor,
                "REMOVE_GROUP_MEMBER",
                "GROUP",
                group.id,
                "Removed $playerId from ${group.groupName}: ${reason.ifBlank { "Moderator action" }}"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateGroupStatus(group: MultiplayerGroup, status: String, actor: AdminUser): Result<Unit> {
        val docRef = db.collection("multiplayer_groups").document(group.id)
        return try {
            requireUid()
            docRef.update(mapOf("status" to status, "updatedAt" to FieldValue.serverTimestamp())).await()
            adminRepo.writeAuditLog(actor, "UPDATE_GROUP_STATUS", "GROUP", group.id, "${group.groupName} status -> $status")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun resolveReport(
        report: PlayerReport,
        newStatus: ReportStatus,
        note: String,
        actor: AdminUser,
    ): Result<Unit> {
        val docRef = db.collection("reports").document(report.id)
        return try {
            val uid = requireUid()
            docRef.update(
                mapOf(
                    "status" to newStatus.name,
                    "resolutionNote" to note.trim().ifBlank { "Reviewed by ${actor.displayName}" }.take(300),
                    "resolvedByUid" to uid,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            adminRepo.writeAuditLog(actor, "RESOLVE_REPORT", "REPORT", report.id, "Report vs ${report.targetPlayerName} -> ${newStatus.name}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    // --- STAFF & ADMIN MANAGEMENT ---
    fun observeAdmins(): Flow<List<AdminUser>> = observeCollection("admins")
    fun observeAdminInvites(): Flow<List<AdminInvite>> = observeCollection("admin_invites")

    suspend fun inviteAdmin(
        email: String,
        displayName: String,
        role: AdminRole,
        permissions: List<String>,
        actionPin: String?,
        actor: AdminUser,
    ): Result<Unit> {
        val cleanEmail = email.trim().lowercase()
        if (!cleanEmail.contains("@") || cleanEmail.length < 5 || displayName.trim().isEmpty()) {
            return Result.failure(IllegalArgumentException("Valid Google email and display name are required."))
        }
        val docRef = db.collection("admin_invites").document(cleanEmail)
        return try {
            val uid = requireUid()
            val payload = mutableMapOf<String, Any>(
                "email" to cleanEmail.take(200),
                "displayName" to displayName.trim().take(80),
                "role" to role.name,
                "permissions" to permissions.distinct().take(20),
                "status" to "PENDING",
                "invitedBy" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            actionPin?.trim()?.takeIf { it.isNotBlank() }?.let {
                payload["actionPinHash"] = sha256Hex("${cleanEmail}:$it")
            }
            docRef.set(payload).await()
            adminRepo.writeAuditLog(actor, "INVITE_ADMIN", "ADMIN_INVITE", cleanEmail, "Invited $displayName ($cleanEmail) as ${role.name}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateAdminAccount(
        targetAdmin: AdminUser,
        role: AdminRole,
        permissions: List<String>,
        status: AdminStatus,
        newActionPin: String?,
        actor: AdminUser,
    ): Result<Unit> {
        val docRef = db.collection("admins").document(targetAdmin.uid)
        return try {
            requireUid()
            val updates = mutableMapOf<String, Any>(
                "role" to role.name,
                "permissions" to permissions.distinct().take(20),
                "status" to status.name,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            newActionPin?.trim()?.takeIf { it.isNotBlank() }?.let {
                updates["actionPinHash"] = sha256Hex("${targetAdmin.email}:$it")
            }
            docRef.update(updates).await()
            adminRepo.writeAuditLog(actor, "UPDATE_ADMIN_RBAC", "ADMIN", targetAdmin.uid, "Updated ${targetAdmin.email}: role=${role.name}, status=${status.name}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun removeAdmin(targetAdmin: AdminUser, actor: AdminUser): Result<Unit> {
        if (targetAdmin.uid == actor.uid) {
            return Result.failure(IllegalArgumentException("You cannot remove your own active Master Admin session."))
        }
        val docRef = db.collection("admins").document(targetAdmin.uid)
        return try {
            requireUid()
            docRef.delete().await()
            adminRepo.writeAuditLog(actor, "REMOVE_ADMIN", "ADMIN", targetAdmin.uid, "Removed admin ${targetAdmin.email}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun revokeInvite(invite: AdminInvite, actor: AdminUser): Result<Unit> {
        val docRef = db.collection("admin_invites").document(invite.email)
        return try {
            requireUid()
            docRef.delete().await()
            adminRepo.writeAuditLog(actor, "REVOKE_ADMIN_INVITE", "ADMIN_INVITE", invite.email, "Revoked invite for ${invite.email}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    // --- GAME UPDATES & SYSTEM CONFIG ---
    fun observeGameUpdates(): Flow<List<GameUpdate>> = observeCollection("game_updates")

    fun observeSystemConfig(): Flow<SystemConfig?> = flow {
        val uid = requireUid()
        val path = "system_config/global"
        emitAll(
            db.collection("system_config").document("global")
                .snapshots()
                .map { snap -> snap.toObject(SystemConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val unwrapped = unwrapFirestoreError(error)
                    if (auth.currentUser?.uid == uid) handleFirestoreError(unwrapped, OperationType.GET, path)
                    throw unwrapped
                }
        )
    }

    suspend fun saveSystemConfig(config: SystemConfig, actor: AdminUser): Result<Unit> {
        val docRef = db.collection("system_config").document("global")
        return try {
            val uid = requireUid()
            val fields = mapOf(
                "latestContentVersion" to config.latestContentVersion.trim().ifBlank { "v2.4.0-ota" }.take(40),
                "minEngineVersion" to config.minEngineVersion.trim().ifBlank { "2.1.0" }.take(40),
                "maintenanceMode" to config.maintenanceMode,
                "maintenanceMessage" to config.maintenanceMessage.trim().take(300),
                "antiCheatEnabled" to config.antiCheatEnabled,
                "maxAllowedSpeedKmh" to config.maxAllowedSpeedKmh.coerceIn(50L, 1000L),
                "dailyCoinEarnCap" to config.dailyCoinEarnCap.coerceIn(100L, 10000000L),
                "globalAnnouncement" to config.globalAnnouncement.trim().take(300),
                "bootstrapCompleted" to true,
                "updatedByUid" to uid,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            val exists = docRef.get().await().exists()
            if (exists) {
                docRef.update(fields).await()
            } else {
                docRef.set(fields + ("createdAt" to FieldValue.serverTimestamp())).await()
            }
            adminRepo.writeAuditLog(
                actor,
                "UPDATE_SYSTEM_CONFIG",
                "SYSTEM_CONFIG",
                "global",
                "Maintenance=${config.maintenanceMode}, OTA=${config.latestContentVersion}, AntiCheat=${config.antiCheatEnabled}"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun publishGameUpdate(update: GameUpdate, actor: AdminUser): Result<Unit> {
        if (update.versionName.trim().length < 2 || update.title.trim().length < 2) {
            return Result.failure(IllegalArgumentException("Version name and update title are required."))
        }
        val docRef = db.collection("game_updates").document()
        return try {
            val uid = requireUid()
            val payload = mutableMapOf<String, Any>(
                "versionName" to update.versionName.trim().take(40),
                "buildNumber" to update.buildNumber.coerceAtLeast(1L),
                "updateType" to update.updateType,
                "title" to update.title.trim().take(120),
                "releaseNotes" to update.releaseNotes.trim().ifBlank { "OTA Content Release" }.take(1000),
                "notifyPlayers" to update.notifyPlayers,
                "published" to update.published,
                "publishedByUid" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            update.assetBundleUrl?.trim()?.takeIf { it.isNotBlank() }?.let { payload["assetBundleUrl"] = it.take(500) }
            docRef.set(payload).await()
            adminRepo.writeAuditLog(actor, "PUBLISH_GAME_UPDATE", "GAME_UPDATE", docRef.id, "${update.versionName} (${update.updateType}): ${update.title}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }
}
