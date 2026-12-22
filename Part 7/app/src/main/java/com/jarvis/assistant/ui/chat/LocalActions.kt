package com.jarvis.assistant.ui.chat

import android.app.Activity
import android.app.KeyguardManager
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.text.format.DateFormat
import com.jarvis.assistant.automation.command.LocalRequest
import com.jarvis.assistant.background.JarvisConversationService
import com.jarvis.assistant.util.AccessibilityStatus
import com.jarvis.assistant.util.PermissionHelper

internal object LocalActions {
    const val HELP = "Try status, time, Wi-Fi settings kholo, Bluetooth settings kholo or Stop. A YouTube search asks before sharing your topic."

    fun run(activity: Activity, request: LocalRequest, onSettings: (String, String) -> Unit = { _, _ -> }): String {
        if (request == LocalRequest.Stop) {
            JarvisConversationService.cancelActiveTaskFromOverlay()
            return "Stop requested. Check any action already sent to another app."
        }
        if (activity.getSystemService(KeyguardManager::class.java)?.isDeviceLocked != false)
            return "Unlock the device before continuing."
        return when (request) {
            LocalRequest.Clock -> DateFormat.getTimeFormat(activity).format(java.util.Date())
            LocalRequest.Connection -> when (PermissionHelper.accessibilityStatus(activity)) {
                AccessibilityStatus.CONNECTED -> "Accessibility connected"
                AccessibilityStatus.WAITING -> "Enabled. Waiting for Android to connect."
                AccessibilityStatus.OFF -> "Accessibility off in Android Settings"
                AccessibilityStatus.UNKNOWN -> "Connection unknown. Check Permissions."
            }
            LocalRequest.Wifi, LocalRequest.Bluetooth -> {
                val wifi = request == LocalRequest.Wifi
                val label = if (wifi) "Wi-Fi" else "Bluetooth"
                val intent = Intent(if (wifi) Settings.ACTION_WIFI_SETTINGS else Settings.ACTION_BLUETOOTH_SETTINGS)
                val handler = activity.packageManager.queryIntentActivities(intent,
                    android.content.pm.PackageManager.MATCH_SYSTEM_ONLY or android.content.pm.PackageManager.MATCH_DEFAULT_ONLY)
                    .map { it.activityInfo }.filter { it.exported }.distinctBy { it.packageName to it.name }.singleOrNull()
                    ?: return "No unique system handler for $label settings."
                intent.setClassName(handler.packageName, handler.name)
                dispatch(activity, intent, "Requested $label settings. Window not confirmed.") {
                    onSettings(handler.packageName, label)
                }
            }
            is LocalRequest.Search -> {
                val uri = Uri.Builder().scheme("https").authority("www.youtube.com").appendPath("results")
                    .appendQueryParameter("search_query", request.topic).build()
                dispatch(activity, Intent(Intent.ACTION_VIEW, uri).addCategory(Intent.CATEGORY_BROWSABLE),
                    "Search requested. Results not verified.")
            }
            LocalRequest.MissingTopic -> "Kya search karna hai?"
            else -> HELP
        }
    }

    private fun dispatch(activity: Activity, intent: Intent, receipt: String, onSent: () -> Unit = {}): String = try {
        activity.startActivity(intent)
        onSent()
        receipt
    } catch (_: android.content.ActivityNotFoundException) {
        "No app available for this request."
    } catch (_: SecurityException) {
        "Android blocked this request."
    }
}
