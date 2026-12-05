package com.dpa.sportpro.ui.player

import android.app.DatePickerDialog
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dpa.sportpro.data.model.PlayerAttendanceRecord
import com.dpa.sportpro.data.model.LinkedPlayer
import com.dpa.sportpro.data.model.Academy
import com.dpa.sportpro.data.model.PlayerTechnicalProfile
import com.dpa.sportpro.data.model.RegisteredPlayer
import com.dpa.sportpro.data.repository.AcademyRepository
import com.dpa.sportpro.data.repository.AttendanceRepository
import com.dpa.sportpro.data.repository.FamilyLinkRepository
import com.dpa.sportpro.data.repository.FirestorePlayerService
import com.dpa.sportpro.data.repository.PlayerTechnicalProfileRepository
import com.dpa.sportpro.data.repository.SupabaseStorageRepositoryImpl
import com.google.firebase.FirebaseException
import com.dpa.sportpro.model.UserRole
import com.dpa.sportpro.ui.components.SportProInputField
import com.dpa.sportpro.ui.components.AcademySelector
import com.dpa.sportpro.ui.components.RegistrationCategorySelector
import com.dpa.sportpro.ui.theme.CardBackground
import com.dpa.sportpro.ui.theme.DarkBackground
import com.dpa.sportpro.ui.theme.ErrorRed
import com.dpa.sportpro.ui.theme.InputBorder
import com.dpa.sportpro.ui.theme.NeonGreen
import com.dpa.sportpro.ui.theme.TextMuted
import com.dpa.sportpro.ui.theme.TextWhite
import coil.compose.AsyncImage
import coil.compose.AsyncImagePainter
import java.io.IOException
import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

private val positionOptions =
    listOf("Arquero", "Defensa central", "Lateral", "Mediocampista", "Extremo", "Delantero")
private val dominantFootOptions = listOf("Derecha (Diestro)", "Izquierda (Zurdo)", "Ambas (Ambidiestro)")
private val emergencyRelationshipOptions = listOf("Madre", "Padre", "Tutor", "Otro")

