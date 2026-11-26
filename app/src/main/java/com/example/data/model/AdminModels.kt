package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class AdminRole(val label: String) {
    MASTER_ADMIN("Master Admin"),
    NEW_ADMIN("New Admin"),
    STAFF_ADMIN("Staff Admin");

    companion object {
        fun fromRaw(raw: String?): AdminRole = entries.firstOrNull { it.name == raw } ?: STAFF_ADMIN
    }
}

enum class AdminStatus(val label: String) {
    ACTIVE("Active"),
    DISABLED("Disabled");

    companion object {
        fun fromRaw(raw: String?): AdminStatus = entries.firstOrNull { it.name == raw } ?: ACTIVE
    }
}

enum class AdminPermission(val key: String, val label: String) {
    OVERVIEW("OVERVIEW", "Dashboard Overview"),
    PLAYERS("PLAYERS", "Player Directory"),
    MODERATION("MODERATION", "Suspend / Reactivate"),
    VEHICLES("VEHICLES", "Vehicle Catalog"),
    ECONOMY("ECONOMY", "Coins & Payments"),
    REWARDS("REWARDS", "Reward Rules"),
    FEATURES("FEATURES", "Features & Missions"),
    MAPS("MAPS", "India Map & Zones"),
    MULTIPLAYER("MULTIPLAYER", "Multiplayer & Groups"),
    STAFF("STAFF", "Admin & Staff Roles"),
    UPDATES("UPDATES", "Game Updates & OTA"),
    SECURITY("SECURITY", "Security & Backups");

    companion object {
        fun allKeys(): List<String> = entries.map { it.key }
        fun defaultForRole(role: AdminRole): List<String> = when (role) {
            AdminRole.MASTER_ADMIN -> allKeys()
            AdminRole.NEW_ADMIN -> listOf(
                OVERVIEW.key, PLAYERS.key, MODERATION.key, VEHICLES.key,
                ECONOMY.key, REWARDS.key, FEATURES.key, MAPS.key, MULTIPLAYER.key, UPDATES.key
            )
            AdminRole.STAFF_ADMIN -> listOf(OVERVIEW.key, PLAYERS.key, MODERATION.key, MULTIPLAYER.key)
        }
    }
}

enum class AccountStatus(val label: String) {
    ACTIVE("Active"),
    SUSPENDED("Suspended"),
    REACTIVATED("Reactivated");

    companion object {
        fun fromRaw(raw: String?): AccountStatus = entries.firstOrNull { it.name == raw } ?: ACTIVE
    }
}

enum class VehicleCategory(val label: String) {
    BIKE("Bike"),
    CAR("Car"),
    SUV("SUV"),
    COMMERCIAL("Commercial");

    companion object {
        fun fromRaw(raw: String?): VehicleCategory = entries.firstOrNull { it.name == raw } ?: CAR
    }
}

enum class VehicleAvailability(val label: String) {
    AVAILABLE("Available"),
    DISABLED("Disabled"),
    COMING_SOON("Coming Soon");

    companion object {
        fun fromRaw(raw: String?): VehicleAvailability = entries.firstOrNull { it.name == raw } ?: AVAILABLE
    }
}

enum class TransactionType(val label: String) {
    GATEWAY_PURCHASE("Gateway Purchase"),
    ADMIN_CREDIT("Admin Credit"),
    ADMIN_DEDUCT("Admin Deduct"),
    REWARD_PAYOUT("Reward Payout"),
    VEHICLE_PURCHASE("Vehicle Purchase");

    companion object {
        fun fromRaw(raw: String?): TransactionType = entries.firstOrNull { it.name == raw } ?: GATEWAY_PURCHASE
    }
}

enum class PaymentStatus(val label: String) {
    PENDING_VERIFICATION("Pending Verification"),
    VERIFIED("Verified"),
    FAILED("Failed"),
    REJECTED("Rejected");

    companion object {
        fun fromRaw(raw: String?): PaymentStatus = entries.firstOrNull { it.name == raw } ?: PENDING_VERIFICATION
    }
}

