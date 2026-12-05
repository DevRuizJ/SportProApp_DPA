package com.dpa.sportpro.ui.coach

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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ChevronRight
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import com.dpa.sportpro.data.model.Academy
import com.dpa.sportpro.data.model.UserProfile
import com.dpa.sportpro.data.model.sortedByCategoryName
import com.dpa.sportpro.data.repository.AcademyRepository
import com.dpa.sportpro.data.repository.FirestoreAcademyService
import com.dpa.sportpro.ui.theme.CardBackground
import com.dpa.sportpro.ui.theme.DarkBackground
import com.dpa.sportpro.ui.theme.ErrorRed
import com.dpa.sportpro.ui.theme.InputBorder
import com.dpa.sportpro.ui.theme.NeonGreen
import com.dpa.sportpro.ui.theme.TextMuted
import com.dpa.sportpro.ui.theme.TextWhite
import com.dpa.sportpro.ui.components.SportProInputField
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun CoachTechnicalProfilesScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current
    val academyRepository = remember(context) {
        AcademyRepository.getInstance(context.applicationContext)
    }
    val firestoreAcademyService = remember { FirestoreAcademyService() }
    val academies by academyRepository.academiesState.collectAsState()
    val coaches by academyRepository.availableCoachesState.collectAsState()
    val isLoading by academyRepository.isLoading.collectAsState()
    val repositoryError by academyRepository.loadError.collectAsState()
    val coroutineScope = rememberCoroutineScope()

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategoryFilter by remember { mutableStateOf("Todas") }
    var selectedCoachId by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }

    val selectedCoach = coaches.firstOrNull { it.uid == selectedCoachId }
    val categoryFilters = listOf("Todas") + academies
        .flatMap { academy -> academy.categories.map { it.name } }
        .distinctBy { it.lowercase(Locale.ROOT) }
        .sortedBy { it.lowercase(Locale.ROOT) }
    val filteredCoaches = coaches
        .filter { coach ->
            val fullName = "${coach.names} ${coach.lastNames}"
            val matchesSearch = fullName.contains(searchQuery.trim(), ignoreCase = true) ||
                coach.email.contains(searchQuery.trim(), ignoreCase = true) ||
                coach.academyName.contains(searchQuery.trim(), ignoreCase = true)
            val matchesCategory = selectedCategoryFilter == "Todas" ||
                academies.firstOrNull { it.id == coach.academyId }
                    ?.categories
                    ?.any { category ->
                        category.name.equals(selectedCategoryFilter, ignoreCase = true) &&
                            coach.uid in category.assignedCoachIds
                    } == true
            matchesSearch && matchesCategory
        }
        .sortedBy { "${it.names} ${it.lastNames}".lowercase(Locale.ROOT) }

    selectedCoach?.let { coach ->
        CoachDetailScreen(
            coach = coach,
            academies = academies,
            isSaving = isSaving,
            errorMessage = errorMessage,
            successMessage = successMessage,
            onBack = {
                selectedCoachId = null
                errorMessage = null
                successMessage = null
            },
            onSave = { names, lastNames, academyId, categoryIds ->
                coroutineScope.launch {
                    isSaving = true
                    errorMessage = null
                    successMessage = null
                    try {
                        firestoreAcademyService.updateCoachProfileAndCategories(
                            coachId = coach.uid,
                            names = names,
                            lastNames = lastNames,
                            academyId = academyId,
                            categoryIds = categoryIds
                        )
                        successMessage =
                            "Ficha de ${names.trim()} ${lastNames.trim()} guardada correctamente."
                    } catch (error: FirebaseFirestoreException) {
                        errorMessage = "Firebase no pudo actualizar la ficha: ${error.message}"
                    } catch (error: IllegalArgumentException) {
                        errorMessage = error.message ?: "Revisa los datos del entrenador."
                    } catch (error: IllegalStateException) {
                        errorMessage = error.message ?: "No se pudo actualizar la ficha."
                    } finally {
                        isSaving = false
                    }
                }
            }
        )
        return
    }

    Surface(modifier = Modifier.fillMaxSize(), color = DarkBackground) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBackClick) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Volver",
                        tint = TextWhite
                    )
                }
                Column {
                    Text(
                        "Plantilla de Entrenadores",
                        color = TextWhite,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            SportProInputField(
                label = "Buscar entrenador",
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = "Buscar por nombre, correo o club..."
            )

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                categoryFilters.forEach { categoryName ->
                    val isSelected = selectedCategoryFilter == categoryName
                    Box(
                        modifier = Modifier
                            .background(CardBackground, RoundedCornerShape(20.dp))
                            .border(
                                width = if (isSelected) 1.5.dp else 0.dp,
                                color = if (isSelected) NeonGreen else CardBackground,
                                shape = RoundedCornerShape(20.dp)
                            )
                            .clickable { selectedCategoryFilter = categoryName }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(
                            categoryName,
                            color = if (isSelected) NeonGreen else TextMuted,
                            fontSize = 13.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1
                        )
                    }
                }
            }

            if (isLoading && coaches.isEmpty()) {
                Text("Cargando entrenadores...", color = TextMuted)
            }
            repositoryError?.let { Text(it, color = ErrorRed, fontSize = 13.sp) }
            errorMessage?.let { Text(it, color = ErrorRed, fontSize = 13.sp) }
            successMessage?.let { Text(it, color = NeonGreen, fontSize = 13.sp) }

            if (filteredCoaches.isEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = CardBackground),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text(
                        if (coaches.isEmpty()) "No hay entrenadores registrados."
                        else "No se encontraron entrenadores con esa búsqueda.",
                        color = TextMuted,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            } else {
                Text(
                    "Entrenadores (${filteredCoaches.size})",
                    color = TextMuted,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                filteredCoaches.forEach { coach ->
                    CoachSummaryCard(
                        coach = coach,
                        selected = coach.uid == selectedCoachId,
                        academies = academies,
                        onClick = {
                            selectedCoachId = coach.uid
                            errorMessage = null
                            successMessage = null
                        }
                    )
                }
            }

        }
    }
}

