package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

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

@Keep
@IgnoreExtraProperties
data class BotConfig(
    @DocumentId val id: String = "",
    val userId: String = "",
    val botName: String = "BotKu WA",
    val nomorBot: String = "",
    val ownerNumber: String = "",
    val adminWa: String = "",
    val welcome: String = "Halo! Selamat datang di bot WhatsApp kami. Balas angka atau ketik kata kunci.",
    val helpText: String = "Ketik *menu* untuk melihat daftar perintah.",
    val tombol: Boolean = true,
    val teksCadangan: Boolean = true,
    val autoReplyEnabled: Boolean = false,
    val replyInGroups: Boolean = false,
    val cooldownSeconds: Long = 3L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toCreateMap(uid: String): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "userId" to uid,
            "botName" to botName.trim().ifBlank { "BotKu WA" }.take(60),
            "nomorBot" to sanitizePhone(nomorBot),
            "ownerNumber" to sanitizePhone(ownerNumber),
            "adminWa" to sanitizePhone(adminWa),
            "welcome" to welcome.trim().take(500),
            "helpText" to helpText.trim().take(500),
            "tombol" to tombol,
            "teksCadangan" to teksCadangan,
            "autoReplyEnabled" to autoReplyEnabled,
            "replyInGroups" to replyInGroups,
            "cooldownSeconds" to cooldownSeconds.coerceIn(1L, 60L),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }

    fun toUpdateMap(): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "botName" to botName.trim().ifBlank { "BotKu WA" }.take(60),
            "nomorBot" to sanitizePhone(nomorBot),
            "ownerNumber" to sanitizePhone(ownerNumber),
            "adminWa" to sanitizePhone(adminWa),
            "welcome" to welcome.trim().take(500),
            "helpText" to helpText.trim().take(500),
            "tombol" to tombol,
            "teksCadangan" to teksCadangan,
            "autoReplyEnabled" to autoReplyEnabled,
            "replyInGroups" to replyInGroups,
            "cooldownSeconds" to cooldownSeconds.coerceIn(1L, 60L),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }

    companion object {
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

@Keep
@IgnoreExtraProperties
data class BotRule(
    @DocumentId val id: String = "",
    val userId: String = "",
    val trigger: String = "",
    val buttonLabel: String = "",
    val replyText: String = "",
    val matchType: String = MatchType.MENU.key,
    val enabled: Boolean = true,
    val sortOrder: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedMatchType: MatchType
        get() = MatchType.fromKey(matchType)

    fun toCreateMap(uid: String): Map<String, Any> {
        val cleanTrigger = trigger.trim().lowercase().take(60)
        val cleanLabel = buttonLabel.trim().ifBlank { cleanTrigger.replaceFirstChar { it.uppercase() } }.take(30)
        return mapOf(
            "userId" to uid,
            "trigger" to cleanTrigger,
            "buttonLabel" to cleanLabel,
            "replyText" to replyText.trim().take(1000),
            "matchType" to parsedMatchType.key,
            "enabled" to enabled,
            "sortOrder" to sortOrder.coerceIn(0L, 999L),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
    }

    fun toUpdateMap(): Map<String, Any> {
        val cleanTrigger = trigger.trim().lowercase().take(60)
        val cleanLabel = buttonLabel.trim().ifBlank { cleanTrigger.replaceFirstChar { it.uppercase() } }.take(30)
        return mapOf(
            "trigger" to cleanTrigger,
            "buttonLabel" to cleanLabel,
            "replyText" to replyText.trim().take(1000),
            "matchType" to parsedMatchType.key,
            "enabled" to enabled,
            "sortOrder" to sortOrder.coerceIn(0L, 999L),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
    }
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
