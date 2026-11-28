package com.dpa.sportpro.push

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.dpa.sportpro.ui.theme.ErrorRed
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

@Composable
fun PushNotificationsControl(userUid: String) {
    val context = LocalContext.current.applicationContext
    var enabled by remember(userUid) { mutableStateOf(PushDevices.enabled(context, userUid)) }
    var error by remember(userUid) { mutableStateOf<String?>(null) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            PushDevices.setEnabled(context, userUid, true)
            enabled = true
        } else {
            error = "Puedes habilitar las notificaciones desde los ajustes del dispositivo."
        }
    }
    LaunchedEffect(userUid, enabled) {
        if (enabled && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
            try {
                PushDevices.register(context, userUid, FirebaseMessaging.getInstance().token.await()).await()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                error = "No se pudieron registrar las notificaciones en este dispositivo."
            }
        }
    }
    TextButton(onClick = {
        error = null
        if (enabled) {
            PushDevices.setEnabled(context, userUid, false)
            enabled = false
            PushDevices.remove(context, userUid)
        } else if (context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
            PushDevices.setEnabled(context, userUid, true)
            enabled = true
        } else {
            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }) { Text(if (enabled) "Desactivar notificaciones" else "Activar notificaciones") }
    error?.let { Text(it, color = ErrorRed) }
}
