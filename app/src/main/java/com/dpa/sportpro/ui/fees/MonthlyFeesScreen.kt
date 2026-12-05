package com.dpa.sportpro.ui.fees

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dpa.sportpro.data.model.FeeStatus
import com.dpa.sportpro.data.model.MonthlyFee
import com.dpa.sportpro.data.model.ANNUAL_ENROLLMENT_MONTH
import com.dpa.sportpro.data.repository.AcademyRepository
import com.dpa.sportpro.data.repository.MonthlyFeeRepository
import com.dpa.sportpro.model.UserRole
import com.dpa.sportpro.ui.theme.CardBackground
import com.dpa.sportpro.ui.theme.DarkBackground
import com.dpa.sportpro.ui.theme.ErrorRed
import com.dpa.sportpro.ui.theme.InputBorder
import com.dpa.sportpro.ui.theme.NeonGreen
import com.dpa.sportpro.ui.theme.TextMuted
import com.dpa.sportpro.ui.theme.TextWhite
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestoreException
import java.util.Calendar
import java.util.Locale
import kotlinx.coroutines.launch

private val spanishMonths =
    listOf(
        "Enero",
        "Febrero",
        "Marzo",
        "Abril",
        "Mayo",
        "Junio",
        "Julio",
        "Agosto",
        "Septiembre",
        "Octubre",
        "Noviembre",
        "Diciembre",
    )
private val schoolYears =
    (Calendar.getInstance().get(Calendar.YEAR) - 3..Calendar.getInstance().get(Calendar.YEAR) + 2)
        .toList()

