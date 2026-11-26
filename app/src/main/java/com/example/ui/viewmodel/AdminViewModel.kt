package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.AdminRepository
import com.example.data.firebase.CatalogAndEconomyRepository
import com.example.data.firebase.unwrapFirestoreError
import com.example.data.model.AccountStatus
import com.example.data.model.AdminInvite
import com.example.data.model.AdminRole
import com.example.data.model.AdminSection
import com.example.data.model.AdminStatus
import com.example.data.model.AdminUser
import com.example.data.model.AuditLog
import com.example.data.model.BackupRecord
import com.example.data.model.CoinPackage
import com.example.data.model.CoinTransaction
import com.example.data.model.DashboardMetrics
import com.example.data.model.GameContent
import com.example.data.model.GamePlayer
import com.example.data.model.GameUpdate
import com.example.data.model.MapLocation
import com.example.data.model.ModerationEntry
import com.example.data.model.MultiplayerGroup
import com.example.data.model.PaymentStatus
import com.example.data.model.PlayerActivity
import com.example.data.model.PlayerReport
import com.example.data.model.ReportStatus
import com.example.data.model.RewardHistory
import com.example.data.model.RewardRule
import com.example.data.model.SystemConfig
import com.example.data.model.UiState
import com.example.data.model.Vehicle
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface AdminSessionState {
    data object Bootstrapping : AdminSessionState
    data class Authorized(val admin: AdminUser) : AdminSessionState
    data class AccessDenied(val email: String, val uid: String, val reason: String) : AdminSessionState
    data class Error(val message: String) : AdminSessionState
}

