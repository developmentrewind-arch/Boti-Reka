package com.example.data

import java.util.Calendar
import java.util.Locale

enum class MatchType(val key: String, val label: String) {
    MENU("menu", "Menu"),
    EXACT("exact", "Persis"),
    CONTAINS("contains", "Mengandung");

    companion object {
        fun fromKey(raw: String?): MatchType =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: MENU
    }
}

enum class BotPresetMode(
    val key: String,
    val label: String,
    val defaultMessage: String,
    val usesReplyAll: Boolean,
) {
    OFFLINE(
        key = "offline",
        label = "Offline",
        defaultMessage = "Admin sedang offline, silahkan beritahu apa yang dapat saya bantu untuk anda",
        usesReplyAll = true,
    ),
    BUSY(
        key = "busy",
        label = "Sibuk",
        defaultMessage = "Maaf, admin sedang sibuk saat ini. Pesan Anda sudah masuk dan akan segera dibalas.",
        usesReplyAll = true,
    ),
    HOLIDAY(
        key = "holiday",
        label = "Libur",
        defaultMessage = "Saat ini sedang libur / di luar jam operasional. Pesan Anda akan dibalas saat kami buka kembali.",
        usesReplyAll = true,
    ),
    RULES(
        key = "rules",
        label = "Kata Kunci",
        defaultMessage = "",
        usesReplyAll = false,
    );

    companion object {
        fun fromKey(raw: String?, fallbackReplyAll: Boolean): BotPresetMode {
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) }?.let { return it }
            return if (fallbackReplyAll) OFFLINE else RULES
        }
    }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class BotConfig(
    val id: String = "local",
    val botName: String = "BotKu WA",
    val welcome: String = "Halo! Selamat datang. Balas angka atau ketik kata kunci di bawah:",
    val helpText: String = "Ketik *menu* untuk melihat daftar perintah.",
    val autoReplyEnabled: Boolean = true,
    val replyAllEnabled: Boolean = true,
    val activePreset: String = BotPresetMode.OFFLINE.key,
    val defaultReply: String = DEFAULT_OFFLINE_REPLY,
    val replyInGroups: Boolean = false,
    val cooldownSeconds: Long = 3L,
    val scheduleEnabled: Boolean = false,
    val scheduleStartHour: Int = 21,
    val scheduleStartMinute: Int = 0,
    val scheduleEndHour: Int = 7,
    val scheduleEndMinute: Int = 0,
    val excludedContacts: List<String> = emptyList(),
    val updatedAt: Long = 0L,
) {
    val parsedPreset: BotPresetMode
        get() = BotPresetMode.fromKey(activePreset, replyAllEnabled)

    fun scheduleLabel(): String = String.format(
        Locale.US,
        "%02d:%02d – %02d:%02d",
        scheduleStartHour.coerceIn(0, 23),
        scheduleStartMinute.coerceIn(0, 59),
        scheduleEndHour.coerceIn(0, 23),
        scheduleEndMinute.coerceIn(0, 59),
    )

    fun isWithinSchedule(nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (!scheduleEnabled) return true
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val nowMinutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val startMinutes = scheduleStartHour.coerceIn(0, 23) * 60 + scheduleStartMinute.coerceIn(0, 59)
        val endMinutes = scheduleEndHour.coerceIn(0, 23) * 60 + scheduleEndMinute.coerceIn(0, 59)
        return when {
            startMinutes == endMinutes -> true
            startMinutes < endMinutes -> nowMinutes in startMinutes until endMinutes
            else -> nowMinutes >= startMinutes || nowMinutes < endMinutes
        }
    }

    fun isSenderExcluded(senderName: String): Boolean {
        val cleanSender = senderName.trim()
        if (cleanSender.isEmpty() || excludedContacts.isEmpty()) return false
        return excludedContacts.any { pattern ->
            val cleanPattern = pattern.trim()
            cleanPattern.isNotEmpty() && cleanSender.contains(cleanPattern, ignoreCase = true)
        }
    }

    companion object {
        const val DEFAULT_OFFLINE_REPLY =
            "Admin sedang offline, silahkan beritahu apa yang dapat saya bantu untuk anda"
    }
}

data class BotRule(
    val id: String = "",
    val trigger: String = "",
    val buttonLabel: String = "",
    val replyText: String = "",
    val matchType: String = MatchType.MENU.key,
    val enabled: Boolean = true,
    val sortOrder: Long = 0L,
) {
    val parsedMatchType: MatchType
        get() = MatchType.fromKey(matchType)
}

data class BotActivityLog(
    val id: String,
    val sender: String,
    val packageName: String,
    val incomingText: String,
    val replySent: String,
    val matchedLabel: String,
    val succeeded: Boolean,
    val errorNote: String = "",
    val timestampMillis: Long,
)
