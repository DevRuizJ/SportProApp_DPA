package com.dpa.sportpro.ui.academy

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.dpa.sportpro.data.model.Academy
import com.dpa.sportpro.data.model.AcademyCategory
import com.dpa.sportpro.data.model.UserProfile
import com.dpa.sportpro.data.model.sortedByCategoryName
import com.dpa.sportpro.data.repository.AcademyRepository
import com.dpa.sportpro.data.repository.FirestoreAcademyService
import com.dpa.sportpro.data.repository.SupabaseStorageRepositoryImpl
import com.dpa.sportpro.ui.theme.CardBackground
import com.dpa.sportpro.ui.theme.DarkBackground
import com.dpa.sportpro.ui.theme.InputBorder
import com.dpa.sportpro.ui.theme.NeonGreen
import com.dpa.sportpro.ui.theme.TextMuted
import com.dpa.sportpro.ui.theme.TextWhite
import java.io.IOException
import java.util.Locale
import java.util.UUID
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.launch

private data class CategoryDraft(
    val name: String = "",
    val id: String = "",
)

private fun categoryDisplayName(draft: CategoryDraft): String =
    "Sub-${draft.name.trim()}"

private fun categorySuffix(name: String): String =
    name.trim().removePrefixIgnoreCase("Sub-").trim()

private fun String.removePrefixIgnoreCase(prefix: String): String =
    if (startsWith(prefix, ignoreCase = true)) drop(prefix.length) else this

