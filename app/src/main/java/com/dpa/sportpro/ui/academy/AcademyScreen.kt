package com.dpa.sportpro.ui.academy

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Domain
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dpa.sportpro.ui.components.SportProInputField
import com.dpa.sportpro.data.model.sortedByCategoryName
import com.dpa.sportpro.ui.theme.CardBackground
import com.dpa.sportpro.ui.theme.DarkBackground
import com.dpa.sportpro.ui.theme.InputBorder
import com.dpa.sportpro.ui.theme.NeonGreen
import com.dpa.sportpro.ui.theme.TextMuted
import com.dpa.sportpro.ui.theme.TextPlaceholder
import com.dpa.sportpro.ui.theme.TextWhite

@Composable
fun AcademyScreen(
    viewModel: AcademyViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    var isCoachDropdownExpanded by remember { mutableStateOf(false) }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = DarkBackground
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp)
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "Gestión de Academias",
                color = TextWhite,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Registra clubes, define categorías y asigna Directores Técnicos.",
                color = TextMuted,
                fontSize = 14.sp
            )

            Spacer(modifier = Modifier.height(24.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = CardBackground)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "Registrar Nueva Academia",
                        color = NeonGreen,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    SportProInputField(
                        label = "Nombre de la Academia / Club",
                        value = uiState.academyName,
                        onValueChange = viewModel::onAcademyNameChanged,
                        placeholder = "Ej. SportPro FC",
                        errorMessage = uiState.nameError
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    SportProInputField(
                        label = "URL Escudo (Supabase Storage)",
                        value = uiState.shieldUrl,
                        onValueChange = viewModel::onShieldUrlChanged,
                        placeholder = "https://hlbqygympxnckahjnqkp.supabase.co/storage/v1/object/public/SportProIMG/escudo.png"
                    )

                    val context = androidx.compose.ui.platform.LocalContext.current
                    val shieldImageLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
                        contract = androidx.activity.result.contract.ActivityResultContracts.GetContent()
                    ) { uri ->
                        if (uri != null) {
                            viewModel.uploadShieldImage(context, uri)
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Button(
                        onClick = { shieldImageLauncher.launch("image/*") },
                        enabled = !uiState.isUploadingImage && !uiState.isSaving,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = DarkBackground)
                    ) {
                        Text(
                            if (uiState.isUploadingImage) "Subiendo imagen..." else "Subir Escudo a Supabase Storage",
                            color = NeonGreen,
                            fontSize = 13.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    SportProInputField(
                        label = "Sede Principal",
                        value = uiState.mainVenue,
                        onValueChange = viewModel::onMainVenueChanged,
                        placeholder = "Ej. Sede Central Lima Norte",
                        errorMessage = uiState.venueError
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    SportProInputField(
                        label = "Descripción",
                        value = uiState.description,
                        onValueChange = viewModel::onDescriptionChanged,
                        placeholder = "Descripción del club o academia..."
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    Button(
                        onClick = { viewModel.registerAcademy() },
                        enabled = !uiState.isSaving && !uiState.isUploadingImage,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = NeonGreen)
                    ) {
                        Text(
                            text = if (uiState.isSaving) "Guardando..." else "Guardar Academia",
                            color = DarkBackground,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            Text(
                text = "Academias y Categorías Registradas",
                color = TextWhite,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(14.dp))

            uiState.academies.forEach { academy ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = CardBackground)
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .background(DarkBackground, CircleShape)
                                        .border(1.dp, NeonGreen, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Domain,
                                        contentDescription = null,
                                        tint = NeonGreen,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                Column(modifier = Modifier.padding(start = 12.dp)) {
                                    Text(
                                        text = academy.name,
                                        color = TextWhite,
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.LocationOn,
                                            contentDescription = null,
                                            tint = TextMuted,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = academy.mainVenue,
                                            color = TextMuted,
                                            fontSize = 12.sp,
                                            modifier = Modifier.padding(start = 2.dp)
                                        )
                                    }
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Button(
                                    onClick = { viewModel.openAddCategoryDialog(academy) },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = NeonGreen.copy(alpha = 0.2f)
                                    )
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = "Agregar Categoría",
                                        tint = NeonGreen,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = " Categoría",
                                        color = NeonGreen,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Button(
                                    onClick = { viewModel.openCoachAssignmentDialog(academy) },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = NeonGreen.copy(alpha = 0.2f)
                                    )
                                ) {
                                    Text(
                                        text = "Asignar DT",
                                        color = NeonGreen,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        if (academy.categories.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = "Categorías y Directores Técnicos:",
                                color = TextMuted,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Spacer(modifier = Modifier.height(8.dp))

                            academy.categories.sortedByCategoryName().forEach { category ->
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 6.dp)
                                        .background(DarkBackground, RoundedCornerShape(10.dp))
                                        .border(1.dp, InputBorder, RoundedCornerShape(10.dp))
                                        .padding(horizontal = 14.dp, vertical = 10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Default.Group,
                                                contentDescription = null,
                                                tint = NeonGreen,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = category.name,
                                                color = TextWhite,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(start = 8.dp)
                                            )
                                        }

                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Default.Person,
                                                contentDescription = null,
                                                tint = TextMuted,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = category.assignedCoachNames.joinToString()
                                                    .ifBlank { "Sin DT asignado" },
                                                color = if (category.assignedCoachNames.isNotEmpty()) NeonGreen else TextMuted,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Medium,
                                                modifier = Modifier.padding(start = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (uiState.showAddCategoryDialog) {
        AlertDialog(
            onDismissRequest = { viewModel.closeAddCategoryDialog() },
            containerColor = CardBackground,
            title = {
                Text(
                    text = "Nueva Categoría (${uiState.selectedAcademyForCategory?.name})",
                    color = TextWhite,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            },
            text = {
                Column {
                    SportProInputField(
                        label = "Nombre de Categoría",
                        value = uiState.newCategoryName,
                        onValueChange = viewModel::onNewCategoryNameChanged,
                        placeholder = "Ej. Sub-12, Sub-15, Primera",
                        errorMessage = uiState.categoryError
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = "Guarda la categoría y luego usa «Asignar DT» para seleccionar un entrenador y asignarle una o varias categorías del club.",
                        color = TextMuted,
                        fontSize = 13.sp
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.addCategoryToAcademy() },
                    enabled = !uiState.isSaving,
                    colors = ButtonDefaults.buttonColors(containerColor = NeonGreen)
                ) {
                Text(
                    if (uiState.isSaving) "Guardando..." else "Guardar Categoría",
                    color = DarkBackground,
                    fontWeight = FontWeight.Bold
                )
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.closeAddCategoryDialog() }) {
                    Text("Cancelar", color = TextMuted)
                }
            }
        )
    }

    if (uiState.showCoachAssignmentDialog) {
        var coachDropdownExpanded by remember { mutableStateOf(false) }
        val targetAcademy = uiState.selectedAcademyForCoachAssignment
        val selectedCoach = uiState.selectedCoach
        AlertDialog(
            onDismissRequest = {
                if (!uiState.isSaving) viewModel.closeCoachAssignmentDialog()
            },
            containerColor = CardBackground,
            title = {
                Text(
                    text = "Asignar entrenador",
                    color = TextWhite,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Club: ${targetAcademy?.name.orEmpty()}",
                        color = TextMuted,
                        fontSize = 13.sp
                    )
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .background(DarkBackground, RoundedCornerShape(12.dp))
                                .border(1.dp, InputBorder, RoundedCornerShape(12.dp))
                                .clickable {
                                    if (uiState.availableCoaches.isNotEmpty()) {
                                        coachDropdownExpanded = true
                                    }
                                }
                                .padding(horizontal = 14.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Text(
                                text = selectedCoach?.let {
                                    "${it.names} ${it.lastNames}"
                                } ?: if (uiState.availableCoaches.isEmpty()) {
                                    "No hay entrenadores registrados"
                                } else {
                                    "Seleccionar entrenador..."
                                },
                                color = if (selectedCoach != null) TextWhite else TextPlaceholder,
                                fontSize = 14.sp
                            )
                        }
                        DropdownMenu(
                            expanded = coachDropdownExpanded,
                            onDismissRequest = { coachDropdownExpanded = false },
                            modifier = Modifier.background(CardBackground)
                        ) {
                            uiState.availableCoaches.forEach { coach ->
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(
                                                "${coach.names} ${coach.lastNames}",
                                                color = TextWhite
                                            )
                                            Text(
                                                if (coach.academyName.isBlank()) {
                                                    coach.email
                                                } else {
                                                    "${coach.academyName} · ${coach.email}"
                                                },
                                                color = TextMuted,
                                                fontSize = 11.sp
                                            )
                                        }
                                    },
                                    onClick = {
                                        viewModel.onCoachSelected(coach)
                                        coachDropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    if (selectedCoach != null &&
                        selectedCoach.academyId.isNotBlank() &&
                        selectedCoach.academyId != targetAcademy?.id
                    ) {
                        Text(
                            "Este entrenador será trasladado desde ${selectedCoach.academyName.ifBlank { "otro club" }}. Sus asignaciones anteriores se limpiarán.",
                            color = NeonGreen,
                            fontSize = 12.sp
                        )
                    }

                    Text(
                        "Selecciona todas las categorías que impartirá:",
                        color = TextMuted,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                    targetAcademy?.categories.orEmpty().forEach { category ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = selectedCoach != null) {
                                    viewModel.toggleCoachCategory(category.id)
                                }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = category.id in uiState.selectedCoachCategoryIds,
                                onCheckedChange = {
                                    viewModel.toggleCoachCategory(category.id)
                                },
                                enabled = selectedCoach != null,
                                colors = CheckboxDefaults.colors(
                                    checkedColor = NeonGreen,
                                    uncheckedColor = TextMuted,
                                    checkmarkColor = DarkBackground
                                )
                            )
                            Column {
                                Text(category.name, color = TextWhite, fontSize = 14.sp)
                                if (category.assignedCoachNames.isNotEmpty() &&
                                    selectedCoach?.uid !in category.assignedCoachIds
                                ) {
                                    Text(
                                        "Actualmente: ${category.assignedCoachNames.joinToString()}",
                                        color = TextMuted,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                    }
                    if (targetAcademy?.categories.isNullOrEmpty()) {
                        Text(
                            "Primero registra las categorías de este club.",
                            color = TextMuted,
                            fontSize = 13.sp
                        )
                    }
                    uiState.categoryError?.let {
                        Text(it, color = com.dpa.sportpro.ui.theme.ErrorRed, fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.assignCoachToCategories() },
                    enabled = !uiState.isSaving &&
                        selectedCoach != null &&
                        uiState.selectedCoachCategoryIds.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = NeonGreen)
                ) {
                    Text(
                        if (uiState.isSaving) "Guardando..." else "Guardar asignación",
                        color = DarkBackground,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { viewModel.closeCoachAssignmentDialog() },
                    enabled = !uiState.isSaving
                ) {
                    Text("Cancelar", color = TextMuted)
                }
            }
        )
    }

    uiState.successMessage?.let { message ->
        AlertDialog(
            onDismissRequest = { viewModel.dismissSuccessMessage() },
            containerColor = CardBackground,
            title = {
                Text("Operación Exitosa", color = NeonGreen, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(message, color = TextWhite)
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.dismissSuccessMessage() },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonGreen)
                ) {
                    Text("Aceptar", color = DarkBackground, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    uiState.errorMessage?.let { message ->
        AlertDialog(
            onDismissRequest = { viewModel.dismissErrorMessage() },
            containerColor = CardBackground,
            title = {
                Text("No se pudo completar", color = NeonGreen, fontWeight = FontWeight.Bold)
            },
            text = { Text(message, color = TextWhite) },
            confirmButton = {
                Button(
                    onClick = { viewModel.dismissErrorMessage() },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonGreen)
                ) {
                    Text("Aceptar", color = DarkBackground, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}
