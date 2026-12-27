package com.example.data

import android.content.Context
import kotlinx.coroutines.flow.Flow
import java.util.UUID

/**
 * Local-first repository backed directly by BotRuntimeStore so BotKu works
 * immediately on device with zero login and zero network required.
 */
class BotRepository(
    private val appContext: Context,
) {
    fun ensureRuntimeLoaded() {
        BotRuntimeStore.ensureLoaded(appContext)
    }

    fun ensureDefaultSetupIfEmpty(): Boolean =
        BotRuntimeStore.ensureDefaultSetup(appContext)

    fun observeConfig(): Flow<BotConfig> = BotRuntimeStore.configFlow

    fun observeRules(): Flow<List<BotRule>> = BotRuntimeStore.rulesFlow

    fun observeLogs(): Flow<List<BotActivityLog>> = BotRuntimeStore.logsFlow

    fun clearActivityLogs() {
        BotRuntimeStore.clearLogs(appContext)
    }

    fun saveConfig(config: BotConfig): Result<Unit> = runCatching {
        val cleanName = config.botName.trim()
        require(cleanName.isNotEmpty() && cleanName.length <= 60) {
            "Nama bot wajib 1–60 karakter."
        }
        BotRuntimeStore.saveConfig(appContext, config)
    }

    fun setAutoReplyEnabled(enabled: Boolean, currentConfig: BotConfig): Result<Unit> =
        saveConfig(currentConfig.copy(autoReplyEnabled = enabled))

    fun applyPresetMode(mode: BotPresetMode, currentConfig: BotConfig): Result<Unit> {
        val updated = if (mode.usesReplyAll) {
            currentConfig.copy(
                activePreset = mode.key,
                replyAllEnabled = true,
                defaultReply = mode.defaultMessage,
                autoReplyEnabled = true,
            )
        } else {
            currentConfig.copy(
                activePreset = mode.key,
                replyAllEnabled = false,
                autoReplyEnabled = true,
            )
        }
        return saveConfig(updated)
    }

    fun saveRule(rule: BotRule): Result<Unit> = runCatching {
        val cleanTrigger = rule.trigger.trim().lowercase().take(60)
        val cleanReply = rule.replyText.trim().take(1000)
        require(cleanTrigger.isNotEmpty()) { "Kata kunci wajib diisi." }
        require(cleanReply.isNotEmpty()) { "Isi balasan wajib diisi." }

        val current = BotRuntimeStore.loadRules(appContext).toMutableList()
        val normalized = rule.copy(
            id = rule.id.ifBlank { UUID.randomUUID().toString() },
            trigger = cleanTrigger,
            buttonLabel = rule.buttonLabel.trim().ifBlank {
                cleanTrigger.replaceFirstChar { it.uppercase() }
            }.take(30),
            replyText = cleanReply,
            matchType = rule.parsedMatchType.key,
            sortOrder = rule.sortOrder.coerceIn(0L, 999L),
        )
        val idx = current.indexOfFirst { it.id == normalized.id }
        if (idx >= 0) {
            current[idx] = normalized
        } else {
            current.add(normalized)
        }
        BotRuntimeStore.saveRules(appContext, current)
    }

    fun toggleRule(rule: BotRule, enabled: Boolean): Result<Unit> = runCatching {
        val current = BotRuntimeStore.loadRules(appContext).map {
            if (it.id == rule.id) it.copy(enabled = enabled) else it
        }
        BotRuntimeStore.saveRules(appContext, current)
    }

    fun deleteRule(ruleId: String): Result<Unit> = runCatching {
        val current = BotRuntimeStore.loadRules(appContext).filterNot { it.id == ruleId }
        BotRuntimeStore.saveRules(appContext, current)
    }
}