@Composable
fun PlayerTechnicalProfileScreen(
    viewerRole: UserRole,
    viewerId: String,
    viewerName: String,
    onBackClick: () -> Unit,
) {
    if (viewerRole == UserRole.PARENT) {
        ParentLinkedPlayersScreen(
            viewerId = viewerId,
            onBackClick = onBackClick
        )
        return
    }
    if (viewerRole == UserRole.ADMIN) {
        AdminPlayerRosterScreen(onBackClick = onBackClick)
        return
    }
    if (viewerRole == UserRole.PLAYER) {
        PlayerOwnTechnicalProfileScreen(
            playerId = viewerId,
            onBackClick = onBackClick
        )
        return
    }

    val context = LocalContext.current
    val academyRepository = remember(context) {
        AcademyRepository.getInstance(context.applicationContext)
    }
    val profileRepository = remember(context) { PlayerTechnicalProfileRepository(context.applicationContext) }
    val attendanceRepository = remember(context) { AttendanceRepository(context.applicationContext) }
    val storageRepository = remember { SupabaseStorageRepositoryImpl() }
    val firestorePlayerService = remember { FirestorePlayerService() }

    var selectedPlayerProfile by remember { mutableStateOf<PlayerTechnicalProfile?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategoryFilter by remember { mutableStateOf("Todas") }

    Surface(modifier = Modifier.fillMaxSize(), color = DarkBackground) {
        if (selectedPlayerProfile == null) {
            PlayerRosterListView(
                playerProfiles = profileRepository.playerProfiles,
                searchQuery = searchQuery,
                onSearchQueryChanged = { searchQuery = it },
                selectedCategoryFilter = selectedCategoryFilter,
                onCategoryFilterSelected = { selectedCategoryFilter = it },
                onPlayerSelected = { selectedPlayerProfile = it },
                onBackClick = onBackClick
            )
        } else {
            val activeProfile = selectedPlayerProfile!!
            val playerAttendance = attendanceRepository.records
                .filter { it.playerId == activeProfile.id || it.playerId == "player_mateo" }
                .sortedByDescending { it.sessionDate }

            val isAssignedCoach = viewerRole == UserRole.COACH &&
                    academyRepository.academies.any { academy ->
                        val belongsToPlayerAcademy = academy.id == activeProfile.academyId ||
                            (activeProfile.academyId.isBlank() &&
                                academy.name.equals(activeProfile.academyName, ignoreCase = true))
                        academy.categories.any { category ->
                            belongsToPlayerAcademy &&
                                category.name.equals(activeProfile.category, ignoreCase = true) &&
                                (viewerId in category.assignedCoachIds ||
                                    (category.assignedCoachIds.isEmpty() &&
                                        category.coachName.equals(viewerName.trim(), ignoreCase = true)))
                        }
                    }

            val canViewPrivateData = viewerRole == UserRole.ADMIN || isAssignedCoach
            val canManageProfile = viewerRole == UserRole.ADMIN || isAssignedCoach

            SinglePlayerDetailView(
                profile = activeProfile,
                playerAttendance = playerAttendance,
                canViewPrivateData = canViewPrivateData,
                canManageProfile = canManageProfile,
                onSaveProfile = { updatedProfile ->
                    val photoUri = Uri.parse(updatedProfile.profilePhotoUri)
                    val profileWithStoredPhoto =
                        if (photoUri.scheme == "content" || photoUri.scheme == "file") {
                            val imageUrl = storageRepository.uploadImage(
                                context = context,
                                imageUri = photoUri,
                                fileName = "player_${updatedProfile.id}_${System.currentTimeMillis()}.jpg"
                            ) ?: throw IOException("No se pudo leer la foto seleccionada.")
                            updatedProfile.copy(profilePhotoUri = imageUrl)
                        } else {
                            updatedProfile
                        }

                    firestorePlayerService.savePlayerProfile(
                        profile = profileWithStoredPhoto,
                        syncAccount = true
                    )
                    profileRepository.updateProfile(profileWithStoredPhoto)
                    selectedPlayerProfile = profileWithStoredPhoto
                    profileWithStoredPhoto
                },
                onBackToRoster = { selectedPlayerProfile = null }
            )
        }
    }
}

@Composable
private fun PlayerOwnTechnicalProfileScreen(
    playerId: String,
    onBackClick: () -> Unit,
) {
    val context = LocalContext.current
    val playerService = remember { FirestorePlayerService() }
    val storageRepository = remember { SupabaseStorageRepositoryImpl() }
    var player by remember(playerId) { mutableStateOf<RegisteredPlayer?>(null) }
    var isLoading by remember(playerId) { mutableStateOf(true) }
    var errorMessage by remember(playerId) { mutableStateOf<String?>(null) }

    DisposableEffect(playerService, playerId) {
        if (playerId.isBlank()) {
            isLoading = false
            errorMessage = "No se pudo identificar la cuenta del jugador."
            onDispose { }
        } else {
            val registration = playerService.listenToRegisteredPlayer(
                playerId = playerId,
                onChange = {
                    player = it
                    isLoading = false
                    errorMessage = null
                },
                onError = {
                    errorMessage = it
                    isLoading = false
                }
            )
            onDispose { registration.remove() }
        }
    }

    val registeredPlayer = player
    val profile = registeredPlayer?.toTechnicalProfile()
    when {
        profile != null -> SinglePlayerDetailView(
            profile = profile,
            playerAttendance = emptyList(),
            canViewPrivateData = true,
            canManageProfile = true,
            onSaveProfile = { updatedProfile ->
                val photoUri = Uri.parse(updatedProfile.profilePhotoUri)
                val profileWithStoredPhoto =
                    if (photoUri.scheme == "content" || photoUri.scheme == "file") {
                        val imageUrl = storageRepository.uploadImage(
                            context = context,
                            imageUri = photoUri,
                            fileName = "player_${updatedProfile.id}_${System.currentTimeMillis()}.jpg"
                        ) ?: throw IOException("No se pudo leer la foto seleccionada.")
                        updatedProfile.copy(profilePhotoUri = imageUrl)
                    } else {
                        updatedProfile
                    }
                playerService.savePlayerProfile(
                    profile = profileWithStoredPhoto,
                    syncAccount = true
                )
                profileWithStoredPhoto
            },
            onBackToRoster = onBackClick
        )
        isLoading -> Surface(
            modifier = Modifier.fillMaxSize(),
            color = DarkBackground
        ) {
            Text(
                "Cargando tu ficha técnica...",
                color = TextMuted,
                modifier = Modifier.padding(24.dp)
            )
        }
        else -> Surface(
            modifier = Modifier.fillMaxSize(),
            color = DarkBackground
        ) {
            Column(Modifier.padding(24.dp)) {
                Text(
                    errorMessage ?: "No se pudo cargar tu ficha técnica.",
                    color = ErrorRed
                )
                TextButton(onClick = onBackClick) {
                    Text("Volver", color = NeonGreen)
                }
            }
        }
    }
}

private fun RegisteredPlayer.toTechnicalProfile(): PlayerTechnicalProfile {
    val stored = technicalProfile
    return if (stored != null) {
        stored.copy(
            fullName = stored.fullName.ifBlank { fullName },
            category = stored.category.ifBlank { category },
            dateOfBirth = stored.dateOfBirth.ifBlank { dateOfBirthIso },
            contactPhone = stored.contactPhone.ifBlank { contactPhone },
            emergencyContactName = stored.emergencyContactName.ifBlank { emergencyContactName },
            emergencyRelationship = stored.emergencyRelationship.ifBlank { emergencyRelationship },
            emergencyPhone = stored.emergencyPhone.ifBlank { emergencyPhone },
            email = email,
            academyName = stored.academyName.ifBlank { academyName },
            academyId = stored.academyId.ifBlank { academyId },
            categoryId = stored.categoryId.ifBlank { categoryId }
        )
    } else {
        PlayerTechnicalProfile(
            id = id,
            fullName = fullName,
            category = category.ifBlank { "Sin categoría" },
            dateOfBirth = dateOfBirthIso,
            primaryPosition = "Sin registrar",
            secondaryPosition = "Sin registrar",
            dominantFoot = "Sin registrar",
            heightMeters = 0.0,
            weightKilograms = 0.0,
            profilePhotoUri = "",
            contactPhone = contactPhone,
            emergencyContactName = emergencyContactName,
            emergencyRelationship = emergencyRelationship,
            emergencyPhone = emergencyPhone,
            physicalHistory = emptyList(),
            email = email,
            academyName = academyName,
            academyId = academyId,
            categoryId = categoryId
        )
    }
}

@Composable
private fun AdminPlayerRosterScreen(
    onBackClick: () -> Unit,
) {
    val context = LocalContext.current
    val playerService = remember { FirestorePlayerService() }
    val storageRepository = remember { SupabaseStorageRepositoryImpl() }
    val academyRepository = remember(context) {
        AcademyRepository.getInstance(context.applicationContext)
    }
    val academies by academyRepository.academiesState.collectAsState()
    var players by remember { mutableStateOf<List<RegisteredPlayer>>(emptyList()) }
    var selectedPlayerId by remember { mutableStateOf<String?>(null) }
    var selectedAcademyId by remember { mutableStateOf("") }
    var selectedCategoryId by remember { mutableStateOf("") }
    var searchQuery by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val selectedPlayer = players.firstOrNull { it.id == selectedPlayerId }
    val selectedAcademy = academies.firstOrNull { it.id == selectedAcademyId }
    val availableCategories = selectedAcademy?.categories.orEmpty()
    val selectedCategory = availableCategories.firstOrNull { it.id == selectedCategoryId }
    val filteredPlayers = players.filter { player ->
        val belongsToAcademy = player.academyId == selectedAcademyId ||
            (player.academyId.isBlank() &&
                player.academyName.equals(selectedAcademy?.name, ignoreCase = true))
        val playerCategory = player.toTechnicalProfile().category
        val belongsToCategory = availableCategories
            .firstOrNull { it.id == selectedCategoryId }
            ?.name
            ?.equals(playerCategory, ignoreCase = true) == true
        val matchesSearch = searchQuery.isBlank() ||
            player.fullName.contains(searchQuery.trim(), ignoreCase = true) ||
            player.toTechnicalProfile().primaryPosition.contains(searchQuery.trim(), ignoreCase = true)
        belongsToAcademy && belongsToCategory && matchesSearch
    }.sortedBy { it.fullName.lowercase(Locale.ROOT) }

    if (selectedPlayer != null) {
        val profile = selectedPlayer.toTechnicalProfile()
        SinglePlayerDetailView(
            profile = profile,
            playerAttendance = emptyList(),
            canViewPrivateData = true,
            canManageProfile = true,
            onSaveProfile = { updatedProfile ->
                val photoUri = Uri.parse(updatedProfile.profilePhotoUri)
                val profileWithStoredPhoto =
                    if (photoUri.scheme == "content" || photoUri.scheme == "file") {
                        val imageUrl = storageRepository.uploadImage(
                            context = context,
                            imageUri = photoUri,
                            fileName = "player_${updatedProfile.id}_${System.currentTimeMillis()}.jpg"
                        ) ?: throw IOException("No se pudo leer la foto seleccionada.")
                        updatedProfile.copy(profilePhotoUri = imageUrl)
                    } else {
                        updatedProfile
                    }
                playerService.savePlayerProfile(profileWithStoredPhoto)
                players = players.map { player ->
                    if (player.id == selectedPlayer.id) {
                        player.copy(technicalProfile = profileWithStoredPhoto)
                    } else {
                        player
                    }
                }
                profileWithStoredPhoto
            },
            onBackToRoster = { selectedPlayerId = null }
        )
        return
    }

    DisposableEffect(playerService) {
        val registration = playerService.listenToRegisteredPlayers(
            onChange = {
                players = it
                isLoading = false
                errorMessage = null
            },
            onError = {
                errorMessage = it
                isLoading = false
            }
        )
        onDispose { registration.remove() }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = DarkBackground) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBackClick, modifier = Modifier.size(40.dp)) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Volver",
                        tint = TextWhite
                    )
                }
                Text(
                    text = "Ficha técnica de jugadores",
                    color = TextWhite,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 8.dp)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Filtra los jugadores primero por club y luego por categoría.",
                color = TextMuted,
                fontSize = 13.sp
            )
            Spacer(modifier = Modifier.height(16.dp))
            AcademySelector(
                academies = academies,
                selectedAcademyId = selectedAcademyId,
                errorMessage = null,
                onAcademySelected = { academy ->
                    selectedAcademyId = academy.id
                    selectedCategoryId = ""
                    selectedPlayerId = null
                }
            )
            if (selectedAcademy != null) {
                Spacer(modifier = Modifier.height(10.dp))
                RegistrationCategorySelector(
                    categories = availableCategories,
                    selectedCategoryId = selectedCategoryId,
                    errorMessage = null,
                    onCategorySelected = { category ->
                        selectedCategoryId = category.id
                        selectedPlayerId = null
                    }
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            SportProInputField(
                label = "Buscar jugador",
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = "Buscar por nombre o posición..."
            )
            Spacer(modifier = Modifier.height(16.dp))
            when {
                errorMessage != null -> Text(
                    text = errorMessage.orEmpty(),
                    color = ErrorRed,
                    fontSize = 13.sp
                )
                isLoading -> Text("Cargando jugadores...", color = TextMuted)
                players.isEmpty() -> Text(
                    "No hay jugadores registrados en Firebase.",
                    color = TextMuted
                )
                selectedAcademy == null -> Text(
                    "Selecciona un club para continuar.",
                    color = TextMuted
                )
                selectedCategoryId.isBlank() -> Text(
                    "Selecciona una categoría para ver sus jugadores.",
                    color = TextMuted
                )
                filteredPlayers.isEmpty() -> Text(
                    "No hay jugadores registrados en esta categoría.",
                    color = TextMuted
                )
                else -> {
                    Text(
                        "Jugadores del plantel (${filteredPlayers.size})",
                        color = TextMuted,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(bottom = 10.dp)
                    )
                    filteredPlayers.forEach { player ->
                        val profile = player.technicalProfile ?: player.toTechnicalProfile()
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 12.dp)
                                .clickable { selectedPlayerId = player.id },
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = CardBackground)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ProfileAvatar(photoUri = profile.profilePhotoUri, size = 60)
                                Column(
                                    modifier = Modifier.weight(1f).padding(start = 14.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        profile.fullName.ifBlank { player.fullName.ifBlank { "Jugador" } },
                                        color = TextWhite,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        "${profile.primaryPosition.ifBlank { "Sin posición" }}  •  ${profile.category.ifBlank { selectedCategory?.name.orEmpty() }}",
                                        color = NeonGreen,
                                        fontSize = 13.sp
                                    )
                                    Text(
                                        "Estatura: ${if (profile.heightMeters > 0) String.format(Locale.US, "%.2f m", profile.heightMeters) else "Sin registrar"}  •  Peso: ${if (profile.weightKilograms > 0) String.format(Locale.US, "%.1f kg", profile.weightKilograms) else "Sin registrar"}",
                                        color = TextMuted,
                                        fontSize = 12.sp
                                    )
                                    Text(
                                        "Edad: ${calculatePlayerAge(profile.dateOfBirth.ifBlank { player.dateOfBirthIso })}",
                                        color = TextMuted,
                                        fontSize = 12.sp
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Default.ChevronRight,
                                    contentDescription = "Ver ficha",
                                    tint = NeonGreen,
                                    modifier = Modifier.size(24.dp)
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
private fun ParentLinkedPlayersScreen(
    viewerId: String,
    onBackClick: () -> Unit,
) {
    val repository = remember { FamilyLinkRepository() }
    var linkedPlayers by remember(viewerId) { mutableStateOf<List<LinkedPlayer>>(emptyList()) }
    var isLoading by remember(viewerId) { mutableStateOf(true) }
    var errorMessage by remember(viewerId) { mutableStateOf<String?>(null) }

    DisposableEffect(repository, viewerId) {
        if (viewerId.isBlank()) {
            isLoading = false
            errorMessage = "No se pudo identificar la cuenta de apoderado."
            onDispose { }
        } else {
            val registration = repository.listenToLinkedPlayers(
                guardianId = viewerId,
                onChange = {
                    linkedPlayers = it
                    isLoading = false
                    errorMessage = null
                },
                onError = {
                    errorMessage = it
                    isLoading = false
                }
            )
            onDispose { registration.remove() }
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = DarkBackground) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBackClick, modifier = Modifier.size(40.dp)) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Volver",
                        tint = TextWhite
                    )
                }
                Text(
                    text = "Familiares en el Club",
                    color = TextWhite,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 8.dp)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Esta lista muestra los familiares vinculados a tu cuenta en Firebase.",
                color = TextMuted,
                fontSize = 13.sp
            )
            Spacer(modifier = Modifier.height(16.dp))
            when {
                errorMessage != null -> Text(
                    text = errorMessage.orEmpty(),
                    color = ErrorRed,
                    fontSize = 13.sp
                )
                isLoading -> Text("Cargando familiares vinculados...", color = TextMuted)
                linkedPlayers.isEmpty() -> Text(
                    "No hay familiares vinculados a esta cuenta en Firebase.",
                    color = TextMuted
                )
                else -> linkedPlayers.forEach { player ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = CardBackground)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp)
                        ) {
                            Text(
                                text = player.name.ifBlank { "Jugador" },
                                color = TextWhite,
                                fontWeight = FontWeight.Bold
                            )
                            if (player.email.isNotBlank()) {
                                Text(player.email, color = TextMuted, fontSize = 13.sp)
                            }
                            if (player.relationship.isNotBlank()) {
                                Text(
                                    "Parentesco: ${player.relationship}",
                                    color = TextMuted,
                                    fontSize = 13.sp
                                )
                            }
                            if (player.contactPhone.isNotBlank()) {
                                Text(
                                    "Teléfono de contacto: ${player.contactPhone}",
                                    color = TextMuted,
                                    fontSize = 13.sp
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
private fun PlayerRosterListView(
    playerProfiles: List<PlayerTechnicalProfile>,
    searchQuery: String,
    onSearchQueryChanged: (String) -> Unit,
    selectedCategoryFilter: String,
    onCategoryFilterSelected: (String) -> Unit,
    onPlayerSelected: (PlayerTechnicalProfile) -> Unit,
    onBackClick: () -> Unit
) {
    val categories = listOf("Todas", "Sub-15", "Sub-17", "Primera")

    val filteredList = playerProfiles.filter { player ->
        val matchesCategory = selectedCategoryFilter == "Todas" || player.category.equals(selectedCategoryFilter, ignoreCase = true)
        val matchesQuery = searchQuery.isBlank() || player.fullName.contains(searchQuery, ignoreCase = true) || player.primaryPosition.contains(searchQuery, ignoreCase = true)
        matchesCategory && matchesQuery
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 20.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBackClick, modifier = Modifier.size(40.dp)) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Volver",
                    tint = TextWhite
                )
            }
            Text(
                text = "Plantilla de Jugadores",
                color = TextWhite,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 8.dp)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        SportProInputField(
            label = "Buscar Jugador",
            value = searchQuery,
            onValueChange = onSearchQueryChanged,
            placeholder = "Buscar por nombre o posición..."
        )

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            categories.forEach { categoryName ->
                val isSelected = selectedCategoryFilter == categoryName
                Box(
                    modifier = Modifier
                        .background(
                            color = CardBackground,
                            shape = RoundedCornerShape(20.dp)
                        )
                        .border(
                            width = if (isSelected) 1.5.dp else 0.dp,
                            color = if (isSelected) NeonGreen else InputBorder,
                            shape = RoundedCornerShape(20.dp)
                        )
                        .clickable { onCategoryFilterSelected(categoryName) }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = categoryName,
                        color = if (isSelected) NeonGreen else TextMuted,
                        fontSize = 13.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = "Jugadores del Plantel (${filteredList.size})",
            color = TextMuted,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold
        )

        Spacer(modifier = Modifier.height(12.dp))

        filteredList.forEach { player ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
                    .clickable { onPlayerSelected(player) },
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = CardBackground)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ProfileAvatar(photoUri = player.profilePhotoUri, size = 60)

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 14.dp)
                    ) {
                        Text(
                            text = player.fullName,
                            color = TextWhite,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${player.primaryPosition}  •  ${player.category}",
                            color = NeonGreen,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                        Text(
                            text = "Estatura: ${String.format(Locale.US, "%.2fm", player.heightMeters)}  •  Peso: ${String.format(Locale.US, "%.1fkg", player.weightKilograms)}",
                            color = TextMuted,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }

                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = "Ver ficha",
                        tint = NeonGreen,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SinglePlayerDetailView(
    profile: PlayerTechnicalProfile,
    playerAttendance: List<PlayerAttendanceRecord>,
    canViewPrivateData: Boolean,
    canManageProfile: Boolean,
    onSaveProfile: suspend (PlayerTechnicalProfile) -> PlayerTechnicalProfile,
    onBackToRoster: () -> Unit
) {
    val context = LocalContext.current
    val academyRepository = remember(context) {
        AcademyRepository.getInstance(context.applicationContext)
    }
    val academies by academyRepository.academiesState.collectAsState()
    val coroutineScope = rememberCoroutineScope()
    var isSaving by remember { mutableStateOf(false) }

    var fullName by remember(profile.id) { mutableStateOf(profile.fullName) }
    var dateOfBirth by remember(profile.id) { mutableStateOf(profile.dateOfBirth) }
    var primaryPosition by remember(profile.id) { mutableStateOf(profile.primaryPosition) }
    var secondaryPosition by remember(profile.id) { mutableStateOf(profile.secondaryPosition) }
    var dominantFoot by remember(profile.id) { mutableStateOf(profile.dominantFoot) }
    var heightText by remember(profile.id) { mutableStateOf(profile.heightMeters.toString()) }
    var weightText by remember(profile.id) { mutableStateOf(profile.weightKilograms.toString()) }
    var photoUri by remember(profile.id) { mutableStateOf(profile.profilePhotoUri) }
    var contactPhone by remember(profile.id) { mutableStateOf(profile.contactPhone) }
    var emergencyName by remember(profile.id) { mutableStateOf(profile.emergencyContactName) }
    var emergencyRelationship by remember(profile.id) { mutableStateOf(profile.emergencyRelationship) }
    var emergencyPhone by remember(profile.id) { mutableStateOf(profile.emergencyPhone) }
    var academyId by remember(profile.id) { mutableStateOf(profile.academyId) }
    var academyName by remember(profile.id) { mutableStateOf(profile.academyName) }
    var categoryId by remember(profile.id) { mutableStateOf(profile.categoryId) }
    var category by remember(profile.id) { mutableStateOf(profile.category) }
    var formError by remember { mutableStateOf<String?>(null) }
    var photoError by remember { mutableStateOf<String?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }
    val selectedAcademy = academies.firstOrNull { it.id == academyId }
        ?: academies.firstOrNull { it.name.equals(academyName, ignoreCase = true) }
    val selectedCategory = selectedAcademy?.categories?.firstOrNull { it.id == categoryId }
        ?: selectedAcademy?.categories?.firstOrNull {
            it.name.equals(category, ignoreCase = true)
        }

    LaunchedEffect(profile.id, academies) {
        if (academyId.isBlank() && academyName.isNotBlank()) {
            academies.firstOrNull { it.name.equals(academyName, ignoreCase = true) }?.let {
                academyId = it.id
            }
        }
        val currentAcademy = academies.firstOrNull { it.id == academyId }
        if (categoryId.isBlank() && category.isNotBlank()) {
            categoryId = currentAcademy?.categories
                ?.firstOrNull { it.name.equals(category, ignoreCase = true) }
                ?.id
                .orEmpty()
        }
    }

    val galleryPicker = rememberLauncherForActivityResult(contract = ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            val previousPhotoUri = photoUri
            photoError = null
            successMessage = null
            photoUri = uri.toString()
            coroutineScope.launch {
                isSaving = true
                try {
                    photoUri = onSaveProfile(profile.copy(profilePhotoUri = uri.toString()))
                        .profilePhotoUri
                    successMessage = "Foto de perfil guardada correctamente."
                } catch (error: IOException) {
                    photoUri = previousPhotoUri
                    photoError = error.message ?: "No se pudo subir la foto."
                } catch (error: FirebaseException) {
                    photoUri = previousPhotoUri
                    photoError = "Firebase no pudo guardar la foto: ${error.message}"
                } catch (_: SecurityException) {
                    photoUri = previousPhotoUri
                    photoError = "No se pudo acceder a la foto seleccionada."
                } finally {
                    isSaving = false
                }
            }
        }
    }

    fun saveProfile() {
        val height = heightText.toDoubleOrNull()
        val weight = weightText.toDoubleOrNull()
        if (fullName.isBlank() || dateOfBirth.isBlank() || primaryPosition.isBlank() ||
            height == null || height <= 0.0 || weight == null || weight <= 0.0
        ) {
            formError = "Completa los campos obligatorios y revisa los datos físicos."
            successMessage = null
            return
        }
        if (academyId.isBlank() || selectedAcademy == null) {
            formError = "Selecciona un club registrado."
            successMessage = null
            return
        }
        if (categoryId.isBlank() || selectedCategory == null) {
            formError = "Selecciona una categoría del club."
            successMessage = null
            return
        }

        val updated = profile.copy(
            fullName = fullName.trim(),
            dateOfBirth = dateOfBirth,
            primaryPosition = primaryPosition,
            secondaryPosition = secondaryPosition,
            dominantFoot = dominantFoot,
            heightMeters = height,
            weightKilograms = weight,
            profilePhotoUri = photoUri,
            contactPhone = contactPhone.trim(),
            emergencyContactName = emergencyName.trim(),
            emergencyRelationship = emergencyRelationship,
            emergencyPhone = emergencyPhone.trim(),
            academyId = academyId,
            academyName = selectedAcademy.name,
            categoryId = categoryId,
            category = selectedCategory.name
        )
        coroutineScope.launch {
            isSaving = true
            formError = null
            successMessage = null
            try {
                val savedProfile = onSaveProfile(updated)
                photoUri = savedProfile.profilePhotoUri
                successMessage = "Cambios guardados correctamente."
            } catch (error: IOException) {
                formError = error.message ?: "No se pudo subir la foto."
            } catch (error: FirebaseException) {
                formError = "Firebase no pudo guardar la ficha: ${error.message}"
            } catch (_: SecurityException) {
                formError = "No se pudo acceder a la foto seleccionada."
            } finally {
                isSaving = false
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBackToRoster, modifier = Modifier.size(40.dp)) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Volver a plantilla",
                    tint = TextWhite
                )
            }
            Text(
                text = "Ficha del Jugador",
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 8.dp),
                color = TextWhite,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            PlayerIdentityCard(
                name = if (canManageProfile) fullName else profile.fullName,
                category = if (canManageProfile) category else profile.category,
                primaryPosition = if (canManageProfile) primaryPosition else profile.primaryPosition,
                photoUri = if (canManageProfile) photoUri else profile.profilePhotoUri,
                onPhotoClick = if (canManageProfile && !isSaving) {
                    { galleryPicker.launch(arrayOf("image/*")) }
                } else {
                    null
                }
            )
            if (photoError != null) {
                Text(photoError.orEmpty(), color = ErrorRed, fontSize = 13.sp)
            }

            if (canManageProfile) {
                ProfileEditor(
                    fullName = fullName,
                    onFullNameChange = { fullName = it; successMessage = null },
                    dateOfBirth = dateOfBirth,
                    onDateOfBirthChange = { dateOfBirth = it; successMessage = null },
                    primaryPosition = primaryPosition,
                    onPrimaryPositionChange = { primaryPosition = it; successMessage = null },
                    secondaryPosition = secondaryPosition,
                    onSecondaryPositionChange = { secondaryPosition = it; successMessage = null },
                    dominantFoot = dominantFoot,
                    onDominantFootChange = { dominantFoot = it; successMessage = null },
                    heightText = heightText,
                    onHeightChange = { heightText = it; successMessage = null },
                    weightText = weightText,
                    onWeightChange = { weightText = it; successMessage = null },
                    contactPhone = contactPhone,
                    onContactPhoneChange = { contactPhone = it; successMessage = null },
                    emergencyName = emergencyName,
                    onEmergencyNameChange = { emergencyName = it; successMessage = null },
                    emergencyRelationship = emergencyRelationship,
                    onEmergencyRelationshipChange = { emergencyRelationship = it; successMessage = null },
                    emergencyPhone = emergencyPhone,
                    onEmergencyPhoneChange = { emergencyPhone = it; successMessage = null },
                    academies = academies,
                    selectedAcademyId = academyId,
                    onAcademySelected = { selected ->
                        academyId = selected.id
                        academyName = selected.name
                        categoryId = ""
                        category = ""
                        successMessage = null
                    },
                    selectedCategoryId = selectedCategory?.id.orEmpty(),
                    onCategorySelected = { selected ->
                        categoryId = selected.id
                        category = selected.name
                        successMessage = null
                    }
                )
                formError?.let { Text(it, color = ErrorRed, fontSize = 13.sp) }
                successMessage?.let { Text(it, color = NeonGreen, fontSize = 13.sp) }
                Button(
                    onClick = ::saveProfile,
                    enabled = !isSaving,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                    contentPadding = PaddingValues(vertical = 14.dp)
                ) {
                    Text(
                        if (isSaving) "Guardando..." else "Guardar cambios",
                        color = DarkBackground,
                        fontWeight = FontWeight.Bold
                    )
                }
                PhysicalHistoryCard(profile)
                AttendanceHistoryCard(playerAttendance)
            } else {
                PhysicalSummary(profile)
                InformationCard(title = "Datos Personales") {
                    InformationRow("Fecha de Nacimiento", formatBirthDate(profile.dateOfBirth))
                    if (profile.email.isNotBlank()) {
                        InformationRow("Correo", profile.email)
                    }
                    if (profile.academyName.isNotBlank()) {
                        InformationRow("Club", profile.academyName)
                    }
                    InformationRow("Posición Secundaria", profile.secondaryPosition)
                    InformationRow("Pierna Hábil", profile.dominantFoot)
                }
                if (canViewPrivateData) {
                    InformationCard(title = "Contacto") {
                        InformationRow("Teléfono", profile.contactPhone)
                    }
                    InformationCard(title = "Apoderado / Emergencia") {
                        InformationRow("Nombre", profile.emergencyContactName)
                        InformationRow("Parentesco", profile.emergencyRelationship)
                        InformationRow("Teléfono Emergencia", profile.emergencyPhone)
                    }
                } else {
                    PrivacyNotice()
                }
                PhysicalHistoryCard(profile)
                AttendanceHistoryCard(playerAttendance)
            }
        }
    }
}

@Composable
private fun PlayerIdentityCard(
    name: String,
    category: String,
    primaryPosition: String,
    photoUri: String,
    onPhotoClick: (() -> Unit)? = null,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = CardBackground),
    ) {
        Row(modifier = Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            ProfileAvatar(photoUri = photoUri, size = 76, onClick = onPhotoClick)
            Column(modifier = Modifier.padding(start = 16.dp)) {
                Text(name, color = TextWhite, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(
                    "$primaryPosition  •  Categoría $category",
                    color = NeonGreen,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(top = 5.dp),
                )
            }
        }
    }
}

@Composable
private fun PhysicalSummary(profile: PlayerTechnicalProfile) {
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Card(
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = CardBackground),
        ) {
            Column(Modifier.padding(16.dp)) {
                Text("Estatura", color = TextMuted, fontSize = 13.sp)
                Text(
                    "%.2f m".format(Locale.US, profile.heightMeters),
                    color = TextWhite,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 6.dp),
                )
                Text(
                    "Historial: ${profile.physicalHistory.size} registro(s)",
                    color = NeonGreen,
                    fontSize = 11.sp,
                )
            }
        }
        Card(
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = CardBackground),
        ) {
            Column(Modifier.padding(16.dp)) {
                Text("Peso", color = TextMuted, fontSize = 13.sp)
                Text(
                    "%.1f kg".format(Locale.US, profile.weightKilograms),
                    color = TextWhite,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 6.dp),
                )
                Text(
                    "Act: ${formatDate(profile.physicalHistory.lastOrNull()?.recordedAt)}",
                    color = TextMuted,
                    fontSize = 11.sp,
                )
            }
        }
    }
}

