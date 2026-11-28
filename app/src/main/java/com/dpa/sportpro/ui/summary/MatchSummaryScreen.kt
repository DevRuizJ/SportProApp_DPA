package com.dpa.sportpro.ui.summary

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.dpa.sportpro.data.repository.MatchSummary
import com.dpa.sportpro.data.repository.MatchSummaryRepository
import com.dpa.sportpro.domain.match.LiveMatch
import com.dpa.sportpro.ui.components.SportProScreenHeader
import com.dpa.sportpro.ui.theme.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

@Composable
fun MatchSummaryScreen(match: LiveMatch, owner: Boolean, onBack: () -> Unit) {
    val repo = remember(match.id) { MatchSummaryRepository(match.id) }
    val scope = rememberCoroutineScope()
    var record by remember { mutableStateOf<MatchSummary?>(null) }
    var loaded by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var confirm by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(match.id, owner, reload) {
        loaded = false
        record = null
        error = null
        repo.observe(owner).catch {
            loaded = true
            error = "No se pudo consultar el resumen. Verifica la conexión y los permisos."
        }.collect {
            loaded = true
            record = it
        }
    }

    fun action(block: suspend () -> Unit) {
        busy = true
        error = null
        scope.launch {
            try { withTimeout(15_000) { block() } }
            catch (_: TimeoutCancellationException) { error = "El servidor tardó demasiado. Actualiza antes de reintentar." }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { error = "No se pudo guardar el cambio del resumen." }
            finally { busy = false }
        }
    }

    val summary = record
    var text by rememberSaveable(match.id, summary?.requestId, summary?.status) {
        mutableStateOf(summary?.text.orEmpty())
    }
    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SportProScreenHeader(if (owner) "Resumen IA" else "Resumen del partido",
            subtitle = "${match.home} vs. ${match.away}", onBack = onBack)
        if (!loaded || busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        error?.let {
            Text(it, color = ErrorRed)
            TextButton(onClick = { reload++ }, enabled = !busy) { Text("Actualizar") }
        }
        if (loaded && summary == null && error == null) {
            Text(if (owner) "Genera un borrador usando los eventos confirmados del partido."
                else "El entrenador aún no ha publicado el resumen.", color = TextMuted)
        }
        when (summary?.status) {
            "REQUESTED", "GENERATING" -> Text("Generando borrador…", color = TextMuted)
            "REVIEW_REQUESTED" -> Text("Comprobando que el registro del partido siga vigente…", color = TextMuted)
            "ERROR" -> Text("No se pudo completar la solicitud. Puedes volver a generarla.", color = ErrorRed)
            "STALE" -> Text("Se corrigieron eventos después de generar el borrador. Genera uno actualizado.", color = ErrorRed)
            "REJECTED" -> Text("Borrador rechazado.", color = TextMuted)
            "PUBLISHED" -> Card(colors = CardDefaults.cardColors(containerColor = CardBackground)) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Text("Publicado", color = NeonGreen)
                    Text(summary.text, color = TextWhite)
                }
            }
            "DRAFT" -> {
                Text("Revisar resumen · ${summary.eventCount} eventos confirmados", color = NeonGreen)
                OutlinedTextField(
                    value = text, onValueChange = { if (it.length <= 3000) text = it },
                    label = { Text("Borrador editable") }, enabled = !busy,
                    modifier = Modifier.fillMaxWidth(), minLines = 6,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(enabled = !busy, onClick = { confirm = "reject" }) { Text("Rechazar") }
                    Button(enabled = !busy && text.isNotBlank(), onClick = { confirm = "publish" }) { Text("Aprobar y publicar") }
                }
            }
        }
        if (owner && loaded && error == null && summary?.status in setOf(null, "ERROR", "REJECTED", "STALE")) {
            Button(enabled = !busy, onClick = { action { repo.request() } }) { Text("Generar resumen con IA") }
        }
    }
    confirm?.let { option ->
        val publish = option == "publish"
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(if (publish) "Publicar resumen" else "Rechazar borrador") },
            text = { Text(if (publish) "El resumen estará disponible para quienes tengan acceso al partido."
                else "Podrás pedir un nuevo borrador.") },
            confirmButton = { TextButton(onClick = {
                confirm = null
                action { repo.review(if (publish) text else null) }
            }) { Text(if (publish) "Publicar" else "Rechazar") } },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Cancelar") } },
        )
    }
}
