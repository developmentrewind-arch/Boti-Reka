package com.example.data

enum class MatchType(val key: String, val label: String) {
    MENU("menu", "Menu & Tombol"),
    EXACT("exact", "Cocok Persis"),
    CONTAINS("contains", "Mengandung Kata");

    companion object {
        fun fromKey(raw: String?): MatchType =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: MENU
    }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class BotConfig(
    val id: String = "local",
    val userId: String = "local",
    val botName: String = "BotKu WA",
    val nomorBot: String = "",
    val ownerNumber: String = "",
    val adminWa: String = "",
    val welcome: String = "Halo! Selamat datang di bot WhatsApp kami. Balas angka atau ketik kata kunci.",
    val helpText: String = "Ketik *menu* untuk melihat daftar perintah.",
    val tombol: Boolean = true,
    val teksCadangan: Boolean = true,
    val autoReplyEnabled: Boolean = true,
    val replyAllEnabled: Boolean = true,
    val defaultReply: String = DEFAULT_OFFLINE_REPLY,
    val replyInGroups: Boolean = false,
    val cooldownSeconds: Long = 3L,
    val updatedAt: Long = 0L,
) {
    companion object {
        const val DEFAULT_OFFLINE_REPLY =
            "Admin sedang offline, silahkan beritahu apa yang dapat saya bantu untuk anda"

        fun sanitizePhone(input: String): String {
            val digits = input.filter { it.isDigit() }
            if (digits.isEmpty()) return ""
            return when {
                digits.startsWith("0") -> "62${digits.drop(1)}"
                digits.startsWith("62") -> digits
                else -> digits
            }.take(20)
        }
    }
}

data class BotRule(
    val id: String = "",
    val userId: String = "local",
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