@Composable
private fun InformationCard(title: String, content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = CardBackground),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(title, color = TextWhite, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            content()
        }
    }
}

@Composable
private fun InformationRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = TextMuted, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Text(
            value,
            color = TextWhite,
            fontSize = 14.sp,
            modifier = Modifier.padding(start = 12.dp),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PrivacyNotice() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = CardBackground),
    ) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Lock, contentDescription = null, tint = NeonGreen)
            Text(
                "Por privacidad, los datos de contacto y emergencia solo son visibles para el DT de la categoría y el Administrador.",
                color = TextMuted,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                modifier = Modifier.padding(start = 12.dp),
            )
        }
    }
}

@Composable
private fun PhysicalHistoryCard(profile: PlayerTechnicalProfile) {
    InformationCard(title = "Historial físico") {
        profile.physicalHistory
            .sortedByDescending { it.recordedAt }
            .forEach { measurement ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Default.History,
                        contentDescription = null,
                        tint = NeonGreen,
                        modifier = Modifier.size(19.dp),
                    )
                    Text(
                        "${formatDate(measurement.recordedAt)}  •  %.2f m  •  %.1f kg"
                            .format(
                                Locale.US,
                                measurement.heightMeters,
                                measurement.weightKilograms,
                            ),
                        color = TextMuted,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(start = 10.dp),
                    )
                }
            }
    }
}

