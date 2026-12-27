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
 * Local persistent store & instant in-memory cache shared between the UI and
 * the background Android NotificationListenerService. Works 100% offline with
 * zero login and zero disk reads per notification.
 */
object BotRuntimeStore {
    private const val PREFS_NAME = "botku_runtime_prefs"
    private const val KEY_CONFIG = "runtime_config_json"
    private const val KEY_RULES = "runtime_rules_json"
    private const val KEY_LOGS = "runtime_activity_logs_json"
    private const val KEY_STARTER_SEEDED = "local_starter_seeded"
    private const val MAX_LOGS = 80

    private val _configFlow = MutableStateFlow(BotConfig())
    val configFlow: StateFlow<BotConfig> = _configFlow.asStateFlow()

    private val _rulesFlow = MutableStateFlow<List<BotRule>>(emptyList())
    val rulesFlow: StateFlow<List<BotRule>> = _rulesFlow.asStateFlow()

    private val _logsFlow = MutableStateFlow<List<BotActivityLog>>(emptyList())
    val logsFlow: StateFlow<List<BotActivityLog>> = _logsFlow.asStateFlow()

    @Volatile
    private var logsLoaded = false

    @Volatile
    private var cachedConfig: BotConfig? = null

    @Volatile
    private var cachedRules: List<BotRule>? = null

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Synchronized
    fun ensureLoaded(context: Context) {
        if (cachedConfig == null) {
            val loaded = readConfigInternal(context)
            cachedConfig = loaded
            _configFlow.value = loaded
        }
        if (cachedRules == null) {
            val loaded = readRulesInternal(context)
            cachedRules = loaded
            _rulesFlow.value = loaded
        }
        if (!logsLoaded) {
            _logsFlow.value = readLogsInternal(context)
            logsLoaded = true
        }
    }

    @Synchronized
    fun ensureDefaultSetup(context: Context): Boolean {
        ensureLoaded(context)
        val p = prefs(context)
        if (p.getBoolean(KEY_STARTER_SEEDED, false)) return false

        if (!p.contains(KEY_CONFIG)) {
            saveConfig(
                context,
                BotConfig(
                    botName = "BotKu WA",
                    welcome = "Halo! Terima kasih sudah menghubungi. Balas angka atau ketik kata kunci di bawah:",
                    helpText = "Ketik *menu* kapan saja untuk melihat daftar pilihan otomatis.",
                    autoReplyEnabled = true,
                    replyAllEnabled = true,
                    activePreset = BotPresetMode.OFFLINE.key,
                    defaultReply = BotConfig.DEFAULT_OFFLINE_REPLY,
                    replyInGroups = false,
                    cooldownSeconds = 3L,
                    scheduleEnabled = false,
                    scheduleStartHour = 21,
                    scheduleStartMinute = 0,
                    scheduleEndHour = 7,
                    scheduleEndMinute = 0,
                    excludedContacts = emptyList(),
                ),
            )
        }

        if (cachedRules.isNullOrEmpty()) {
            val starters = listOf(
                BotRule(
                    id = UUID.randomUUID().toString(),
                    trigger = "info",
                    buttonLabel = "Info Layanan",
                    replyText = "Halo! Pesan Anda diterima otomatis. Admin akan segera menindaklanjuti jika diperlukan.",
                    matchType = MatchType.MENU.key,
                    enabled = true,
                    sortOrder = 0L,
                ),
                BotRule(
                    id = UUID.randomUUID().toString(),
                    trigger = "jam",
                    buttonLabel = "Jam Buka",
                    replyText = "Layanan kami aktif setiap hari pukul 08.00 - 21.00 WIB.",
                    matchType = MatchType.MENU.key,
                    enabled = true,
                    sortOrder = 1L,
                ),
                BotRule(
                    id = UUID.randomUUID().toString(),
                    trigger = "harga",
                    buttonLabel = "Tanya Harga",
                    replyText = "Silakan kirim detail barang/layanan yang Anda cari agar kami bisa segera kirimkan daftar harga.",
                    matchType = MatchType.CONTAINS.key,
                    enabled = true,
                    sortOrder = 2L,
                ),
            )
            saveRules(context, starters)
        }

        p.edit().putBoolean(KEY_STARTER_SEEDED, true).apply()
        return true
    }

