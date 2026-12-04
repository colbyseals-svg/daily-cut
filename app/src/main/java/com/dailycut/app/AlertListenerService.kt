package com.dailycut.app

import android.app.Notification
import android.content.Intent
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import org.json.JSONObject
import java.util.UUID

class AlertListenerService : NotificationListenerService() {

    companion object {
        const val ACTION_NEW_ALERT = "com.dailycut.app.NEW_ALERT"
        private val DOLLAR_REGEX = Regex("\\$\\s*\\d{1,3}(?:,\\d{3})*(?:\\.\\d{1,2})?|\\$\\s*\\d+(?:\\.\\d{1,2})?")
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        val pkg = sbn.packageName ?: return
        if (pkg == packageName || pkg == "android" || pkg == "com.android.systemui") return

        val notification = sbn.notification ?: return
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return
        if ((notification.flags and Notification.FLAG_ONGOING_EVENT) != 0) return

        val extras = notification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim() ?: ""
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim() ?: ""
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim() ?: ""
        val body = if (bigText.isNotEmpty()) bigText else text
        val combined = listOf(title, body).filter { it.isNotEmpty() }.joinToString(" - ")

        if (combined.isBlank()) return

        val hasDollar = DOLLAR_REGEX.containsMatchIn(combined)
        val ignored = AlertStorage.getIgnoredPackages(this)
        val watched = AlertStorage.getWatchedPackages(this)
        val captureAll = AlertStorage.getCaptureAllDollar(this)

        val isWatched = watched.contains(pkg)
        if (!hasDollar && !isWatched) return

        val nowMs = System.currentTimeMillis()
        val sig = "$pkg|$combined"
        if (AlertStorage.isDuplicate(this, sig, nowMs)) return

        val appLabel = try {
            val ai = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(ai).toString()
        } catch (_: Exception) {
            pkg.substringAfterLast('.')
        }

        val shouldIngest = hasDollar && !ignored.contains(pkg) && (captureAll || isWatched)

        val alertObj = JSONObject().apply {
            put("id", "nat-" + UUID.randomUUID().toString().take(8))
            put("timestamp", nowMs)
            put("packageName", pkg)
            put("appName", appLabel)
            put("title", title)
            put("text", body)
            put("rawText", combined)
            put("ingested", shouldIngest)
        }

        AlertStorage.appendRawAndPending(this, alertObj, shouldIngest)

        if (shouldIngest) {
            val intent = Intent(ACTION_NEW_ALERT).apply {
                setPackage(packageName)
            }
            sendBroadcast(intent)
        }
    }
}