@Composable
fun AcademiesScreen(
    onBackClick: () -> Unit,
    canManage: Boolean = false,
) {
    val context = LocalContext.current
    val repository = remember(context) { AcademyRepository.getInstance(context.applicationContext) }
    val firestoreAcademyService = remember { FirestoreAcademyService() }
    val storageRepository = remember { SupabaseStorageRepositoryImpl() }
    val academies by repository.academiesState.collectAsState()
    val availableCoaches by repository.availableCoachesState.collectAsState()
    val repositoryLoadError by repository.loadError.collectAsState()
    var searchQuery by remember { mutableStateOf("") }
    var showCreateDialog by remember { mutableStateOf(false) }
    var successMessage by remember { mutableStateOf<String?>(null) }
    var selectedAcademyId by remember { mutableStateOf<String?>(null) }
    val selectedAcademy = academies.firstOrNull { it.id == selectedAcademyId }

    Surface(modifier = Modifier.fillMaxSize(), color = DarkBackground) {
        if (selectedAcademy != null) {
            AcademyDetailScreen(
                academy = selectedAcademy,
                canManage = canManage,
                coaches = availableCoaches,
                onBack = { selectedAcademyId = null },
                onSave = { updatedAcademy ->
                    firestoreAcademyService.updateAcademy(updatedAcademy)
                    firestoreAcademyService.saveCategoryCoachAssignments(
                        academyId = updatedAcademy.id,
                        categoryCoachIds = updatedAcademy.categories.associate { category ->
                            category.id to category.assignedCoachIds.toSet()
                        }
                    )
                    repository.replaceAcademy(updatedAcademy)
                    successMessage = "Academia ${updatedAcademy.name} actualizada correctamente."
                },
                onUploadImage = { imageUri ->
                    val imageFileName = "academy_${selectedAcademy.id}_${UUID.randomUUID()}.jpg"
                    storageRepository.uploadImage(context, imageUri, imageFileName)
                        ?: throw IOException("No se pudo leer la imagen seleccionada.")
                }
            )
        } else Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Academias",
                        modifier = Modifier.weight(1f),
                        color = TextWhite,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    IconButton(
                        onClick = {},
                        modifier =
                            Modifier.background(CardBackground, RoundedCornerShape(14.dp))
                                .size(48.dp),
                    ) {
                        Icon(
                            Icons.Default.Notifications,
                            contentDescription = "Notificaciones",
                            tint = TextWhite,
                        )
                    }

                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("Buscar academia o equipo...", color = TextMuted) },
                    leadingIcon = {
                        Icon(Icons.Default.Search, contentDescription = null, tint = TextMuted)
                    },
                    shape = RoundedCornerShape(16.dp),
                    colors = academyTextFieldColors(),
                )

                Spacer(modifier = Modifier.height(22.dp))
                repositoryLoadError?.let {
                    Text(it, color = MaterialTheme.colorScheme.error)
                    Spacer(modifier = Modifier.height(8.dp))
                }
                successMessage?.let {
                    Text(it, color = NeonGreen)
                    Spacer(modifier = Modifier.height(8.dp))
                }

                val filteredAcademies =
                    academies.filter {
                        it.name.contains(searchQuery, ignoreCase = true) ||
                            it.categories.any { category ->
                                category.name.contains(searchQuery, ignoreCase = true)
                            }
                    }
                if (filteredAcademies.isEmpty()) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(top = 72.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            Icons.Default.Shield,
                            contentDescription = null,
                            tint = TextMuted,
                            modifier = Modifier.size(48.dp),
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            if (searchQuery.isBlank()) "Aún no hay academias registradas"
                            else "No se encontraron academias",
                            color = TextWhite,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            if (searchQuery.isBlank() && canManage) "Usa + para registrar la primera."
                            else if (searchQuery.isBlank()) "Aún no hay academias disponibles."
                            else "Prueba con otro nombre o categoría.",
                            color = TextMuted,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                } else {
                    Column(
                        modifier =
                            Modifier.fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        filteredAcademies.forEach { academy ->
                            AcademyCard(
                                academy = academy,
                                onClick = if (canManage) {
                                    { selectedAcademyId = academy.id }
                                } else {
                                    null
                                }
                            )
                        }
                    }
                }
            }

            if (canManage) {
                FloatingActionButton(
                    onClick = { showCreateDialog = true },
                    modifier = Modifier.align(Alignment.BottomEnd).padding(end = 24.dp, bottom = 24.dp),
                    containerColor = NeonGreen,
                    contentColor = DarkBackground,
                    shape = CircleShape,
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Registrar academia")
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateAcademyDialog(
            onDismiss = { showCreateDialog = false },
            onSave = { name, selectedImage, venue, description, categories ->
                val imageFileName = "academy_${UUID.randomUUID()}.jpg"
                val imageUrl = storageRepository.uploadImage(
                    context = context,
                    imageUri = selectedImage,
                    fileName = imageFileName
                ) ?: throw IOException("No se pudo leer la imagen seleccionada.")
                val academyId = UUID.randomUUID().toString()
                val academy = Academy(
                    id = academyId,
                    name = name.trim(),
                    shieldUrl = imageUrl,
                    crestUri = imageUrl,
                    venue = venue.trim(),
                    mainVenue = venue.trim(),
                    description = description.trim(),
                    categories = categories
                )
                firestoreAcademyService.saveAcademy(academy)
                successMessage = "Academia ${academy.name} guardada en Firebase."
            },
        )
    }
}

