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
import androidx.compose.foundation.layout.width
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
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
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
import com.dpa.sportpro.data.model.FeePlayer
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
    var selectedFeeMonths by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var showPaymentForm by remember { mutableStateOf(false) }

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
        ?: if (usesAdminFilters) null else filteredPlayers.firstOrNull()
    val months = Calendar.JANUARY..Calendar.DECEMBER
    val selectedPaymentFees = selectedPlayer?.let { player ->
        selectedFeeMonths.mapNotNull { month ->
            repository.feeFor(player.id, selectedYear, month)
                ?.takeIf { it.status == FeeStatus.PENDING && it.amount > 0.0 }
        }.sortedBy { it.month }
    }.orEmpty()
    val selectedPaymentTotal = selectedPaymentFees.sumOf { it.amount }

    LaunchedEffect(selectedPlayer?.id, selectedYear) {
        selectedFeeMonths = emptySet()
    }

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
                    Spacer(Modifier.height(8.dp))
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
                        SearchablePlayerDropdown(
                            players = filteredPlayers,
                            selectedPlayer = selectedPlayer,
                            enabled = selectedCategory.isNotBlank(),
                            placeholder = if (selectedCategory.isBlank()) {
                                "Selecciona primero una categoría"
                            } else {
                                "Escribe el nombre del jugador"
                            },
                            onSelect = { player ->
                                selectedPlayerId = player.id
                                showPlayerPicker = false
                            }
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
                                    if (viewerRole == UserRole.PARENT) {
                                        TableHeader("PAGAR", Modifier.width(52.dp), centered = true)
                                    }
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
                                    showSelection = viewerRole == UserRole.PARENT,
                                    selected = ANNUAL_ENROLLMENT_MONTH in selectedFeeMonths,
                                    onToggleSelection = {
                                        selectedFeeMonths =
                                            if (ANNUAL_ENROLLMENT_MONTH in selectedFeeMonths) {
                                                selectedFeeMonths - ANNUAL_ENROLLMENT_MONTH
                                            } else {
                                                selectedFeeMonths + ANNUAL_ENROLLMENT_MONTH
                                            }
                                    },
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
                                        showSelection = viewerRole == UserRole.PARENT,
                                        selected = month in selectedFeeMonths,
                                        onToggleSelection = {
                                            selectedFeeMonths =
                                                if (month in selectedFeeMonths) {
                                                    selectedFeeMonths - month
                                                } else {
                                                    selectedFeeMonths + month
                                                }
                                        },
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
                        if (viewerRole == UserRole.PARENT) {
                            Button(
                                onClick = {
                                    saveError = null
                                    showPaymentForm = true
                                },
                                enabled = selectedPaymentFees.isNotEmpty() && !isSaving,
                                modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = NeonGreen,
                                    disabledContainerColor = InputBorder
                                ),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Text(
                                    "Pagar ${selectedPaymentFees.size} cuotas · S/ ${
                                        "%.2f".format(Locale.US, selectedPaymentTotal)
                                    }",
                                    color = DarkBackground,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(vertical = 5.dp)
                                )
                            }
                        }
                        saveError?.let { Text(it, color = ErrorRed, fontSize = 13.sp) }
                        successMessage?.let { Text(it, color = NeonGreen, fontSize = 13.sp) }
                        Text(
                            if (viewerRole == UserRole.PARENT) {
                                "Selecciona las cuotas pendientes que deseas pagar."
                            } else {
                                "Montos de referencia para control interno."
                            },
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

    if (showPaymentForm && selectedPlayer != null && selectedPaymentFees.isNotEmpty()) {
        SimulatedPaymentDialog(
            playerName = selectedPlayer.name,
            selectedFees = selectedPaymentFees,
            total = selectedPaymentTotal,
            initialCardholder = viewerName,
            isProcessing = isSaving,
            onDismiss = { if (!isSaving) showPaymentForm = false },
            onConfirm = {
                coroutineScope.launch {
                    isSaving = true
                    saveError = null
                    try {
                        val paymentId = repository.registerSimulatedPayment(
                            selectedPlayer,
                            selectedPaymentFees
                        )
                        successMessage = "Pago registrado correctamente. Operación: $paymentId"
                        selectedFeeMonths = emptySet()
                        showPaymentForm = false
                    } catch (error: FirebaseFirestoreException) {
                        saveError = "Firebase no pudo registrar el pago: ${error.message}"
                        showPaymentForm = false
                    } catch (error: IllegalArgumentException) {
                        saveError = error.message ?: "No se pudo completar el pago."
                        showPaymentForm = false
                    } finally {
                        isSaving = false
                    }
                }
            },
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
private fun SearchablePlayerDropdown(
    players: List<FeePlayer>,
    selectedPlayer: FeePlayer?,
    enabled: Boolean,
    placeholder: String,
    onSelect: (FeePlayer) -> Unit,
) {
    var query by remember { mutableStateOf(selectedPlayer?.name.orEmpty()) }
    var expanded by remember { mutableStateOf(false) }

    LaunchedEffect(selectedPlayer?.id) {
        query = selectedPlayer?.name.orEmpty()
    }

    Box(modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = query,
            onValueChange = {
                query = it
                expanded = enabled
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = enabled,
            singleLine = true,
            label = { Text("Jugador") },
            placeholder = { Text(placeholder, color = TextMuted) },
            trailingIcon = {
                Icon(
                    Icons.Default.ArrowDropDown,
                    contentDescription = "Buscar jugador",
                    tint = TextMuted
                )
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = TextWhite,
                unfocusedTextColor = TextWhite,
                disabledTextColor = TextMuted,
                focusedBorderColor = NeonGreen,
                unfocusedBorderColor = InputBorder,
                disabledBorderColor = InputBorder,
                focusedLabelColor = NeonGreen,
                unfocusedLabelColor = TextMuted,
                cursorColor = NeonGreen,
                focusedContainerColor = CardBackground,
                unfocusedContainerColor = CardBackground,
                disabledContainerColor = CardBackground,
            )
        )
        DropdownMenu(
            expanded = expanded && enabled,
            onDismissRequest = { expanded = false },
            modifier = Modifier.heightIn(max = 280.dp)
        ) {
            val matchingPlayers = players.filter {
                query.isBlank() || it.name.contains(query.trim(), ignoreCase = true)
            }
            if (matchingPlayers.isEmpty()) {
                DropdownMenuItem(
                    text = {
                        Text(
                            if (players.isEmpty()) "No hay jugadores en esta categoría"
                            else "No se encontraron coincidencias",
                            color = TextMuted
                        )
                    },
                    onClick = { expanded = false },
                    enabled = false
                )
            } else {
                matchingPlayers.forEach { player ->
                    DropdownMenuItem(
                        text = { Text(player.name) },
                        onClick = {
                            query = player.name
                            expanded = false
                            onSelect(player)
                        }
                    )
                }
            }
        }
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
private fun FeeRow(
    monthName: String,
    fee: MonthlyFee?,
    editable: Boolean,
    showSelection: Boolean = false,
    selected: Boolean = false,
    onToggleSelection: () -> Unit = {},
    onEdit: () -> Unit,
) {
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
                .then(
                    if (showSelection && fee?.status == FeeStatus.PENDING && fee.amount > 0.0) {
                        Modifier.clickable(onClick = onToggleSelection)
                    } else if (editable) {
                        Modifier.clickable(onClick = onEdit)
                    } else {
                        Modifier
                    }
                )
                .border(width = 0.5.dp, color = InputBorder)
                .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showSelection) {
            Checkbox(
                checked = selected,
                onCheckedChange = { onToggleSelection() },
                enabled = fee?.status == FeeStatus.PENDING && fee.amount > 0.0,
                colors = CheckboxDefaults.colors(
                    checkedColor = NeonGreen,
                    uncheckedColor = TextMuted,
                    checkmarkColor = DarkBackground,
                    disabledUncheckedColor = InputBorder,
                    disabledCheckedColor = InputBorder
                ),
                modifier = Modifier.width(52.dp)
            )
        }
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
private fun SimulatedPaymentDialog(
    playerName: String,
    selectedFees: List<MonthlyFee>,
    total: Double,
    initialCardholder: String,
    isProcessing: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    var cardholder by remember { mutableStateOf(initialCardholder) }
    var cardNumber by remember { mutableStateOf("") }
    var expiryDigits by remember { mutableStateOf("") }
    var securityCode by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardBackground,
        title = {
            Text("Formulario de pago", color = TextWhite, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 540.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Pago simulado para $playerName", color = TextWhite, fontWeight = FontWeight.SemiBold)
                selectedFees.forEach { fee ->
                    val period = if (fee.month == ANNUAL_ENROLLMENT_MONTH) {
                        "Matrícula anual"
                    } else {
                        spanishMonths[fee.month]
                    }
                    Text(
                        "$period ${fee.year} · S/ ${"%.2f".format(Locale.US, fee.amount)}",
                        color = TextMuted,
                        fontSize = 13.sp
                    )
                }
                Text(
                    "Total: S/ ${"%.2f".format(Locale.US, total)}",
                    color = NeonGreen,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    modifier = Modifier.padding(vertical = 2.dp)
                )
                OutlinedTextField(
                    value = cardholder,
                    onValueChange = { cardholder = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Titular de la tarjeta") },
                    colors = feeFieldColors()
                )
                OutlinedTextField(
                    value = cardNumber.chunked(4).joinToString(" "),
                    onValueChange = { cardNumber = it.filter(Char::isDigit).take(16) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Número de tarjeta de prueba") },
                    placeholder = { Text("16 dígitos") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = feeFieldColors()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = if (expiryDigits.length <= 2) expiryDigits
                        else "${expiryDigits.take(2)}/${expiryDigits.drop(2)}",
                        onValueChange = { expiryDigits = it.filter(Char::isDigit).take(4) },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        label = { Text("Vencimiento") },
                        placeholder = { Text("MM/AA") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = feeFieldColors()
                    )
                    OutlinedTextField(
                        value = securityCode,
                        onValueChange = { securityCode = it.filter(Char::isDigit).take(4) },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        label = { Text("CVV") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        colors = feeFieldColors()
                    )
                }
                Text(
                    "Simulación: no se realizará un cargo real y los datos de tarjeta no se guardarán.",
                    color = TextMuted,
                    fontSize = 12.sp
                )
                error?.let { Text(it, color = ErrorRed, fontSize = 13.sp) }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val month = expiryDigits.take(2).toIntOrNull()
                    when {
                        cardholder.isBlank() -> error = "Ingresa el nombre del titular."
                        cardNumber.length != 16 -> error = "Ingresa los 16 dígitos de la tarjeta de prueba."
                        expiryDigits.length != 4 || month !in 1..12 ->
                            error = "Ingresa un vencimiento válido en formato MM/AA."
                        securityCode.length !in 3..4 -> error = "Ingresa un CVV válido."
                        else -> onConfirm()
                    }
                },
                enabled = !isProcessing,
                colors = ButtonDefaults.buttonColors(containerColor = NeonGreen)
            ) {
                Text(
                    if (isProcessing) "Procesando..." else "Confirmación de Pago",
                    color = DarkBackground,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isProcessing) {
                Text("Cancelar", color = TextMuted)
            }
        }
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
