package com.dpa.sportpro.ui.bulletins

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.dpa.sportpro.data.repository.ClubAnnouncement
import com.dpa.sportpro.data.repository.ClubBulletinRepository
import com.dpa.sportpro.data.repository.OpenTryout
import com.dpa.sportpro.ui.components.SportProInputField
import com.dpa.sportpro.ui.components.SportProScreenHeader
import com.dpa.sportpro.ui.theme.CardBackground
import com.dpa.sportpro.ui.theme.ErrorRed
import com.dpa.sportpro.ui.theme.NeonGreen
import com.dpa.sportpro.ui.theme.TextMuted
import com.dpa.sportpro.ui.theme.TextWhite
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.UUID

private val localDateTime = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm")
    .withResolverStyle(java.time.format.ResolverStyle.STRICT)

@Composable
fun ClubAnnouncementsScreen(clubId: String, canPublish: Boolean, onBack: () -> Unit) {
    val repo = remember { ClubBulletinRepository() }
    val scope = rememberCoroutineScope()
    var records by remember(clubId) { mutableStateOf<List<ClubAnnouncement>>(emptyList()) }
    var clubName by remember(clubId) { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var publishing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var revision by remember { mutableIntStateOf(0) }
    var title by rememberSaveable(clubId) { mutableStateOf("") }
    var body by rememberSaveable(clubId) { mutableStateOf("") }
    var urgent by rememberSaveable(clubId) { mutableStateOf(false) }
    var requestId by rememberSaveable(clubId) { mutableStateOf(UUID.randomUUID().toString()) }

    LaunchedEffect(clubId, revision) {
        loading = true
        error = null
        try {
            withTimeout(20_000) {
                clubName = repo.clubName(clubId)
                records = repo.announcements(clubId)
            }
        } catch (exception: Exception) {
            records = emptyList()
            error = bulletinError(exception)
        } finally {
            loading = false
        }
    }

    LazyColumn(
        Modifier.fillMaxSize().imePadding(),
        contentPadding = PaddingValues(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SportProScreenHeader(
                "Anuncios", subtitle = clubName.takeIf { it.isNotBlank() }, onBack = onBack,
                action = { TextButton(enabled = !loading, onClick = { revision++ }) { Text("Actualizar") } },
            )
            if (loading || publishing) LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        if (canPublish) {
            item {
                BulletinCard {
                    Text("Nuevo anuncio oficial", color = TextWhite, fontWeight = FontWeight.Bold)
                    SportProInputField(label = "Título", placeholder = "", value = title, onValueChange = { title = it })
                    OutlinedTextField(
                        value = body, onValueChange = { body = it }, label = { Text("Mensaje") },
                        modifier = Modifier.fillMaxWidth(), minLines = 3, enabled = !publishing,
                    )
                    FilterChip(urgent, { urgent = !urgent }, label = { Text("Urgente") })
                    Button(
                        onClick = {
                            publishing = true
                            error = null
                            scope.launch {
                                try {
                                    withTimeout(20_000) {
                                        repo.publishAnnouncement(clubId, requestId, title, body, urgent)
                                    }
                                    title = ""
                                    body = ""
                                    urgent = false
                                    requestId = UUID.randomUUID().toString()
                                    revision++
                                } catch (exception: Exception) {
                                    error = bulletinError(exception)
                                } finally {
                                    publishing = false
                                }
                            }
                        },
                        enabled = title.isNotBlank() && body.isNotBlank() && !publishing && !loading,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Publicar anuncio") }
                }
            }
        }
        error?.let { item { Text(it, color = ErrorRed) } }
        if (!loading && error == null && records.isEmpty()) {
            item { Text("Aún no hay anuncios para este club.", color = TextMuted) }
        }
        items(records, key = { it.id }) { item ->
            BulletinCard {
                Text(if (item.urgent) "Urgente" else "Informativo", color = if (item.urgent) ErrorRed else NeonGreen)
                Text(item.title, color = TextWhite, fontWeight = FontWeight.Bold)
                Text(item.body, color = TextMuted)
            }
        }
    }
}

@Composable
fun TryoutsScreen(onBack: () -> Unit) {
    val repo = remember { ClubBulletinRepository() }
    val context = LocalContext.current
    var records by remember { mutableStateOf<List<OpenTryout>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var revision by remember { mutableIntStateOf(0) }
    var search by rememberSaveable { mutableStateOf("") }
    val result = records.filter { record ->
        search.trim().split(Regex("\\s+")).all { term ->
            listOf(record.category, record.position, record.location, record.clubName).any { it.contains(term, ignoreCase = true) }
        }
    }
    LaunchedEffect(revision) {
        loading = true
        error = null
        try {
            records = withTimeout(20_000) { repo.openTryouts() }
        } catch (exception: Exception) {
            records = emptyList()
            error = bulletinError(exception)
        } finally {
            loading = false
        }
    }
    LazyColumn(
        Modifier.fillMaxSize().imePadding(),
        contentPadding = PaddingValues(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SportProScreenHeader(
                "Tryouts Abiertos", subtitle = "Pruebas de las academias", onBack = onBack,
                action = { TextButton(enabled = !loading, onClick = { revision++ }) { Text("Actualizar") } },
            )
            SportProInputField(
                label = "Buscar", placeholder = "Categoría, posición o lugar",
                value = search, onValueChange = { search = it },
            )
            if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        error?.let { item { Text(it, color = ErrorRed) } }
        if (!loading && error == null && result.isEmpty()) {
            item { Text("No hay pruebas abiertas que coincidan.", color = TextMuted) }
        }
        items(result, key = { it.id }) { item ->
            BulletinCard {
                Text(item.clubName, color = TextWhite, fontWeight = FontWeight.Bold)
                Text(item.category, color = NeonGreen)
                Text("${item.position} · ${item.location}", color = TextMuted)
                Text(item.startsAt.atZone(ZoneId.systemDefault()).format(localDateTime), color = TextMuted)
                if (item.requirements.isNotBlank()) Text(item.requirements, color = TextMuted)
                Button(
                    onClick = {
                        try {
                            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", item.phone, null)))
                        } catch (_: ActivityNotFoundException) {
                            error = "Este dispositivo no tiene una app de teléfono. Contacto: ${item.phone}"
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Contactar academia") }
            }
        }
    }
}

@Composable
fun PublishTryoutScreen(clubId: String, onBack: () -> Unit) {
    val repo = remember { ClubBulletinRepository() }
    val scope = rememberCoroutineScope()
    val requestId = rememberSaveable(clubId) { UUID.randomUUID().toString() }
    var category by rememberSaveable { mutableStateOf("") }
    var position by rememberSaveable { mutableStateOf("") }
    var location by rememberSaveable { mutableStateOf("") }
    var date by rememberSaveable { mutableStateOf("") }
    var requirements by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf("") }
    var publishing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    LazyColumn(
        Modifier.fillMaxSize().imePadding(),
        contentPadding = PaddingValues(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SportProScreenHeader("Publicar prueba abierta", onBack = onBack, backEnabled = !publishing)
        }
        item { SportProInputField(label = "Categoría", placeholder = "", value = category, onValueChange = { category = it }) }
        item { SportProInputField(label = "Posición", placeholder = "", value = position, onValueChange = { position = it }) }
        item { SportProInputField(label = "Lugar", placeholder = "", value = location, onValueChange = { location = it }) }
        item {
            SportProInputField(
                label = "Fecha y hora", placeholder = "AAAA-MM-DD HH:mm",
                value = date, onValueChange = { date = it },
            )
        }
        item { SportProInputField(label = "Requisitos", placeholder = "", value = requirements, onValueChange = { requirements = it }) }
        item { SportProInputField(label = "Teléfono institucional", placeholder = "", value = phone, onValueChange = { phone = it }) }
        error?.let { item { Text(it, color = ErrorRed) } }
        item {
            Button(
                modifier = Modifier.fillMaxWidth(),
                enabled = !publishing && listOf(category, position, location, date, phone).all { it.isNotBlank() },
                onClick = {
                    val startsAt = try {
                        LocalDateTime.parse(date.trim(), localDateTime).atZone(ZoneId.systemDefault()).toInstant()
                    } catch (_: DateTimeParseException) {
                        error = "Usa el formato AAAA-MM-DD HH:mm para la fecha y la hora."
                        return@Button
                    }
                    publishing = true
                    error = null
                    scope.launch {
                        try {
                            withTimeout(20_000) {
                                repo.publishTryout(clubId, requestId, category, position, location, requirements, phone, startsAt)
                            }
                            onBack()
                        } catch (exception: Exception) {
                            error = bulletinError(exception)
                        } finally {
                            publishing = false
                        }
                    }
                },
            ) { Text(if (publishing) "Publicando…" else "Publicar prueba") }
        }
    }
}

@Composable
private fun BulletinCard(content: @Composable () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = CardBackground)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            content()
        }
    }
}

private fun bulletinError(exception: Exception): String = when (exception) {
    is TimeoutCancellationException -> "El servidor tardó demasiado. Vuelve a intentar."
    is CancellationException -> throw exception
    is IllegalArgumentException -> exception.message ?: "Revisa los datos."
    else -> "No se pudo completar la operación. Verifica la conexión y el acceso al club."
}