    fun saveConfig(context: Context, config: BotConfig) {
        val cleanExcluded = config.excludedContacts
            .map { it.trim().take(60) }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
            .take(100)
        val stamped = config.copy(
            id = "local",
            botName = config.botName.trim().ifBlank { "BotKu WA" }.take(60),
            welcome = config.welcome.trim().take(500),
            helpText = config.helpText.trim().take(500),
            activePreset = BotPresetMode.fromKey(config.activePreset, config.replyAllEnabled).key,
            defaultReply = config.defaultReply.trim().take(1000).ifBlank { BotConfig.DEFAULT_OFFLINE_REPLY },
            cooldownSeconds = config.cooldownSeconds.coerceIn(1L, 60L),
            scheduleStartHour = config.scheduleStartHour.coerceIn(0, 23),
            scheduleStartMinute = config.scheduleStartMinute.coerceIn(0, 59),
            scheduleEndHour = config.scheduleEndHour.coerceIn(0, 23),
            scheduleEndMinute = config.scheduleEndMinute.coerceIn(0, 59),
            excludedContacts = cleanExcluded,
            updatedAt = System.currentTimeMillis(),
        )
        cachedConfig = stamped
        _configFlow.value = stamped

        val excludedArr = JSONArray().apply {
            cleanExcluded.forEach { put(it) }
        }
        val json = JSONObject().apply {
            put("botName", stamped.botName)
            put("welcome", stamped.welcome)
            put("helpText", stamped.helpText)
            put("autoReplyEnabled", stamped.autoReplyEnabled)
            put("replyAllEnabled", stamped.replyAllEnabled)
            put("activePreset", stamped.activePreset)
            put("defaultReply", stamped.defaultReply)
            put("replyInGroups", stamped.replyInGroups)
            put("cooldownSeconds", stamped.cooldownSeconds)
            put("scheduleEnabled", stamped.scheduleEnabled)
            put("scheduleStartHour", stamped.scheduleStartHour)
            put("scheduleStartMinute", stamped.scheduleStartMinute)
            put("scheduleEndHour", stamped.scheduleEndHour)
            put("scheduleEndMinute", stamped.scheduleEndMinute)
            put("excludedContacts", excludedArr)
            put("updatedAt", stamped.updatedAt)
        }
        prefs(context).edit().putString(KEY_CONFIG, json.toString()).apply()
    }

    fun loadConfig(context: Context): BotConfig {
        cachedConfig?.let { return it }
        return synchronized(this) {
            cachedConfig ?: readConfigInternal(context).also {
                cachedConfig = it
                _configFlow.value = it
            }
        }
    }

    private fun readConfigInternal(context: Context): BotConfig {
        val raw = prefs(context).getString(KEY_CONFIG, null) ?: return BotConfig()
        return try {
            val json = JSONObject(raw)
            val replyAll = json.optBoolean("replyAllEnabled", true)
            val excludedArr = json.optJSONArray("excludedContacts")
            val excluded = buildList {
                if (excludedArr != null) {
                    for (i in 0 until excludedArr.length()) {
                        val name = excludedArr.optString(i, "").trim()
                        if (name.isNotEmpty()) add(name)
                    }
                }
            }
            BotConfig(
                botName = json.optString("botName", "BotKu WA"),
                welcome = json.optString("welcome", "Halo! Selamat datang. Balas angka atau ketik kata kunci di bawah:"),
                helpText = json.optString("helpText", "Ketik *menu* untuk melihat daftar perintah."),
                autoReplyEnabled = json.optBoolean("autoReplyEnabled", true),
                replyAllEnabled = replyAll,
                activePreset = BotPresetMode.fromKey(json.optString("activePreset", ""), replyAll).key,
                defaultReply = json.optString("defaultReply", BotConfig.DEFAULT_OFFLINE_REPLY)
                    .ifBlank { BotConfig.DEFAULT_OFFLINE_REPLY },
                replyInGroups = json.optBoolean("replyInGroups", false),
                cooldownSeconds = json.optLong("cooldownSeconds", 3L).coerceIn(1L, 60L),
                scheduleEnabled = json.optBoolean("scheduleEnabled", false),
                scheduleStartHour = json.optInt("scheduleStartHour", 21).coerceIn(0, 23),
                scheduleStartMinute = json.optInt("scheduleStartMinute", 0).coerceIn(0, 59),
                scheduleEndHour = json.optInt("scheduleEndHour", 7).coerceIn(0, 23),
                scheduleEndMinute = json.optInt("scheduleEndMinute", 0).coerceIn(0, 59),
                excludedContacts = excluded,
                updatedAt = json.optLong("updatedAt", 0L),
            )
        } catch (_: Exception) {
            BotConfig()
        }
    }

    fun saveRules(context: Context, rules: List<BotRule>) {
        val sorted = rules.sortedBy { it.sortOrder }
        cachedRules = sorted
        _rulesFlow.value = sorted
        val arr = JSONArray()
        sorted.forEach { rule ->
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
        cachedRules?.let { return it }
        return synchronized(this) {
            cachedRules ?: readRulesInternal(context).also {
                cachedRules = it
                _rulesFlow.value = it
            }
        }
    }

    private fun readRulesInternal(context: Context): List<BotRule> {
        val raw = prefs(context).getString(KEY_RULES, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        BotRule(
                            id = obj.optString("id", UUID.randomUUID().toString()),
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
        if (!logsLoaded) {
            _logsFlow.value = readLogsInternal(context)
            logsLoaded = true
        }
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
        val updated = (listOf(entry) + _logsFlow.value).take(MAX_LOGS)
        _logsFlow.value = updated
        writeLogsInternal(context, updated)
    }

    @Synchronized
    fun clearLogs(context: Context) {
        prefs(context).edit().remove(KEY_LOGS).apply()
        _logsFlow.value = emptyList()
        logsLoaded = true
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
