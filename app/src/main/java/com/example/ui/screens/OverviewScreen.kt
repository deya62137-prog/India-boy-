package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AdminPermission
import com.example.data.model.AdminSection
import com.example.data.model.AdminUser
import com.example.data.model.AuditLog
import com.example.data.model.DashboardMetrics
import com.example.data.model.SystemConfig
import com.example.data.model.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.StatusPill
import com.example.ui.components.UiStateContainer
import com.example.ui.components.formatNumber
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.CyanTelemetry
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.SaffronPrimary
import com.example.ui.theme.StatusActiveGreen
import com.example.ui.theme.StatusIndigoBadge
import com.example.ui.theme.StatusSuspendedRed
import com.example.ui.theme.StatusWarningAmber

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OverviewScreen(
    admin: AdminUser,
    metrics: DashboardMetrics,
    systemConfigState: UiState<SystemConfig?>,
    auditLogsState: UiState<List<AuditLog>>,
    onNavigateSection: (AdminSection) -> Unit,
) {
    val config = (systemConfigState as? UiState.Success)?.data

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(176.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_admin_hero_banner),
                        contentDescription = "India Open World 3D Telemetry Header",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        Color(0xEE090D16),
                                        Color(0xAA0F172A),
                                        Color(0x440F172A)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPill(
                                text = if (config?.maintenanceMode == true) "MAINTENANCE MODE" else "SERVERS LIVE • INDIA",
                                color = if (config?.maintenanceMode == true) StatusSuspendedRed else EmeraldAccent
                            )
                            StatusPill(
                                text = admin.roleEnum.label.uppercase(),
                                color = SaffronPrimary
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "India Open World 3D Command",
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "OTA ${config?.latestContentVersion ?: "v2.4.0"}  •  Min Engine ${config?.minEngineVersion ?: "2.1.0"}  •  Anti-Cheat ${if (config?.antiCheatEnabled != false) "ACTIVE" else "PAUSED"}",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFFCBD5E1)
                            )
                        }
                    }
                }
            }
        }

        item {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val columns = when {
                    maxWidth >= 900.dp -> 4
                    maxWidth >= 600.dp -> 3
                    else -> 2
                }
                val kpiItems = listOf(
                    KpiSpec("Total Registered Players", formatNumber(metrics.totalRegisteredPlayers.toLong()), "All accounts", Icons.Rounded.Group, CyanTelemetry) {
                        onNavigateSection(AdminSection.PLAYERS)
                    },
                    KpiSpec("Total Online Players", formatNumber(metrics.totalOnlinePlayers.toLong()), "Live in India 3D", Icons.Rounded.Public, StatusActiveGreen) {
                        onNavigateSection(AdminSection.MULTIPLAYER)
                    },
                    KpiSpec("Total Suspended Players", formatNumber(metrics.totalSuspendedPlayers.toLong()), "Blocked from login", Icons.Rounded.Block, StatusSuspendedRed) {
                        onNavigateSection(AdminSection.PLAYERS)
                    },
                    KpiSpec("Total Active Players", formatNumber(metrics.totalActivePlayers.toLong()), "Verified standing", Icons.Rounded.CheckCircle, EmeraldAccent) {
                        onNavigateSection(AdminSection.PLAYERS)
                    },
                    KpiSpec("Total Vehicles", formatNumber(metrics.totalVehicles.toLong()), "Bikes, Cars & SUVs", Icons.Rounded.DirectionsCar, SaffronPrimary) {
                        onNavigateSection(AdminSection.VEHICLES)
                    },
                    KpiSpec("Total Coins Sold", formatNumber(metrics.totalCoinsSold), "Verified gateway credits", Icons.Rounded.MonetizationOn, StatusWarningAmber) {
                        onNavigateSection(AdminSection.ECONOMY)
                    },
                    KpiSpec("Total Transactions", formatNumber(metrics.totalTransactions.toLong()), "${metrics.pendingVerifications} pending verification", Icons.Rounded.ReceiptLong, StatusIndigoBadge) {
                        onNavigateSection(AdminSection.ECONOMY)
                    },
                    KpiSpec("Open Abuse Reports", formatNumber(metrics.openReports.toLong()), "Requires moderation", Icons.Rounded.ReportProblem, if (metrics.openReports > 0) StatusSuspendedRed else EmeraldAccent) {
                        onNavigateSection(AdminSection.MULTIPLAYER)
                    },
                )
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    kpiItems.chunked(columns).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowItems.forEach { item ->
                                KpiMetricCard(
                                    title = item.title,
                                    value = item.value,
                                    subtitle = item.subtitle,
                                    icon = item.icon,
                                    accentColor = item.accent,
                                    modifier = Modifier.weight(1f),
                                    onClick = item.onClick
                                )
                            }
                            repeat(columns - rowItems.size) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Quick Operations",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (admin.hasPermission(AdminPermission.ECONOMY)) {
                        AssistChip(
                            onClick = { onNavigateSection(AdminSection.ECONOMY) },
                            label = { Text("Verify Payments (${metrics.pendingVerifications})") },
                            leadingIcon = { Icon(Icons.Rounded.AccountBalanceWallet, null, Modifier.size(18.dp)) }
                        )
                    }
                    if (admin.hasPermission(AdminPermission.VEHICLES)) {
                        AssistChip(
                            onClick = { onNavigateSection(AdminSection.VEHICLES) },
                            label = { Text("Manage 3D Vehicles") },
                            leadingIcon = { Icon(Icons.Rounded.DirectionsCar, null, Modifier.size(18.dp)) }
                        )
                    }
                    if (admin.hasPermission(AdminPermission.UPDATES)) {
                        AssistChip(
                            onClick = { onNavigateSection(AdminSection.UPDATES) },
                            label = { Text("OTA & Maintenance") },
                            leadingIcon = { Icon(Icons.Rounded.SystemUpdate, null, Modifier.size(18.dp)) }
                        )
                    }
                    if (admin.hasPermission(AdminPermission.STAFF)) {
                        AssistChip(
                            onClick = { onNavigateSection(AdminSection.STAFF) },
                            label = { Text("Staff & Roles") },
                            leadingIcon = { Icon(Icons.Rounded.VerifiedUser, null, Modifier.size(18.dp)) }
                        )
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        text = "Recent Admin Activities",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
                StatusPill(text = "LIVE AUDIT", color = CyanTelemetry)
            }
        }

        item {
            UiStateContainer(uiState = auditLogsState) { logs ->
                if (logs.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Rounded.History,
                        title = "No Admin Activities Yet",
                        hint = "Every moderation, vehicle, economy, and config change is recorded here."
                    )
                }
            }
        }

        val recentLogs = (auditLogsState as? UiState.Success)?.data?.take(12) ?: emptyList()
        items(recentLogs, key = { it.id }) { log ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Surface(
                        color = SaffronPrimary.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text(
                            text = log.action.take(18),
                            style = MaterialTheme.typography.labelSmall,
                            color = SaffronPrimary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = log.details,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${log.actorEmail} (${log.actorRole}) • ${formatTimestamp(log.createdAt)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

private data class KpiSpec(
    val title: String,
    val value: String,
    val subtitle: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val accent: Color,
    val onClick: () -> Unit,
)
