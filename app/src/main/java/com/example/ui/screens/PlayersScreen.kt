package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.AccountStatus
import com.example.data.model.AdminPermission
import com.example.data.model.AdminUser
import com.example.data.model.CoinTransaction
import com.example.data.model.GamePlayer
import com.example.data.model.ModerationEntry
import com.example.data.model.PlayerActivity
import com.example.data.model.PlayerReport
import com.example.data.model.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SearchFilterBar
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.UiStateContainer
import com.example.ui.components.formatNumber
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.CyanTelemetry
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.SaffronPrimary
import com.example.ui.theme.StatusActiveGreen
import com.example.ui.theme.StatusReactivatedCyan
import com.example.ui.theme.StatusSuspendedRed
import com.example.ui.theme.StatusWarningAmber

private enum class PlayerFilter(val label: String) {
    ALL("All"),
    ONLINE("Online"),
    ACTIVE("Active"),
    SUSPENDED("Suspended"),
    REACTIVATED("Reactivated")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlayersScreen(
    admin: AdminUser,
    playersState: UiState<List<GamePlayer>>,
    transactionsState: UiState<List<CoinTransaction>>,
    reportsState: UiState<List<PlayerReport>>,
    selectedPlayerId: String?,
    moderationHistory: List<ModerationEntry>,
    activityLogs: List<PlayerActivity>,
    onSelectPlayer: (String) -> Unit,
    onCloseDetail: () -> Unit,
    onCreatePlayer: (String, String, String?, String?, Long) -> Unit,
    onSuspendPlayer: (GamePlayer, String) -> Unit,
    onReactivatePlayer: (GamePlayer, String) -> Unit,
    onToggleCheatFlag: (GamePlayer, Boolean, String) -> Unit,
    onAdjustCoins: (GamePlayer, Long, String) -> Unit,
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(PlayerFilter.ALL) }
    var showCreateDialog by remember { mutableStateOf(false) }

    val players = (playersState as? UiState.Success)?.data ?: emptyList()
    val selectedPlayer = players.firstOrNull { it.id == selectedPlayerId }
    val allTransactions = (transactionsState as? UiState.Success)?.data ?: emptyList()
    val allReports = (reportsState as? UiState.Success)?.data ?: emptyList()

    val filteredPlayers = remember(players, searchQuery, filter) {
        val q = searchQuery.trim().lowercase()
        players.filter { p ->
            val matchesQuery = q.isEmpty() ||
                p.playerCode.lowercase().contains(q) ||
                p.id.lowercase().contains(q) ||
                p.playerName.lowercase().contains(q) ||
                p.username.lowercase().contains(q)
            val matchesFilter = when (filter) {
                PlayerFilter.ALL -> true
                PlayerFilter.ONLINE -> p.online && p.accountStatusEnum != AccountStatus.SUSPENDED
                PlayerFilter.ACTIVE -> p.accountStatusEnum == AccountStatus.ACTIVE
                PlayerFilter.SUSPENDED -> p.accountStatusEnum == AccountStatus.SUSPENDED
                PlayerFilter.REACTIVATED -> p.accountStatusEnum == AccountStatus.REACTIVATED
            }
            matchesQuery && matchesFilter
        }
    }

