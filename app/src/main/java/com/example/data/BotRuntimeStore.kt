package com.example.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Local runtime cache bridging Firestore config/rules with the background
 * Android NotificationListenerService so real WhatsApp auto-replies execute
 * instantaneously even when the app UI is closed or offline.
 */
object BotRuntimeStore {
    private const val PREFS_NAME = "botku_runtime_prefs"
    private const val KEY_CONFIG = "runtime_config_json"
    private const val KEY_RULES = "runtime_rules_json"
    private const val KEY_LOGS = "runtime_activity_logs_json"
    private const val MAX_LOGS = 80

    private val _logsFlow = MutableStateFlow<List<BotActivityLog>>(emptyList())
    val logsFlow: StateFlow<List<BotActivityLog>> = _logsFlow.asStateFlow()

    @Volatile
    private var loaded = false

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Synchronized
    fun ensureLoaded(context: Context) {
        if (!loaded) {
            _logsFlow.value = readLogsInternal(context)
            loaded = true
        }
    }

    fun saveConfig(context: Context, config: BotConfig) {
        val json = JSONObject().apply {
            put("botName", config.botName)
            put("nomorBot", config.nomorBot)
            put("ownerNumber", config.ownerNumber)
            put("adminWa", config.adminWa)
            put("welcome", config.welcome)
            put("helpText", config.helpText)
            put("tombol", config.tombol)
            put("teksCadangan", config.teksCadangan)
            put("autoReplyEnabled", config.autoReplyEnabled)
            put("replyInGroups", config.replyInGroups)
            put("cooldownSeconds", config.cooldownSeconds)
        }
        prefs(context).edit().putString(KEY_CONFIG, json.toString()).apply()
    }

    fun loadConfig(context: Context): BotConfig {
        val raw = prefs(context).getString(KEY_CONFIG, null) ?: return BotConfig()
        return try {
            val json = JSONObject(raw)
            BotConfig(
                botName = json.optString("botName", "BotKu WA"),
                nomorBot = json.optString("nomorBot", ""),
                ownerNumber = json.optString("ownerNumber", ""),
                adminWa = json.optString("adminWa", ""),
                welcome = json.optString("welcome", ""),
                helpText = json.optString("helpText", ""),
                tombol = json.optBoolean("tombol", true),
                teksCadangan = json.optBoolean("teksCadangan", true),
                autoReplyEnabled = json.optBoolean("autoReplyEnabled", false),
                replyInGroups = json.optBoolean("replyInGroups", false),
                cooldownSeconds = json.optLong("cooldownSeconds", 3L).coerceIn(1L, 60L),
            )
        } catch (_: Exception) {
            BotConfig()
        }
    }

    fun saveRules(context: Context, rules: List<BotRule>) {
        val arr = JSONArray()
        rules.sortedBy { it.sortOrder }.forEach { rule ->
            arr.put(
                JSONObject().apply {
                    put("id", rule.id)
                    put("trigger", rule.trigger)
                    put("buttonLabel", rule.buttonLabel)
                    put("replyText", rule.replyText)
                    put("matchType", rule.matchType)
                    put("enabled", rule.enabled)
                    put("sortOrder", rule.sortOrder)
                }
            )
        }
        prefs(context).edit().putString(KEY_RULES, arr.toString()).apply()
    }

    fun loadRules(context: Context): List<BotRule> {
        val raw = prefs(context).getString(KEY_RULES, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        BotRule(
                            id = obj.optString("id", ""),
                            trigger = obj.optString("trigger", ""),
                            buttonLabel = obj.optString("buttonLabel", ""),
                            replyText = obj.optString("replyText", ""),
                            matchType = obj.optString("matchType", MatchType.MENU.key),
                            enabled = obj.optBoolean("enabled", true),
                            sortOrder = obj.optLong("sortOrder", i.toLong()),
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    @Synchronized
    fun appendLog(
        context: Context,
        sender: String,
        packageName: String,
        incomingText: String,
        replySent: String,
        matchedLabel: String,
        succeeded: Boolean,
        errorNote: String = "",
    ) {
        val entry = BotActivityLog(
            id = UUID.randomUUID().toString(),
            sender = sender.take(80),
            packageName = packageName,
            incomingText = incomingText.take(200),
            replySent = replySent.take(250),
            matchedLabel = matchedLabel.take(50),
            succeeded = succeeded,
            errorNote = errorNote.take(200),
            timestampMillis = System.currentTimeMillis(),
        )
        val updated = (listOf(entry) + readLogsInternal(context)).take(MAX_LOGS)
        writeLogsInternal(context, updated)
        _logsFlow.value = updated
        loaded = true
    }

    @Synchronized
    fun clearLogs(context: Context) {
        prefs(context).edit().remove(KEY_LOGS).apply()
        _logsFlow.value = emptyList()
        loaded = true
    }

    fun clearSessionCache(context: Context) {
        prefs(context).edit()
            .remove(KEY_CONFIG)
            .remove(KEY_RULES)
            .apply()
    }

    private fun readLogsInternal(context: Context): List<BotActivityLog> {
        val raw = prefs(context).getString(KEY_LOGS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        BotActivityLog(
                            id = o.optString("id", UUID.randomUUID().toString()),
                            sender = o.optString("sender", ""),
                            packageName = o.optString("packageName", ""),
                            incomingText = o.optString("incomingText", ""),
                            replySent = o.optString("replySent", ""),
                            matchedLabel = o.optString("matchedLabel", ""),
                            succeeded = o.optBoolean("succeeded", false),
                            errorNote = o.optString("errorNote", ""),
                            timestampMillis = o.optLong("timestampMillis", 0L),
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun writeLogsInternal(context: Context, logs: List<BotActivityLog>) {
        val arr = JSONArray()
        logs.forEach { log ->
            arr.put(
                JSONObject().apply {
                    put("id", log.id)
                    put("sender", log.sender)
                    put("packageName", log.packageName)
                    put("incomingText", log.incomingText)
                    put("replySent", log.replySent)
                    put("matchedLabel", log.matchedLabel)
                    put("succeeded", log.succeeded)
                    put("errorNote", log.errorNote)
                    put("timestampMillis", log.timestampMillis)
                }
            )
        }
        prefs(context).edit().putString(KEY_LOGS, arr.toString()).apply()
    }
}