@Composable
private fun AttendanceHistoryCard(records: List<PlayerAttendanceRecord>) {
    InformationCard(title = "Historial de asistencia") {
        if (records.isEmpty()) {
            Text("Aún no hay asistencias registradas.", color = TextMuted, fontSize = 13.sp)
        } else {
            records.forEach { record ->
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        "${formatSessionDate(record.sessionDate)}  •  ${record.status.label}",
                        color = NeonGreen,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (record.observation.isNotBlank()) {
                        Text(record.observation, color = TextMuted, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileEditor(
    fullName: String,
    onFullNameChange: (String) -> Unit,
    dateOfBirth: String,
    onDateOfBirthChange: (String) -> Unit,
    primaryPosition: String,
    onPrimaryPositionChange: (String) -> Unit,
    secondaryPosition: String,
    onSecondaryPositionChange: (String) -> Unit,
    dominantFoot: String,
    onDominantFootChange: (String) -> Unit,
    heightText: String,
    onHeightChange: (String) -> Unit,
    weightText: String,
    onWeightChange: (String) -> Unit,
    contactPhone: String,
    onContactPhoneChange: (String) -> Unit,
    emergencyName: String,
    onEmergencyNameChange: (String) -> Unit,
    emergencyRelationship: String,
    onEmergencyRelationshipChange: (String) -> Unit,
    emergencyPhone: String,
    onEmergencyPhoneChange: (String) -> Unit,
    academies: List<Academy>,
    selectedAcademyId: String,
    onAcademySelected: (Academy) -> Unit,
    selectedCategoryId: String,
    onCategorySelected: (com.dpa.sportpro.data.model.AcademyCategory) -> Unit,
) {
    val context = LocalContext.current
    InformationCard(title = "Datos del jugador") {
        AcademySelector(
            academies = academies,
            selectedAcademyId = selectedAcademyId,
            errorMessage = null,
            onAcademySelected = onAcademySelected
        )
        val selectedAcademy = academies.firstOrNull { it.id == selectedAcademyId }
        RegistrationCategorySelector(
            categories = selectedAcademy?.categories.orEmpty(),
            selectedCategoryId = selectedCategoryId,
            errorMessage = null,
            onCategorySelected = onCategorySelected
        )
        ProfileInput(fullName, onFullNameChange, "Nombre completo")
        Button(
            onClick = {
                val calendar = parseBirthDate(dateOfBirth)
                DatePickerDialog(
                    context,
                    { _, year, month, day ->
                        onDateOfBirthChange(
                            "%04d-%02d-%02d".format(Locale.US, year, month + 1, day)
                        )
                    },
                    calendar.get(Calendar.YEAR),
                    calendar.get(Calendar.MONTH),
                    calendar.get(Calendar.DAY_OF_MONTH),
                )
                    .show()
            },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = DarkBackground),
        ) {
            Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = NeonGreen)
            Text("  Fecha de nacimiento: ${formatBirthDate(dateOfBirth)}", color = TextWhite)
        }
        SelectInput("Posición principal", primaryPosition, positionOptions, onPrimaryPositionChange)
        SelectInput("Posición secundaria", secondaryPosition, positionOptions, onSecondaryPositionChange)
        SelectInput("Pierna hábil", dominantFoot, dominantFootOptions, onDominantFootChange)
    }

    InformationCard(title = "Datos físicos") {
        ProfileInput(
            heightText,
            onHeightChange,
            "Estatura (m)",
            keyboardType = KeyboardType.Decimal,
        )
        ProfileInput(weightText, onWeightChange, "Peso (kg)", keyboardType = KeyboardType.Decimal)
    }

    InformationCard(title = "Contacto") {
        ProfileInput(
            contactPhone,
            onContactPhoneChange,
            "Teléfono de contacto",
            keyboardType = KeyboardType.Phone,
        )
    }

    InformationCard(title = "Apoderado / Emergencia") {
        ProfileInput(emergencyName, onEmergencyNameChange, "Nombre del apoderado")
        SelectInput(
            "Parentesco",
            emergencyRelationship,
            emergencyRelationshipOptions,
            onEmergencyRelationshipChange,
        )
        ProfileInput(
            emergencyPhone,
            onEmergencyPhoneChange,
            "Teléfono de emergencia *",
            keyboardType = KeyboardType.Phone,
        )
    }
}

@Composable
private fun ProfileInput(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    keyboardType: KeyboardType = KeyboardType.Text,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        colors = profileFieldColors(),
    )
}

@Composable
private fun SelectInput(
    label: String,
    selected: String,
    options: List<String>,
    onSelect: (String) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedTextField(
            value = selected,
            onValueChange = {},
            modifier = Modifier.fillMaxWidth().clickable { expanded = true },
            label = { Text(label) },
            readOnly = true,
            singleLine = true,
            colors = profileFieldColors(),
        )
        Box(modifier = Modifier.matchParentSize().clickable { expanded = true })
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option) },
                    onClick = {
                        onSelect(option)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
private fun ProfileAvatar(photoUri: String, size: Int, onClick: (() -> Unit)? = null) {
    val bitmap = loadProfileBitmap(photoUri)
    val photoScheme = Uri.parse(photoUri).scheme
    val isRemoteImage = photoScheme == "https" || photoScheme == "http"
    var remoteImageLoaded by remember(photoUri) { mutableStateOf(false) }
    Box(
        modifier =
            Modifier.size(size.dp)
                .background(DarkBackground, CircleShape)
                .border(1.5.dp, NeonGreen, CircleShape)
                .clickable(enabled = onClick != null) { onClick?.invoke() },
        contentAlignment = Alignment.Center,
    ) {
        if (isRemoteImage) {
            AsyncImage(
                model = photoUri,
                contentDescription = "Foto de perfil del jugador",
                modifier = Modifier.size(size.dp).clip(CircleShape),
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                onState = { state ->
                    remoteImageLoaded = state is AsyncImagePainter.State.Success
                    if (state is AsyncImagePainter.State.Error) {
                        Log.e(
                            "ProfileAvatar",
                            "No se pudo cargar la foto remota del perfil.",
                            state.result.throwable,
                        )
                    }
                },
            )
            if (!remoteImageLoaded) {
                Icon(
                    Icons.Default.Person,
                    contentDescription = "Foto de perfil no disponible",
                    tint = NeonGreen,
                    modifier = Modifier.size((size / 2).dp),
                )
            }
        } else if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "Foto de perfil del jugador",
                modifier = Modifier.size(size.dp).clip(CircleShape),
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
            )
        } else {
            Icon(
                Icons.Default.Person,
                contentDescription = "Foto de perfil no seleccionada",
                tint = NeonGreen,
                modifier = Modifier.size((size / 2).dp),
            )
        }
        if (onClick != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(24.dp)
                    .background(NeonGreen, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Default.AddAPhoto,
                    contentDescription = "Cambiar foto de perfil",
                    tint = DarkBackground,
                    modifier = Modifier.size(15.dp),
                )
            }
        }
    }
}

