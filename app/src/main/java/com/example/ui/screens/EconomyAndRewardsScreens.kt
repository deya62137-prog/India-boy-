package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Verified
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.AdminPermission
import com.example.data.model.AdminUser
import com.example.data.model.CoinPackage
import com.example.data.model.CoinTransaction
import com.example.data.model.GamePlayer
import com.example.data.model.PaymentStatus
import com.example.data.model.RewardHistory
import com.example.data.model.RewardRule
import com.example.data.model.RewardType
import com.example.data.model.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.UiStateContainer
import com.example.ui.components.formatNumber
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.CyanTelemetry
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.SaffronPrimary
import com.example.ui.theme.StatusSuspendedRed
import com.example.ui.theme.StatusWarningAmber

@Composable
fun EconomyScreen(
    admin: AdminUser,
    playersState: UiState<List<GamePlayer>>,
    packagesState: UiState<List<CoinPackage>>,
    transactionsState: UiState<List<CoinTransaction>>,
    onSavePackage: (CoinPackage) -> Unit,
    onDeletePackage: (CoinPackage) -> Unit,
    onRecordPendingPurchase: (GamePlayer, CoinPackage, String, String) -> Unit,
    onVerifyPayment: (CoinTransaction, String, String) -> Unit,
    onRejectPayment: (CoinTransaction, String) -> Unit,
    onAdjustPlayerCoins: (GamePlayer, Long, String) -> Unit,
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var editingPkg by remember { mutableStateOf<CoinPackage?>(null) }
    var verifyingTx by remember { mutableStateOf<CoinTransaction?>(null) }
    var rejectingTx by remember { mutableStateOf<CoinTransaction?>(null) }
    var showLogPurchaseDialog by remember { mutableStateOf(false) }
    var adjustingPlayer by remember { mutableStateOf<GamePlayer?>(null) }

    val canEdit = admin.hasPermission(AdminPermission.ECONOMY)
    val players = (playersState as? UiState.Success)?.data ?: emptyList()
    val packages = (packagesState as? UiState.Success)?.data ?: emptyList()
    val transactions = (transactionsState as? UiState.Success)?.data ?: emptyList()

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Payments (${transactions.size})") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Packages (${packages.size})") })
            Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Wallets") })
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (selectedTab) {
                0 -> {
                    item {
                        SectionHeader(
                            title = "Payment Verification & Ledger",
                            subtitle = "Coins are never credited before gateway payment confirmation",
                            actionLabel = if (canEdit && players.isNotEmpty() && packages.isNotEmpty()) "Log Order" else null,
                            actionIcon = Icons.Rounded.Add,
                            actionTestTag = "log_gateway_order_button",
                            onAction = { showLogPurchaseDialog = true }
                        )
                    }
                    item {
                        UiStateContainer(uiState = transactionsState) {
                            if (transactions.isEmpty()) {
                                EmptyStateCard(Icons.Rounded.ReceiptLong, "No Transactions", "Payment orders and admin coin adjustments appear here.")
                            }
                        }
                    }
                    items(transactions, key = { it.id }) { tx ->
                        val statusColor = when (tx.paymentStatusEnum) {
                            PaymentStatus.VERIFIED -> EmeraldAccent
                            PaymentStatus.PENDING_VERIFICATION -> StatusWarningAmber
                            PaymentStatus.FAILED, PaymentStatus.REJECTED -> StatusSuspendedRed
                        }
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, statusColor.copy(alpha = 0.4f))
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(tx.playerName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Text("${tx.gatewayName} • Ref: ${tx.gatewayRef}", style = MaterialTheme.typography.labelMedium, color = CyanTelemetry)
                                    }
                                    StatusPill(text = tx.paymentStatusEnum.label.uppercase(), color = statusColor)
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${if (tx.coinsDelta > 0) "+${formatNumber(tx.coinsDelta)}" else formatNumber(tx.coinsDelta)} coins",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = StatusWarningAmber,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (tx.amountInr > 0) "₹${tx.amountInr}" else tx.typeEnum.label,
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                }
                                if (!tx.note.isNullOrBlank()) {
                                    Text(tx.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(
                                    text = "Coins Credited: ${if (tx.coinsCredited) "YES" else "NO (Locked until verified)"} • ${formatTimestamp(tx.createdAt)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (canEdit && tx.paymentStatusEnum == PaymentStatus.PENDING_VERIFICATION && !tx.coinsCredited) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = { verifyingTx = tx },
                                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldAccent),
                                            modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("verify_payment_button")
                                        ) {
                                            Icon(Icons.Rounded.Verified, null, Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Verify & Credit")
                                        }
                                        OutlinedButton(
                                            onClick = { rejectingTx = tx },
                                            modifier = Modifier.weight(1f).minimumInteractiveComponentSize()
                                        ) {
                                            Icon(Icons.Rounded.Close, null, Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Reject")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                1 -> {
                    item {
                        SectionHeader(
                            title = "Coin Packages & Pricing",
                            subtitle = "Configure store bundles and INR pricing",
                            actionLabel = if (canEdit) "Add Package" else null,
                            actionIcon = Icons.Rounded.Add,
                            actionTestTag = "add_coin_package_button",
                            onAction = { editingPkg = CoinPackage() }
                        )
                    }
                    items(packages, key = { it.id }) { pkg ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp).fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(pkg.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        if (!pkg.tag.isNullOrBlank()) StatusPill(pkg.tag, SaffronPrimary)
                                    }
                                    Text("${formatNumber(pkg.coins)} + ${formatNumber(pkg.bonusCoins)} bonus coins  •  ₹${pkg.priceInr}", style = MaterialTheme.typography.bodyMedium, color = StatusWarningAmber)
                                    StatusPill(if (pkg.enabled) "ACTIVE" else "DISABLED", if (pkg.enabled) EmeraldAccent else StatusSuspendedRed)
                                }
                                if (canEdit) {
                                    Row {
                                        IconButton(onClick = { editingPkg = pkg }, modifier = Modifier.minimumInteractiveComponentSize()) {
                                            Icon(Icons.Rounded.Edit, contentDescription = "Edit package")
                                        }
                                        IconButton(onClick = { onDeletePackage(pkg) }, modifier = Modifier.minimumInteractiveComponentSize()) {
                                            Icon(Icons.Rounded.Delete, contentDescription = "Delete package", tint = StatusSuspendedRed)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                else -> {
                    item {
                        SectionHeader(
                            title = "Player Coin Wallets",
                            subtitle = "Audit balances and execute authorized coin credits or deductions"
                        )
                    }
                    items(players, key = { it.id }) { player ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp).fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(player.playerName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("${player.playerCode} • @${player.username}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("${formatNumber(player.coinBalance)} Coins", style = MaterialTheme.typography.titleMedium, color = StatusWarningAmber, fontWeight = FontWeight.Bold)
                                }
                                if (canEdit) {
                                    OutlinedButton(
                                        onClick = { adjustingPlayer = player },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.Rounded.AccountBalanceWallet, null, Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Adjust")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editingPkg?.let { pkg ->
        CoinPackageDialog(
            initial = pkg,
            onDismiss = { editingPkg = null },
            onSave = {
                onSavePackage(it)
                editingPkg = null
            }
        )
    }

    verifyingTx?.let { tx ->
        VerifyPaymentDialog(
            tx = tx,
            onDismiss = { verifyingTx = null },
            onConfirm = { ref, note ->
                onVerifyPayment(tx, ref, note)
                verifyingTx = null
            }
        )
    }

    rejectingTx?.let { tx ->
        ReasonInputDialog(
            title = "Reject Payment ${tx.gatewayRef}",
            subtitle = "No coins will be credited to ${tx.playerName}.",
            confirmLabel = "Mark Rejected",
            confirmColor = StatusSuspendedRed,
            initialText = "Gateway signature mismatch",
            requireReason = true,
            onDismiss = { rejectingTx = null },
            onConfirm = { reason ->
                onRejectPayment(tx, reason)
                rejectingTx = null
            }
        )
    }

    if (showLogPurchaseDialog && players.isNotEmpty() && packages.isNotEmpty()) {
        LogGatewayOrderDialog(
            players = players,
            packages = packages,
            onDismiss = { showLogPurchaseDialog = false },
            onConfirm = { p, pkg, gw, ref ->
                onRecordPendingPurchase(p, pkg, gw, ref)
                showLogPurchaseDialog = false
            }
        )
    }

    adjustingPlayer?.let { player ->
        var amountText by remember { mutableStateOf("") }
        var deduct by remember { mutableStateOf(false) }
        var reason by remember { mutableStateOf("") }
        val amt = amountText.toLongOrNull() ?: 0L
        AlertDialog(
            onDismissRequest = { adjustingPlayer = null },
            title = { Text("Adjust Wallet: ${player.playerName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Current: ${formatNumber(player.coinBalance)} coins")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = !deduct, onClick = { deduct = false }, label = { Text("+ Credit") })
                        FilterChip(selected = deduct, onClick = { deduct = true }, label = { Text("- Deduct") })
                    }
                    OutlinedTextField(value = amountText, onValueChange = { amountText = it.filter(Char::isDigit) }, label = { Text("Coins") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                    OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Authorization Reason") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAdjustPlayerCoins(player, if (deduct) -amt else amt, reason)
                        adjustingPlayer = null
                    },
                    enabled = amt > 0 && reason.trim().length >= 3
                ) { Text("Apply") }
            },
            dismissButton = { TextButton(onClick = { adjustingPlayer = null }) { Text("Cancel") } }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RewardsScreen(
    admin: AdminUser,
    rewardsState: UiState<List<RewardRule>>,
    rewardHistoryState: UiState<List<RewardHistory>>,
    onSaveReward: (RewardRule) -> Unit,
    onToggleReward: (RewardRule, Boolean) -> Unit,
) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var editingRule by remember { mutableStateOf<RewardRule?>(null) }
    val canEdit = admin.hasPermission(AdminPermission.REWARDS)
    val rewards = (rewardsState as? UiState.Success)?.data ?: emptyList()
    val history = (rewardHistoryState as? UiState.Success)?.data ?: emptyList()

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Reward Rules (${rewards.size})") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Claim History (${history.size})") })
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (tab == 0) {
                item {
                    SectionHeader(
                        title = "Daily & Gameplay Rewards",
                        subtitle = "Configure coin payouts, streak milestones, and cooldowns",
                        actionLabel = if (canEdit) "Add Reward" else null,
                        actionIcon = Icons.Rounded.Add,
                        actionTestTag = "add_reward_button",
                        onAction = { editingRule = RewardRule() }
                    )
                }
                items(rewards, key = { it.id }) { rule ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp).fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(rule.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    StatusPill(rule.rewardTypeEnum.label.uppercase(), CyanTelemetry)
                                    StatusPill("${formatNumber(rule.coinAmount)} COINS", StatusWarningAmber)
                                    StatusPill("${rule.cooldownHours}H COOLDOWN", SaffronPrimary)
                                }
                                if (!rule.bonusItem.isNullOrBlank()) {
                                    Text("Bonus Item: ${rule.bonusItem}", style = MaterialTheme.typography.bodySmall, color = EmeraldAccent)
                                }
                            }
                            if (canEdit) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Switch(checked = rule.enabled, onCheckedChange = { onToggleReward(rule, it) })
                                    IconButton(onClick = { editingRule = rule }, modifier = Modifier.minimumInteractiveComponentSize()) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "Edit reward")
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                item {
                    SectionHeader(title = "Player Reward Claims", subtitle = "Verified payouts from daily streaks & missions")
                }
                if (history.isEmpty()) {
                    item { EmptyStateCard(Icons.Rounded.CardGiftcard, "No Claims Yet", "Reward payouts claimed by players appear here.") }
                }
                items(history, key = { it.id }) { item ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp).fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.playerName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(item.rewardTitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(formatTimestamp(item.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            StatusPill("+${formatNumber(item.coinsAwarded)} COINS", EmeraldAccent)
                        }
                    }
                }
            }
        }
    }

    editingRule?.let { rule ->
        RewardRuleDialog(
            initial = rule,
            onDismiss = { editingRule = null },
            onSave = {
                onSaveReward(it)
                editingRule = null
            }
        )
    }
}

@Composable
private fun CoinPackageDialog(
    initial: CoinPackage,
    onDismiss: () -> Unit,
    onSave: (CoinPackage) -> Unit,
) {
    var title by remember { mutableStateOf(initial.title) }
    var coins by remember { mutableStateOf(initial.coins.toString()) }
    var bonus by remember { mutableStateOf(initial.bonusCoins.toString()) }
    var priceInr by remember { mutableStateOf(initial.priceInr.toString()) }
    var tag by remember { mutableStateOf(initial.tag ?: "") }
    var enabled by remember { mutableStateOf(initial.enabled) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id.isBlank()) "Create Coin Package" else "Edit Coin Package") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Package Name") }, singleLine = true)
                OutlinedTextField(value = coins, onValueChange = { coins = it.filter(Char::isDigit) }, label = { Text("Base Coins") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                OutlinedTextField(value = bonus, onValueChange = { bonus = it.filter(Char::isDigit) }, label = { Text("Bonus Coins") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                OutlinedTextField(value = priceInr, onValueChange = { priceInr = it.filter(Char::isDigit) }, label = { Text("Price (INR ₹)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                OutlinedTextField(value = tag, onValueChange = { tag = it }, label = { Text("Promo Tag (Optional)") }, singleLine = true)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Enabled in Store")
                    Switch(checked = enabled, onCheckedChange = { enabled = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        initial.copy(
                            title = title,
                            coins = coins.toLongOrNull() ?: 500L,
                            bonusCoins = bonus.toLongOrNull() ?: 0L,
                            priceInr = priceInr.toLongOrNull() ?: 99L,
                            tag = tag.ifBlank { null },
                            enabled = enabled
                        )
                    )
                },
                enabled = title.trim().length >= 2 && (coins.toLongOrNull() ?: 0L) > 0 && (priceInr.toLongOrNull() ?: 0L) > 0
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun VerifyPaymentDialog(
    tx: CoinTransaction,
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit,
) {
    var ref by remember { mutableStateOf(tx.gatewayRef) }
    var note by remember { mutableStateOf("Gateway webhook checksum verified") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Verify Payment & Credit Coins") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Player: ${tx.playerName}\nAmount: ₹${tx.amountInr} for +${formatNumber(tx.coinsDelta)} coins", style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(value = ref, onValueChange = { ref = it }, label = { Text("Confirmed Gateway Ref ID") }, singleLine = true)
                OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Verification Note") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(ref, note) },
                enabled = ref.trim().length >= 3,
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldAccent)
            ) { Text("Verify & Credit") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LogGatewayOrderDialog(
    players: List<GamePlayer>,
    packages: List<CoinPackage>,
    onDismiss: () -> Unit,
    onConfirm: (GamePlayer, CoinPackage, String, String) -> Unit,
) {
    var selectedPlayer by remember { mutableStateOf(players.first()) }
    var selectedPkg by remember { mutableStateOf(packages.first()) }
    var gatewayName by remember { mutableStateOf("Razorpay UPI") }
    var gatewayRef by remember { mutableStateOf("RZP_${System.currentTimeMillis().toString().takeLast(6)}") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Log Gateway Purchase Order") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Select Player", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    players.take(4).forEach { p ->
                        FilterChip(selected = selectedPlayer.id == p.id, onClick = { selectedPlayer = p }, label = { Text(p.playerName) })
                    }
                }
                Text("Select Coin Package", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    packages.take(4).forEach { pkg ->
                        FilterChip(selected = selectedPkg.id == pkg.id, onClick = { selectedPkg = pkg }, label = { Text("${pkg.coins} ₹${pkg.priceInr}") })
                    }
                }
                OutlinedTextField(value = gatewayName, onValueChange = { gatewayName = it }, label = { Text("Payment Gateway") }, singleLine = true)
                OutlinedTextField(value = gatewayRef, onValueChange = { gatewayRef = it }, label = { Text("Gateway Reference ID") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedPlayer, selectedPkg, gatewayName, gatewayRef) },
                enabled = gatewayRef.trim().length >= 3
            ) { Text("Create Pending Order") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RewardRuleDialog(
    initial: RewardRule,
    onDismiss: () -> Unit,
    onSave: (RewardRule) -> Unit,
) {
    var title by remember { mutableStateOf(initial.title) }
    var type by remember { mutableStateOf(initial.rewardTypeEnum) }
    var dayIdx by remember { mutableStateOf(initial.dayIndex.toString()) }
    var coins by remember { mutableStateOf(initial.coinAmount.toString()) }
    var cooldown by remember { mutableStateOf(initial.cooldownHours.toString()) }
    var bonusItem by remember { mutableStateOf(initial.bonusItem ?: "") }
    var enabled by remember { mutableStateOf(initial.enabled) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id.isBlank()) "Create Reward Rule" else "Edit Reward Rule") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Reward Title") }, singleLine = true)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    RewardType.entries.forEach { t ->
                        FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.label) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = coins, onValueChange = { coins = it.filter(Char::isDigit) }, label = { Text("Coins") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = cooldown, onValueChange = { cooldown = it.filter(Char::isDigit) }, label = { Text("Cooldown (h)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = dayIdx, onValueChange = { dayIdx = it.filter(Char::isDigit) }, label = { Text("Streak Day (0 if non-daily)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                OutlinedTextField(value = bonusItem, onValueChange = { bonusItem = it }, label = { Text("Bonus Item (Optional)") }, singleLine = true)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Reward Feature Enabled")
                    Switch(checked = enabled, onCheckedChange = { enabled = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        initial.copy(
                            title = title,
                            rewardType = type.name,
                            dayIndex = (dayIdx.toLongOrNull() ?: 0L).coerceIn(0L, 30L),
                            coinAmount = coins.toLongOrNull() ?: 0L,
                            cooldownHours = (cooldown.toLongOrNull() ?: 24L).coerceIn(0L, 720L),
                            bonusItem = bonusItem.ifBlank { null },
                            enabled = enabled
                        )
                    )
                },
                enabled = title.trim().length >= 2
            ) { Text("Save Rule") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