@OptIn(ExperimentalCoroutinesApi::class)
class AdminViewModel(
    private val adminRepo: AdminRepository,
    private val catalogRepo: CatalogAndEconomyRepository,
    private val currentUserId: String,
) : ViewModel() {

    private val _sessionState = MutableStateFlow<AdminSessionState>(AdminSessionState.Bootstrapping)
    val sessionState: StateFlow<AdminSessionState> = _sessionState.asStateFlow()

    private val _activeSection = MutableStateFlow(AdminSection.OVERVIEW)
    val activeSection: StateFlow<AdminSection> = _activeSection.asStateFlow()

    private val _selectedPlayerId = MutableStateFlow<String?>(null)
    val selectedPlayerId: StateFlow<String?> = _selectedPlayerId.asStateFlow()

    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastEvents: SharedFlow<String> = _toastEvents.asSharedFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    init {
        verifyAndBootstrapSession()
    }

    fun verifyAndBootstrapSession() {
        val user = Firebase.auth.currentUser
        if (user == null || user.uid != currentUserId) {
            _sessionState.value = AdminSessionState.Error("Authenticated session mismatch.")
            return
        }
        viewModelScope.launch {
            _sessionState.value = AdminSessionState.Bootstrapping
            adminRepo.bootstrapAdminSession(user)
                .onSuccess { admin ->
                    if (admin == null) {
                        _sessionState.value = AdminSessionState.AccessDenied(
                            email = user.email ?: "Unknown",
                            uid = user.uid,
                            reason = "This Google account is not registered as an Admin or Staff member. Ask the Master Admin to add your email."
                        )
                    } else if (admin.statusEnum != AdminStatus.ACTIVE) {
                        _sessionState.value = AdminSessionState.AccessDenied(
                            email = admin.email,
                            uid = admin.uid,
                            reason = "Your Admin account is currently disabled by the Master Admin."
                        )
                    } else {
                        _sessionState.value = AdminSessionState.Authorized(admin)
                    }
                }
                .onFailure { err ->
                    _sessionState.value = AdminSessionState.Error(
                        err.localizedMessage ?: "Failed to initialize admin session."
                    )
                }
        }
    }

    fun selectSection(section: AdminSection) {
        val admin = (_sessionState.value as? AdminSessionState.Authorized)?.admin ?: return
        if (!admin.hasPermission(section.requiredPermission)) {
            _toastEvents.tryEmit("Access restricted: ${section.title} requires ${section.requiredPermission.label} permission.")
            return
        }
        _selectedPlayerId.value = null
        _activeSection.value = section
    }

    fun openPlayerDetail(playerId: String) {
        _selectedPlayerId.value = playerId
    }

    fun closePlayerDetail() {
        _selectedPlayerId.value = null
    }

    private fun <T> Flow<T>.asUiStateFlow(tag: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val root = unwrapFirestoreError(error)
                Log.w("AdminVM", "Error observing $tag", root)
                emit(UiState.Error(root.localizedMessage ?: "Failed to load $tag"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val playersState: StateFlow<UiState<List<GamePlayer>>> =
        adminRepo.observePlayers().asUiStateFlow("players")

    val vehiclesState: StateFlow<UiState<List<Vehicle>>> =
        catalogRepo.observeVehicles().asUiStateFlow("vehicles")

    val coinPackagesState: StateFlow<UiState<List<CoinPackage>>> =
        catalogRepo.observeCoinPackages().asUiStateFlow("coin_packages")

    val transactionsState: StateFlow<UiState<List<CoinTransaction>>> =
        catalogRepo.observeTransactions().asUiStateFlow("transactions")

    val rewardsState: StateFlow<UiState<List<RewardRule>>> =
        catalogRepo.observeRewards().asUiStateFlow("rewards")

    val rewardHistoryState: StateFlow<UiState<List<RewardHistory>>> =
        catalogRepo.observeRewardHistory().asUiStateFlow("reward_history")

    val gameContentState: StateFlow<UiState<List<GameContent>>> =
        catalogRepo.observeGameContent().asUiStateFlow("game_content")

    val mapLocationsState: StateFlow<UiState<List<MapLocation>>> =
        catalogRepo.observeMapLocations().asUiStateFlow("map_locations")

    val multiplayerGroupsState: StateFlow<UiState<List<MultiplayerGroup>>> =
        catalogRepo.observeMultiplayerGroups().asUiStateFlow("multiplayer_groups")

    val reportsState: StateFlow<UiState<List<PlayerReport>>> =
        catalogRepo.observeReports().asUiStateFlow("reports")

    val adminsState: StateFlow<UiState<List<AdminUser>>> =
        catalogRepo.observeAdmins().asUiStateFlow("admins")

    val adminInvitesState: StateFlow<UiState<List<AdminInvite>>> =
        catalogRepo.observeAdminInvites().asUiStateFlow("admin_invites")

    val gameUpdatesState: StateFlow<UiState<List<GameUpdate>>> =
        catalogRepo.observeGameUpdates().asUiStateFlow("game_updates")

    val systemConfigState: StateFlow<UiState<SystemConfig?>> =
        catalogRepo.observeSystemConfig().asUiStateFlow("system_config")

    val auditLogsState: StateFlow<UiState<List<AuditLog>>> =
        adminRepo.observeAuditLogs().asUiStateFlow("audit_logs")

    val backupsState: StateFlow<UiState<List<BackupRecord>>> =
        adminRepo.observeBackups().asUiStateFlow("backups")

    val selectedPlayerModerationHistory: StateFlow<List<ModerationEntry>> =
        _selectedPlayerId.flatMapLatest { pid ->
            if (pid.isNullOrBlank()) flowOf(emptyList())
            else adminRepo.observePlayerModerationHistory(pid).catch { emit(emptyList()) }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val selectedPlayerActivities: StateFlow<List<PlayerActivity>> =
        _selectedPlayerId.flatMapLatest { pid ->
            if (pid.isNullOrBlank()) flowOf(emptyList())
            else adminRepo.observePlayerActivities(pid).catch { emit(emptyList()) }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val dashboardMetrics: StateFlow<DashboardMetrics> = combine(
        playersState,
        vehiclesState,
        transactionsState,
        reportsState,
    ) { playersUi, vehiclesUi, txUi, reportsUi ->
        val players = (playersUi as? UiState.Success)?.data ?: emptyList()
        val vehicles = (vehiclesUi as? UiState.Success)?.data ?: emptyList()
        val txs = (txUi as? UiState.Success)?.data ?: emptyList()
        val reports = (reportsUi as? UiState.Success)?.data ?: emptyList()

        DashboardMetrics(
            totalRegisteredPlayers = players.size,
            totalOnlinePlayers = players.count { it.online && it.accountStatusEnum != AccountStatus.SUSPENDED },
            totalSuspendedPlayers = players.count { it.accountStatusEnum == AccountStatus.SUSPENDED },
            totalActivePlayers = players.count { it.accountStatusEnum != AccountStatus.SUSPENDED },
            totalVehicles = vehicles.size,
            totalCoinsSold = txs.filter { it.paymentStatusEnum == PaymentStatus.VERIFIED && it.coinsDelta > 0 }
                .sumOf { it.coinsDelta },
            totalTransactions = txs.size,
            pendingVerifications = txs.count { it.paymentStatusEnum == PaymentStatus.PENDING_VERIFICATION },
            openReports = reports.count { it.statusEnum == ReportStatus.OPEN },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DashboardMetrics())

    private fun currentActor(): AdminUser? =
        (_sessionState.value as? AdminSessionState.Authorized)?.admin

    private fun launchAdminAction(
        successMessage: String,
        block: suspend (AdminUser) -> Result<Unit>,
    ) {
        val actor = currentActor()
        if (actor == null) {
            _toastEvents.tryEmit("Session not authorized.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val result = block(actor)
            _isBusy.value = false
            result.onSuccess {
                _toastEvents.tryEmit(successMessage)
            }.onFailure { err ->
                _toastEvents.tryEmit(err.localizedMessage ?: "Action failed.")
            }
        }
    }

    // --- Player Actions ---
    fun createPlayer(name: String, username: String, mobile: String?, city: String?, coins: Long) =
        launchAdminAction("Player registered to Firestore.") { actor ->
            adminRepo.createPlayer(name, username, mobile, city, coins, actor)
        }

    fun suspendPlayer(player: GamePlayer, reason: String) =
        launchAdminAction("Player ${player.playerCode} suspended.") { actor ->
            adminRepo.suspendPlayer(player, reason, actor)
        }

    fun reactivatePlayer(player: GamePlayer, reason: String) =
        launchAdminAction("Player ${player.playerCode} reactivated.") { actor ->
            adminRepo.reactivatePlayer(player, reason, actor)
        }

    fun toggleCheatFlag(player: GamePlayer, flagged: Boolean, reason: String) =
        launchAdminAction(if (flagged) "Player flagged for anti-cheat review." else "Cheat flag cleared.") { actor ->
            adminRepo.togglePlayerCheatFlag(player, flagged, reason, actor)
        }

    // --- Vehicle Actions ---
    fun saveVehicle(vehicle: Vehicle) =
        launchAdminAction("Vehicle saved to catalog.") { actor ->
            catalogRepo.saveVehicle(vehicle, actor)
        }

    fun toggleVehiclePublish(vehicle: Vehicle, published: Boolean) =
        launchAdminAction(if (published) "Vehicle published live." else "Vehicle unpublished.") { actor ->
            catalogRepo.toggleVehiclePublish(vehicle, published, actor)
        }

    fun deleteVehicle(vehicle: Vehicle) =
        launchAdminAction("Vehicle deleted.") { actor ->
            catalogRepo.deleteVehicle(vehicle, actor)
        }

    // --- Economy & Payment Actions ---
    fun saveCoinPackage(pkg: CoinPackage) =
        launchAdminAction("Coin package saved.") { actor ->
            catalogRepo.saveCoinPackage(pkg, actor)
        }

    fun deleteCoinPackage(pkg: CoinPackage) =
        launchAdminAction("Coin package deleted.") { actor ->
            catalogRepo.deleteCoinPackage(pkg, actor)
        }

    fun recordPendingPurchase(player: GamePlayer, pkg: CoinPackage, gatewayName: String, gatewayRef: String) =
        launchAdminAction("Pending payment logged. Verify before crediting coins.") { actor ->
            catalogRepo.createPendingGatewayPurchase(player.id, player.playerName, pkg, gatewayName, gatewayRef, actor)
        }

    fun verifyPaymentAndCredit(tx: CoinTransaction, gatewayRef: String, note: String) =
        launchAdminAction("Payment verified and +${tx.coinsDelta} coins credited.") { actor ->
            catalogRepo.verifyPaymentAndCreditCoins(tx, gatewayRef, note, actor)
        }

    fun rejectPayment(tx: CoinTransaction, reason: String) =
        launchAdminAction("Payment marked rejected.") { actor ->
            catalogRepo.rejectPayment(tx, reason, actor)
        }

    fun adjustPlayerCoins(player: GamePlayer, delta: Long, reason: String) =
        launchAdminAction("Coin balance updated and audited.") { actor ->
            catalogRepo.adjustPlayerCoins(player.id, player.playerName, delta, reason, actor)
        }

    // --- Rewards Actions ---
    fun saveRewardRule(rule: RewardRule) =
        launchAdminAction("Reward rule saved.") { actor ->
            catalogRepo.saveRewardRule(rule, actor)
        }

    fun toggleRewardEnabled(rule: RewardRule, enabled: Boolean) =
        launchAdminAction("Reward status updated.") { actor ->
            catalogRepo.toggleRewardEnabled(rule, enabled, actor)
        }

    // --- Game Content Actions ---
    fun saveGameContent(item: GameContent) =
        launchAdminAction("Game content saved.") { actor ->
            catalogRepo.saveGameContent(item, actor)
        }

    fun toggleGameContent(item: GameContent, enabled: Boolean) =
        launchAdminAction("Feature/mission toggled.") { actor ->
            catalogRepo.toggleGameContentEnabled(item, enabled, actor)
        }

    fun deleteGameContent(item: GameContent) =
        launchAdminAction("Content item removed.") { actor ->
            catalogRepo.deleteGameContent(item, actor)
        }

    // --- Map Actions ---
    fun saveMapLocation(loc: MapLocation) =
        launchAdminAction("Map location saved.") { actor ->
            catalogRepo.saveMapLocation(loc, actor)
        }

    fun toggleMapPublish(loc: MapLocation, published: Boolean) =
        launchAdminAction(if (published) "Map zone published." else "Map zone hidden.") { actor ->
            catalogRepo.toggleMapLocationPublish(loc, published, actor)
        }

    // --- Multiplayer & Reports Actions ---
    fun removeMemberFromGroup(group: MultiplayerGroup, playerId: String, reason: String) =
        launchAdminAction("Removed player from ${group.groupName}.") { actor ->
            catalogRepo.removeMemberFromGroup(group, playerId, reason, actor)
        }

    fun updateGroupStatus(group: MultiplayerGroup, status: String) =
        launchAdminAction("Group status updated to $status.") { actor ->
            catalogRepo.updateGroupStatus(group, status, actor)
        }

    fun resolveReport(report: PlayerReport, status: ReportStatus, note: String, targetPlayer: GamePlayer?, suspendTarget: Boolean) {
        val actor = currentActor() ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = catalogRepo.resolveReport(report, status, note, actor)
            if (res.isSuccess && suspendTarget && targetPlayer != null) {
                adminRepo.suspendPlayer(targetPlayer, note.ifBlank { "Suspended from report ${report.id}" }, actor)
            }
            _isBusy.value = false
            res.onSuccess {
                _toastEvents.tryEmit(if (suspendTarget) "Report resolved & player suspended." else "Report updated.")
            }.onFailure { err ->
                _toastEvents.tryEmit(err.localizedMessage ?: "Failed to resolve report.")
            }
        }
    }

    // --- Staff & RBAC Actions ---
    fun inviteAdmin(email: String, displayName: String, role: AdminRole, permissions: List<String>, pin: String?) =
        launchAdminAction("Staff invite created for $email.") { actor ->
            catalogRepo.inviteAdmin(email, displayName, role, permissions, pin, actor)
        }

    fun updateAdminAccount(target: AdminUser, role: AdminRole, permissions: List<String>, status: AdminStatus, newPin: String?) =
        launchAdminAction("Admin account updated.") { actor ->
            catalogRepo.updateAdminAccount(target, role, permissions, status, newPin, actor)
        }

    fun removeAdmin(target: AdminUser) =
        launchAdminAction("Admin access revoked.") { actor ->
            catalogRepo.removeAdmin(target, actor)
        }

    fun revokeInvite(invite: AdminInvite) =
        launchAdminAction("Invite revoked.") { actor ->
            catalogRepo.revokeInvite(invite, actor)
        }

    // --- Updates & Remote Config ---
    fun saveSystemConfig(config: SystemConfig) =
        launchAdminAction("Remote configuration & rules synced.") { actor ->
            catalogRepo.saveSystemConfig(config, actor)
        }

    fun publishGameUpdate(update: GameUpdate) =
        launchAdminAction("Game update ${update.versionName} published.") { actor ->
            catalogRepo.publishGameUpdate(update, actor)
        }

    // --- Backup & Recovery ---
    fun generateBackupJson(label: String, onJsonReady: (String) -> Unit) {
        val actor = currentActor() ?: return
        viewModelScope.launch {
            _isBusy.value = true
            adminRepo.createBackupSnapshotJson(label, actor)
                .onSuccess { json ->
                    _isBusy.value = false
                    _toastEvents.tryEmit("Backup snapshot verified & ready to save.")
                    onJsonReady(json)
                }
                .onFailure { err ->
                    _isBusy.value = false
                    _toastEvents.tryEmit(err.localizedMessage ?: "Backup failed.")
                }
        }
    }

    fun restoreFromBackupJson(jsonString: String) {
        val actor = currentActor() ?: return
        viewModelScope.launch {
            _isBusy.value = true
            adminRepo.restoreFromBackupJson(jsonString, actor)
                .onSuccess { count ->
                    _isBusy.value = false
                    _toastEvents.tryEmit("Restored $count catalog & config records.")
                }
                .onFailure { err ->
                    _isBusy.value = false
                    _toastEvents.tryEmit(err.localizedMessage ?: "Restore failed.")
                }
        }
    }
}
