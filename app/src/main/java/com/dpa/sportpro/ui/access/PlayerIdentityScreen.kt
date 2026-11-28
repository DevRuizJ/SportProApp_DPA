package com.dpa.sportpro.ui.access

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.dpa.sportpro.data.repository.ClubPlayer
import com.dpa.sportpro.data.repository.PlayerAccount
import com.dpa.sportpro.data.repository.PlayerIdentity
import com.dpa.sportpro.data.repository.PlayerIdentityRepository
import com.dpa.sportpro.ui.components.SportProScreenHeader
import com.dpa.sportpro.ui.fees.ClubFeesScreen
import com.dpa.sportpro.ui.theme.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

@Composable
fun PlayerIdentityScreen(onBack: () -> Unit, adminPlayer: ClubPlayer? = null) {
    val repo = remember { PlayerIdentityRepository() }
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var identities by remember { mutableStateOf<List<PlayerIdentity>>(emptyList()) }
    var eligible by remember { mutableStateOf<List<PlayerAccount>>(emptyList()) }
    var chosenAccount by rememberSaveable { mutableStateOf<String?>(null) }
    var chargesId by rememberSaveable { mutableStateOf<String?>(null) }

    suspend fun load() {
        identities = if (adminPlayer == null) repo.mine() else listOfNotNull(repo.current(adminPlayer.id))
        eligible = if (adminPlayer == null) emptyList() else repo.eligibleAccounts(adminPlayer.clubId)
    }

    fun runAction(block: suspend () -> Unit) {
        busy = true
        error = null
        scope.launch {
            try { withTimeout(20_000) { block(); load() } }
            catch (_: TimeoutCancellationException) { error = "El servidor tardó demasiado. Recarga e inténtalo otra vez." }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (failure: IllegalArgumentException) { error = failure.message }
            catch (_: Exception) { error = "No se pudo consultar o cambiar el vínculo. Verifica la conexión y los permisos." }
            finally { busy = false }
        }
    }

    LaunchedEffect(adminPlayer?.id) { runAction {} }
    val linked = identities.firstOrNull { it.playerId == chargesId && it.status == "LINKED" }
    if (adminPlayer == null && linked != null) {
        val close = { chargesId = null }
        BackHandler(onBack = close)
        ClubFeesScreen(linked.playerId, linked.playerName, canEdit = false, onBack = close)
        return
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            SportProScreenHeader(
                if (adminPlayer == null) "Mis fichas deportivas" else "Vincular cuenta del jugador",
                subtitle = adminPlayer?.name, onBack = onBack,
            )
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            error?.let { Text(it, color = ErrorRed) }
            TextButton(onClick = { runAction {} }, enabled = !busy) { Text("Actualizar") }
        }
        items(identities, key = { it.playerId }) { identity ->
            Card(colors = CardDefaults.cardColors(containerColor = CardBackground)) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Text("${identity.playerName} · ${identity.category}", fontWeight = FontWeight.Bold)
                    val status = when (identity.status) {
                        "OFFERED" -> "Invitación por aceptar"
                        "LINKED" -> "Cuenta vinculada"
                        "DECLINED" -> "Invitación rechazada"
                        else -> "Vínculo revocado"
                    }
                    Text(status, color = NeonGreen)
                    if (adminPlayer != null && identity.status in setOf("OFFERED", "LINKED")) {
                        eligible.firstOrNull { it.uid == identity.accountUid }?.let { Text(it.email, color = TextMuted) }
                        TextButton(enabled = !busy, onClick = { runAction { repo.change(identity, "REVOKED") } }) { Text("Revocar") }
                    }
                    if (adminPlayer == null && identity.status == "OFFERED") {
                        Row {
                            TextButton(enabled = !busy, onClick = { runAction { repo.change(identity, "LINKED") } }) { Text("Aceptar mi ficha") }
                            TextButton(enabled = !busy, onClick = { runAction { repo.change(identity, "DECLINED") } }) { Text("Rechazar") }
                        }
                    }
                    if (adminPlayer == null && identity.status == "LINKED") {
                        TextButton(onClick = { chargesId = identity.playerId }) { Text("Ver mensualidades") }
                    }
                }
            }
        }
        if (adminPlayer == null && !busy && identities.isEmpty() && error == null) {
            item { Text("Solicita acceso como jugador en tu club. Cuando aprueben tu cuenta, el administrador podrá enviarte tu ficha.", color = TextMuted) }
        }
        if (adminPlayer != null && identities.none { it.status in setOf("OFFERED", "LINKED") }) {
            item { Text("Selecciona la cuenta del jugador aprobada en este club.", color = TextMuted) }
            if (!busy && eligible.isEmpty() && error == null) item { Text("Aún no hay cuentas de jugador aprobadas.") }
            items(eligible, key = { it.uid }) { choice ->
                Row {
                    RadioButton(chosenAccount == choice.uid, { chosenAccount = choice.uid }, enabled = !busy)
                    Column(Modifier.padding(top = 8.dp)) {
                        Text(choice.name, color = TextWhite)
                        Text(choice.email, color = TextMuted)
                    }
                }
            }
            item {
                val account = eligible.firstOrNull { it.uid == chosenAccount }
                Button(enabled = account != null && !busy, onClick = {
                    account?.let { runAction { repo.offer(adminPlayer, it) } }
                }) { Text("Enviar solicitud de vínculo") }
            }
        }
    }
}