enum class RewardType(val label: String) {
    DAILY_LOGIN("Daily Login"),
    GAMEPLAY_MISSION("Gameplay Mission"),
    DRIFT_CHALLENGE("Drift Challenge"),
    REFERRAL("Referral Bonus"),
    STREAK_BONUS("Streak Bonus");

    companion object {
        fun fromRaw(raw: String?): RewardType = entries.firstOrNull { it.name == raw } ?: DAILY_LOGIN
    }
}

enum class GameContentKind(val label: String) {
    FEATURE("Feature"),
    MODE("Game Mode"),
    MISSION("Mission"),
    CHARACTER_ITEM("Character / Item"),
    EVENT("Event & Challenge");

    companion object {
        fun fromRaw(raw: String?): GameContentKind = entries.firstOrNull { it.name == raw } ?: FEATURE
    }
}

enum class ZoneType(val label: String) {
    METRO_CITY("Metro City"),
    HIGHWAY("Express Highway"),
    LANDMARK("Indian Landmark"),
    RACING_CIRCUIT("Racing Circuit"),
    GARAGE_HUB("Garage Hub");

    companion object {
        fun fromRaw(raw: String?): ZoneType = entries.firstOrNull { it.name == raw } ?: METRO_CITY
    }
}

enum class GroupStatus(val label: String) {
    ACTIVE("Active"),
    LOCKED("Locked"),
    DISBANDED("Disbanded");

    companion object {
        fun fromRaw(raw: String?): GroupStatus = entries.firstOrNull { it.name == raw } ?: ACTIVE
    }
}

enum class ReportCategory(val label: String) {
    CHEATING("Cheating / Speed Hack"),
    ABUSE("Verbal Abuse"),
    GRIEFING("Multiplayer Griefing"),
    PAYMENT_FRAUD("Payment Fraud"),
    EXPLOIT("Coin Exploit");

    companion object {
        fun fromRaw(raw: String?): ReportCategory = entries.firstOrNull { it.name == raw } ?: ABUSE
    }
}

enum class ReportStatus(val label: String) {
    OPEN("Open"),
    REVIEWED("Reviewed"),
    ACTION_TAKEN("Action Taken"),
    DISMISSED("Dismissed");

    companion object {
        fun fromRaw(raw: String?): ReportStatus = entries.firstOrNull { it.name == raw } ?: OPEN
    }
}

enum class UpdateType(val label: String) {
    CONTENT_OTA("Content OTA"),
    ENGINE_BINARY("Engine Binary"),
    ANNOUNCEMENT("Announcement"),
    HOTFIX("Hotfix");

    companion object {
        fun fromRaw(raw: String?): UpdateType = entries.firstOrNull { it.name == raw } ?: CONTENT_OTA
    }
}

enum class AdminSection(val title: String, val requiredPermission: AdminPermission) {
    OVERVIEW("Overview", AdminPermission.OVERVIEW),
    PLAYERS("Players", AdminPermission.PLAYERS),
    VEHICLES("Vehicles", AdminPermission.VEHICLES),
    ECONOMY("Coins & Payments", AdminPermission.ECONOMY),
    REWARDS("Rewards", AdminPermission.REWARDS),
    FEATURES("Features & Missions", AdminPermission.FEATURES),
    MAPS("India Map", AdminPermission.MAPS),
    MULTIPLAYER("Multiplayer", AdminPermission.MULTIPLAYER),
    STAFF("Admin & Staff", AdminPermission.STAFF),
    UPDATES("Game Updates", AdminPermission.UPDATES),
    SECURITY("Security & Backups", AdminPermission.SECURITY)
}

@Keep
@IgnoreExtraProperties
data class AdminUser(
    @DocumentId val id: String = "",
    val uid: String = "",
    val email: String = "",
    val displayName: String = "",
    val role: String = AdminRole.STAFF_ADMIN.name,
    val permissions: List<String> = emptyList(),
    val status: String = AdminStatus.ACTIVE.name,
    val actionPinHash: String? = null,
    val createdBy: String = "",
    val lastLoginAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val roleEnum: AdminRole get() = AdminRole.fromRaw(role)
    val statusEnum: AdminStatus get() = AdminStatus.fromRaw(status)
    fun hasPermission(perm: AdminPermission): Boolean =
        statusEnum == AdminStatus.ACTIVE && (roleEnum == AdminRole.MASTER_ADMIN || permissions.contains(perm.key))
}

