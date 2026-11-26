package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AdminSection
import com.example.data.model.AdminUser
import com.example.ui.components.StatusPill
import com.example.ui.screens.EconomyScreen
import com.example.ui.screens.FeaturesAndMissionsScreen
import com.example.ui.screens.MapsScreen
import com.example.ui.screens.MultiplayerScreen
import com.example.ui.screens.OverviewScreen
import com.example.ui.screens.PlayersScreen
import com.example.ui.screens.RewardsScreen
import com.example.ui.screens.SecurityAndBackupScreen
import com.example.ui.screens.StaffManagementScreen
import com.example.ui.screens.UpdatesAndConfigScreen
import com.example.ui.screens.VehiclesScreen
import com.example.ui.theme.SaffronPrimary
import com.example.ui.viewmodel.AdminViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDashboardShell(
    admin: AdminUser,
    viewModel: AdminViewModel,
    onSignOut: () -> Unit,
) {
    val activeSection by viewModel.activeSection.collectAsStateWithLifecycle()
    val selectedPlayerId by viewModel.selectedPlayerId.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    val metrics by viewModel.dashboardMetrics.collectAsStateWithLifecycle()
    val playersState by viewModel.playersState.collectAsStateWithLifecycle()
    val vehiclesState by viewModel.vehiclesState.collectAsStateWithLifecycle()
    val packagesState by viewModel.coinPackagesState.collectAsStateWithLifecycle()
    val transactionsState by viewModel.transactionsState.collectAsStateWithLifecycle()
    val rewardsState by viewModel.rewardsState.collectAsStateWithLifecycle()
    val rewardHistoryState by viewModel.rewardHistoryState.collectAsStateWithLifecycle()
    val gameContentState by viewModel.gameContentState.collectAsStateWithLifecycle()
    val mapsState by viewModel.mapLocationsState.collectAsStateWithLifecycle()
    val groupsState by viewModel.multiplayerGroupsState.collectAsStateWithLifecycle()
    val reportsState by viewModel.reportsState.collectAsStateWithLifecycle()
    val adminsState by viewModel.adminsState.collectAsStateWithLifecycle()
    val invitesState by viewModel.adminInvitesState.collectAsStateWithLifecycle()
    val updatesState by viewModel.gameUpdatesState.collectAsStateWithLifecycle()
    val systemConfigState by viewModel.systemConfigState.collectAsStateWithLifecycle()
    val auditLogsState by viewModel.auditLogsState.collectAsStateWithLifecycle()
    val backupsState by viewModel.backupsState.collectAsStateWithLifecycle()
    val moderationHistory by viewModel.selectedPlayerModerationHistory.collectAsStateWithLifecycle()
    val activityLogs by viewModel.selectedPlayerActivities.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        viewModel.toastEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val permittedSections = remember(admin) {
        AdminSection.entries.filter { admin.hasPermission(it.requiredPermission) }
    }

    if (activeSection != AdminSection.OVERVIEW && selectedPlayerId == null) {
        BackHandler {
            viewModel.selectSection(AdminSection.OVERVIEW)
        }
    }

    val bottomNavSections = remember(permittedSections) {
        listOf(
            AdminSection.OVERVIEW,
            AdminSection.PLAYERS,
            AdminSection.VEHICLES,
            AdminSection.ECONOMY,
            AdminSection.UPDATES
        ).filter { it in permittedSections }.ifEmpty { permittedSections.take(5) }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isDesktopOrTablet = maxWidth >= 720.dp

        val mainContent: @Composable () -> Unit = {
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    TopAppBar(
                        title = {
                            Column {
                                Text(
                                    text = activeSection.title,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "INDIA OPEN WORLD 3D • ${admin.roleEnum.label}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SaffronPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        },
                        navigationIcon = {
                            if (!isDesktopOrTablet) {
                                IconButton(
                                    onClick = { scope.launch { drawerState.open() } },
                                    modifier = Modifier.minimumInteractiveComponentSize().testTag("open_drawer_button")
                                ) {
                                    Icon(Icons.Rounded.Menu, contentDescription = "Open admin menu")
                                }
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = onSignOut,
                                modifier = Modifier.minimumInteractiveComponentSize().testTag("sign_out_button")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = "Sign out")
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        )
                    )
                },
                bottomBar = {
                    if (!isDesktopOrTablet && bottomNavSections.isNotEmpty()) {
                        NavigationBar(
                            windowInsets = WindowInsets.navigationBars,
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            bottomNavSections.forEach { sec ->
                                NavigationBarItem(
                                    selected = activeSection == sec,
                                    onClick = { viewModel.selectSection(sec) },
                                    icon = { Icon(sectionIcon(sec), contentDescription = sec.title) },
                                    label = { Text(shortLabel(sec), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    modifier = Modifier.testTag("bottom_nav_${sec.name.lowercase()}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (isBusy) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    Box(modifier = Modifier.fillMaxSize()) {
                        when (activeSection) {
                            AdminSection.OVERVIEW -> OverviewScreen(
                                admin = admin,
                                metrics = metrics,
                                systemConfigState = systemConfigState,
                                auditLogsState = auditLogsState,
                                onNavigateSection = { viewModel.selectSection(it) }
                            )
                            AdminSection.PLAYERS -> PlayersScreen(
                                admin = admin,
                                playersState = playersState,
                                transactionsState = transactionsState,
                                reportsState = reportsState,
                                selectedPlayerId = selectedPlayerId,
                                moderationHistory = moderationHistory,
                                activityLogs = activityLogs,
                                onSelectPlayer = viewModel::openPlayerDetail,
                                onCloseDetail = viewModel::closePlayerDetail,
                                onCreatePlayer = viewModel::createPlayer,
                                onSuspendPlayer = viewModel::suspendPlayer,
                                onReactivatePlayer = viewModel::reactivatePlayer,
                                onToggleCheatFlag = viewModel::toggleCheatFlag,
                                onAdjustCoins = viewModel::adjustPlayerCoins
                            )
                            AdminSection.VEHICLES -> VehiclesScreen(
                                admin = admin,
                                vehiclesState = vehiclesState,
                                onSaveVehicle = viewModel::saveVehicle,
                                onTogglePublish = viewModel::toggleVehiclePublish,
                                onDeleteVehicle = viewModel::deleteVehicle
                            )
                            AdminSection.ECONOMY -> EconomyScreen(
                                admin = admin,
                                playersState = playersState,
                                packagesState = packagesState,
                                transactionsState = transactionsState,
                                onSavePackage = viewModel::saveCoinPackage,
                                onDeletePackage = viewModel::deleteCoinPackage,
                                onRecordPendingPurchase = viewModel::recordPendingPurchase,
                                onVerifyPayment = viewModel::verifyPaymentAndCredit,
                                onRejectPayment = viewModel::rejectPayment,
                                onAdjustPlayerCoins = viewModel::adjustPlayerCoins
                            )
                            AdminSection.REWARDS -> RewardsScreen(
                                admin = admin,
                                rewardsState = rewardsState,
                                rewardHistoryState = rewardHistoryState,
                                onSaveReward = viewModel::saveRewardRule,
                                onToggleReward = viewModel::toggleRewardEnabled
                            )
                            AdminSection.FEATURES -> FeaturesAndMissionsScreen(
                                admin = admin,
                                contentState = gameContentState,
                                onSaveContent = viewModel::saveGameContent,
                                onToggleContent = viewModel::toggleGameContent,
                                onDeleteContent = viewModel::deleteGameContent
                            )
                            AdminSection.MAPS -> MapsScreen(
                                admin = admin,
                                mapsState = mapsState,
                                onSaveMap = viewModel::saveMapLocation,
                                onTogglePublish = viewModel::toggleMapPublish
                            )
                            AdminSection.MULTIPLAYER -> MultiplayerScreen(
                                admin = admin,
                                playersState = playersState,
                                groupsState = groupsState,
                                reportsState = reportsState,
                                onRemoveMember = viewModel::removeMemberFromGroup,
                                onUpdateGroupStatus = viewModel::updateGroupStatus,
                                onResolveReport = viewModel::resolveReport
                            )
                            AdminSection.STAFF -> StaffManagementScreen(
                                currentAdmin = admin,
                                adminsState = adminsState,
                                invitesState = invitesState,
                                onInviteAdmin = viewModel::inviteAdmin,
                                onUpdateAdmin = viewModel::updateAdminAccount,
                                onRemoveAdmin = viewModel::removeAdmin,
                                onRevokeInvite = viewModel::revokeInvite
                            )
                            AdminSection.UPDATES -> UpdatesAndConfigScreen(
                                admin = admin,
                                configState = systemConfigState,
                                updatesState = updatesState,
                                onSaveConfig = viewModel::saveSystemConfig,
                                onPublishUpdate = viewModel::publishGameUpdate
                            )
                            AdminSection.SECURITY -> SecurityAndBackupScreen(
                                admin = admin,
                                auditLogsState = auditLogsState,
                                backupsState = backupsState,
                                onGenerateBackupJson = viewModel::generateBackupJson,
                                onRestoreBackupJson = viewModel::restoreFromBackupJson
                            )
                        }
                    }
                }
            }
        }

        if (isDesktopOrTablet) {
            Row(modifier = Modifier.fillMaxSize()) {
                Surface(
                    modifier = Modifier
                        .width(256.dp)
                        .fillMaxHeight(),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                ) {
                    SidebarNavContent(
                        admin = admin,
                        sections = permittedSections,
                        activeSection = activeSection,
                        onSelectSection = { viewModel.selectSection(it) }
                    )
                }
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    mainContent()
                }
            }
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet(modifier = Modifier.width(292.dp)) {
                        SidebarNavContent(
                            admin = admin,
                            sections = permittedSections,
                            activeSection = activeSection,
                            onSelectSection = { sec ->
                                viewModel.selectSection(sec)
                                scope.launch { drawerState.close() }
                            }
                        )
                    }
                },
                content = mainContent
            )
        }
    }
}

@Composable
private fun SidebarNavContent(
    admin: AdminUser,
    sections: List<AdminSection>,
    activeSection: AdminSection,
    onSelectSection: (AdminSection) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Surface(
            color = SaffronPrimary.copy(alpha = 0.14f),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, SaffronPrimary.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("INDIA3D ADMIN", style = MaterialTheme.typography.labelMedium, color = SaffronPrimary, fontWeight = FontWeight.Bold)
                Text(admin.displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(admin.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(2.dp))
                StatusPill(admin.roleEnum.label.uppercase(), MaterialTheme.colorScheme.secondary)
            }
        }
        Spacer(Modifier.height(8.dp))
        HorizontalDivider()
        Spacer(Modifier.height(6.dp))

        sections.forEach { sec ->
            NavigationDrawerItem(
                label = { Text(sec.title) },
                selected = activeSection == sec,
                onClick = { onSelectSection(sec) },
                icon = { Icon(sectionIcon(sec), contentDescription = sec.title) },
                modifier = Modifier.testTag("drawer_nav_${sec.name.lowercase()}")
            )
        }
    }
}

private fun sectionIcon(section: AdminSection): ImageVector = when (section) {
    AdminSection.OVERVIEW -> Icons.Rounded.Dashboard
    AdminSection.PLAYERS -> Icons.Rounded.Group
    AdminSection.VEHICLES -> Icons.Rounded.DirectionsCar
    AdminSection.ECONOMY -> Icons.Rounded.AccountBalanceWallet
    AdminSection.REWARDS -> Icons.Rounded.CardGiftcard
    AdminSection.FEATURES -> Icons.Rounded.Extension
    AdminSection.MAPS -> Icons.Rounded.Map
    AdminSection.MULTIPLAYER -> Icons.Rounded.Groups
    AdminSection.STAFF -> Icons.Rounded.AdminPanelSettings
    AdminSection.UPDATES -> Icons.Rounded.SystemUpdate
    AdminSection.SECURITY -> Icons.Rounded.Security
}

private fun shortLabel(section: AdminSection): String = when (section) {
    AdminSection.OVERVIEW -> "Overview"
    AdminSection.PLAYERS -> "Players"
    AdminSection.VEHICLES -> "Vehicles"
    AdminSection.ECONOMY -> "Coins"
    AdminSection.UPDATES -> "Updates"
    else -> section.title
}
