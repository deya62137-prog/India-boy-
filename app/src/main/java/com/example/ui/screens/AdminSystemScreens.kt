package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.model.AdminInvite
import com.example.data.model.AdminPermission
import com.example.data.model.AdminRole
import com.example.data.model.AdminStatus
import com.example.data.model.AdminUser
import com.example.data.model.AuditLog
import com.example.data.model.BackupRecord
import com.example.data.model.GameUpdate
import com.example.data.model.SystemConfig
import com.example.data.model.UiState
import com.example.data.model.UpdateType
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.CyanTelemetry
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.SaffronPrimary
import com.example.ui.theme.StatusSuspendedRed
import com.example.ui.theme.StatusWarningAmber

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StaffManagementScreen(
    currentAdmin: AdminUser,
    adminsState: UiState<List<AdminUser>>,
    invitesState: UiState<List<AdminInvite>>,
    onInviteAdmin: (String, String, AdminRole, List<String>, String?) -> Unit,
    onUpdateAdmin: (AdminUser, AdminRole, List<String>, AdminStatus, String?) -> Unit,
    onRemoveAdmin: (AdminUser) -> Unit,
    onRevokeInvite: (AdminInvite) -> Unit,
) {
    var showInviteDialog by remember { mutableStateOf(false) }
    var editingAdmin by remember { mutableStateOf<AdminUser?>(null) }

    val isMaster = currentAdmin.roleEnum == AdminRole.MASTER_ADMIN
    val admins = (adminsState as? UiState.Success)?.data ?: emptyList()
    val invites = (invitesState as? UiState.Success)?.data ?: emptyList()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Admin & Staff RBAC",
                subtitle = "Master Admin, New Admin & Staff Admin roles secured via Google Auth",
                actionLabel = if (isMaster) "Add Admin" else null,
                actionIcon = Icons.Rounded.PersonAdd,
                actionTestTag = "invite_admin_button",
                onAction = { showInviteDialog = true }
            )
        }

        items(admins, key = { it.id }) { staff ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(staff.displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(staff.email, style = MaterialTheme.typography.bodySmall, color = CyanTelemetry)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StatusPill(staff.roleEnum.label.uppercase(), if (staff.roleEnum == AdminRole.MASTER_ADMIN) SaffronPrimary else CyanTelemetry)
                            StatusPill(staff.statusEnum.label.uppercase(), if (staff.statusEnum == AdminStatus.ACTIVE) EmeraldAccent else StatusSuspendedRed)
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        staff.permissions.forEach { perm -> StatusPill(perm, MaterialTheme.colorScheme.primary) }
                    }
                    Text(
                        text = "Action PIN: ${if (staff.actionPinHash.isNullOrBlank()) "Not set" else "Configured (SHA-256)"} • Last login: ${formatTimestamp(staff.lastLoginAt)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (isMaster && staff.uid != currentAdmin.uid) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { editingAdmin = staff }, modifier = Modifier.minimumInteractiveComponentSize()) {
                                Icon(Icons.Rounded.Edit, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Edit Permissions / PIN")
                            }
                            OutlinedButton(onClick = { onRemoveAdmin(staff) }, modifier = Modifier.minimumInteractiveComponentSize()) {
                                Icon(Icons.Rounded.Delete, null, Modifier.size(16.dp), tint = StatusSuspendedRed)
                                Spacer(Modifier.width(4.dp))
                                Text("Revoke", color = StatusSuspendedRed)
                            }
                        }
                    }
                }
            }
        }

        if (invites.isNotEmpty()) {
            item {
                Text("Pending Staff Invitations (${invites.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            items(invites, key = { it.email }) { inv ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                ) {
                    Row(modifier = Modifier.padding(14.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${inv.displayName} (${inv.email})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("${inv.role} • Status: ${inv.status}", style = MaterialTheme.typography.labelSmall, color = StatusWarningAmber)
                        }
                        if (isMaster) {
                            IconButton(onClick = { onRevokeInvite(inv) }, modifier = Modifier.minimumInteractiveComponentSize()) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Revoke invite", tint = StatusSuspendedRed)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showInviteDialog) {
        AdminRoleDialog(
            title = "Add New Admin / Staff",
            initialEmail = "",
            emailEditable = true,
            initialName = "",
            initialRole = AdminRole.STAFF_ADMIN,
            initialPermissions = AdminPermission.defaultForRole(AdminRole.STAFF_ADMIN),
            initialStatus = AdminStatus.ACTIVE,
            showStatus = false,
            onDismiss = { showInviteDialog = false },
            onConfirm = { email, name, role, perms, _, pin ->
                onInviteAdmin(email, name, role, perms, pin)
                showInviteDialog = false
            }
        )
    }

    editingAdmin?.let { target ->
        AdminRoleDialog(
            title = "Manage ${target.displayName}",
            initialEmail = target.email,
            emailEditable = false,
            initialName = target.displayName,
            initialRole = target.roleEnum,
            initialPermissions = target.permissions,
            initialStatus = target.statusEnum,
            showStatus = true,
            onDismiss = { editingAdmin = null },
            onConfirm = { _, _, role, perms, status, pin ->
                onUpdateAdmin(target, role, perms, status, pin)
                editingAdmin = null
            }
        )
    }
}

@Composable
fun UpdatesAndConfigScreen(
    admin: AdminUser,
    configState: UiState<SystemConfig?>,
    updatesState: UiState<List<GameUpdate>>,
    onSaveConfig: (SystemConfig) -> Unit,
    onPublishUpdate: (GameUpdate) -> Unit,
) {
    val canEdit = admin.hasPermission(AdminPermission.UPDATES) || admin.hasPermission(AdminPermission.SECURITY)
    val remoteConfig = (configState as? UiState.Success)?.data ?: SystemConfig()
    val updates = (updatesState as? UiState.Success)?.data ?: emptyList()

    var otaVer by remember(remoteConfig) { mutableStateOf(remoteConfig.latestContentVersion) }
    var minEngine by remember(remoteConfig) { mutableStateOf(remoteConfig.minEngineVersion) }
    var maintenance by remember(remoteConfig) { mutableStateOf(remoteConfig.maintenanceMode) }
    var maintMsg by remember(remoteConfig) { mutableStateOf(remoteConfig.maintenanceMessage) }
    var announcement by remember(remoteConfig) { mutableStateOf(remoteConfig.globalAnnouncement) }
    var antiCheat by remember(remoteConfig) { mutableStateOf(remoteConfig.antiCheatEnabled) }
    var maxSpeed by remember(remoteConfig) { mutableStateOf(remoteConfig.maxAllowedSpeedKmh.toString()) }
    var dailyCap by remember(remoteConfig) { mutableStateOf(remoteConfig.dailyCoinEarnCap.toString()) }
    var showPublishDialog by remember { mutableStateOf(false) }

    LaunchedEffect(remoteConfig) {
        otaVer = remoteConfig.latestContentVersion
        minEngine = remoteConfig.minEngineVersion
        maintenance = remoteConfig.maintenanceMode
        maintMsg = remoteConfig.maintenanceMessage
        announcement = remoteConfig.globalAnnouncement
        antiCheat = remoteConfig.antiCheatEnabled
        maxSpeed = remoteConfig.maxAllowedSpeedKmh.toString()
        dailyCap = remoteConfig.dailyCoinEarnCap.toString()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "Game Updates & Remote Config",
                subtitle = "Publish OTA assets, versions & maintenance mode without rebuilding",
                actionLabel = if (canEdit) "Publish Release" else null,
                actionIcon = Icons.Rounded.SystemUpdate,
                actionTestTag = "publish_update_button",
                onAction = { showPublishDialog = true }
            )
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Live Remote Configuration", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = otaVer, onValueChange = { otaVer = it }, label = { Text("OTA Content Version") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = minEngine, onValueChange = { minEngine = it }, label = { Text("Min Engine Version") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = announcement, onValueChange = { announcement = it }, label = { Text("Global Player Announcement") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Maintenance Mode", fontWeight = FontWeight.SemiBold)
                            Text("Blocks non-admin logins during server maintenance", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = maintenance, onCheckedChange = { if (canEdit) maintenance = it })
                    }
                    if (maintenance) {
                        OutlinedTextField(value = maintMsg, onValueChange = { maintMsg = it }, label = { Text("Maintenance Banner Message") }, modifier = Modifier.fillMaxWidth())
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Anti-Cheat Protection", fontWeight = FontWeight.SemiBold)
                            Text("Server validation for vehicle speeds and daily coin limits", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = antiCheat, onCheckedChange = { if (canEdit) antiCheat = it })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = maxSpeed, onValueChange = { maxSpeed = it.filter(Char::isDigit) }, label = { Text("Speed Cap km/h") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = dailyCap, onValueChange = { dailyCap = it.filter(Char::isDigit) }, label = { Text("Daily Coin Cap") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    }

                    if (canEdit) {
                        Button(
                            onClick = {
                                onSaveConfig(
                                    remoteConfig.copy(
                                        latestContentVersion = otaVer,
                                        minEngineVersion = minEngine,
                                        maintenanceMode = maintenance,
                                        maintenanceMessage = maintMsg,
                                        globalAnnouncement = announcement,
                                        antiCheatEnabled = antiCheat,
                                        maxAllowedSpeedKmh = (maxSpeed.toLongOrNull() ?: 380L).coerceIn(50L, 1000L),
                                        dailyCoinEarnCap = (dailyCap.toLongOrNull() ?: 25000L).coerceIn(100L, 10000000L),
                                    )
                                )
                            },
                            modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("save_remote_config_button")
                        ) {
                            Icon(Icons.Rounded.Save, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Save Remote Config")
                        }
                    }
                }
            }
        }

        item {
            Text("Published Releases & Announcements (${updates.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        items(updates, key = { it.id }) { upd ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        StatusPill("${upd.versionName} • #${upd.buildNumber}", SaffronPrimary)
                        StatusPill(upd.updateTypeEnum.label.uppercase(), CyanTelemetry)
                    }
                    Text(upd.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(upd.releaseNotes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (!upd.assetBundleUrl.isNullOrBlank()) {
                        Text("Asset Bundle: ${upd.assetBundleUrl}", style = MaterialTheme.typography.labelSmall, color = EmeraldAccent)
                    }
                    Text("Published ${formatTimestamp(upd.createdAt)} • Notify Players: ${if (upd.notifyPlayers) "Yes" else "Silent"}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }

    if (showPublishDialog) {
        PublishUpdateDialog(
            onDismiss = { showPublishDialog = false },
            onPublish = {
                onPublishUpdate(it)
                showPublishDialog = false
            }
        )
    }
}

@Composable
fun SecurityAndBackupScreen(
    admin: AdminUser,
    auditLogsState: UiState<List<AuditLog>>,
    backupsState: UiState<List<BackupRecord>>,
    onGenerateBackupJson: (String, (String) -> Unit) -> Unit,
    onRestoreBackupJson: (String) -> Unit,
) {
    val context = LocalContext.current
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var pendingJsonToSave by remember { mutableStateOf<String?>(null) }
    var backupLabel by remember { mutableStateOf("India3D Snapshot") }

    val canManageSecurity = admin.roleEnum == AdminRole.MASTER_ADMIN || admin.hasPermission(AdminPermission.SECURITY)
    val auditLogs = (auditLogsState as? UiState.Success)?.data ?: emptyList()
    val backups = (backupsState as? UiState.Success)?.data ?: emptyList()

    val createBackupDoc = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val json = pendingJsonToSave
        if (uri != null && json != null) {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(json.toByteArray(Charsets.UTF_8))
            }
            pendingJsonToSave = null
        }
    }

    val openRestoreDoc = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val content = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            if (!content.isNullOrBlank()) {
                onRestoreBackupJson(content)
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Backup & Security") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Audit Trail (${auditLogs.size})") })
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (tab == 0) {
                item {
                    SectionHeader(
                        title = "Security & Database Recovery",
                        subtitle = "Zero-trust RBAC, SHA-256 verified backups & JSON restore"
                    )
                }
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, EmeraldAccent.copy(alpha = 0.45f))
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.Shield, null, tint = EmeraldAccent)
                                Text("Verified Security Safeguards", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                            Text("• Google Credential Manager authentication + RBAC security rules", style = MaterialTheme.typography.bodySmall)
                            Text("• Atomic payment verification gate (no coin credits prior to verification)", style = MaterialTheme.typography.bodySmall)
                            Text("• Immutable audit_logs & moderation_history collections (update/delete blocked)", style = MaterialTheme.typography.bodySmall)
                            Text("• Zero advertisements or third-party ad SDKs in Admin Console", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                if (canManageSecurity) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Database Backup & Recovery", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                OutlinedTextField(
                                    value = backupLabel,
                                    onValueChange = { backupLabel = it },
                                    label = { Text("Backup Label") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = {
                                            onGenerateBackupJson(backupLabel) { json ->
                                                pendingJsonToSave = json
                                                createBackupDoc.launch("india3d_backup_${System.currentTimeMillis()}.json")
                                            }
                                        },
                                        modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("export_backup_button")
                                    ) {
                                        Icon(Icons.Rounded.Backup, null, Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Export Backup")
                                    }
                                    OutlinedButton(
                                        onClick = { openRestoreDoc.launch(arrayOf("application/json")) },
                                        modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("restore_backup_button")
                                    ) {
                                        Icon(Icons.Rounded.Restore, null, Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Restore JSON")
                                    }
                                }
                            }
                        }
                    }
                }
                item {
                    Text("Backup History (${backups.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                if (backups.isEmpty()) {
                    item { EmptyStateCard(Icons.Rounded.Backup, "No Backups Created", "Export a verified JSON database snapshot to record its SHA-256 checksum.") }
                }
                items(backups, key = { it.id }) { b ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(b.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                StatusPill("${b.recordCount} RECORDS", CyanTelemetry)
                            }
                            Text("SHA-256: ${b.checksumSha256.take(24)}...", style = MaterialTheme.typography.labelSmall, color = EmeraldAccent)
                            Text("By ${b.createdByEmail} • ${formatTimestamp(b.createdAt)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            } else {
                item {
                    SectionHeader("Immutable Audit Logs", "All admin & staff actions are permanently logged")
                }
                if (auditLogs.isEmpty()) {
                    item { EmptyStateCard(Icons.Rounded.History, "No Audit Logs", "Actions performed in the panel are recorded automatically.") }
                }
                items(auditLogs, key = { it.id }) { log ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                StatusPill(log.action, SaffronPrimary)
                                Text(formatTimestamp(log.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(log.details, style = MaterialTheme.typography.bodySmall)
                            Text("${log.actorEmail} (${log.actorRole}) • Target: ${log.targetType}/${log.targetId}", style = MaterialTheme.typography.labelSmall, color = CyanTelemetry)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminRoleDialog(
    title: String,
    initialEmail: String,
    emailEditable: Boolean,
    initialName: String,
    initialRole: AdminRole,
    initialPermissions: List<String>,
    initialStatus: AdminStatus,
    showStatus: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String, String, AdminRole, List<String>, AdminStatus, String?) -> Unit,
) {
    var email by remember { mutableStateOf(initialEmail) }
    var name by remember { mutableStateOf(initialName) }
    var role by remember { mutableStateOf(initialRole) }
    var perms by remember { mutableStateOf(initialPermissions.toSet()) }
    var status by remember { mutableStateOf(initialStatus) }
    var pin by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (emailEditable) {
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Google Email") }, singleLine = true)
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Staff Name") }, singleLine = true)
                }
                Text("Role", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AdminRole.entries.forEach { r ->
                        FilterChip(
                            selected = role == r,
                            onClick = {
                                role = r
                                perms = AdminPermission.defaultForRole(r).toSet()
                            },
                            label = { Text(r.label) }
                        )
                    }
                }
                if (showStatus) {
                    Text("Account Status", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AdminStatus.entries.forEach { s ->
                            FilterChip(selected = status == s, onClick = { status = s }, label = { Text(s.label) })
                        }
                    }
                }
                OutlinedTextField(
                    value = pin,
                    onValueChange = { pin = it },
                    label = { Text("Action PIN / Passcode (Optional, hashed)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true
                )
                Text("Section Permissions", style = MaterialTheme.typography.labelMedium)
                AdminPermission.entries.forEach { perm ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = perm.key in perms || role == AdminRole.MASTER_ADMIN,
                            enabled = role != AdminRole.MASTER_ADMIN,
                            onCheckedChange = { checked ->
                                perms = if (checked) perms + perm.key else perms - perm.key
                            }
                        )
                        Text(perm.label, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(email, name, role, perms.toList(), status, pin.ifBlank { null }) },
                enabled = !emailEditable || (email.contains("@") && name.trim().isNotEmpty())
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PublishUpdateDialog(
    onDismiss: () -> Unit,
    onPublish: (GameUpdate) -> Unit,
) {
    var version by remember { mutableStateOf("v2.5.0-ota") }
    var buildNum by remember { mutableStateOf("250") }
    var type by remember { mutableStateOf(UpdateType.CONTENT_OTA) }
    var title by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var bundleUrl by remember { mutableStateOf("cdn/india3d/ota/v2.5.0/bundle.json") }
    var notify by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Publish Game Update / Announcement") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    UpdateType.entries.forEach { t ->
                        FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.label) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = version, onValueChange = { version = it }, label = { Text("Version") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = buildNum, onValueChange = { buildNum = it.filter(Char::isDigit) }, label = { Text("Build #") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Release / Announcement Title") }, singleLine = true)
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Release Notes") }, minLines = 2)
                OutlinedTextField(value = bundleUrl, onValueChange = { bundleUrl = it }, label = { Text("Asset Bundle / Manifest URL") }, singleLine = true)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Send Update Notification")
                    Switch(checked = notify, onCheckedChange = { notify = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onPublish(
                        GameUpdate(
                            versionName = version,
                            buildNumber = (buildNum.toLongOrNull() ?: 1L).coerceAtLeast(1L),
                            updateType = type.name,
                            title = title,
                            releaseNotes = notes,
                            assetBundleUrl = bundleUrl.ifBlank { null },
                            notifyPlayers = notify,
                            published = true
                        )
                    )
                },
                enabled = version.trim().length >= 2 && title.trim().length >= 2
            ) { Text("Publish") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