@Composable
fun MonthlyFeesScreen(viewerRole: UserRole, viewerName: String, onBackClick: () -> Unit) {
    val context = LocalContext.current
    val repository = remember { MonthlyFeeRepository() }
    val academyRepository = remember(context) { AcademyRepository.getInstance(context.applicationContext) }
    val academies by academyRepository.academiesState.collectAsState()
    val isAdministrator = viewerRole == UserRole.ADMIN
    val authorizedViewer = viewerRole == UserRole.PARENT || viewerRole == UserRole.PLAYER
    val viewerId = remember { FirebaseAuth.getInstance().currentUser?.uid.orEmpty() }
    val visiblePlayers = repository.visiblePlayers(viewerRole, viewerId)
    val coroutineScope = rememberCoroutineScope()
    var adminView by remember { mutableStateOf(true) }
    var selectedPlayerId by remember { mutableStateOf("") }
    var selectedYear by remember { mutableStateOf(Calendar.getInstance().get(Calendar.YEAR)) }
    var selectedAcademyId by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("") }
    var showPlayerPicker by remember { mutableStateOf(false) }
    var showYearPicker by remember { mutableStateOf(false) }
    var showAcademyPicker by remember { mutableStateOf(false) }
    var showCategoryPicker by remember { mutableStateOf(false) }
    var editingFee by remember { mutableStateOf<MonthlyFee?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }
    var saveError by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    DisposableEffect(repository) {
        val registration = repository.listen { }
        onDispose { registration.remove() }
    }

    val canEdit = isAdministrator && adminView
    val currentPlayers = if (isAdministrator && adminView) repository.players else visiblePlayers
    val clubOptions = academies.sortedBy { it.name.lowercase(Locale.ROOT) }
    LaunchedEffect(clubOptions) {
        if (selectedAcademyId.isBlank() && clubOptions.isNotEmpty()) {
            selectedAcademyId = clubOptions.first().id
        } else if (selectedAcademyId.isNotBlank() && clubOptions.none { it.id == selectedAcademyId }) {
            selectedAcademyId = clubOptions.firstOrNull()?.id.orEmpty()
        }
    }
    val usesAdminFilters = isAdministrator && adminView
    val playersInClub = if (!usesAdminFilters || selectedAcademyId.isBlank()) currentPlayers else {
        val selectedAcademy = clubOptions.firstOrNull { it.id == selectedAcademyId }
        currentPlayers.filter {
            it.academyId == selectedAcademyId ||
                (it.academyId.isBlank() && it.academyName.equals(selectedAcademy?.name, ignoreCase = true))
        }
    }
    val selectedAcademy = clubOptions.firstOrNull { it.id == selectedAcademyId }
    val categoryOptions = if (usesAdminFilters) {
        selectedAcademy?.categories
            ?.map { it.name.trim() }
            ?.filter(String::isNotBlank)
            ?.distinctBy { it.lowercase(Locale.ROOT) }
            .orEmpty()
    } else {
        playersInClub.map { it.category }.filter(String::isNotBlank).distinct().sorted()
    }
    val filteredPlayers = when {
        usesAdminFilters && selectedCategory.isBlank() -> emptyList()
        !usesAdminFilters -> playersInClub
        else -> playersInClub.filter {
            it.category.trim().equals(selectedCategory.trim(), ignoreCase = true)
        }
    }
    LaunchedEffect(selectedAcademyId, categoryOptions) {
        if (selectedCategory.isNotBlank() &&
            categoryOptions.none { it.equals(selectedCategory, ignoreCase = true) }
        ) {
            selectedCategory = ""
            selectedPlayerId = ""
        }
    }
    val selectedPlayer = filteredPlayers.firstOrNull { it.id == selectedPlayerId }
        ?: filteredPlayers.firstOrNull()
    val months = Calendar.JANUARY..Calendar.DECEMBER

    Surface(modifier = Modifier.fillMaxSize(), color = DarkBackground) {
        Column(modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Mensualidades",
                    modifier = Modifier.weight(1f),
                    color = TextWhite,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                )
                IconButton(onClick = onBackClick) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Volver",
                        tint = TextWhite
                    )
                }
            }

            if (!isAdministrator && !authorizedViewer) {
                Text(
                    "Esta sección está disponible para Administración y Familia.",
                    color = TextMuted,
                    modifier = Modifier.padding(top = 24.dp),
                )
            } else {
                if (isAdministrator) {
                    Row(
                        modifier =
                            Modifier.fillMaxWidth()
                                .padding(top = 8.dp, bottom = 18.dp)
                                .background(CardBackground, RoundedCornerShape(14.dp))
                                .border(1.dp, InputBorder, RoundedCornerShape(14.dp))
                                .padding(4.dp)
                    ) {
                        ViewTab(
                            title = "Vista Admin (Editar)",
                            selected = adminView,
                            modifier = Modifier.weight(1f),
                            onClick = { adminView = true },
                        )
                        ViewTab(
                            title = "Vista Familiar",
                            selected = !adminView,
                            modifier = Modifier.weight(1f),
                            onClick = { adminView = false },
                        )
                    }
                } else {
                    Spacer(Modifier.height(10.dp))
                }

                if (repository.isLoading) {
                    Text("Cargando jugadores y cobros...", color = TextMuted)
                } else if (repository.errorMessage != null && currentPlayers.isEmpty()) {
                    Text(repository.errorMessage.orEmpty(), color = ErrorRed)
                } else if (currentPlayers.isNotEmpty()) {
                    if (isAdministrator && adminView) {
                        FilterDropdown(
                            label = "Año",
                            value = selectedYear.toString(),
                            options = schoolYears.map(Int::toString),
                            expanded = showYearPicker,
                            onExpand = { showYearPicker = true },
                            onDismiss = { showYearPicker = false },
                            onSelect = { selectedYear = it.toInt(); showYearPicker = false },
                            emptyLabel = "No hay años disponibles"
                        )
                        Spacer(Modifier.height(8.dp))
                        FilterDropdown(
                            label = "Club",
                            value = clubOptions.firstOrNull { it.id == selectedAcademyId }?.name
                                ?: "Seleccionar club",
                            options = clubOptions.map { it.name },
                            expanded = showAcademyPicker,
                            onExpand = { showAcademyPicker = true },
                            onDismiss = { showAcademyPicker = false },
                            onSelect = { name ->
                                selectedAcademyId = clubOptions.firstOrNull { it.name == name }?.id.orEmpty()
                                selectedCategory = ""
                                selectedPlayerId = ""
                                showAcademyPicker = false
                            },
                            emptyLabel = "No hay clubes registrados"
                        )
                        Spacer(Modifier.height(8.dp))
                        FilterDropdown(
                            label = "Categoría",
                            value = selectedCategory.ifBlank { "Seleccionar categoría" },
                            options = categoryOptions,
                            expanded = showCategoryPicker,
                            onExpand = { showCategoryPicker = true },
                            onDismiss = { showCategoryPicker = false },
                            onSelect = { selectedCategory = it; selectedPlayerId = ""; showCategoryPicker = false },
                            emptyLabel = "No hay categorías para este club"
                        )
                        Spacer(Modifier.height(8.dp))
                        FilterDropdown(
                            label = "Jugador",
                            value = selectedPlayer?.name
                                ?: if (selectedCategory.isBlank()) "Selecciona primero una categoría"
                                else "Seleccionar jugador",
                            options = filteredPlayers.map { it.name },
                            expanded = showPlayerPicker,
                            onExpand = { if (selectedCategory.isNotBlank()) showPlayerPicker = true },
                            onDismiss = { showPlayerPicker = false },
                            onSelect = { name ->
                                selectedPlayerId = filteredPlayers.firstOrNull { it.name == name }?.id.orEmpty()
                                showPlayerPicker = false
                            },
                            emptyLabel = "No hay jugadores para estos filtros",
                            enabled = selectedCategory.isNotBlank()
                        )
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(modifier = Modifier.weight(1f)) {
                                SelectorField(
                                    value = selectedPlayer?.let { "${it.name} (${it.category})" }
                                        ?: "Seleccionar jugador",
                                    onClick = { showPlayerPicker = true },
                                )
                                DropdownMenu(
                                    expanded = showPlayerPicker,
                                    onDismissRequest = { showPlayerPicker = false },
                                ) {
                                    currentPlayers.forEach { player ->
                                        DropdownMenuItem(
                                            text = { Text("${player.name} (${player.category})") },
                                            onClick = {
                                                selectedPlayerId = player.id
                                                showPlayerPicker = false
                                            },
                                        )
                                    }
                                }
                            }
                            Box(modifier = Modifier.weight(0.55f)) {
                                SelectorField(
                                    value = selectedYear.toString(),
                                    onClick = { showYearPicker = true },
                                )
                                DropdownMenu(
                                    expanded = showYearPicker,
                                    onDismissRequest = { showYearPicker = false },
                                ) {
                                    schoolYears.forEach { year ->
                                        DropdownMenuItem(
                                            text = { Text(year.toString()) },
                                            onClick = {
                                                selectedYear = year
                                                showYearPicker = false
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(20.dp))

                    if (selectedPlayer != null) Column(
                        modifier =
                            Modifier.weight(1f, fill = false)
                                .verticalScroll(rememberScrollState())
                                .padding(bottom = 24.dp)
                    ) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = CardBackground),
                        ) {
                            Column {
                                Row(
                                    modifier =
                                        Modifier.fillMaxWidth()
                                            .background(Color(0xFF1A2D4B))
                                            .padding(horizontal = 18.dp, vertical = 15.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    TableHeader("MES", Modifier.weight(1f))
                                    TableHeader("MONTO", Modifier.weight(1f), centered = true)
                                    TableHeader("ESTADO", Modifier.weight(1f), centered = true)
                                }
                                val enrollmentFee = repository.feeFor(
                                    selectedPlayer.id,
                                    selectedYear,
                                    ANNUAL_ENROLLMENT_MONTH
                                )
                                FeeRow(
                                    monthName = "Matrícula anual",
                                    fee = enrollmentFee,
                                    editable = canEdit,
                                    onEdit = {
                                        editingFee = enrollmentFee ?: MonthlyFee(
                                            selectedPlayer.id,
                                            selectedYear,
                                            ANNUAL_ENROLLMENT_MONTH,
                                            0.0,
                                            FeeStatus.PENDING
                                        )
                                    }
                                )
                                months.forEach { month ->
                                    val fee =
                                        repository.feeFor(selectedPlayer.id, selectedYear, month)
                                    FeeRow(
                                        monthName = spanishMonths[month],
                                        fee = fee,
                                        editable = canEdit,
                                        onEdit = {
                                            editingFee = fee ?: MonthlyFee(
                                                selectedPlayer.id,
                                                selectedYear,
                                                month,
                                                0.0,
                                                FeeStatus.PENDING
                                            )
                                        },
                                    )
                                }
                            }
                        }
                        saveError?.let { Text(it, color = ErrorRed, fontSize = 13.sp) }
                        successMessage?.let { Text(it, color = NeonGreen, fontSize = 13.sp) }
                        Text(
                            "Montos de referencia para control interno. Esta vista no procesa pagos.",
                            color = TextMuted,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(top = 12.dp, bottom = 14.dp),
                        )
                    }
                } else {
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(top = 18.dp),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = CardBackground),
                    ) {
                        Text(
                            if (repository.players.isEmpty()) {
                                "No hay jugadores registrados en Firebase."
                            } else if (isAdministrator && adminView) {
                                "Selecciona un club, categoría y jugador para administrar sus cobros."
                            } else {
                                "No hay jugadores vinculados a esta cuenta."
                            },
                            color = TextMuted,
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            modifier = Modifier.padding(18.dp),
                        )
                    }
                }
            }
        }
    }

    editingFee?.let { fee ->
        EditFeeDialog(
            monthName = if (fee.month == ANNUAL_ENROLLMENT_MONTH) {
                "Matrícula anual ${fee.year}"
            } else {
                "${spanishMonths[fee.month]} ${fee.year}"
            },
            initialAmount = fee.amount,
            initialStatus = fee.status,
            onDismiss = { editingFee = null },
            onSave = { amount, status ->
                val feePlayer = repository.players.firstOrNull { it.id == fee.playerId }
                if (feePlayer == null) {
                    saveError = "No se encontró el jugador en Firebase."
                    editingFee = null
                } else {
                    coroutineScope.launch {
                        isSaving = true
                        saveError = null
                        successMessage = null
                        try {
                            repository.updateFee(feePlayer, fee.year, fee.month, amount, status)
                            successMessage = "Cobro guardado correctamente."
                            editingFee = null
                        } catch (error: FirebaseFirestoreException) {
                            saveError = "Firebase no pudo guardar el cobro: ${error.message}"
                        } catch (error: IllegalArgumentException) {
                            saveError = error.message ?: "El cobro no es válido."
                        } finally {
                            isSaving = false
                        }
                    }
                }
            },
        )
    }
}

