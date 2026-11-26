package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.GroupRemove
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.ReportProblem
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AccountStatus
import com.example.data.model.AdminPermission
import com.example.data.model.AdminUser
import com.example.data.model.GameContent
import com.example.data.model.GameContentKind
import com.example.data.model.GamePlayer
import com.example.data.model.GroupStatus
import com.example.data.model.MapLocation
import com.example.data.model.MultiplayerGroup
import com.example.data.model.PlayerReport
import com.example.data.model.ReportStatus
import com.example.data.model.UiState
import com.example.data.model.ZoneType
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SearchFilterBar
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.CyanTelemetry
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.SaffronPrimary
import com.example.ui.theme.StatusActiveGreen
import com.example.ui.theme.StatusSuspendedRed
import com.example.ui.theme.StatusWarningAmber

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FeaturesAndMissionsScreen(
    admin: AdminUser,
    contentState: UiState<List<GameContent>>,
    onSaveContent: (GameContent) -> Unit,
    onToggleContent: (GameContent, Boolean) -> Unit,
    onDeleteContent: (GameContent) -> Unit,
) {
    var kindFilter by rememberSaveable { mutableStateOf<GameContentKind?>(null) }
    var editingItem by remember { mutableStateOf<GameContent?>(null) }
    val canEdit = admin.hasPermission(AdminPermission.FEATURES)
    val items = (contentState as? UiState.Success)?.data ?: emptyList()
    val filtered = remember(items, kindFilter) {
        items.filter { kindFilter == null || it.kindEnum == kindFilter }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Features, Modes & Missions",
                subtitle = "Manage missions, characters, items, modes & live seasonal events",
                actionLabel = if (canEdit) "Add Content" else null,
                actionIcon = Icons.Rounded.Add,
                actionTestTag = "add_game_content_button",
                onAction = { editingItem = GameContent() }
            )
        }
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = kindFilter == null, onClick = { kindFilter = null }, label = { Text("All (${items.size})") })
                GameContentKind.entries.forEach { k ->
                    FilterChip(selected = kindFilter == k, onClick = { kindFilter = k }, label = { Text(k.label) })
                }
            }
        }
        if (filtered.isEmpty()) {
            item { EmptyStateCard(Icons.Rounded.Extension, "No Game Content", "Create a feature, mission, mode, character item, or event.") }
        }
        items(filtered, key = { it.id }) { item ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        StatusPill(item.kindEnum.label.uppercase(), SaffronPrimary)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (item.rewardCoins > 0) StatusPill("+${item.rewardCoins} COINS", StatusWarningAmber)
                            StatusPill(if (item.published) "LIVE" else "DRAFT", if (item.published) EmeraldAccent else CyanTelemetry)
                        }
                    }
                    Text(item.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(item.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "${item.cityOrScope ?: "Global"} • ${item.difficultyOrTier ?: "Standard"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = CyanTelemetry
                        )
                        if (canEdit) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Switch(checked = item.enabled, onCheckedChange = { onToggleContent(item, it) })
                                IconButton(onClick = { editingItem = item }, modifier = Modifier.minimumInteractiveComponentSize()) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Edit content")
                                }
                                IconButton(onClick = { onDeleteContent(item) }, modifier = Modifier.minimumInteractiveComponentSize()) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Delete content", tint = StatusSuspendedRed)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editingItem?.let { target ->
        GameContentDialog(
            initial = target,
            onDismiss = { editingItem = null },
            onSave = {
                onSaveContent(it)
                editingItem = null
            }
        )
    }
}

