package com.dpa.sportpro.push

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import com.dpa.sportpro.MainActivity
import com.dpa.sportpro.data.repository.SportProFirestore
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import java.security.MessageDigest

internal object PushDevices {
    private fun prefs(context: Context) = context.getSharedPreferences("sportpro_notifications", Context.MODE_PRIVATE)

    fun enabled(context: Context, uid: String): Boolean =
        prefs(context).getBoolean("enabled_$uid", false)

    fun setEnabled(context: Context, uid: String, enabled: Boolean) {
        prefs(context).edit().putBoolean("enabled_$uid", enabled).apply()
    }

    fun register(context: Context, uid: String, token: String): com.google.android.gms.tasks.Task<Void> {
        val key = MessageDigest.getInstance("SHA-256").digest(token.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it.toInt() and 255) }
        val previous = prefs(context).getString("device_$uid", null)
        val devices = SportProFirestore.instance.collection("users").document(uid).collection("pushDevices")
        val task = SportProFirestore.instance.batch().apply {
            set(devices.document(key), mapOf("token" to token, "updatedAt" to FieldValue.serverTimestamp()))
            if (previous != null && previous != key) delete(devices.document(previous))
        }.commit()
        task.addOnSuccessListener {
            prefs(context).edit().putString("device_$uid", key).apply()
        }
        return task
    }

    fun remove(context: Context, uid: String) {
        val key = prefs(context).getString("device_$uid", null) ?: return
        SportProFirestore.instance.collection("users").document(uid).collection("pushDevices").document(key)
            .delete().addOnSuccessListener { prefs(context).edit().remove("device_$uid").apply() }
    }
}

class SportProMessagingService : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        if (PushDevices.enabled(this, uid) &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
            PushDevices.register(this, uid, token)
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        if (message.data["recipient"] != uid || !PushDevices.enabled(this, uid) ||
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val id = message.data["eventId"] ?: return
        val text = when (message.data["kind"]) {
            "ANNOUNCEMENT" -> "Hay un anuncio nuevo en tu club."
            "CALLOUT" -> "Tienes una convocatoria nueva."
            else -> return
        }
        val manager = getSystemService(NotificationManager::class.java)
        val channel = "sportpro_updates"
        manager.createNotificationChannel(NotificationChannel(channel, "Novedades de SportPro", NotificationManager.IMPORTANCE_DEFAULT))
        val request = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = Notification.Builder(this, channel)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("SportPro")
            .setContentText(text)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setContentIntent(request)
            .build()
        manager.notify(id, 1, notification)
    }
}
