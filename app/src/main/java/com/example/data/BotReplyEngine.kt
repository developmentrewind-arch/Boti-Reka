package com.example.data

/**
 * Pure reply evaluation logic shared by WhatsAppBotListenerService and the
 * built-in Beranda reply tester so both always behave identically.
 */
object BotReplyEngine {
    val NUMERIC_REPLY_REGEX = Regex("^\\d{1,2}$")
    val MENU_TRIGGERS = setOf(
        "menu", "start", "halo", "hai", "hi", "hello", "p", "tes", "test",
        "assalamualaikum", "pagi", "siang", "sore", "malam", "?",
    )

    data class ReplyMatch(
        val replyText: String,
        val label: String,
    )

    sealed interface EvaluationResult {
        data class Reply(val match: ReplyMatch) : EvaluationResult
        data class Skipped(val reason: String) : EvaluationResult
    }

    fun evaluate(
        senderName: String,
        rawText: String,
        config: BotConfig,
        rules: List<BotRule>,
        lastMenuRules: List<BotRule>? = null,
        nowMillis: Long = System.currentTimeMillis(),
        checkAutoReplyFlag: Boolean = true,
    ): EvaluationResult {
        if (checkAutoReplyFlag && !config.autoReplyEnabled) {
            return EvaluationResult.Skipped("Sakelar utama bot sedang dijeda.")
        }
        if (!config.isWithinSchedule(nowMillis)) {
            return EvaluationResult.Skipped("Di luar jadwal aktif (${config.scheduleLabel()}).")
        }
        if (config.isSenderExcluded(senderName)) {
            return EvaluationResult.Skipped("Kontak \"$senderName\" ada di daftar pengecualian.")
        }
        val activeRules = rules.filter { it.enabled }.sortedBy { it.sortOrder }
        val match = resolveReply(
            rawText = rawText,
            config = config,
            rules = activeRules,
            lastMenuRules = lastMenuRules,
        )
        return if (match != null) {
            EvaluationResult.Reply(match)
        } else {
            EvaluationResult.Skipped("Tidak ada kata kunci yang cocok dengan pesan ini.")
        }
    }

    fun resolveReply(
        rawText: String,
        config: BotConfig,
        rules: List<BotRule>,
        lastMenuRules: List<BotRule>? = null,
    ): ReplyMatch? {
        if (config.replyAllEnabled && config.defaultReply.isNotBlank()) {
            return ReplyMatch(
                replyText = config.defaultReply.trim(),
                label = "Mode ${config.parsedPreset.label}",
            )
        }

        val clean = rawText.trim().lowercase()
        val menuRules = rules.filter { it.parsedMatchType == MatchType.MENU }

        if (NUMERIC_REPLY_REGEX.matches(clean)) {
            val activeMenu = lastMenuRules ?: menuRules
            val idx = clean.toIntOrNull()?.minus(1) ?: -1
            if (idx in activeMenu.indices) {
                val chosen = activeMenu[idx]
                return ReplyMatch(
                    replyText = chosen.replyText,
                    label = "#${idx + 1} ${chosen.buttonLabel.ifBlank { chosen.trigger }}",
                )
            }
        }

        if (clean in MENU_TRIGGERS) {
            return ReplyMatch(
                replyText = buildMenuText(config, menuRules),
                label = "Menu Utama",
            )
        }

        if (clean == "bantuan" || clean == "help") {
            return ReplyMatch(
                replyText = config.helpText.ifBlank { "Ketik *menu* untuk melihat daftar perintah." },
                label = "Bantuan",
            )
        }

        rules.firstOrNull {
            (it.parsedMatchType == MatchType.EXACT || it.parsedMatchType == MatchType.MENU) &&
                it.trigger.trim().equals(clean, ignoreCase = true)
        }?.let { rule ->
            return ReplyMatch(
                replyText = rule.replyText,
                label = rule.buttonLabel.ifBlank { rule.trigger },
            )
        }

        rules.firstOrNull {
            it.parsedMatchType == MatchType.CONTAINS &&
                it.trigger.isNotBlank() &&
                clean.contains(it.trigger.trim(), ignoreCase = true)
        }?.let { rule ->
            return ReplyMatch(
                replyText = rule.replyText,
                label = rule.buttonLabel.ifBlank { rule.trigger },
            )
        }

        return null
    }

    fun buildMenuText(config: BotConfig, menuRules: List<BotRule>): String {
        val header = buildString {
            append("*").append(config.botName.ifBlank { "BotKu WA" }).append("*")
            if (config.welcome.isNotBlank()) {
                append("\n").append(config.welcome)
            }
        }
        if (menuRules.isEmpty()) return header
        val list = menuRules.mapIndexed { idx, r ->
            "*${idx + 1}.* ${r.buttonLabel.ifBlank { r.trigger }}"
        }.joinToString("\n")
        return "$header\n\n*Balas angka:*\n$list"
    }
}
