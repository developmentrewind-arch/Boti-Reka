package com.example.service

import android.app.Notification
import android.app.PendingIntent
import android.app.RemoteInput
import android.content.Intent
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.example.data.BotConfig
import com.example.data.BotRule
import com.example.data.BotRuntimeStore
import com.example.data.MatchType
import java.util.concurrent.ConcurrentHashMap

/**
 * Real Android NotificationListenerService that listens to incoming
 * WhatsApp & WhatsApp Business notifications and sends genuine replies
 * using Android's RemoteInput notification action API.
 *
 * Designed for low battery/memory overhead:
 * - Immediate early exit for non-WhatsApp, summary, and ongoing notifications.
 * - Uses in-memory cached config/rules from BotRuntimeStore (zero disk I/O per message).
 * - Bounded caches with periodic cleanup to prevent memory growth.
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
        val isGroup = (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P &&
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

        // Avoid replying twice to the exact same notification update burst
        val dedupKey = "$pkg|$sender|$messageText|${notification.`when`}"
        val now = System.currentTimeMillis()
        val prevProcessed = recentProcessedKeys[dedupKey] ?: 0L
        if (now - prevProcessed < DEDUP_WINDOW_MS) return
        recentProcessedKeys[dedupKey] = now
        pruneCachesIfNeeded(now)

        // Per-sender cooldown to prevent bot-vs-bot reply loops
        val senderKey = "$pkg|$sender"
        val cooldownMs = config.cooldownSeconds.coerceIn(1L, 60L) * 1_000L
        val lastReplyTime = cooldownMap[senderKey] ?: 0L
        if (now - lastReplyTime < cooldownMs) return

        val rules = BotRuntimeStore.loadRules(this).filter { it.enabled }
        val match = resolveReply(senderKey, messageText, config, rules, now) ?: return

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

    private fun resolveReply(
        senderKey: String,
        rawText: String,
        config: BotConfig,
        rules: List<BotRule>,
        now: Long,
    ): ReplyMatch? {
        if (config.replyAllEnabled && config.defaultReply.isNotBlank()) {
            return ReplyMatch(
                replyText = config.defaultReply.trim(),
                label = "Balas Semua",
            )
        }

        val clean = rawText.trim().lowercase()
        val menuRules = rules.filter { it.parsedMatchType == MatchType.MENU }

        // 1. Numeric fallback reply matching last menu sent to this sender
        if (NUMERIC_REPLY_REGEX.matches(clean)) {
            val activeMenu = lastMenuBySender[senderKey]?.rules ?: menuRules
            val idx = clean.toIntOrNull()?.minus(1) ?: -1
            if (idx in activeMenu.indices) {
                val chosen = activeMenu[idx]
                return ReplyMatch(
                    replyText = chosen.replyText,
                    label = "#${idx + 1} ${chosen.buttonLabel}",
                )
            }
        }

        // 2. Built-in menu triggers
        if (clean in MENU_TRIGGERS) {
            lastMenuBySender[senderKey] = CachedMenu(menuRules, now)
            val menuText = buildMenuText(config, menuRules)
            return ReplyMatch(replyText = menuText, label = "Menu Utama")
        }

        // 3. Built-in help trigger
        if (clean == "bantuan" || clean == "help") {
            val adminLine = if (config.adminWa.isNotBlank()) "\nAdmin: wa.me/${config.adminWa}" else ""
            val body = "${config.helpText.ifBlank { "Ketik *menu* untuk melihat daftar perintah." }}$adminLine"
            return ReplyMatch(replyText = body, label = "Bantuan")
        }

        // 4. Exact / Menu keyword matches
        rules.firstOrNull {
            (it.parsedMatchType == MatchType.EXACT || it.parsedMatchType == MatchType.MENU) &&
                it.trigger.trim().equals(clean, ignoreCase = true)
        }?.let { rule ->
            return ReplyMatch(replyText = rule.replyText, label = rule.buttonLabel.ifBlank { rule.trigger })
        }

        // 5. Contains keyword matches
        rules.firstOrNull {
            it.parsedMatchType == MatchType.CONTAINS &&
                it.trigger.isNotBlank() &&
                clean.contains(it.trigger.trim(), ignoreCase = true)
        }?.let { rule ->
            return ReplyMatch(replyText = rule.replyText, label = rule.buttonLabel.ifBlank { rule.trigger })
        }

        return null
    }

    private fun buildMenuText(config: BotConfig, menuRules: List<BotRule>): String {
        val header = buildString {
            append("*").append(config.botName.ifBlank { "BotKu WA" }).append("*")
            if (config.welcome.isNotBlank()) {
                append("\n").append(config.welcome)
            }
        }
        if (menuRules.isEmpty()) {
            return header
        }
        val list = menuRules.mapIndexed { idx, r ->
            "*${idx + 1}.* ${r.buttonLabel.ifBlank { r.trigger }}"
        }.joinToString("\n")
        return "$header\n\n*Balas angka:*\n$list"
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

    private data class ReplyMatch(
        val replyText: String,
        val label: String,
    )

    companion object {
        private const val TAG = "BotKuListener"
        private const val DEDUP_WINDOW_MS = 4_000L
        private const val DEDUP_RETENTION_MS = 60_000L
        private const val COOLDOWN_RETENTION_MS = 3_600_000L
        private const val MENU_RETENTION_MS = 3_600_000L
        private const val MAX_CACHE_ENTRIES = 150
        private val NUMERIC_REPLY_REGEX = Regex("^\\d{1,2}$")
        private val WHATSAPP_PACKAGES = setOf("com.whatsapp", "com.whatsapp.w4b")
        private val MENU_TRIGGERS = setOf(
            "menu", "start", "halo", "hai", "hi", "hello", "p", "tes", "test",
            "assalamualaikum", "pagi", "siang", "sore", "malam", "?",
        )
        private val IGNORED_SENDERS = setOf(
            "WhatsApp",
            "WhatsApp Business",
            "Checking for new messages",
            "Backup in progress",
            "Mencari pesan baru",
        )
    }
}
