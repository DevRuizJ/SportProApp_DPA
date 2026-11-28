package com.dpa.sportpro.ui.community

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.dpa.sportpro.data.storage.CommunityImageEncoder
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.dpa.sportpro.data.repository.AuthSession
import com.dpa.sportpro.data.repository.ClubCommunityRepository
import com.dpa.sportpro.data.repository.CommunityPost
import com.dpa.sportpro.data.repository.CommunityThread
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
import java.util.UUID

@Composable
fun ClubCommunityScreen(clubId: String, admin: Boolean, onBack: () -> Unit) {
    val repository = remember(clubId) { ClubCommunityRepository(clubId) }
    val actor = AuthSession.profile.value?.uid ?: return
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var moderate by rememberSaveable(clubId) { mutableStateOf(false) }
    var reviewed by rememberSaveable(clubId) { mutableStateOf(false) }
    var records by remember { mutableStateOf<List<CommunityPost>>(emptyList()) }
    var blocks by remember { mutableStateOf<Set<String>>(emptySet()) }
    var threadPost by remember { mutableStateOf<CommunityPost?>(null) }
    var thread by remember { mutableStateOf<CommunityThread?>(null) }
    var report by remember { mutableStateOf<CommunityPost?>(null) }
    var reasons by remember { mutableStateOf<List<String>?>(null) }
    var suspension by remember { mutableStateOf<CommunityPost?>(null) }
    var image by remember(clubId, actor) { mutableStateOf<ByteArray?>(null) }
    var viewedImage by remember(clubId, actor) { mutableStateOf<ByteArray?>(null) }
    var text by rememberSaveable(clubId) { mutableStateOf("") }
    var postRequestId by rememberSaveable(clubId) { mutableStateOf(UUID.randomUUID().toString()) }
    var commentRequestId by rememberSaveable(clubId) { mutableStateOf(UUID.randomUUID().toString()) }
    var comment by rememberSaveable(clubId) { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf<String?>(null) }

    suspend fun loadFeed() {
        val hiddenAuthors = if (moderate) emptySet() else repository.blocklist()
        val posts = if (moderate) repository.moderation() else repository.feed()
        blocks = hiddenAuthors
        records = posts
    }

    fun runAction(action: suspend () -> Unit) {
        if (busy) return
        busy = true
        error = null
        status = null
        scope.launch {
            try {
                withTimeout(25_000) { action() }
            } catch (_: TimeoutCancellationException) {
                error = "El servidor tardó demasiado. Vuelve a intentar."
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: IllegalArgumentException) {
                error = exception.message ?: "Revisa los datos ingresados."
            } catch (_: Exception) {
                error = "No se pudo completar la operación. Revisa tu conexión, membresía y permisos."
            } finally {
                busy = false
            }
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) runAction { image = CommunityImageEncoder.encode(context.contentResolver, uri) }
    }

    fun loadPhoto(postId: String) = runAction {
        viewedImage = requireNotNull(repository.photo(postId)) { "Esta imagen ya no está disponible." }
    }

    LaunchedEffect(clubId, actor) { runAction { loadFeed() } }

    LazyColumn(
        Modifier.fillMaxSize().imePadding(),
        contentPadding = PaddingValues(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SportProScreenHeader(
                title = if (moderate) "Moderación" else "Comunidad",
                subtitle = if (moderate) "Reportes del club" else "Conversaciones del club",
                onBack = onBack,
                action = { TextButton(enabled = !busy, onClick = { runAction { loadFeed() } }) { Text("Actualizar") } },
            )
            if (admin) {
                FilterChip(
                    moderate,
                    onClick = {
                        if (!busy) {
                            moderate = !moderate
                            records = emptyList()
                            threadPost = null
                            thread = null
                            runAction { loadFeed() }
                        }
                    },
                    label = { Text(if (moderate) "Volver a Comunidad" else "Moderación") },
                    enabled = !busy,
                )
            }
            if (moderate) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(!reviewed, { reviewed = false }, label = { Text("Pendientes") })
                    FilterChip(reviewed, { reviewed = true }, label = { Text("Revisados") })
                }
            }
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            error?.let { Text(it, color = ErrorRed) }
            status?.let { Text(it, color = NeonGreen) }
        }

        if (!moderate && threadPost == null) {
            item {
                CommunityCard {
                    OutlinedTextField(
                        text, { text = it }, label = { Text("Comparte noticias con el club") },
                        enabled = !busy, modifier = Modifier.fillMaxWidth(), minLines = 2,
                    )
                    image?.let { bytes ->
                        CommunityPhoto(bytes)
                        TextButton(enabled = !busy, onClick = { image = null }) { Text("Quitar foto") }
                    }
                    TextButton(enabled = !busy, onClick = {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }) { Text(if (image == null) "Agregar foto" else "Cambiar foto") }
                    Button(
                        enabled = !busy && (text.isNotBlank() || image != null),
                        onClick = { runAction {
                            repository.publish(postRequestId, text, image)
                            image = null
                            text = ""
                            postRequestId = UUID.randomUUID().toString()
                            loadFeed()
                        } },
                    ) { Text("Publicar") }
                }
            }
        }
        val selected = threadPost
        if (selected == null) {
            val visible = if (moderate) records.filter { (it.reviewState != "PENDING") == reviewed }
                else records.filter { it.authorUid !in blocks }
            if (!busy && visible.isEmpty() && error == null) {
                item { Text(if (moderate) "No hay reportes en esta bandeja." else "El muro está vacío.", color = TextMuted) }
            }
            items(visible, key = { it.id }) { post ->
                CommunityCard {
                    Text(post.author, color = TextWhite, fontWeight = FontWeight.Bold)
                    if (post.text.isNotBlank()) Text(post.text, color = TextWhite)
                    if (post.hasPhoto) {
                        TextButton(enabled = !busy, onClick = { loadPhoto(post.id) }) { Text("Ver foto") }
                    }
                    if (moderate) {
                        Text("${post.reportCount} reportes · ${post.reviewState}", color = ErrorRed)
                        TextButton(enabled = !busy, onClick = { runAction { reasons = repository.reportReasons(post.id) } }) {
                            Text("Ver motivos")
                        }
                        if (!reviewed) {
                            Row {
                                TextButton(enabled = !busy, onClick = { runAction { repository.decide(post.id, false); loadFeed() } }) { Text("Desestimar") }
                                TextButton(enabled = !busy, onClick = { runAction { repository.decide(post.id, true); loadFeed() } }) { Text("Retirar", color = ErrorRed) }
                            }
                        }
                        if (post.authorUid != actor) {
                            TextButton(enabled = !busy, onClick = { suspension = post }) { Text("Suspender en comunidad", color = ErrorRed) }
                        }
                    } else {
                        TextButton(enabled = !busy, onClick = {
                            threadPost = post
                            comment = ""
                            commentRequestId = UUID.randomUUID().toString()
                            runAction { thread = repository.thread(post.id) }
                        }) { Text("Comentarios y reacciones") }
                        if (post.authorUid != actor) {
                            Row {
                                TextButton(enabled = !busy, onClick = { reason = ""; report = post }) { Text("Reportar") }
                                TextButton(enabled = !busy, onClick = { runAction { repository.block(post.authorUid); loadFeed() } }) {
                                    Text("Bloquear")
                                }
                            }
                        }
                    }
                }
            }
        } else {
            item {
                TextButton(enabled = !busy, onClick = { threadPost = null; thread = null }) { Text("Volver al muro") }
                CommunityCard {
                    Text(selected.author, fontWeight = FontWeight.Bold)
                    if (selected.text.isNotBlank()) Text(selected.text)
                    if (selected.hasPhoto) {
                        TextButton(enabled = !busy, onClick = { loadPhoto(selected.id) }) { Text("Ver foto") }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("LIKE" to "Me gusta", "LOVE" to "Me encanta").forEach { (kind, label) ->
                            val count = if (kind == "LIKE") thread?.likes ?: 0 else thread?.loves ?: 0
                            FilterChip(
                                selected = thread?.ownReaction == kind,
                                enabled = thread != null && !busy,
                                onClick = { runAction {
                                    repository.react(selected.id, kind, thread?.ownReaction != kind)
                                    thread = repository.thread(selected.id)
                                } },
                                label = { Text("$label · $count") },
                            )
                        }
                    }
                    OutlinedTextField(
                        comment, { comment = it }, label = { Text("Escribe un comentario") },
                        modifier = Modifier.fillMaxWidth(), enabled = thread != null && !busy,
                    )
                    Button(
                        onClick = { runAction {
                            repository.comment(selected.id, commentRequestId, comment)
                            commentRequestId = UUID.randomUUID().toString()
                            comment = ""
                            thread = repository.thread(selected.id)
                        } },
                        enabled = comment.isNotBlank() && thread != null && !busy,
                    ) { Text("Comentar") }
                }
            }
            items(thread?.comments.orEmpty().filter { it.authorUid !in blocks }, key = { it.id }) { reply ->
                CommunityCard {
                    Text(reply.author, fontWeight = FontWeight.Bold)
                    Text(reply.text, color = TextMuted)
                }
            }
        }
    }

    viewedImage?.let { bytes ->
        AlertDialog(
            onDismissRequest = { viewedImage = null },
            title = { Text("Foto de Comunidad") },
            text = { CommunityPhoto(bytes) },
            confirmButton = { TextButton(onClick = { viewedImage = null }) { Text("Cerrar") } },
        )
    }
    report?.let { post ->
        AlertDialog(
            onDismissRequest = { report = null },
            title = { Text("Reportar publicación") },
            text = { OutlinedTextField(reason, { reason = it }, label = { Text("Motivo") }) },
            confirmButton = { TextButton(enabled = reason.isNotBlank() && !busy, onClick = {
                report = null
                runAction { repository.report(post.id, reason); loadFeed(); status = "Reporte recibido." }
            }) { Text("Enviar reporte") } },
            dismissButton = { TextButton(onClick = { report = null }) { Text("Cancelar") } },
        )
    }
    reasons?.let { details ->
        AlertDialog(
            onDismissRequest = { reasons = null },
            title = { Text("Motivos de reporte") },
            text = { LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) { items(details) { Text(it) } } },
            confirmButton = { TextButton(onClick = { reasons = null }) { Text("Cerrar") } },
        )
    }
    suspension?.let { post ->
        AlertDialog(
            onDismissRequest = { suspension = null },
            title = { Text("Suspender en comunidad") },
            text = { Text("Esta acción impide publicar, comentar y reaccionar en este club.") },
            confirmButton = { TextButton(enabled = !busy, onClick = {
                suspension = null
                runAction { repository.suspendAuthor(post); status = "Suspensión registrada en el club." }
            }) { Text("Suspender") } },
            dismissButton = { TextButton(onClick = { suspension = null }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun CommunityPhoto(bytes: ByteArray) {
    val context = LocalContext.current
    val request = remember(context, bytes) {
        ImageRequest.Builder(context).data(bytes)
            .diskCachePolicy(CachePolicy.DISABLED)
            .memoryCachePolicy(CachePolicy.DISABLED)
            .build()
    }
    AsyncImage(model = request, contentDescription = "Imagen de la publicación",
        modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp))
}

@Composable
private fun CommunityCard(content: @Composable () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = CardBackground)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            content()
        }
    }
}