@Keep
@IgnoreExtraProperties
data class AdminInvite(
    @DocumentId val id: String = "",
    val email: String = "",
    val displayName: String = "",
    val role: String = AdminRole.STAFF_ADMIN.name,
    val permissions: List<String> = emptyList(),
    val status: String = "PENDING",
    val actionPinHash: String? = null,
    val invitedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class GamePlayer(
    @DocumentId val id: String = "",
    val playerCode: String = "",
    val playerName: String = "",
    val username: String = "",
    val mobileNumber: String? = null,
    val city: String? = null,
    val online: Boolean = false,
    val accountStatus: String = AccountStatus.ACTIVE.name,
    val canLogin: Boolean = true,
    val multiplayerAllowed: Boolean = true,
    val suspensionReason: String? = null,
    val suspendedBy: String? = null,
    val coinBalance: Long = 0L,
    val ownedVehiclesCount: Long = 0L,
    val ownedVehicles: List<String> = emptyList(),
    val ownedItems: List<String> = emptyList(),
    val riskScore: Long = 0L,
    val flaggedForCheat: Boolean = false,
    val lastIpRegion: String? = null,
    val registeredAt: Timestamp? = null,
    val lastActiveAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val accountStatusEnum: AccountStatus get() = AccountStatus.fromRaw(accountStatus)
}

@Keep
@IgnoreExtraProperties
data class ModerationEntry(
    @DocumentId val id: String = "",
    val playerId: String = "",
    val action: String = "SUSPENDED",
    val reason: String = "",
    val performedByUid: String = "",
    val performedByEmail: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class PlayerActivity(
    @DocumentId val id: String = "",
    val playerId: String = "",
    val eventType: String = "LOGIN",
    val summary: String = "",
    val city: String? = null,
    val deviceInfo: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Vehicle(
    @DocumentId val id: String = "",
    val name: String = "",
    val category: String = VehicleCategory.CAR.name,
    val description: String = "",
    val topSpeedKmh: Long = 160L,
    val acceleration: Long = 75L,
    val handling: Long = 75L,
    val engineSpec: String = "",
    val seats: Long = 2L,
    val coinPrice: Long = 1000L,
    val modelAssetUrl: String? = null,
    val imageUrl: String? = null,
    val availability: String = VehicleAvailability.AVAILABLE.name,
    val published: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val categoryEnum: VehicleCategory get() = VehicleCategory.fromRaw(category)
    val availabilityEnum: VehicleAvailability get() = VehicleAvailability.fromRaw(availability)
}

@Keep
@IgnoreExtraProperties
data class CoinPackage(
    @DocumentId val id: String = "",
    val title: String = "",
    val coins: Long = 500L,
    val bonusCoins: Long = 0L,
    val priceInr: Long = 99L,
    val tag: String? = null,
    val enabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CoinTransaction(
    @DocumentId val id: String = "",
    val playerId: String = "",
    val playerName: String = "",
    val packageId: String? = null,
    val type: String = TransactionType.GATEWAY_PURCHASE.name,
    val coinsDelta: Long = 0L,
    val amountInr: Long = 0L,
    val gatewayName: String = "",
    val gatewayRef: String = "",
    val paymentStatus: String = PaymentStatus.PENDING_VERIFICATION.name,
    val coinsCredited: Boolean = false,
    val note: String? = null,
    val verifiedByUid: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val typeEnum: TransactionType get() = TransactionType.fromRaw(type)
    val paymentStatusEnum: PaymentStatus get() = PaymentStatus.fromRaw(paymentStatus)
}

@Keep
@IgnoreExtraProperties
data class RewardRule(
    @DocumentId val id: String = "",
    val title: String = "",
    val rewardType: String = RewardType.DAILY_LOGIN.name,
    val dayIndex: Long = 1L,
    val coinAmount: Long = 100L,
    val cooldownHours: Long = 24L,
    val bonusItem: String? = null,
    val enabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val rewardTypeEnum: RewardType get() = RewardType.fromRaw(rewardType)
}

@Keep
@IgnoreExtraProperties
data class RewardHistory(
    @DocumentId val id: String = "",
    val playerId: String = "",
    val playerName: String = "",
    val rewardId: String = "",
    val rewardTitle: String = "",
    val coinsAwarded: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class GameContent(
    @DocumentId val id: String = "",
    val kind: String = GameContentKind.FEATURE.name,
    val title: String = "",
    val description: String = "",
    val cityOrScope: String? = null,
    val rewardCoins: Long = 0L,
    val difficultyOrTier: String? = null,
    val enabled: Boolean = true,
    val published: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val kindEnum: GameContentKind get() = GameContentKind.fromRaw(kind)
}

@Keep
@IgnoreExtraProperties
data class MapLocation(
    @DocumentId val id: String = "",
    val cityName: String = "",
    val stateName: String = "",
    val zoneTitle: String = "",
    val zoneType: String = ZoneType.METRO_CITY.name,
    val coordX: Double = 0.0,
    val coordY: Double = 0.0,
    val coordZ: Double = 0.0,
    val maxPlayers: Long = 64L,
    val searchableInGame: Boolean = true,
    val searchKeywords: String? = null,
    val mapVersion: String = "v2.4",
    val published: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val zoneTypeEnum: ZoneType get() = ZoneType.fromRaw(zoneType)
}

@Keep
@IgnoreExtraProperties
data class MultiplayerGroup(
    @DocumentId val id: String = "",
    val groupName: String = "",
    val cityZone: String = "",
    val serverRegion: String = "IN-MUM-01",
    val leaderPlayerId: String = "",
    val memberIds: List<String> = emptyList(),
    val maxMembers: Long = 8L,
    val status: String = GroupStatus.ACTIVE.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val statusEnum: GroupStatus get() = GroupStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class PlayerReport(
    @DocumentId val id: String = "",
    val reporterPlayerId: String = "",
    val targetPlayerId: String = "",
    val targetPlayerName: String = "",
    val category: String = ReportCategory.CHEATING.name,
    val description: String = "",
    val status: String = ReportStatus.OPEN.name,
    val resolutionNote: String? = null,
    val resolvedByUid: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val categoryEnum: ReportCategory get() = ReportCategory.fromRaw(category)
    val statusEnum: ReportStatus get() = ReportStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class GameUpdate(
    @DocumentId val id: String = "",
    val versionName: String = "",
    val buildNumber: Long = 1L,
    val updateType: String = UpdateType.CONTENT_OTA.name,
    val title: String = "",
    val releaseNotes: String = "",
    val assetBundleUrl: String? = null,
    val notifyPlayers: Boolean = true,
    val published: Boolean = true,
    val publishedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val updateTypeEnum: UpdateType get() = UpdateType.fromRaw(updateType)
}

@Keep
@IgnoreExtraProperties
data class SystemConfig(
    @DocumentId val id: String = "",
    val latestContentVersion: String = "v2.4.0-ota",
    val minEngineVersion: String = "2.1.0",
    val maintenanceMode: Boolean = false,
    val maintenanceMessage: String = "",
    val antiCheatEnabled: Boolean = true,
    val maxAllowedSpeedKmh: Long = 380L,
    val dailyCoinEarnCap: Long = 25000L,
    val globalAnnouncement: String = "",
    val bootstrapCompleted: Boolean = true,
    val updatedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val actorUid: String = "",
    val actorEmail: String = "",
    val actorRole: String = "",
    val action: String = "",
    val targetType: String = "",
    val targetId: String = "",
    val details: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class BackupRecord(
    @DocumentId val id: String = "",
    val label: String = "",
    val createdByUid: String = "",
    val createdByEmail: String = "",
    val recordCount: Long = 0L,
    val collectionsIncluded: List<String> = emptyList(),
    val checksumSha256: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

data class DashboardMetrics(
    val totalRegisteredPlayers: Int = 0,
    val totalOnlinePlayers: Int = 0,
    val totalSuspendedPlayers: Int = 0,
    val totalActivePlayers: Int = 0,
    val totalVehicles: Int = 0,
    val totalCoinsSold: Long = 0L,
    val totalTransactions: Int = 0,
    val pendingVerifications: Int = 0,
    val openReports: Int = 0,
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
