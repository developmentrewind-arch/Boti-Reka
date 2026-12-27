package com.example.service

import android.app.Notification
import android.app.PendingIntent
import android.app.RemoteInput
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.example.data.BotReplyEngine
import com.example.data.BotRule
import com.example.data.BotRuntimeStore
import com.example.data.MatchType
import java.util.concurrent.ConcurrentHashMap

/**
 * Real Android NotificationListenerService that listens to incoming
 * WhatsApp & WhatsApp Business notifications and sends genuine replies
 * using Android's RemoteInput notification action API.
 */
class WhatsAppBotListenerService : NotificationListenerService() {

    private val cooldownMap = ConcurrentHashMap<String, Long>()
    private val lastMenuBySender = ConcurrentHashMap<String, CachedMenu>()
    private val recentProcessedKeys = ConcurrentHashMap<String, Long>()

    private data class CachedMenu(
        val rules: List<BotRule>,
        val savedAtMillis: Long,
    )

    override fun onListenerConnected() {
        super.onListenerConnected()
        BotRuntimeStore.ensureLoaded(this)
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        clearCaches()
    }

    override fun onDestroy() {
        clearCaches()
        super.onDestroy()
    }

    private fun clearCaches() {
        cooldownMap.clear()
        lastMenuBySender.clear()
        recentProcessedKeys.clear()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        val pkg = sbn.packageName ?: return
        if (pkg !in WHATSAPP_PACKAGES) return

        val notification = sbn.notification ?: return
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return
        if ((notification.flags and Notification.FLAG_ONGOING_EVENT) != 0) return

        val config = BotRuntimeStore.loadConfig(this)
        if (!config.autoReplyEnabled) return

        val extras = notification.extras ?: return
        val isGroup = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
            extras.getBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION, false)) ||
            extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE) != null
        if (isGroup && !config.replyInGroups) return

        val sender = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val messageText = (
            extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
                ?: extras.getCharSequence(Notification.EXTRA_TEXT)
            )?.toString()?.trim().orEmpty()

        if (sender.isEmpty() || messageText.isEmpty()) return
        if (IGNORED_SENDERS.any { sender.equals(it, ignoreCase = true) }) return

        val now = System.currentTimeMillis()
        if (!config.isWithinSchedule(now)) return
        if (config.isSenderExcluded(sender)) return

        // Avoid replying twice to the exact same notification update burst
        val dedupKey = "$pkg|$sender|$messageText|${notification.`when`}"
        val prevProcessed = recentProcessedKeys[dedupKey] ?: 0L
        if (now - prevProcessed < DEDUP_WINDOW_MS) return
        recentProcessedKeys[dedupKey] = now
        pruneCachesIfNeeded(now)

        // Per-sender cooldown according to user's configured seconds
        val senderKey = "$pkg|$sender"
        val cooldownMs = config.cooldownSeconds.coerceIn(1L, 60L) * 1_000L
        val lastReplyTime = cooldownMap[senderKey] ?: 0L
        if (now - lastReplyTime < cooldownMs) return

        val rules = BotRuntimeStore.loadRules(this)
        val evaluation = BotReplyEngine.evaluate(
            senderName = sender,
            rawText = messageText,
            config = config,
            rules = rules,
            lastMenuRules = lastMenuBySender[senderKey]?.rules,
            nowMillis = now,
            checkAutoReplyFlag = false,
        )
        val match = (evaluation as? BotReplyEngine.EvaluationResult.Reply)?.match ?: return
        if (match.label == "Menu Utama") {
            lastMenuBySender[senderKey] = CachedMenu(
                rules = rules.filter { it.enabled && it.parsedMatchType == MatchType.MENU }.sortedBy { it.sortOrder },
                savedAtMillis = now,
            )
        }

        val replyAction = findReplyAction(notification)
        if (replyAction == null) {
            Log.w(TAG, "No RemoteInput action found for WhatsApp notification")
            BotRuntimeStore.appendLog(
                context = this,
                sender = sender,
                packageName = pkg,
                incomingText = messageText,
                replySent = match.replyText,
                matchedLabel = match.label,
                succeeded = false,
                errorNote = "Aksi balas otomatis tidak tersedia pada notifikasi ini.",
            )
            return
        }

        val remoteInputs = replyAction.remoteInputs ?: return
        val replyIntent = Intent()
        val bundle = Bundle()
        var populatedInput = false
        for (input in remoteInputs) {
            if (input.allowFreeFormInput) {
                bundle.putCharSequence(input.resultKey, match.replyText)
                populatedInput = true
            }
        }
        if (!populatedInput) return

        RemoteInput.addResultsToIntent(remoteInputs, replyIntent, bundle)

        try {
            replyAction.actionIntent.send(this, 0, replyIntent)
            cooldownMap[senderKey] = now
            BotRuntimeStore.appendLog(
                context = this,
                sender = sender,
                packageName = pkg,
                incomingText = messageText,
                replySent = match.replyText,
                matchedLabel = match.label,
                succeeded = true,
            )
        } catch (e: PendingIntent.CanceledException) {
            Log.w(TAG, "Reply PendingIntent expired before dispatch")
            BotRuntimeStore.appendLog(
                context = this,
                sender = sender,
                packageName = pkg,
                incomingText = messageText,
                replySent = match.replyText,
                matchedLabel = match.label,
                succeeded = false,
                errorNote = "Notifikasi sudah kedaluwarsa sebelum dibalas.",
            )
        } catch (e: Exception) {
            Log.e(TAG, "Unexpected error replying to WhatsApp notification", e)
            BotRuntimeStore.appendLog(
                context = this,
                sender = sender,
                packageName = pkg,
                incomingText = messageText,
                replySent = match.replyText,
                matchedLabel = match.label,
                succeeded = false,
                errorNote = e.localizedMessage ?: "Gagal mengirim balasan.",
            )
        }
    }

    private fun pruneCachesIfNeeded(now: Long) {
        if (recentProcessedKeys.size > MAX_CACHE_ENTRIES) {
            recentProcessedKeys.entries.removeIf { now - it.value > DEDUP_RETENTION_MS }
        }
        if (cooldownMap.size > MAX_CACHE_ENTRIES) {
            cooldownMap.entries.removeIf { now - it.value > COOLDOWN_RETENTION_MS }
        }
        if (lastMenuBySender.size > MAX_CACHE_ENTRIES) {
            lastMenuBySender.entries.removeIf { now - it.value.savedAtMillis > MENU_RETENTION_MS }
        }
    }

    private fun findReplyAction(notification: Notification): Notification.Action? {
        val actions = notification.actions ?: return null
        return actions.firstOrNull { action ->
            val inputs = action.remoteInputs
            !inputs.isNullOrEmpty() &&
                inputs.any { it.allowFreeFormInput } &&
                action.actionIntent != null
        }
    }

    companion object {
        private const val TAG = "BotKuListener"
        private const val DEDUP_WINDOW_MS = 4_000L
        private const val DEDUP_RETENTION_MS = 60_000L
        private const val COOLDOWN_RETENTION_MS = 3_600_000L
        private const val MENU_RETENTION_MS = 3_600_000L
        private const val MAX_CACHE_ENTRIES = 150
        private val WHATSAPP_PACKAGES = setOf("com.whatsapp", "com.whatsapp.w4b")
        private val IGNORED_SENDERS = setOf(
            "WhatsApp",
            "WhatsApp Business",
            "Checking for new messages",
            "Backup in progress",
            "Mencari pesan baru",
        )
    }
}