@Composable
private fun AcademyCard(academy: Academy, onClick: (() -> Unit)? = null) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = onClick != null) { onClick?.invoke() },
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = CardBackground),
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier =
                        Modifier.size(62.dp)
                            .background(DarkBackground, RoundedCornerShape(16.dp))
                            .border(1.dp, InputBorder, RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (academy.shieldUrl.isNotBlank()) {
                        AsyncImage(
                            model = academy.shieldUrl,
                            contentDescription = "Escudo de ${academy.name}",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Icon(
                            Icons.Default.Shield,
                            contentDescription = "Escudo",
                            tint = NeonGreen,
                            modifier = Modifier.size(30.dp),
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f).padding(start = 14.dp, end = 8.dp)) {
                    Text(
                        academy.name,
                        color = TextWhite,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        "Sede Principal: ${academy.mainVenue}",
                        color = TextMuted,
                        fontSize = 14.sp,
                        lineHeight = 19.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Box(
                    modifier =
                        Modifier.background(NeonGreen.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        "${academy.categories.size} Categorías",
                        color = NeonGreen,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            if (academy.description.isNotBlank()) {
                Text(
                    academy.description,
                    color = TextMuted,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(InputBorder))
            Text(
                "CATEGORÍAS INSCRITAS",
                color = TextMuted,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 16.dp, bottom = 8.dp),
            )
            academy.categories.sortedByCategoryName().forEach { category ->
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        category.name,
                        color = TextWhite,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (category.assignedCoachNames.isEmpty()) {
                        Text("DT: Sin asignar", color = TextMuted, fontSize = 13.sp)
                    } else {
                        category.assignedCoachNames.forEach { coachName ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    Icons.Default.PersonAdd,
                                    contentDescription = "Director técnico",
                                    tint = TextMuted,
                                    modifier = Modifier.padding(top = 2.dp).size(15.dp),
                                )
                                Text(
                                    "DT: $coachName",
                                    color = TextMuted,
                                    modifier = Modifier.padding(start = 6.dp).weight(1f),
                                    fontSize = 13.sp,
                                    lineHeight = 18.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CoachCategoryAssignmentDialog(
    academy: Academy,
    categoryId: String,
    coaches: List<UserProfile>,
    onDismiss: () -> Unit,
    onAdd: (Set<String>) -> Unit,
) {
    val category = academy.categories.firstOrNull { it.id == categoryId }
    val eligibleCoaches = remember(academy.id, academy.name, coaches) {
        coaches.filter { coach ->
            coach.academyId == academy.id ||
                (coach.academyId.isBlank() &&
                    coach.academyName.equals(academy.name, ignoreCase = true))
        }
    }
    var selectedCoachIds by remember(
        academy.id,
        categoryId,
        eligibleCoaches.map { it.uid }.toSet()
    ) {
        mutableStateOf(
            category?.assignedCoachIds
                ?.toSet()
                ?.intersect(eligibleCoaches.map { it.uid }.toSet())
                .orEmpty()
        )
    }
    var searchQuery by remember(academy.id, categoryId) { mutableStateOf("") }
    var dropdownExpanded by remember { mutableStateOf(false) }
    val filteredCoaches = eligibleCoaches
        .filter { coach ->
            "${coach.names} ${coach.lastNames}".contains(searchQuery.trim(), ignoreCase = true) ||
                coach.email.contains(searchQuery.trim(), ignoreCase = true)
        }
        .filterNot { it.uid in selectedCoachIds }
        .sortedBy { "${it.names} ${it.lastNames}".lowercase(Locale.ROOT) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardBackground,
        title = {
            Text("Añadir entrenador(es)", color = TextWhite, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 500.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Club: ${academy.name}", color = TextMuted, fontSize = 13.sp)
                Text(
                    "Selecciona entrenadores registrados en este club. Los cambios se guardarán al pulsar Guardar cambios en la academia.",
                    color = TextMuted,
                    fontSize = 12.sp
                )
                Text(
                    category?.name.orEmpty(),
                    color = NeonGreen,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                if (eligibleCoaches.isEmpty()) {
                    Text(
                        "No hay entrenadores registrados para este club.",
                        color = TextMuted,
                        fontSize = 13.sp
                    )
                }
                Box {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = {
                            searchQuery = it
                            dropdownExpanded = true
                        },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("Buscar entrenador") },
                        placeholder = { Text("Escribe un nombre") },
                        leadingIcon = {
                            Icon(Icons.Default.Search, contentDescription = null, tint = TextMuted)
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = academyTextFieldColors()
                    )
                    DropdownMenu(
                        expanded = dropdownExpanded && filteredCoaches.isNotEmpty(),
                        onDismissRequest = { dropdownExpanded = false },
                        modifier = Modifier.background(CardBackground)
                    ) {
                        filteredCoaches.forEach { coach ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(
                                            "${coach.names} ${coach.lastNames}".trim(),
                                            color = TextWhite
                                        )
                                        Text(coach.email, color = TextMuted, fontSize = 11.sp)
                                    }
                                },
                                onClick = {
                                    selectedCoachIds = selectedCoachIds + coach.uid
                                    searchQuery = ""
                                    dropdownExpanded = false
                                }
                            )
                        }
                    }
                }
                Text("Entrenadores añadidos", color = TextWhite, fontWeight = FontWeight.SemiBold)
                val selectedCoaches = eligibleCoaches.filter { it.uid in selectedCoachIds }
                if (selectedCoaches.isEmpty()) {
                    Text("Aún no se añadieron entrenadores.", color = TextMuted, fontSize = 12.sp)
                }
                selectedCoaches.forEach { coach ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(DarkBackground, RoundedCornerShape(10.dp))
                            .padding(start = 12.dp, end = 4.dp, top = 7.dp, bottom = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "${coach.names} ${coach.lastNames}".trim(),
                                color = TextWhite,
                                fontSize = 13.sp
                            )
                            if (coach.email.isNotBlank()) {
                                Text(coach.email, color = TextMuted, fontSize = 11.sp)
                            }
                        }
                        TextButton(onClick = { selectedCoachIds = selectedCoachIds - coach.uid }) {
                            Text("Quitar", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
                if (category == null) {
                    Text("No se encontró la categoría seleccionada.", color = TextMuted)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (category != null) onAdd(selectedCoachIds)
                },
                enabled = category != null,
                colors = ButtonDefaults.buttonColors(containerColor = NeonGreen)
            ) {
                Text(
                    "Añadir entrenador(es)",
                    color = DarkBackground,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", color = TextMuted)
            }
        }
    )
}

@Composable
private fun AcademyDetailScreen(
    academy: Academy,
    canManage: Boolean,
    coaches: List<UserProfile>,
    onBack: () -> Unit,
    onSave: suspend (Academy) -> Unit,
    onUploadImage: suspend (Uri) -> String,
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var name by remember(academy.id) { mutableStateOf(academy.name) }
    var venue by remember(academy.id) { mutableStateOf(academy.mainVenue) }
    var description by remember(academy.id) { mutableStateOf(academy.description) }
    var shieldUrl by remember(academy.id) { mutableStateOf(academy.shieldUrl) }
    var imagePreview by remember(academy.id) { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    var coachAssignmentCategoryId by remember(academy.id) { mutableStateOf<String?>(null) }
    var categoryCoachIds by remember(academy.id) {
        mutableStateOf(
            academy.categories.associate { category ->
                category.id to category.assignedCoachIds.toSet()
            }
        )
    }
    val categories = remember(academy.id) {
        mutableStateListOf<CategoryDraft>().apply {
            addAll(
                academy.categories.sortedByCategoryName().map {
                    CategoryDraft(
                        name = categorySuffix(it.name),
                        id = it.id
                    )
                }
            )
        }
    }

    val imagePicker =
        rememberLauncherForActivityResult(contract = ActivityResultContracts.OpenDocument()) {
            uri: Uri? ->
            if (uri != null && canManage && !isSaving) {
                imagePreview = uri.toString()
                errorMessage = null
                successMessage = null
                coroutineScope.launch {
                    isSaving = true
                    try {
                        val uploadedUrl = onUploadImage(uri)
                        onSave(academy.copy(shieldUrl = uploadedUrl, crestUri = uploadedUrl))
                        shieldUrl = uploadedUrl
                        imagePreview = null
                        successMessage = "Escudo actualizado correctamente."
                    } catch (error: IOException) {
                        imagePreview = null
                        errorMessage = error.message ?: "No se pudo subir el escudo."
                    } catch (error: FirebaseFirestoreException) {
                        imagePreview = null
                        errorMessage = "Firebase no pudo guardar el escudo: ${error.message}"
                    } catch (error: IllegalStateException) {
                        imagePreview = null
                        errorMessage = "No se pudo guardar el escudo: ${error.message}"
                    } finally {
                        isSaving = false
                    }
                }
            }
        }

    Surface(modifier = Modifier.fillMaxSize(), color = DarkBackground) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Volver a academias",
                        tint = TextWhite
                    )
                }
                Text(
                    if (canManage) "Editar academia" else "Detalle de academia",
                    modifier = Modifier.weight(1f),
                    color = TextWhite,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = CardBackground)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(124.dp)
                                .background(DarkBackground, RoundedCornerShape(24.dp))
                                .border(1.dp, InputBorder, RoundedCornerShape(24.dp))
                                .clickable(enabled = canManage && !isSaving) {
                                    imagePicker.launch(arrayOf("image/*"))
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            val imageModel = imagePreview ?: shieldUrl
                            if (imageModel.isNotBlank()) {
                                AsyncImage(
                                    model = imageModel,
                                    contentDescription = "Escudo de ${academy.name}",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Icon(
                                    Icons.Default.Shield,
                                    contentDescription = "Sin escudo",
                                    tint = NeonGreen,
                                    modifier = Modifier.size(56.dp)
                                )
                            }
                            if (canManage) {
                                Icon(
                                    Icons.Default.AddAPhoto,
                                    contentDescription = "Cambiar escudo",
                                    tint = DarkBackground,
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(8.dp)
                                        .size(30.dp)
                                        .background(NeonGreen, CircleShape)
                                        .padding(6.dp)
                                )
                            }
                        }
                        if (canManage) {
                            Text(
                                if (isSaving) "Guardando escudo..." else "Toca la imagen para cambiar el escudo",
                                color = TextMuted,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(top = 10.dp)
                            )
                        }
                    }
                }

                if (canManage) {
                    InformationAcademyCard(title = "Información del club") {
                        AcademyInput(name, { name = it; successMessage = null }, "Nombre de academia/club")
                        AcademyInput(venue, { venue = it; successMessage = null }, "Sede principal")
                        AcademyInput(
                            description,
                            { description = it; successMessage = null },
                            "Descripción",
                            singleLine = false
                        )
                    }
                    InformationAcademyCard(title = "Categorías y entrenadores") {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "Categorías",
                                modifier = Modifier.weight(1f),
                                color = TextWhite,
                                fontWeight = FontWeight.SemiBold
                            )
                            TextButton(onClick = {
                                categories.add(CategoryDraft(id = "cat_${UUID.randomUUID()}"))
                                successMessage = null
                            }) {
                                Icon(Icons.Default.Add, contentDescription = null, tint = NeonGreen)
                                Text("Agregar", color = NeonGreen)
                            }
                        }
                        Text(
                            "Cada categoría se registra una sola vez. Puedes añadir varios entrenadores a cada una.",
                            color = TextMuted,
                            fontSize = 12.sp
                        )
                        categories.forEachIndexed { index, category ->
                            val assignedIds = categoryCoachIds[category.id].orEmpty()
                            val assignedNames = assignedIds.mapNotNull { coachId ->
                                coaches.firstOrNull { it.uid == coachId }?.let {
                                    "${it.names} ${it.lastNames}".trim()
                                }
                            }
                            CategoryInput(
                                category = category,
                                canRemove = true,
                                assignedCoachNames = assignedNames,
                                onAddCoach = {
                                    coachAssignmentCategoryId = category.id
                                },
                                onCategoryChange = {
                                    categories[index] = it
                                    successMessage = null
                                },
                                onRemove = {
                                    categories.removeAt(index)
                                    successMessage = null
                                }
                            )
                        }
                    }
                    errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp) }
                    successMessage?.let { Text(it, color = NeonGreen, fontSize = 13.sp) }
                    Button(
                        onClick = {
                            val names = categories.map { categoryDisplayName(it) }
                            val hasDuplicateCategories = names
                                .map { it.trim().lowercase(Locale.ROOT) }
                                .distinct()
                                .size != names.size
                            if (name.isBlank() || venue.isBlank() || description.isBlank() ||
                                categories.isEmpty() || categories.any { it.name.isBlank() } ||
                                hasDuplicateCategories
                            ) {
                                errorMessage = if (hasDuplicateCategories) {
                                    "No puedes registrar dos veces la misma categoría."
                                } else {
                                    "Completa el nombre, la sede, descripción y cada categoría."
                                }
                                successMessage = null
                            } else {
                                val updatedAcademy = academy.copy(
                                    name = name.trim(),
                                    mainVenue = venue.trim(),
                                    venue = venue.trim(),
                                    description = description.trim(),
                                    shieldUrl = shieldUrl,
                                    crestUri = shieldUrl,
                                    categories = categories.map { category ->
                                        val existingCategory =
                                            academy.categories.firstOrNull { it.id == category.id }
                                        AcademyCategory(
                                            id = category.id.ifBlank { "cat_${UUID.randomUUID()}" },
                                            name = categoryDisplayName(category),
                                            coachId = categoryCoachIds[category.id]?.firstOrNull()
                                                ?: existingCategory?.assignedCoachIds?.firstOrNull(),
                                            coachName = categoryCoachIds[category.id]
                                                ?.firstOrNull()
                                                ?.let { coachId ->
                                                    coaches.firstOrNull { it.uid == coachId }
                                                        ?.let { "${it.names} ${it.lastNames}".trim() }
                                                }
                                                ?: existingCategory?.assignedCoachNames?.firstOrNull().orEmpty(),
                                            coachIds = categoryCoachIds[category.id]
                                                ?.toList()
                                                ?: existingCategory?.assignedCoachIds.orEmpty(),
                                            coachNames = categoryCoachIds[category.id]
                                                ?.mapNotNull { coachId ->
                                                    coaches.firstOrNull { it.uid == coachId }?.let {
                                                        "${it.names} ${it.lastNames}".trim()
                                                    }
                                                }
                                                ?: existingCategory?.assignedCoachNames.orEmpty()
                                        )
                                    }
                                )
                                coroutineScope.launch {
                                    isSaving = true
                                    errorMessage = null
                                    successMessage = null
                                    try {
                                        onSave(updatedAcademy)
                                        successMessage = "Información de la academia guardada correctamente."
                                    } catch (error: FirebaseFirestoreException) {
                                        errorMessage = "Firebase no pudo actualizar la academia: ${error.message}"
                                    } catch (error: IllegalStateException) {
                                        errorMessage = "No se pudo actualizar la academia: ${error.message}"
                                    } catch (error: IllegalArgumentException) {
                                        errorMessage = error.message ?: "Revisa las categorías del club."
                                    } finally {
                                        isSaving = false
                                    }
                                }

                            }
                        },
                        enabled = !isSaving,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = NeonGreen)
                    ) {
                        Text(
                            if (isSaving) "Guardando..." else "Guardar cambios",
                            color = DarkBackground,
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else {
                    Text(academy.name, color = TextWhite, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text("Sede principal: ${academy.mainVenue}", color = TextMuted)
                    if (academy.description.isNotBlank()) Text(academy.description, color = TextMuted)
                    academy.categories.sortedByCategoryName().forEach { category ->
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(category.name, color = TextWhite, fontWeight = FontWeight.SemiBold)
                            if (category.assignedCoachNames.isEmpty()) {
                                Text("DT: Sin asignar", color = TextMuted, fontSize = 13.sp)
                            } else {
                                category.assignedCoachNames.forEach { coachName ->
                                    Text("DT: $coachName", color = TextMuted, fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }
            }
            coachAssignmentCategoryId?.let { categoryId ->
                val category = categories.firstOrNull { it.id == categoryId }
                if (category != null) {
                    val academyForDialog = academy.copy(
                        categories = academy.categories.filterNot { it.id == categoryId } +
                            AcademyCategory(
                                id = category.id,
                                name = categoryDisplayName(category),
                                coachIds = categoryCoachIds[categoryId].orEmpty().toList()
                            )
                    )
                    CoachCategoryAssignmentDialog(
                        academy = academyForDialog,
                        categoryId = categoryId,
                        coaches = coaches,
                        onDismiss = { coachAssignmentCategoryId = null },
                        onAdd = { selectedIds ->
                            categoryCoachIds = categoryCoachIds + (categoryId to selectedIds)
                            coachAssignmentCategoryId = null
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun InformationAcademyCard(title: String, content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = CardBackground)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(title, color = TextWhite, fontWeight = FontWeight.Bold)
            content()
        }
    }
}

@Composable
private fun CreateAcademyDialog(
    onDismiss: () -> Unit,
    onSave: suspend (String, Uri, String, String, List<AcademyCategory>) -> Unit,
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var venue by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var crestUri by remember { mutableStateOf("") }
    var formError by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    val categories = remember { mutableStateListOf(CategoryDraft()) }
    val imagePicker =
        rememberLauncherForActivityResult(contract = ActivityResultContracts.OpenDocument()) {
            uri: Uri? ->
            if (uri != null) {
                try {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION,
                    )
                } catch (_: SecurityException) {
                    // The selected image remains available for the current session.
                }
                crestUri = uri.toString()
                formError = null
            }
        }

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        containerColor = CardBackground,
        title = { Text("Registrar academia", color = TextWhite, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier =
                    Modifier.fillMaxWidth()
                        .heightIn(max = 600.dp)
                        .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AcademyInput(name, { name = it }, "Nombre de la academia/club")
                AcademyInput(venue, { venue = it }, "Sede principal")
                AcademyInput(description, { description = it }, "Descripción", singleLine = false)

                OutlinedButtonLike(
                    text = if (crestUri.isBlank()) "Seleccionar escudo" else "Escudo seleccionado",
                    icon = Icons.Default.Image,
                    onClick = { imagePicker.launch(arrayOf("image/*")) },
                )
                Text(
                    "El escudo se subirá a Supabase Storage y su URL quedará guardada en Firebase.",
                    color = TextMuted,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Categorías",
                        modifier = Modifier.weight(1f),
                        color = TextWhite,
                        fontWeight = FontWeight.SemiBold,
                    )
                    TextButton(
                        onClick = {
                            categories.add(CategoryDraft())
                            formError = null
                        },
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(4.dp),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = NeonGreen)
                        Text("Agregar", color = NeonGreen)
                    }
                }
                Text(
                    "Escribe el identificador después de «Sub-». No se permiten categorías repetidas.",
                    color = TextMuted,
                    fontSize = 12.sp
                )

                categories.forEachIndexed { index, category ->
                    CategoryInput(
                        category = category,
                        canRemove = categories.size > 1,
                        assignedCoachNames = emptyList(),
                        onCategoryChange = { categories[index] = it },
                        onRemove = { categories.removeAt(index) },
                    )
                }

                formError?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val completeCategories = categories.mapIndexed { index, category ->
                        AcademyCategory(
                            id = "cat_${UUID.randomUUID()}_$index",
                            name = categoryDisplayName(category)
                        )
                    }
                    val hasDuplicateCategories = completeCategories
                        .map { it.name.trim().lowercase(Locale.ROOT) }
                        .distinct()
                        .size != completeCategories.size
                    val hasValidInput =
                        name.isNotBlank() &&
                            venue.isNotBlank() &&
                            description.isNotBlank() &&
                            crestUri.isNotBlank() &&
                            completeCategories.isNotEmpty() &&
                            completeCategories.all { it.name.removePrefixIgnoreCase("Sub-").isNotBlank() } &&
                            !hasDuplicateCategories
                    if (hasValidInput) {
                        val selectedImage = Uri.parse(crestUri)
                        coroutineScope.launch {
                            isSaving = true
                            formError = null
                            try {
                                onSave(
                                    name,
                                    selectedImage,
                                    venue,
                                    description,
                                    completeCategories
                                )
                                onDismiss()
                            } catch (error: IOException) {
                                formError = error.message
                                    ?: "No se pudo subir el escudo a Supabase."
                            } catch (error: FirebaseFirestoreException) {
                                formError = "Firebase no guardó la academia: ${error.message}"
                            } catch (error: IllegalStateException) {
                                formError = "Firebase no está inicializado: ${error.message}"
                            } catch (error: IllegalArgumentException) {
                                formError = error.message ?: "Revisa las categorías de la academia."
                            } finally {
                                isSaving = false
                            }
                        }
                    } else {
                        formError = if (hasDuplicateCategories) {
                            "No puedes registrar dos veces la misma categoría."
                        } else {
                            "Completa los datos, selecciona el escudo e ingresa cada categoría."
                        }
                    }
                },
                enabled = !isSaving,
                colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
            ) {
                Text(
                    if (isSaving) "Guardando..." else "Guardar academia",
                    color = DarkBackground
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSaving) {
                Text("Cancelar", color = TextMuted)
            }
        },
    )
}

@Composable
private fun CategoryInput(
    category: CategoryDraft,
    canRemove: Boolean,
    assignedCoachNames: List<String> = emptyList(),
    onAddCoach: (() -> Unit)? = null,
    onCategoryChange: (CategoryDraft) -> Unit,
    onRemove: () -> Unit,
) {
    Column(
        modifier =
            Modifier.fillMaxWidth()
                .background(DarkBackground, RoundedCornerShape(12.dp))
                .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Sub-",
                color = TextWhite,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(end = 4.dp)
            )
            OutlinedTextField(
                value = categorySuffix(category.name),
                onValueChange = { onCategoryChange(category.copy(name = categorySuffix(it))) },
                modifier = Modifier.weight(1f),
                singleLine = true,
                label = { Text("Número o identificador") },
                placeholder = { Text("Ej. 10") },
                colors = academyTextFieldColors(),
            )
            if (onAddCoach != null) {
                TextButton(
                    onClick = onAddCoach,
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        horizontal = 4.dp,
                        vertical = 0.dp
                    )
                ) {
                    Icon(
                        Icons.Default.PersonAdd,
                        contentDescription = "Añadir entrenador a ${categoryDisplayName(category)}",
                        tint = NeonGreen,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        "Add DT",
                        color = NeonGreen,
                        fontSize = 10.sp
                    )
                }
            }
        }
        if (onAddCoach != null) {
            if (assignedCoachNames.isEmpty()) {
                Text("Sin entrenadores", color = TextMuted, fontSize = 11.sp)
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(start = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    assignedCoachNames.forEach { coachName ->
                        Text(
                            "• $coachName",
                            color = TextWhite,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            if (canRemove) {
                TextButton(onClick = onRemove) { Text("Quitar", color = TextMuted) }
            }
        }
    }
}

@Composable
private fun AcademyInput(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    singleLine: Boolean = true,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(label) },
        singleLine = singleLine,
        minLines = if (singleLine) 1 else 3,
        colors = academyTextFieldColors(),
    )
}

@Composable
private fun OutlinedButtonLike(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .border(1.dp, InputBorder, RoundedCornerShape(12.dp))
                .clickable(onClick = onClick)
                .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = NeonGreen, modifier = Modifier.size(20.dp))
        Text(
            text,
            color = TextWhite,
            modifier = Modifier.padding(start = 10.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun academyTextFieldColors() =
    OutlinedTextFieldDefaults.colors(
        focusedTextColor = TextWhite,
        unfocusedTextColor = TextWhite,
        focusedBorderColor = NeonGreen,
        unfocusedBorderColor = InputBorder,
        focusedLabelColor = NeonGreen,
        unfocusedLabelColor = TextMuted,
        cursorColor = NeonGreen,
        focusedContainerColor = CardBackground,
        unfocusedContainerColor = CardBackground,
    )