@Composable
private fun ViewTab(title: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier =
            modifier
                .background(
                    if (selected) Color(0xFF1A2D4B) else Color.Transparent,
                    RoundedCornerShape(11.dp),
                )
                .clickable(onClick = onClick)
                .padding(horizontal = 8.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            title,
            color = if (selected) NeonGreen else TextMuted,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SelectorField(value: String, onClick: () -> Unit, enabled: Boolean = true) {
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .background(CardBackground, RoundedCornerShape(15.dp))
                .border(1.dp, InputBorder, RoundedCornerShape(15.dp))
                .clickable(enabled = enabled, onClick = onClick)
                .padding(horizontal = 14.dp, vertical = 17.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Default.Person,
            contentDescription = null,
            tint = TextMuted,
            modifier = Modifier.size(20.dp),
        )
        Text(
            value,
            color = if (enabled) TextWhite else TextMuted,
            modifier = Modifier.weight(1f).padding(start = 10.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            fontSize = 14.sp,
        )
        Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = TextMuted)
    }
}

@Composable
private fun TableHeader(text: String, modifier: Modifier, centered: Boolean = false) {
    Text(
        text,
        modifier = modifier,
        color = TextMuted,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        textAlign =
            if (centered) androidx.compose.ui.text.style.TextAlign.Center
            else androidx.compose.ui.text.style.TextAlign.Start,
    )
}

@Composable
private fun FilterDropdown(
    label: String,
    value: String,
    options: List<String>,
    expanded: Boolean,
    onExpand: () -> Unit,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
    emptyLabel: String,
    enabled: Boolean = true,
) {
    Box {
        SelectorField(value = "$label: $value", onClick = onExpand, enabled = enabled)
        DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
            if (options.isEmpty()) {
                DropdownMenuItem(text = { Text(emptyLabel) }, onClick = onDismiss)
            } else {
                options.forEach { option ->
                    DropdownMenuItem(text = { Text(option) }, onClick = { onSelect(option) })
                }
            }
        }
    }
}

