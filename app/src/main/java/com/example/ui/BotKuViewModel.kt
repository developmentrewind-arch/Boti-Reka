package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BotActivityLog
import com.example.data.BotConfig
import com.example.data.BotPresetMode
import com.example.data.BotRepository
import com.example.data.BotRule
import com.example.data.UiState
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

class BotKuViewModel(
    private val repository: BotRepository,
) : ViewModel() {

    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toastEvents = _toastEvents.asSharedFlow()

    init {
        val seeded = repository.ensureDefaultSetupIfEmpty()
        if (seeded) {
            _toastEvents.tryEmit("BotKu siap dipakai dalam mode Offline.")
        }
    }

    val configState: StateFlow<UiState<BotConfig>> = repository.observeConfig()
        .map<BotConfig, UiState<BotConfig>> { UiState.Success(it) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading,
        )

    val rulesState: StateFlow<UiState<List<BotRule>>> = repository.observeRules()
        .map<List<BotRule>, UiState<List<BotRule>>> { UiState.Success(it) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading,
        )

    val activityLogs: StateFlow<List<BotActivityLog>> = repository.observeLogs()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList(),
        )

    fun saveConfig(config: BotConfig) {
        repository.saveConfig(config)
            .onSuccess { _toastEvents.tryEmit("Pengaturan disimpan & langsung aktif.") }
            .onFailure { _toastEvents.tryEmit(it.message ?: "Gagal menyimpan pengaturan.") }
    }

    fun toggleAutoReply(enabled: Boolean, current: BotConfig) {
        repository.setAutoReplyEnabled(enabled, current)
            .onSuccess {
                _toastEvents.tryEmit(
                    if (enabled) "Auto-reply WhatsApp diaktifkan." else "Auto-reply dijeda."
                )
            }
            .onFailure { _toastEvents.tryEmit(it.message ?: "Gagal mengubah status bot.") }
    }

    fun selectPresetMode(mode: BotPresetMode, current: BotConfig) {
        repository.applyPresetMode(mode, current)
            .onSuccess {
                _toastEvents.tryEmit("Mode diganti ke ${mode.label}.")
            }
            .onFailure { _toastEvents.tryEmit(it.message ?: "Gagal mengganti mode.") }
    }

    fun saveRule(rule: BotRule) {
        repository.saveRule(rule)
            .onSuccess {
                _toastEvents.tryEmit(
                    if (rule.id.isBlank()) "Aturan baru ditambahkan." else "Aturan diperbarui."
                )
            }
            .onFailure { _toastEvents.tryEmit(it.message ?: "Gagal menyimpan aturan.") }
    }

    fun toggleRule(rule: BotRule, enabled: Boolean) {
        repository.toggleRule(rule, enabled)
            .onFailure { _toastEvents.tryEmit(it.message ?: "Gagal memperbarui aturan.") }
    }

    fun deleteRule(ruleId: String) {
        repository.deleteRule(ruleId)
            .onSuccess { _toastEvents.tryEmit("Aturan dihapus.") }
            .onFailure { _toastEvents.tryEmit(it.message ?: "Gagal menghapus aturan.") }
    }

    fun clearActivityLogs() {
        repository.clearActivityLogs()
        _toastEvents.tryEmit("Riwayat balasan dibersihkan.")
    }

    fun addStarterTemplates(existingCount: Int) {
        val starters = listOf(
            BotRule(
                trigger = "info",
                buttonLabel = "Info Layanan",
                replyText = "Halo! Pesan Anda diterima otomatis. Admin akan segera menindaklanjuti jika diperlukan.",
                matchType = "menu",
                enabled = true,
                sortOrder = existingCount.toLong(),
            ),
            BotRule(
                trigger = "jam",
                buttonLabel = "Jam Buka",
                replyText = "Layanan aktif setiap hari pukul 08.00 - 21.00 WIB.",
                matchType = "menu",
                enabled = true,
                sortOrder = (existingCount + 1).toLong(),
            ),
            BotRule(
                trigger = "harga",
                buttonLabel = "Tanya Harga",
                replyText = "Silakan kirim detail layanan yang Anda butuhkan agar admin dapat memberikan harga terbaik.",
                matchType = "contains",
                enabled = true,
                sortOrder = (existingCount + 2).toLong(),
            ),
        )
        var okCount = 0
        for (r in starters) {
            repository.saveRule(r).onSuccess { okCount++ }
        }
        if (okCount > 0) {
            _toastEvents.tryEmit("$okCount aturan awal ditambahkan.")
        } else {
            _toastEvents.tryEmit("Gagal menambahkan aturan awal.")
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