@Composable
private fun loadProfileBitmap(photoUri: String): Bitmap? {
    val context = LocalContext.current
    return remember(photoUri) {
        if (photoUri.isBlank()) {
            null
        } else {
            val uri = Uri.parse(photoUri)
            try {
                when (uri.scheme) {
                    "file" -> BitmapFactory.decodeFile(uri.path)
                    "content" ->
                        context.contentResolver.openInputStream(uri)?.use {
                            BitmapFactory.decodeStream(it)
                        }
                    else -> null
                }
            } catch (_: IOException) {
                null
            } catch (_: SecurityException) {
                null
            }
        }
    }
}

@Composable
private fun profileFieldColors() =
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

private fun parseBirthDate(date: String): Calendar {
    val calendar = Calendar.getInstance()
    val parsed =
        try {
            SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }.parse(date)
        } catch (_: ParseException) {
            null
        }
    if (parsed != null) calendar.time = parsed
    return calendar
}

private fun formatBirthDate(date: String): String {
    val parsed =
        try {
            SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }.parse(date)
        } catch (_: ParseException) {
            null
        } ?: return date
    return SimpleDateFormat("dd 'de' MMMM, yyyy", Locale("es", "PE")).format(parsed)
}

private fun calculatePlayerAge(dateOfBirth: String): String {
    val birthDate = try {
        SimpleDateFormat("yyyy-MM-dd", Locale.US)
            .apply { isLenient = false }
            .parse(dateOfBirth)
    } catch (_: ParseException) {
        null
    } ?: return "Sin registrar"

    val birthCalendar = Calendar.getInstance().apply { time = birthDate }
    val today = Calendar.getInstance()
    var age = today.get(Calendar.YEAR) - birthCalendar.get(Calendar.YEAR)
    if (today.get(Calendar.DAY_OF_YEAR) < birthCalendar.get(Calendar.DAY_OF_YEAR)) {
        age--
    }
    return if (age >= 0) "$age años" else "Sin registrar"
}

private fun formatDate(timestamp: Long?): String {
    if (timestamp == null) return "Sin registros"
    return SimpleDateFormat("dd/MM/yyyy", Locale("es", "PE")).format(Date(timestamp))
}

private fun formatSessionDate(value: String): String {
    val parsed =
        try {
            SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }.parse(value)
        } catch (_: ParseException) {
            null
        } ?: return value
    return SimpleDateFormat("dd/MM/yyyy", Locale("es", "PE")).format(parsed)
}