@Composable
private fun CoachSummaryCard(
    coach: UserProfile,
    selected: Boolean,
    academies: List<Academy>,
    onClick: () -> Unit,
) {
    val academyName = academies.firstOrNull { it.id == coach.academyId }?.name
        ?: coach.academyName.ifBlank { "Club sin asignar" }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) NeonGreen.copy(alpha = 0.12f) else CardBackground
        ),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = if (selected) NeonGreen else CardBackground,
                    shape = RoundedCornerShape(16.dp)
                )
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(60.dp)
                    .background(DarkBackground, CircleShape)
                    .border(1.dp, InputBorder, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Person, contentDescription = null, tint = NeonGreen)
            }
            Column(
                modifier = Modifier.weight(1f).padding(start = 14.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    "${coach.names} ${coach.lastNames}".trim(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = TextWhite,
                    fontWeight = FontWeight.Bold
                )
                Text(academyName, color = NeonGreen, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val assignedCategories = academies
                    .firstOrNull { it.id == coach.academyId }
                    ?.categories
                    ?.filter { coach.uid in it.assignedCoachIds }
                    ?.map { it.name }
                    .orEmpty()
                Text(
                    "Categorías: ${assignedCategories.joinToString().ifBlank { "Sin asignar" }}",
                    color = TextMuted,
                    fontSize = 12.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                Icons.Default.ChevronRight,
                contentDescription = "Editar ficha",
                tint = NeonGreen,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
private fun CoachDetailScreen(
    coach: UserProfile,
    academies: List<Academy>,
    isSaving: Boolean,
    errorMessage: String?,
    successMessage: String?,
    onBack: () -> Unit,
    onSave: (String, String, String, Set<String>) -> Unit,
) {
    var names by remember(coach.uid) { mutableStateOf(coach.names) }
    var lastNames by remember(coach.uid) { mutableStateOf(coach.lastNames) }
    var academyId by remember(coach.uid) {
        mutableStateOf(
            academies.firstOrNull { it.id == coach.academyId }?.id
                ?: academies.firstOrNull {
                    it.name.equals(coach.academyName, ignoreCase = true)
                }?.id.orEmpty()
        )
    }
    var selectedCategoryIds by remember(coach.uid, academyId, academies) {
        mutableStateOf(
            academies.firstOrNull { it.id == academyId }
                ?.categories
                ?.filter { coach.uid in it.assignedCoachIds }
                ?.map { it.id }
                ?.toSet()
                .orEmpty()
        )
    }
    var academyMenuExpanded by remember { mutableStateOf(false) }
    val selectedAcademy = academies.firstOrNull { it.id == academyId }

    Surface(modifier = Modifier.fillMaxSize(), color = DarkBackground) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Volver a plantilla de entrenadores",
                        tint = TextWhite
                    )
                }
                Column {
                    Text(
                        "Ficha del entrenador",
                        color = TextWhite,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "${coach.names} ${coach.lastNames}".trim(),
                        color = TextMuted,
                        fontSize = 13.sp
                    )
                }
            }
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = CardBackground),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Datos personales", color = NeonGreen, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    errorMessage?.let { Text(it, color = ErrorRed, fontSize = 13.sp) }
                    successMessage?.let { Text(it, color = NeonGreen, fontSize = 13.sp) }
            OutlinedTextField(
                value = names,
                onValueChange = { names = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("Nombres") },
                colors = coachFieldColors()
            )
            OutlinedTextField(
                value = lastNames,
                onValueChange = { lastNames = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("Apellidos") },
                colors = coachFieldColors()
            )
            OutlinedTextField(
                value = coach.email,
                onValueChange = {},
                modifier = Modifier.fillMaxWidth(),
                enabled = false,
                singleLine = true,
                label = { Text("Correo de acceso") },
                colors = coachFieldColors()
            )
            Box {
                OutlinedTextField(
                    value = selectedAcademy?.name.orEmpty(),
                    onValueChange = {},
                    modifier = Modifier.fillMaxWidth().clickable { academyMenuExpanded = true },
                    readOnly = true,
                    singleLine = true,
                    label = { Text("Club") },
                    placeholder = { Text("Selecciona el club") },
                    colors = coachFieldColors()
                )
                Box(
                    Modifier
                        .matchParentSize()
                        .clickable { academyMenuExpanded = true }
                )
                DropdownMenu(
                    expanded = academyMenuExpanded,
                    onDismissRequest = { academyMenuExpanded = false }
                ) {
                    academies.sortedBy { it.name.lowercase(Locale.ROOT) }.forEach { academy ->
                        DropdownMenuItem(
                            text = { Text(academy.name) },
                            onClick = {
                                academyId = academy.id
                                selectedCategoryIds = emptySet()
                                academyMenuExpanded = false
                            }
                        )
                    }
                }
            }

            Text("Categorías que enseña", color = TextWhite, fontWeight = FontWeight.SemiBold)
            val categories = selectedAcademy?.categories?.sortedByCategoryName().orEmpty()
            if (categories.isEmpty()) {
                Text("El club seleccionado no tiene categorías registradas.", color = TextMuted)
            } else {
                categories.forEach { category ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                selectedCategoryIds =
                                    if (category.id in selectedCategoryIds) {
                                        selectedCategoryIds - category.id
                                    } else {
                                        selectedCategoryIds + category.id
                                    }
                            },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = category.id in selectedCategoryIds,
                            onCheckedChange = { checked ->
                                selectedCategoryIds =
                                    if (checked) selectedCategoryIds + category.id
                                    else selectedCategoryIds - category.id
                            },
                            colors = CheckboxDefaults.colors(
                                checkedColor = NeonGreen,
                                uncheckedColor = TextMuted,
                                checkmarkColor = DarkBackground
                            )
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(category.name, color = TextWhite)
                            val otherCoaches = category.assignedCoachNames
                                .filterNot { it.equals("${coach.names} ${coach.lastNames}".trim(), true) }
                            if (otherCoaches.isNotEmpty()) {
                                Text(
                                    "También: ${otherCoaches.joinToString()}",
                                    color = TextMuted,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
            }
            Button(
                onClick = {
                    onSave(names, lastNames, academyId, selectedCategoryIds)
                },
                enabled = !isSaving && names.isNotBlank() && lastNames.isNotBlank() &&
                    academyId.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    if (isSaving) "Guardando..." else "Guardar cambios",
                    color = DarkBackground,
                    fontWeight = FontWeight.Bold
                )
            }
        }
            }
        }
    }
}

@Composable
private fun coachFieldColors() =
    OutlinedTextFieldDefaults.colors(
        focusedTextColor = TextWhite,
        unfocusedTextColor = TextWhite,
        disabledTextColor = TextMuted,
        focusedBorderColor = NeonGreen,
        unfocusedBorderColor = InputBorder,
        focusedLabelColor = NeonGreen,
        unfocusedLabelColor = TextMuted,
        cursorColor = NeonGreen,
        focusedContainerColor = CardBackground,
        unfocusedContainerColor = CardBackground,
        disabledContainerColor = CardBackground,
    )