    if (selectedPlayer != null) {
        BackHandler { onCloseDetail() }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 860.dp

        if (!isWide && selectedPlayer != null) {
            PlayerDetailPane(
                admin = admin,
                player = selectedPlayer,
                moderationHistory = moderationHistory,
                activityLogs = activityLogs,
                playerTransactions = allTransactions.filter { it.playerId == selectedPlayer.id },
                playerReports = allReports.filter { it.targetPlayerId == selectedPlayer.id },
                showBackButton = true,
                onBack = onCloseDetail,
                onSuspendPlayer = onSuspendPlayer,
                onReactivatePlayer = onReactivatePlayer,
                onToggleCheatFlag = onToggleCheatFlag,
                onAdjustCoins = onAdjustCoins,
            )
        } else {
            Row(modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    modifier = Modifier
                        .weight(if (isWide && selectedPlayer != null) 0.48f else 1f)
                        .fillMaxHeight(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        SectionHeader(
                            title = "Player Directory",
                            subtitle = "${players.size} registered accounts • Real-time moderation",
                            actionLabel = if (admin.hasPermission(AdminPermission.PLAYERS)) "Add Player" else null,
                            actionIcon = Icons.Rounded.PersonAdd,
                            actionTestTag = "add_player_button",
                            onAction = { showCreateDialog = true }
                        )
                    }

                    item {
                        SearchFilterBar(
                            query = searchQuery,
                            onQueryChange = { searchQuery = it },
                            placeholder = "Search by Player ID (IOW-PLR-...), Name, or Username",
                            testTag = "player_search_input"
                        )
                    }

                    item {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PlayerFilter.entries.forEach { item ->
                                FilterChip(
                                    selected = filter == item,
                                    onClick = { filter = item },
                                    label = { Text(item.label) }
                                )
                            }
                        }
                    }

                    item {
                        UiStateContainer(uiState = playersState) {
                            if (filteredPlayers.isEmpty()) {
                                EmptyStateCard(
                                    icon = Icons.Rounded.Security,
                                    title = "No Matching Players",
                                    hint = "Try clearing the search query or changing the status filter."
                                )
                            }
                        }
                    }

                    items(filteredPlayers, key = { it.id }) { player ->
                        PlayerListCard(
                            player = player,
                            isSelected = player.id == selectedPlayerId,
                            onClick = { onSelectPlayer(player.id) }
                        )
                    }
                }

                if (isWide && selectedPlayer != null) {
                    Surface(
                        modifier = Modifier
                            .weight(0.52f)
                            .fillMaxHeight(),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp
                    ) {
                        PlayerDetailPane(
                            admin = admin,
                            player = selectedPlayer,
                            moderationHistory = moderationHistory,
                            activityLogs = activityLogs,
                            playerTransactions = allTransactions.filter { it.playerId == selectedPlayer.id },
                            playerReports = allReports.filter { it.targetPlayerId == selectedPlayer.id },
                            showBackButton = false,
                            onBack = onCloseDetail,
                            onSuspendPlayer = onSuspendPlayer,
                            onReactivatePlayer = onReactivatePlayer,
                            onToggleCheatFlag = onToggleCheatFlag,
                            onAdjustCoins = onAdjustCoins,
                        )
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreatePlayerDialog(
            onDismiss = { showCreateDialog = false },
            onConfirm = { name, username, mobile, city, coins ->
                onCreatePlayer(name, username, mobile, city, coins)
                showCreateDialog = false
            }
        )
    }
}

@Composable
private fun PlayerListCard(
    player: GamePlayer,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val statusColor = when (player.accountStatusEnum) {
        AccountStatus.ACTIVE -> StatusActiveGreen
        AccountStatus.SUSPENDED -> StatusSuspendedRed
        AccountStatus.REACTIVATED -> StatusReactivatedCyan
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("player_card_${player.id}"),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
            else MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
        ),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = CircleShape,
                        color = if (player.online) StatusActiveGreen else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                        modifier = Modifier.size(10.dp)
                    ) {}
                    Column {
                        Text(
                            text = player.playerName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${player.playerCode}  •  @${player.username}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                StatusPill(text = player.accountStatusEnum.label.uppercase(), color = statusColor)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (player.online) "Online • ${player.city ?: "India"}" else "Offline • ${player.city ?: "India"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (player.online) StatusActiveGreen else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Joined ${formatTimestamp(player.registeredAt)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Coins: ${formatNumber(player.coinBalance)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = StatusWarningAmber
                )
                Text(
                    text = "Vehicles: ${player.ownedVehiclesCount}",
                    style = MaterialTheme.typography.labelMedium,
                    color = CyanTelemetry
                )
                if (!player.mobileNumber.isNullOrBlank()) {
                    Text(
                        text = player.mobileNumber,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlayerDetailPane(
    admin: AdminUser,
    player: GamePlayer,
    moderationHistory: List<ModerationEntry>,
    activityLogs: List<PlayerActivity>,
    playerTransactions: List<CoinTransaction>,
    playerReports: List<PlayerReport>,
    showBackButton: Boolean,
    onBack: () -> Unit,
    onSuspendPlayer: (GamePlayer, String) -> Unit,
    onReactivatePlayer: (GamePlayer, String) -> Unit,
    onToggleCheatFlag: (GamePlayer, Boolean, String) -> Unit,
    onAdjustCoins: (GamePlayer, Long, String) -> Unit,
) {
    var tabIndex by rememberSaveable { mutableIntStateOf(0) }
    var showSuspendDialog by remember { mutableStateOf(false) }
    var showReactivateDialog by remember { mutableStateOf(false) }
    var showCoinsDialog by remember { mutableStateOf(false) }

    val canModerate = admin.hasPermission(AdminPermission.MODERATION) || admin.hasPermission(AdminPermission.PLAYERS)
    val canEconomy = admin.hasPermission(AdminPermission.ECONOMY)
    val isSuspended = player.accountStatusEnum == AccountStatus.SUSPENDED

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (showBackButton) {
                    IconButton(onClick = onBack, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to players")
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = player.playerName,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${player.playerCode} • @${player.username} • ${player.city ?: "India"}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                StatusPill(
                    text = player.accountStatusEnum.label.uppercase(),
                    color = when (player.accountStatusEnum) {
                        AccountStatus.ACTIVE -> StatusActiveGreen
                        AccountStatus.SUSPENDED -> StatusSuspendedRed
                        AccountStatus.REACTIVATED -> StatusReactivatedCyan
                    }
                )
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Coin Balance", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(formatNumber(player.coinBalance), style = MaterialTheme.typography.titleLarge, color = StatusWarningAmber, fontWeight = FontWeight.Bold)
                        }
                        Column {
                            Text("Vehicles Owned", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${player.ownedVehiclesCount}", style = MaterialTheme.typography.titleLarge, color = CyanTelemetry, fontWeight = FontWeight.Bold)
                        }
                        Column {
                            Text("Cheat Risk", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                "${player.riskScore}/100",
                                style = MaterialTheme.typography.titleLarge,
                                color = if (player.flaggedForCheat || player.riskScore >= 60) StatusSuspendedRed else EmeraldAccent,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.PhoneAndroid, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = "Mobile: ${player.mobileNumber ?: "Not provided"} • Login: ${if (player.canLogin) "Allowed" else "Blocked"} • Multiplayer: ${if (player.multiplayerAllowed) "Allowed" else "Blocked"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (isSuspended && !player.suspensionReason.isNullOrBlank()) {
                        Surface(
                            color = StatusSuspendedRed.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, StatusSuspendedRed.copy(alpha = 0.4f))
                        ) {
                            Text(
                                text = "Suspension Reason: ${player.suspensionReason}",
                                style = MaterialTheme.typography.bodySmall,
                                color = StatusSuspendedRed,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (canModerate && !isSuspended) {
                            Button(
                                onClick = { showSuspendDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = StatusSuspendedRed),
                                modifier = Modifier.minimumInteractiveComponentSize().testTag("suspend_player_button")
                            ) {
                                Icon(Icons.Rounded.Block, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Suspend Account")
                            }
                        }
                        if (canModerate && isSuspended) {
                            Button(
                                onClick = { showReactivateDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldAccent),
                                modifier = Modifier.minimumInteractiveComponentSize().testTag("reactivate_player_button")
                            ) {
                                Icon(Icons.Rounded.CheckCircle, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Reactivate Account")
                            }
                        }
                        if (canEconomy) {
                            OutlinedButton(
                                onClick = { showCoinsDialog = true },
                                modifier = Modifier.minimumInteractiveComponentSize().testTag("adjust_player_coins_button")
                            ) {
                                Icon(Icons.Rounded.AccountBalanceWallet, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Adjust Coins")
                            }
                        }
                        if (canModerate) {
                            OutlinedButton(
                                onClick = {
                                    onToggleCheatFlag(
                                        player,
                                        !player.flaggedForCheat,
                                        if (!player.flaggedForCheat) "Flagged by admin telemetry audit" else "Cheat flag cleared"
                                    )
                                },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Rounded.Flag, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (player.flaggedForCheat) "Clear Cheat Flag" else "Flag Cheat")
                            }
                        }
                    }
                }
            }
        }

        item {
            val tabs = listOf("Garage & Items", "Moderation (${moderationHistory.size})", "Activity (${activityLogs.size})", "Transactions (${playerTransactions.size})", "Reports (${playerReports.size})")
            ScrollableTabRow(selectedTabIndex = tabIndex, edgePadding = 0.dp) {
                tabs.forEachIndexed { idx, title ->
                    Tab(
                        selected = tabIndex == idx,
                        onClick = { tabIndex = idx },
                        text = { Text(title, maxLines = 1) }
                    )
                }
            }
        }

        when (tabIndex) {
            0 -> {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Rounded.DirectionsCar, null, tint = SaffronPrimary, modifier = Modifier.size(18.dp))
                                Text("Purchased Bikes & Cars (${player.ownedVehicles.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            }
                            if (player.ownedVehicles.isEmpty()) {
                                Text("No vehicles purchased yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    player.ownedVehicles.forEach { veh -> StatusPill(text = veh, color = CyanTelemetry) }
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text("Equipped Items & Skins (${player.ownedItems.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            if (player.ownedItems.isEmpty()) {
                                Text("No custom items owned.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    player.ownedItems.forEach { item -> StatusPill(text = item, color = SaffronPrimary) }
                                }
                            }
                        }
                    }
                }
            }
            1 -> {
                if (moderationHistory.isEmpty()) {
                    item {
                        EmptyStateCard(Icons.Rounded.History, "Clean Standing", "No suspensions or moderation actions recorded for this player.")
                    }
                } else {
                    items(moderationHistory, key = { it.id }) { entry ->
                        SimpleHistoryCard(
                            badge = entry.action,
                            badgeColor = if (entry.action == "SUSPENDED" || entry.action == "FLAGGED") StatusSuspendedRed else EmeraldAccent,
                            title = entry.reason,
                            meta = "By ${entry.performedByEmail} • ${formatTimestamp(entry.createdAt)}"
                        )
                    }
                }
            }
            2 -> {
                if (activityLogs.isEmpty()) {
                    item {
                        EmptyStateCard(Icons.Rounded.History, "No Recent Telemetry", "Login and gameplay events will appear here as players connect.")
                    }
                } else {
                    items(activityLogs, key = { it.id }) { act ->
                        SimpleHistoryCard(
                            badge = act.eventType,
                            badgeColor = CyanTelemetry,
                            title = act.summary,
                            meta = "${act.city ?: "India"} • ${act.deviceInfo ?: "Android"} • ${formatTimestamp(act.createdAt)}"
                        )
                    }
                }
            }
            3 -> {
                if (playerTransactions.isEmpty()) {
                    item {
                        EmptyStateCard(Icons.Rounded.AccountBalanceWallet, "No Coin Transactions", "No gateway purchases or admin coin adjustments recorded.")
                    }
                } else {
                    items(playerTransactions, key = { it.id }) { tx ->
                        SimpleHistoryCard(
                            badge = tx.paymentStatusEnum.label.uppercase(),
                            badgeColor = if (tx.coinsCredited) EmeraldAccent else StatusWarningAmber,
                            title = "${if (tx.coinsDelta > 0) "+${tx.coinsDelta}" else tx.coinsDelta} Coins • ${tx.gatewayName} (${tx.gatewayRef})",
                            meta = "₹${tx.amountInr} • ${tx.note ?: tx.typeEnum.label} • ${formatTimestamp(tx.createdAt)}"
                        )
                    }
                }
            }
            else -> {
                if (playerReports.isEmpty()) {
                    item {
                        EmptyStateCard(Icons.Rounded.ReportProblem, "No Reports Filed", "No player abuse or cheating reports target this account.")
                    }
                } else {
                    items(playerReports, key = { it.id }) { rep ->
                        SimpleHistoryCard(
                            badge = rep.categoryEnum.label,
                            badgeColor = StatusSuspendedRed,
                            title = rep.description,
                            meta = "Status: ${rep.statusEnum.label} • ${formatTimestamp(rep.createdAt)}"
                        )
                    }
                }
            }
        }
    }

    if (showSuspendDialog) {
        ReasonInputDialog(
            title = "Suspend ${player.playerCode}",
            subtitle = "Suspended players are immediately blocked from login and multiplayer. A suspension reason is mandatory.",
            confirmLabel = "Suspend Player",
            confirmColor = StatusSuspendedRed,
            initialText = "",
            requireReason = true,
            onDismiss = { showSuspendDialog = false },
            onConfirm = { reason ->
                onSuspendPlayer(player, reason)
                showSuspendDialog = false
            }
        )
    }

    if (showReactivateDialog) {
        ReasonInputDialog(
            title = "Reactivate ${player.playerCode}",
            subtitle = "Restores login and multiplayer access and records reactivation in moderation history.",
            confirmLabel = "Reactivate",
            confirmColor = EmeraldAccent,
            initialText = "Appeal reviewed and verified by admin.",
            requireReason = true,
            onDismiss = { showReactivateDialog = false },
            onConfirm = { reason ->
                onReactivatePlayer(player, reason)
                showReactivateDialog = false
            }
        )
    }

    if (showCoinsDialog) {
        AdjustCoinsDialog(
            player = player,
            onDismiss = { showCoinsDialog = false },
            onConfirm = { delta, reason ->
                onAdjustCoins(player, delta, reason)
                showCoinsDialog = false
            }
        )
    }
}

@Composable
private fun SimpleHistoryCard(badge: String, badgeColor: Color, title: String, meta: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            StatusPill(text = badge, color = badgeColor)
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(meta, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun ReasonInputDialog(
    title: String,
    subtitle: String,
    confirmLabel: String,
    confirmColor: Color,
    initialText: String,
    requireReason: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var reason by remember { mutableStateOf(initialText) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Reason (min 3 chars)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("reason_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(reason.trim()) },
                enabled = !requireReason || reason.trim().length >= 3,
                colors = ButtonDefaults.buttonColors(containerColor = confirmColor),
                modifier = Modifier.testTag("confirm_reason_button")
            ) { Text(confirmLabel) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun AdjustCoinsDialog(
    player: GamePlayer,
    onDismiss: () -> Unit,
    onConfirm: (Long, String) -> Unit,
) {
    var amountText by remember { mutableStateOf("") }
    var isDeduct by remember { mutableStateOf(false) }
    var reason by remember { mutableStateOf("") }
    val amount = amountText.toLongOrNull() ?: 0L

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Adjust Coins: ${player.playerName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Current Balance: ${formatNumber(player.coinBalance)} coins", style = MaterialTheme.typography.labelMedium, color = StatusWarningAmber)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !isDeduct, onClick = { isDeduct = false }, label = { Text("+ Credit") })
                    FilterChip(selected = isDeduct, onClick = { isDeduct = true }, label = { Text("- Deduct") })
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter(Char::isDigit) },
                    label = { Text("Coin Amount") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Audit Reason") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(if (isDeduct) -amount else amount, reason) },
                enabled = amount > 0 && reason.trim().length >= 3
            ) { Text(if (isDeduct) "Deduct Coins" else "Credit Coins") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun CreatePlayerDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String, String?, String?, Long) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var mobile by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("Mumbai") }
    var coins by remember { mutableStateOf("1000") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Register New Player") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Player Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = username, onValueChange = { username = it }, label = { Text("Username") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = mobile, onValueChange = { mobile = it }, label = { Text("Mobile Number (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("Home City") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = coins,
                    onValueChange = { coins = it.filter(Char::isDigit) },
                    label = { Text("Starting Coins") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name, username, mobile, city, coins.toLongOrNull() ?: 0L) },
                enabled = name.trim().isNotEmpty() && username.trim().length >= 2
            ) { Text("Register") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