@Composable
private fun FeeRow(monthName: String, fee: MonthlyFee?, editable: Boolean, onEdit: () -> Unit) {
    val statusColor =
        when (fee?.status) {
            FeeStatus.PENDING -> Color(0xFFFFB300)
            FeeStatus.PAID -> NeonGreen
            FeeStatus.EXEMPT -> Color(0xFF00B8FF)
            null -> TextMuted
        }
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .then(if (editable) Modifier.clickable(onClick = onEdit) else Modifier)
                .border(width = 0.5.dp, color = InputBorder)
                .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            monthName,
            modifier = Modifier.weight(1f),
            color = TextWhite,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
        )
        Text(
            fee?.let { "S/ ${"%.2f".format(Locale.US, it.amount)}" } ?: "—",
            modifier = Modifier.weight(1f),
            color = TextWhite,
            fontSize = 14.sp,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            Row(
                modifier =
                    Modifier.background(statusColor.copy(alpha = 0.12f), CircleShape)
                        .padding(horizontal = 11.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    fee?.status?.label ?: "Sin cobro",
                    color = statusColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )
                if (editable) {
                    Icon(
                        if (fee == null) Icons.Default.Add else Icons.Default.Edit,
                        contentDescription = if (fee == null) "Agregar cobro" else "Editar cobro",
                        tint = statusColor,
                        modifier = Modifier.size(13.dp).padding(start = 2.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun EditFeeDialog(
    monthName: String,
    initialAmount: Double,
    initialStatus: FeeStatus,
    onDismiss: () -> Unit,
    onSave: (Double, FeeStatus) -> Unit,
) {
    var amountText by
        remember(initialAmount) { mutableStateOf("%.2f".format(Locale.US, initialAmount)) }
    var status by remember(initialStatus) { mutableStateOf(initialStatus) }
    var statusMenuExpanded by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardBackground,
        title = {
            Text("Mensualidad de $monthName", color = TextWhite, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = {
                        amountText =
                            it.filter { character -> character.isDigit() || character == '.' }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Monto asignado (S/)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = feeFieldColors(),
                )
                Box {
                    Row(
                        modifier =
                            Modifier.fillMaxWidth()
                                .background(DarkBackground, RoundedCornerShape(12.dp))
                                .border(1.dp, InputBorder, RoundedCornerShape(12.dp))
                                .clickable { statusMenuExpanded = true }
                                .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "Estado: ${status.label}",
                            modifier = Modifier.weight(1f),
                            color = TextWhite,
                        )
                        Icon(
                            Icons.Default.ArrowDropDown,
                            contentDescription = null,
                            tint = TextMuted,
                        )
                    }
                    DropdownMenu(
                        expanded = statusMenuExpanded,
                        onDismissRequest = { statusMenuExpanded = false },
                    ) {
                        FeeStatus.entries.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option.label) },
                                onClick = {
                                    status = option
                                    statusMenuExpanded = false
                                },
                            )
                        }
                    }
                }
                error?.let { Text(it, color = ErrorRed, fontSize = 13.sp) }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amount = amountText.toDoubleOrNull()
                    if (amount == null || amount < 0.0) {
                        error = "Ingresa un monto válido, igual o mayor a cero."
                    } else {
                        onSave(amount, status)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
            ) {
                Text("Guardar", color = DarkBackground, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar", color = TextMuted) } },
    )
}

@Composable
private fun feeFieldColors() =
    OutlinedTextFieldDefaults.colors(
        focusedTextColor = TextWhite,
        unfocusedTextColor = TextWhite,
        focusedBorderColor = NeonGreen,
        unfocusedBorderColor = InputBorder,
        focusedLabelColor = NeonGreen,
        unfocusedLabelColor = TextMuted,
        cursorColor = NeonGreen,
        focusedContainerColor = DarkBackground,
        unfocusedContainerColor = DarkBackground,
    )
