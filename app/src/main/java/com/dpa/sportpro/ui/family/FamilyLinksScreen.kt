package com.dpa.sportpro.ui.family

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dpa.sportpro.data.model.GuardianLinkRequest
import com.dpa.sportpro.data.model.LinkedPlayer
import com.dpa.sportpro.data.model.PlayerFamilyInfo
import com.dpa.sportpro.data.repository.FamilyLinkRepository
import com.dpa.sportpro.model.UserRole
import com.dpa.sportpro.ui.theme.CardBackground
import com.dpa.sportpro.ui.theme.DarkBackground
import com.dpa.sportpro.ui.theme.ErrorRed
import com.dpa.sportpro.ui.theme.InputBorder
import com.dpa.sportpro.ui.theme.NeonGreen
import com.dpa.sportpro.ui.theme.TextMuted
import com.dpa.sportpro.ui.theme.TextWhite
import com.dpa.sportpro.ui.components.FamilyRelationshipDropdown
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch

@Composable
fun FamilyLinksScreen(
    viewerRole: UserRole,
    viewerId: String,
    onBackClick: () -> Unit,
) {
    val repository = remember { FamilyLinkRepository() }
    val auth = remember { FirebaseAuth.getInstance() }
    val coroutineScope = rememberCoroutineScope()
    var pendingRequests by remember { mutableStateOf<List<GuardianLinkRequest>>(emptyList()) }
    var linkedPlayers by remember { mutableStateOf<List<LinkedPlayer>>(emptyList()) }
    var playerInfo by remember(viewerId) { mutableStateOf<PlayerFamilyInfo?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    DisposableEffect(viewerRole, viewerId, auth.currentUser?.email) {
        val registrations = mutableListOf<com.google.firebase.firestore.ListenerRegistration>()
        if (viewerRole == UserRole.PARENT) {
            val email = auth.currentUser?.email.orEmpty()
            if (email.isNotBlank()) {
                registrations += repository.listenToGuardianRequests(
                    email,
                    onChange = { pendingRequests = it },
                    onError = { errorMessage = it }
                )
            } else {
                errorMessage = "La sesión actual no tiene un correo de Firebase Authentication."
            }
            if (viewerId.isNotBlank()) {
                registrations += repository.listenToLinkedPlayers(
                    viewerId,
                    onChange = { linkedPlayers = it },
                    onError = { errorMessage = it }
                )
            }
        } else if (viewerRole == UserRole.PLAYER && viewerId.isNotBlank()) {
            registrations += repository.listenToPlayerInfo(
                viewerId,
                onChange = { playerInfo = it },
                onError = { errorMessage = it }
            )
        }
        onDispose { registrations.forEach { it.remove() } }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = DarkBackground) {
        Column(
            modifier = Modifier.fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                if (viewerRole == UserRole.PARENT) "Vínculo Deportivo"
                else "Apoderado(s)",
                color = TextWhite,
                fontSize = 23.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                if (viewerRole == UserRole.PARENT) {
                    "Las solicitudes solo se muestran a la cuenta del apoderado indicada por correo."
                } else {
                    "Administra tus apoderados o tu contacto adulto de emergencia guardado en Firebase."
                },
                color = TextMuted,
                fontSize = 13.sp
            )
            errorMessage?.let { Text(it, color = ErrorRed, fontSize = 13.sp) }

            when (viewerRole) {
                UserRole.PARENT -> {
                    Text(
                        "Solicitudes pendientes (${pendingRequests.size})",
                        color = NeonGreen,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if (pendingRequests.isEmpty()) {
                        FamilyInfoCard("No tienes solicitudes pendientes.")
                    } else {
                        pendingRequests.forEach { request ->
                            GuardianRequestCard(
                                request = request,
                                onAccept = {
                                    coroutineScope.launch {
                                        runFamilyAction(
                                            onError = { errorMessage = it },
                                            onSuccess = { errorMessage = null }
                                        ) {
                                            repository.acceptRequest(
                                                viewerId,
                                                request.playerId,
                                                request.requestId
                                            )
                                        }
                                    }
                                },
                                onReject = {
                                    coroutineScope.launch {
                                        runFamilyAction(
                                            onError = { errorMessage = it },
                                            onSuccess = { errorMessage = null }
                                        ) {
                                            repository.rejectRequest(
                                                viewerId,
                                                request.playerId,
                                                request.requestId
                                            )
                                        }
                                    }
                                }
                            )
                        }
                    }
                    Text(
                        "Jugadores vinculados (${linkedPlayers.size})",
                        color = NeonGreen,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                    if (linkedPlayers.isEmpty()) {
                        FamilyInfoCard("Aún no tienes jugadores vinculados.")
                    } else {
                        linkedPlayers.forEach { player ->
                            FamilyInfoCard(
                                "${player.name}\n${player.email}\n" +
                                    "Parentesco: ${player.relationship}\n" +
                                    "Teléfono de contacto: ${player.contactPhone}"
                            )
                        }
                    }
                }
                UserRole.PLAYER -> {
                    val info = playerInfo
                    if (info == null) {
                        FamilyInfoCard("Cargando la información familiar...")
                    } else if (info.isMinor) {
                        MinorGuardianSection(
                            viewerId = viewerId,
                            info = info,
                            repository = repository,
                            onError = { errorMessage = it },
                            onSuccess = { errorMessage = null }
                        )
                    } else {
                        AdultContactSection(
                            viewerId = viewerId,
                            info = info,
                            repository = repository,
                            onError = { errorMessage = it },
                            onSuccess = { errorMessage = null }
                        )
                    }
                }
                else -> FamilyInfoCard("Esta opción está disponible para jugadores y apoderados.")
            }
            TextButton(onClick = onBackClick) { Text("Volver", color = NeonGreen) }
        }
    }
}

@Composable
private fun MinorGuardianSection(
    viewerId: String,
    info: PlayerFamilyInfo,
    repository: FamilyLinkRepository,
    onError: (String) -> Unit,
    onSuccess: () -> Unit,
) {
    var name by remember(info.guardianName) { mutableStateOf(info.guardianName) }
    var email by remember(info.guardianEmail) { mutableStateOf(info.guardianEmail) }
    var phone by remember(info.guardianPhone) { mutableStateOf(info.guardianPhone) }
    var relationship by remember(info.guardianRelationship) { mutableStateOf(info.guardianRelationship) }
    if (info.guardians.isEmpty() && info.pendingGuardianEmails.isEmpty()) {
        FamilyInfoCard(
            "Registra un apoderado. Cada apoderado debe aceptar la solicitud desde su cuenta Padre de Familia."
        )
    }
    info.guardians.forEach { guardian ->
        FamilyInfoCard(
            "Apoderado: ${guardian.name}\n${guardian.email}\n" +
                "Parentesco: ${guardian.relationship}\n${guardian.phone}"
        )
    }
    info.pendingGuardianEmails.forEach { pendingEmail ->
        FamilyInfoCard("Solicitud pendiente para $pendingEmail.")
    }
    if (info.linkStatus == "REJECTED" && info.pendingGuardianEmails.isEmpty()) {
        FamilyInfoCard("La solicitud anterior fue rechazada. Puedes registrar nuevamente a ese apoderado.")
    }
    Text(
        "Agregar apoderado",
        color = NeonGreen,
        fontSize = 17.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 8.dp)
    )
    FamilyInput("Nombre del apoderado", name, { name = it })
    FamilyInput("Correo de su cuenta SportPro", email, { email = it })
    FamilyInput("Teléfono del apoderado", phone, { phone = it })
    FamilyRelationshipDropdown(
        value = relationship,
        onValueChange = { relationship = it },
        label = "Parentesco del apoderado contigo"
    )
    val coroutineScope = rememberCoroutineScope()
    Button(
        onClick = {
            coroutineScope.launch {
                runFamilyAction(
                    onError = onError,
                    onSuccess = {
                        onSuccess()
                        name = ""
                        email = ""
                        phone = ""
                        relationship = ""
                    }
                ) {
                    repository.requestGuardianLink(viewerId, name, email, phone, relationship)
                }
            }
        },
        modifier = Modifier.fillMaxWidth(),
        colors = ButtonDefaults.buttonColors(containerColor = NeonGreen)
    ) {
        Text(
            "Enviar solicitud al apoderado",
            color = DarkBackground,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun AdultContactSection(
    viewerId: String,
    info: PlayerFamilyInfo,
    repository: FamilyLinkRepository,
    onError: (String) -> Unit,
    onSuccess: () -> Unit,
) {
    var name by remember(info.adultContactName) { mutableStateOf(info.adultContactName) }
    var email by remember(info.adultContactEmail) { mutableStateOf(info.adultContactEmail) }
    var phone by remember(info.adultContactPhone) { mutableStateOf(info.adultContactPhone) }
    var relationship by remember(info.adultContactRelationship) { mutableStateOf(info.adultContactRelationship) }
    val coroutineScope = rememberCoroutineScope()
    FamilyInfoCard("Como jugador adulto, no necesitas apoderado. Registra una persona adulta para contacto de emergencia.")
    if (name.isNotBlank() || relationship.isNotBlank()) {
        FamilyInfoCard("Contacto: $name\nParentesco: $relationship")
    }
    FamilyInput("Nombre del contacto adulto", name, { name = it })
    FamilyInput("Correo (opcional)", email, { email = it })
    FamilyInput("Teléfono", phone, { phone = it })
    FamilyInput("Parentesco", relationship, { relationship = it })
    Button(
        onClick = {
            coroutineScope.launch {
                runFamilyAction(onError, onSuccess) {
                    repository.saveAdultContact(viewerId, name, email, phone, relationship)
                }
            }
        },
        modifier = Modifier.fillMaxWidth(),
        colors = ButtonDefaults.buttonColors(containerColor = NeonGreen)
    ) {
        Text("Guardar contacto adulto", color = DarkBackground, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun GuardianRequestCard(
    request: GuardianLinkRequest,
    onAccept: () -> Unit,
    onReject: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = CardBackground)
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp)) {
            Text(request.playerName, color = TextWhite, fontWeight = FontWeight.Bold)
            Text("Cuenta del jugador: ${request.playerEmail}", color = TextMuted, fontSize = 12.sp)
            Text("Parentesco: ${request.guardianRelationship}", color = TextMuted, fontSize = 12.sp)
            Text("Teléfono de contacto: ${request.guardianPhone}", color = TextMuted, fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onAccept,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = NeonGreen)
                ) {
                    Text("Aceptar vínculo", color = DarkBackground, fontWeight = FontWeight.Bold)
                }
                TextButton(onClick = onReject, modifier = Modifier.weight(1f)) {
                    Text("Rechazar", color = ErrorRed)
                }
            }
        }
    }
}

@Composable
private fun FamilyInfoCard(message: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = CardBackground)
    ) {
        Text(message, color = TextMuted, fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.padding(14.dp))
    }
}

@Composable
private fun FamilyInput(label: String, value: String, onValueChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, color = TextMuted) },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = TextWhite,
            unfocusedTextColor = TextWhite,
            focusedBorderColor = NeonGreen,
            unfocusedBorderColor = InputBorder,
            cursorColor = NeonGreen,
            focusedContainerColor = CardBackground,
            unfocusedContainerColor = CardBackground
        )
    )
}

private suspend fun runFamilyAction(
    onError: (String) -> Unit,
    onSuccess: () -> Unit,
    action: suspend () -> Unit,
) {
    try {
        action()
        onSuccess()
    } catch (error: Exception) {
        onError(error.message ?: "No se pudo completar la acción familiar.")
    }
}
