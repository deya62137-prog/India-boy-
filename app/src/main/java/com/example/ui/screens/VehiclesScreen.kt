package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DirectionsBike
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.AdminPermission
import com.example.data.model.AdminUser
import com.example.data.model.UiState
import com.example.data.model.Vehicle
import com.example.data.model.VehicleAvailability
import com.example.data.model.VehicleCategory
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SearchFilterBar
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.UiStateContainer
import com.example.ui.components.formatNumber
import com.example.ui.theme.CyanTelemetry
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.SaffronPrimary
import com.example.ui.theme.StatusSuspendedRed
import com.example.ui.theme.StatusWarningAmber

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VehiclesScreen(
    admin: AdminUser,
    vehiclesState: UiState<List<Vehicle>>,
    onSaveVehicle: (Vehicle) -> Unit,
    onTogglePublish: (Vehicle, Boolean) -> Unit,
    onDeleteVehicle: (Vehicle) -> Unit,
) {
    var search by rememberSaveable { mutableStateOf("") }
    var selectedCategory by rememberSaveable { mutableStateOf<VehicleCategory?>(null) }
    var editingVehicle by remember { mutableStateOf<Vehicle?>(null) }
    var confirmDelete by remember { mutableStateOf<Vehicle?>(null) }

    val canEdit = admin.hasPermission(AdminPermission.VEHICLES)
    val vehicles = (vehiclesState as? UiState.Success)?.data ?: emptyList()
    val filtered = remember(vehicles, search, selectedCategory) {
        val q = search.trim().lowercase()
        vehicles.filter { v ->
            (selectedCategory == null || v.categoryEnum == selectedCategory) &&
                (q.isEmpty() || v.name.lowercase().contains(q) || v.engineSpec.lowercase().contains(q))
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
                        painter = painterResource(id = R.drawable.img_vehicle_showcase),
                        contentDescription = "3D Vehicle Garage Banner",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier.fillMaxSize().background(
                            Brush.horizontalGradient(listOf(Color(0xE6090D16), Color(0x660F172A)))
                        )
                    )
                    Column(
                        modifier = Modifier.align(Alignment.BottomStart).padding(16.dp)
                    ) {
                        Text("3D VEHICLE & GARAGE CATALOG", style = MaterialTheme.typography.labelMedium, color = SaffronPrimary)
                        Text("${vehicles.size} Vehicles • ${vehicles.count { it.published }} Published Live", style = MaterialTheme.typography.titleLarge, color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        item {
            SectionHeader(
                title = "Bikes, Cars & Fleet",
                subtitle = "Upload 3D models, set coin prices & publish live to players",
                actionLabel = if (canEdit) "Add Vehicle" else null,
                actionIcon = Icons.Rounded.Add,
                actionTestTag = "add_vehicle_button",
                onAction = { editingVehicle = Vehicle() }
            )
        }

        item {
            SearchFilterBar(
                query = search,
                onQueryChange = { search = it },
                placeholder = "Search vehicle name or engine spec",
                testTag = "vehicle_search_input"
            )
        }

        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = selectedCategory == null,
                    onClick = { selectedCategory = null },
                    label = { Text("All (${vehicles.size})") }
                )
                VehicleCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat.label) }
                    )
                }
            }
        }

        item {
            UiStateContainer(uiState = vehiclesState) {
                if (filtered.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Rounded.DirectionsCar,
                        title = "No Vehicles Found",
                        hint = "Add a bike, car, SUV, or commercial vehicle to publish it to the game."
                    )
                }
            }
        }

        items(filtered, key = { it.id }) { vehicle ->
            VehicleCard(
                vehicle = vehicle,
                canEdit = canEdit,
                onTogglePublish = { onTogglePublish(vehicle, it) },
                onEdit = { editingVehicle = vehicle },
                onDelete = { confirmDelete = vehicle }
            )
        }
    }

    editingVehicle?.let { target ->
        VehicleEditorDialog(
            initial = target,
            onDismiss = { editingVehicle = null },
            onSave = { updated ->
                onSaveVehicle(updated)
                editingVehicle = null
            }
        )
    }

    confirmDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("Delete Vehicle?") },
            text = { Text("Remove ${target.name} from the live game vehicle catalog? This action is audited.") },
            confirmButton = {
                Button(onClick = {
                    onDeleteVehicle(target)
                    confirmDelete = null
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun VehicleCard(
    vehicle: Vehicle,
    canEdit: Boolean,
    onTogglePublish: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val catIcon = when (vehicle.categoryEnum) {
        VehicleCategory.BIKE -> Icons.Rounded.DirectionsBike
        VehicleCategory.COMMERCIAL -> Icons.Rounded.LocalShipping
        else -> Icons.Rounded.DirectionsCar
    }
    val availColor = when (vehicle.availabilityEnum) {
        VehicleAvailability.AVAILABLE -> EmeraldAccent
        VehicleAvailability.COMING_SOON -> CyanTelemetry
        VehicleAvailability.DISABLED -> StatusSuspendedRed
    }

    Card(
        modifier = Modifier.fillMaxWidth().testTag("vehicle_card_${vehicle.id}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                if (!vehicle.imageUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = vehicle.imageUrl,
                        contentDescription = vehicle.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(64.dp).clip(RoundedCornerShape(12.dp))
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(SaffronPrimary.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(catIcon, contentDescription = vehicle.categoryEnum.label, tint = SaffronPrimary, modifier = Modifier.size(30.dp))
                    }
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(vehicle.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("${vehicle.categoryEnum.label} • ${vehicle.engineSpec} • ${vehicle.seats} Seats", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StatusPill(text = vehicle.availabilityEnum.label.uppercase(), color = availColor)
                        StatusPill(text = "${formatNumber(vehicle.coinPrice)} COINS", color = StatusWarningAmber)
                    }
                }
            }

            Text(vehicle.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Rounded.Speed, null, Modifier.size(16.dp), tint = CyanTelemetry)
                        Text("${vehicle.topSpeedKmh} km/h", style = MaterialTheme.typography.labelMedium)
                    }
                    Text("ACC ${vehicle.acceleration} • HDL ${vehicle.handling}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                if (canEdit) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (vehicle.published) "Live" else "Draft", style = MaterialTheme.typography.labelSmall)
                        Spacer(Modifier.width(6.dp))
                        Switch(checked = vehicle.published, onCheckedChange = onTogglePublish)
                        IconButton(onClick = onEdit, modifier = Modifier.minimumInteractiveComponentSize()) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit vehicle")
                        }
                        IconButton(onClick = onDelete, modifier = Modifier.minimumInteractiveComponentSize()) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete vehicle", tint = StatusSuspendedRed)
                        }
                    }
                }
            }

            if (!vehicle.modelAssetUrl.isNullOrBlank()) {
                Text(
                    text = "3D Model: ${vehicle.modelAssetUrl}",
                    style = MaterialTheme.typography.labelSmall,
                    color = CyanTelemetry
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VehicleEditorDialog(
    initial: Vehicle,
    onDismiss: () -> Unit,
    onSave: (Vehicle) -> Unit,
) {
    var name by remember { mutableStateOf(initial.name) }
    var category by remember { mutableStateOf(initial.categoryEnum) }
    var description by remember { mutableStateOf(initial.description) }
    var engineSpec by remember { mutableStateOf(initial.engineSpec) }
    var topSpeed by remember { mutableStateOf(initial.topSpeedKmh.toString()) }
    var accel by remember { mutableStateOf(initial.acceleration.toString()) }
    var handling by remember { mutableStateOf(initial.handling.toString()) }
    var seats by remember { mutableStateOf(initial.seats.toString()) }
    var price by remember { mutableStateOf(initial.coinPrice.toString()) }
    var modelAssetUrl by remember { mutableStateOf(initial.modelAssetUrl ?: "") }
    var imageUrl by remember { mutableStateOf(initial.imageUrl ?: "") }
    var availability by remember { mutableStateOf(initial.availabilityEnum) }
    var published by remember { mutableStateOf(initial.published) }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) imageUrl = uri.toString()
    }
    val modelPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) modelAssetUrl = uri.toString()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id.isBlank()) "Add 3D Vehicle" else "Edit Vehicle", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Vehicle Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text("Category", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    VehicleCategory.entries.forEach { cat ->
                        FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat.label) })
                    }
                }
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = engineSpec, onValueChange = { engineSpec = it }, label = { Text("Engine / Powertrain") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = topSpeed, onValueChange = { topSpeed = it.filter(Char::isDigit) }, label = { Text("Top km/h") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = price, onValueChange = { price = it.filter(Char::isDigit) }, label = { Text("Coins") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = accel, onValueChange = { accel = it.filter(Char::isDigit) }, label = { Text("Accel") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = handling, onValueChange = { handling = it.filter(Char::isDigit) }, label = { Text("Handling") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = seats, onValueChange = { seats = it.filter(Char::isDigit) }, label = { Text("Seats") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                }

                OutlinedTextField(value = modelAssetUrl, onValueChange = { modelAssetUrl = it }, label = { Text("3D Model Path / URL (.glb/.fbx)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { modelPicker.launch(arrayOf("*/*")) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.ViewInAr, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Pick 3D File")
                    }
                    OutlinedButton(
                        onClick = { imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Image, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Pick Image")
                    }
                }
                OutlinedTextField(value = imageUrl, onValueChange = { imageUrl = it }, label = { Text("Image URI / URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                Text("Availability", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    VehicleAvailability.entries.forEach { av ->
                        FilterChip(selected = availability == av, onClick = { availability = av }, label = { Text(av.label) })
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Publish to Live Game")
                    Switch(checked = published, onCheckedChange = { published = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        initial.copy(
                            name = name,
                            category = category.name,
                            description = description,
                            engineSpec = engineSpec,
                            topSpeedKmh = (topSpeed.toLongOrNull() ?: 160L).coerceIn(10L, 600L),
                            acceleration = (accel.toLongOrNull() ?: 75L).coerceIn(1L, 100L),
                            handling = (handling.toLongOrNull() ?: 75L).coerceIn(1L, 100L),
                            seats = (seats.toLongOrNull() ?: 2L).coerceIn(1L, 20L),
                            coinPrice = price.toLongOrNull() ?: 0L,
                            modelAssetUrl = modelAssetUrl.ifBlank { null },
                            imageUrl = imageUrl.ifBlank { null },
                            availability = availability.name,
                            published = published,
                        )
                    )
                },
                enabled = name.trim().length >= 2 && description.trim().isNotEmpty()
            ) { Text("Save Vehicle") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