@Composable
fun MapsScreen(
    admin: AdminUser,
    mapsState: UiState<List<MapLocation>>,
    onSaveMap: (MapLocation) -> Unit,
    onTogglePublish: (MapLocation, Boolean) -> Unit,
) {
    var search by rememberSaveable { mutableStateOf("") }
    var editingLoc by remember { mutableStateOf<MapLocation?>(null) }
    val canEdit = admin.hasPermission(AdminPermission.MAPS)
    val locations = (mapsState as? UiState.Success)?.data ?: emptyList()
    val filtered = remember(locations, search) {
        val q = search.trim().lowercase()
        locations.filter {
            q.isEmpty() || it.cityName.lowercase().contains(q) ||
                it.zoneTitle.lowercase().contains(q) ||
                (it.searchKeywords ?: "").lowercase().contains(q)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
            ) {
                Box(modifier = Modifier.fillMaxWidth().height(132.dp)) {
                    Image(
                        painter = painterResource(id = R.drawable.img_india_map_backdrop),
                        contentDescription = "India Open World Map Network",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(modifier = Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(Color(0xE6090D16), Color(0x550F172A)))))
                    Column(modifier = Modifier.align(Alignment.BottomStart).padding(16.dp)) {
                        Text("INDIA OPEN WORLD 3D TERRITORY", style = MaterialTheme.typography.labelMedium, color = CyanTelemetry)
                        Text("${locations.size} Active Cities & Zones", style = MaterialTheme.typography.titleLarge, color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        item {
            SectionHeader(
                title = "Indian Cities & Destinations",
                subtitle = "Configure open-world coordinates, search tags & OTA map updates",
                actionLabel = if (canEdit) "Add Location" else null,
                actionIcon = Icons.Rounded.Add,
                actionTestTag = "add_map_location_button",
                onAction = { editingLoc = MapLocation() }
            )
        }
        item {
            SearchFilterBar(
                query = search,
                onQueryChange = { search = it },
                placeholder = "Search Indian city, landmark, or map keyword",
                testTag = "map_search_input"
            )
        }
        if (filtered.isEmpty()) {
            item { EmptyStateCard(Icons.Rounded.Map, "No Map Locations", "Add Indian cities, circuits, or landmarks to the open-world map.") }
        }
        items(filtered, key = { it.id }) { loc ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${loc.cityName}, ${loc.stateName}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(loc.zoneTitle, style = MaterialTheme.typography.bodyMedium, color = SaffronPrimary)
                        }
                        StatusPill(loc.zoneTypeEnum.label.uppercase(), CyanTelemetry)
                    }
                    Text(
                        text = "Coords: (${loc.coordX}, ${loc.coordY}, ${loc.coordZ}) • Cap: ${loc.maxPlayers}P • Ver: ${loc.mapVersion}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        StatusPill(
                            text = if (loc.searchableInGame) "IN-GAME SEARCH ON" else "HIDDEN FROM SEARCH",
                            color = if (loc.searchableInGame) EmeraldAccent else StatusWarningAmber
                        )
                        if (canEdit) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(if (loc.published) "Published" else "Draft", style = MaterialTheme.typography.labelSmall)
                                Spacer(Modifier.width(6.dp))
                                Switch(checked = loc.published, onCheckedChange = { onTogglePublish(loc, it) })
                                IconButton(onClick = { editingLoc = loc }, modifier = Modifier.minimumInteractiveComponentSize()) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Edit map location")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editingLoc?.let { loc ->
        MapLocationDialog(
            initial = loc,
            onDismiss = { editingLoc = null },
            onSave = {
                onSaveMap(it)
                editingLoc = null
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MultiplayerScreen(
    admin: AdminUser,
    playersState: UiState<List<GamePlayer>>,
    groupsState: UiState<List<MultiplayerGroup>>,
    reportsState: UiState<List<PlayerReport>>,
    onRemoveMember: (MultiplayerGroup, String, String) -> Unit,
    onUpdateGroupStatus: (MultiplayerGroup, String) -> Unit,
    onResolveReport: (PlayerReport, ReportStatus, String, GamePlayer?, Boolean) -> Unit,
) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var resolvingReport by remember { mutableStateOf<PlayerReport?>(null) }

    val canEdit = admin.hasPermission(AdminPermission.MULTIPLAYER) || admin.hasPermission(AdminPermission.MODERATION)
    val players = (playersState as? UiState.Success)?.data ?: emptyList()
    val onlinePlayers = remember(players) { players.filter { it.online && it.accountStatusEnum != AccountStatus.SUSPENDED } }
    val groups = (groupsState as? UiState.Success)?.data ?: emptyList()
    val reports = (reportsState as? UiState.Success)?.data ?: emptyList()

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Groups (${groups.size})") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Online (${onlinePlayers.size})") })
            Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("Reports (${reports.size})") })
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (tab) {
                0 -> {
                    item { SectionHeader("Multiplayer Crews & Groups", "Inspect active squads, kick abusive members, or lock lobbies") }
                    if (groups.isEmpty()) item { EmptyStateCard(Icons.Rounded.Groups, "No Active Groups", "Multiplayer squads created by players appear here.") }
                    items(groups, key = { it.id }) { group ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(group.groupName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Text("${group.cityZone} • ${group.serverRegion}", style = MaterialTheme.typography.bodySmall, color = CyanTelemetry)
                                    }
                                    StatusPill(group.statusEnum.label.uppercase(), if (group.statusEnum == GroupStatus.ACTIVE) EmeraldAccent else StatusSuspendedRed)
                                }
                                Text("Members (${group.memberIds.size}/${group.maxMembers}):", style = MaterialTheme.typography.labelMedium)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    group.memberIds.forEach { memberId ->
                                        val memberName = players.firstOrNull { it.id == memberId }?.playerName ?: memberId
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            StatusPill(memberName, SaffronPrimary)
                                            if (canEdit) {
                                                IconButton(
                                                    onClick = { onRemoveMember(group, memberId, "Removed by moderator") },
                                                    modifier = Modifier.size(32.dp)
                                                ) {
                                                    Icon(Icons.Rounded.GroupRemove, contentDescription = "Remove $memberName", tint = StatusSuspendedRed, modifier = Modifier.size(16.dp))
                                                }
                                            }
                                        }
                                    }
                                }
                                if (canEdit) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(onClick = { onUpdateGroupStatus(group, if (group.statusEnum == GroupStatus.LOCKED) GroupStatus.ACTIVE.name else GroupStatus.LOCKED.name) }) {
                                            Text(if (group.statusEnum == GroupStatus.LOCKED) "Unlock Group" else "Lock Group")
                                        }
                                        OutlinedButton(onClick = { onUpdateGroupStatus(group, GroupStatus.DISBANDED.name) }) {
                                            Text("Disband", color = StatusSuspendedRed)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                1 -> {
                    item { SectionHeader("Live Online Players", "${onlinePlayers.size} players connected to India 3D servers") }
                    if (onlinePlayers.isEmpty()) item { EmptyStateCard(Icons.Rounded.Public, "No Players Online", "Currently connected multiplayer sessions appear here.") }
                    items(onlinePlayers, key = { it.id }) { p ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, StatusActiveGreen.copy(alpha = 0.4f))
                        ) {
                            Row(modifier = Modifier.padding(14.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column {
                                    Text(p.playerName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("${p.playerCode} • @${p.username} • ${p.city ?: "India"}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                StatusPill("ONLINE", StatusActiveGreen)
                            }
                        }
                    }
                }
                else -> {
                    item { SectionHeader("Player Reports & Complaints", "Review abuse/cheat tickets and suspend rule violators") }
                    if (reports.isEmpty()) item { EmptyStateCard(Icons.Rounded.ReportProblem, "No Open Reports", "All multiplayer player reports are resolved.") }
                    items(reports, key = { it.id }) { rep ->
                        val statusColor = when (rep.statusEnum) {
                            ReportStatus.OPEN -> StatusSuspendedRed
                            ReportStatus.REVIEWED -> StatusWarningAmber
                            ReportStatus.ACTION_TAKEN -> EmeraldAccent
                            ReportStatus.DISMISSED -> CyanTelemetry
                        }
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f))
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Target: ${rep.targetPlayerName}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    StatusPill(rep.statusEnum.label.uppercase(), statusColor)
                                }
                                StatusPill(rep.categoryEnum.label.uppercase(), SaffronPrimary)
                                Text(rep.description, style = MaterialTheme.typography.bodySmall)
                                Text("Reporter: ${rep.reporterPlayerId} • ${formatTimestamp(rep.createdAt)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (canEdit && rep.statusEnum == ReportStatus.OPEN) {
                                    Button(
                                        onClick = { resolvingReport = rep },
                                        colors = ButtonDefaults.buttonColors(containerColor = StatusSuspendedRed),
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.Rounded.Block, null, Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Review / Suspend Player")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    resolvingReport?.let { rep ->
        val targetPlayer = players.firstOrNull { it.id == rep.targetPlayerId }
        var note by remember { mutableStateOf("Reviewed multiplayer abuse report") }
        var suspendTarget by remember { mutableStateOf(true) }
        AlertDialog(
            onDismissRequest = { resolvingReport = null },
            title = { Text("Resolve Report vs ${rep.targetPlayerName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Resolution Note / Suspension Reason") }, minLines = 2)
                    if (targetPlayer != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = suspendTarget, onCheckedChange = { suspendTarget = it })
                            Text("Also suspend ${targetPlayer.playerCode} immediately", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onResolveReport(rep, ReportStatus.ACTION_TAKEN, note, targetPlayer, suspendTarget)
                        resolvingReport = null
                    },
                    enabled = note.trim().length >= 3
                ) { Text("Apply Action") }
            },
            dismissButton = {
                TextButton(onClick = {
                    onResolveReport(rep, ReportStatus.DISMISSED, note, null, false)
                    resolvingReport = null
                }) { Text("Dismiss") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GameContentDialog(
    initial: GameContent,
    onDismiss: () -> Unit,
    onSave: (GameContent) -> Unit,
) {
    var kind by remember { mutableStateOf(initial.kindEnum) }
    var title by remember { mutableStateOf(initial.title) }
    var desc by remember { mutableStateOf(initial.description) }
    var scope by remember { mutableStateOf(initial.cityOrScope ?: "All India") }
    var rewardCoins by remember { mutableStateOf(initial.rewardCoins.toString()) }
    var tier by remember { mutableStateOf(initial.difficultyOrTier ?: "STANDARD") }
    var enabled by remember { mutableStateOf(initial.enabled) }
    var published by remember { mutableStateOf(initial.published) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id.isBlank()) "Create Game Content" else "Edit Game Content") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GameContentKind.entries.forEach { k ->
                        FilterChip(selected = kind == k, onClick = { kind = k }, label = { Text(k.label) })
                    }
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true)
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") }, minLines = 2)
                OutlinedTextField(value = scope, onValueChange = { scope = it }, label = { Text("City / Scope") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = rewardCoins, onValueChange = { rewardCoins = it.filter(Char::isDigit) }, label = { Text("Coin Reward") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = tier, onValueChange = { tier = it }, label = { Text("Difficulty / Tier") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Enabled")
                    Switch(checked = enabled, onCheckedChange = { enabled = it })
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Published Live")
                    Switch(checked = published, onCheckedChange = { published = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        initial.copy(
                            kind = kind.name,
                            title = title,
                            description = desc,
                            cityOrScope = scope,
                            rewardCoins = rewardCoins.toLongOrNull() ?: 0L,
                            difficultyOrTier = tier,
                            enabled = enabled,
                            published = published
                        )
                    )
                },
                enabled = title.trim().length >= 2 && desc.trim().isNotEmpty()
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MapLocationDialog(
    initial: MapLocation,
    onDismiss: () -> Unit,
    onSave: (MapLocation) -> Unit,
) {
    var city by remember { mutableStateOf(initial.cityName) }
    var state by remember { mutableStateOf(initial.stateName) }
    var zone by remember { mutableStateOf(initial.zoneTitle) }
    var zoneType by remember { mutableStateOf(initial.zoneTypeEnum) }
    var coordX by remember { mutableStateOf(initial.coordX.toString()) }
    var coordY by remember { mutableStateOf(initial.coordY.toString()) }
    var coordZ by remember { mutableStateOf(initial.coordZ.toString()) }
    var maxPlayers by remember { mutableStateOf(initial.maxPlayers.toString()) }
    var keywords by remember { mutableStateOf(initial.searchKeywords ?: "") }
    var version by remember { mutableStateOf(initial.mapVersion) }
    var searchable by remember { mutableStateOf(initial.searchableInGame) }
    var published by remember { mutableStateOf(initial.published) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id.isBlank()) "Add Indian Map Location" else "Edit Map Location") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("City Name") }, singleLine = true)
                OutlinedTextField(value = state, onValueChange = { state = it }, label = { Text("State / UT") }, singleLine = true)
                OutlinedTextField(value = zone, onValueChange = { zone = it }, label = { Text("Zone / Landmark Title") }, singleLine = true)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ZoneType.entries.forEach { z ->
                        FilterChip(selected = zoneType == z, onClick = { zoneType = z }, label = { Text(z.label) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = coordX, onValueChange = { coordX = it }, label = { Text("X") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = coordY, onValueChange = { coordY = it }, label = { Text("Y") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = coordZ, onValueChange = { coordZ = it }, label = { Text("Z") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = maxPlayers, onValueChange = { maxPlayers = it.filter(Char::isDigit) }, label = { Text("Max Players") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = version, onValueChange = { version = it }, label = { Text("Map Version") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = keywords, onValueChange = { keywords = it }, label = { Text("Search Keywords") }, singleLine = true)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Searchable in Game")
                    Switch(checked = searchable, onCheckedChange = { searchable = it })
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Publish Map Update")
                    Switch(checked = published, onCheckedChange = { published = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        initial.copy(
                            cityName = city,
                            stateName = state,
                            zoneTitle = zone,
                            zoneType = zoneType.name,
                            coordX = coordX.toDoubleOrNull() ?: 0.0,
                            coordY = coordY.toDoubleOrNull() ?: 0.0,
                            coordZ = coordZ.toDoubleOrNull() ?: 0.0,
                            maxPlayers = (maxPlayers.toLongOrNull() ?: 64L).coerceIn(1L, 500L),
                            searchKeywords = keywords.ifBlank { null },
                            mapVersion = version,
                            searchableInGame = searchable,
                            published = published
                        )
                    )
                },
                enabled = city.trim().length >= 2 && zone.trim().length >= 2
            ) { Text("Save Location") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
