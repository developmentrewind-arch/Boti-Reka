package com.example.ui

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BotActivityLog
import com.example.data.BotConfig
import com.example.data.BotRepository
import com.example.data.BotRule
import com.example.data.BotRuntimeStore
import com.example.data.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class BotKuViewModel(
    private val repository: BotRepository,
    private val currentUserId: String,
    appContext: Context,
) : ViewModel() {

    private val context = appContext.applicationContext

    init {
        BotRuntimeStore.ensureLoaded(context)
        viewModelScope.launch {
            repository.ensureDefaultSetupIfEmpty(currentUserId)
                .onSuccess { seeded ->
                    if (seeded) {
                        _toastEvents.tryEmit("Bot sudah disiapkan otomatis dengan 3 balasan siap pakai.")
                    }
                }
        }
    }

    val configState: StateFlow<UiState<BotConfig>> = repository.observeConfig(currentUserId)
        .map<BotConfig, UiState<BotConfig>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Error observing config", root)
            emit(UiState.Error(root.message ?: "Gagal memuat konfigurasi bot."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading,
        )

    val rulesState: StateFlow<UiState<List<BotRule>>> = repository.observeRules(currentUserId)
        .map<List<BotRule>, UiState<List<BotRule>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Error observing rules", root)
            emit(UiState.Error(root.message ?: "Gagal memuat daftar aturan."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading,
        )

    val activityLogs: StateFlow<List<BotActivityLog>> = BotRuntimeStore.logsFlow

    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toastEvents = _toastEvents.asSharedFlow()

    fun saveConfig(config: BotConfig) {
        viewModelScope.launch {
            repository.saveConfig(currentUserId, config)
                .onSuccess { _toastEvents.tryEmit("Pengaturan bot tersimpan & aktif.") }
                .onFailure { _toastEvents.tryEmit(it.message ?: "Gagal menyimpan pengaturan.") }
        }
    }

    fun toggleAutoReply(enabled: Boolean, current: BotConfig) {
        viewModelScope.launch {
            repository.setAutoReplyEnabled(currentUserId, enabled, current)
                .onSuccess {
                    _toastEvents.tryEmit(
                        if (enabled) "Auto-reply WhatsApp diaktifkan." else "Auto-reply dijeda."
                    )
                }
                .onFailure { _toastEvents.tryEmit(it.message ?: "Gagal mengubah status bot.") }
        }
    }

    fun saveRule(rule: BotRule) {
        viewModelScope.launch {
            repository.saveRule(currentUserId, rule)
                .onSuccess {
                    _toastEvents.tryEmit(
                        if (rule.id.isBlank()) "Aturan baru ditambahkan." else "Aturan diperbarui."
                    )
                }
                .onFailure { _toastEvents.tryEmit(it.message ?: "Gagal menyimpan aturan.") }
        }
    }

    fun toggleRule(rule: BotRule, enabled: Boolean) {
        viewModelScope.launch {
            repository.toggleRule(currentUserId, rule, enabled)
                .onFailure { _toastEvents.tryEmit(it.message ?: "Gagal memperbarui aturan.") }
        }
    }

    fun deleteRule(ruleId: String) {
        viewModelScope.launch {
            repository.deleteRule(currentUserId, ruleId)
                .onSuccess { _toastEvents.tryEmit("Aturan dihapus.") }
                .onFailure { _toastEvents.tryEmit(it.message ?: "Gagal menghapus aturan.") }
        }
    }

    fun clearActivityLogs() {
        BotRuntimeStore.clearLogs(context)
        _toastEvents.tryEmit("Riwayat balasan dibersihkan.")
    }

    fun addStarterTemplates(existingCount: Int) {
        viewModelScope.launch {
            val starters = listOf(
                BotRule(
                    trigger = "info",
                    buttonLabel = "Info Bot",
                    replyText = "Bot ini aktif langsung dari ponsel Anda dan dapat diekspor ke Termux Baileys.",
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
                    buttonLabel = "Cek Harga",
                    replyText = "Silakan kirim detail layanan yang Anda butuhkan agar admin dapat memberikan harga terbaik.",
                    matchType = "contains",
                    enabled = true,
                    sortOrder = (existingCount + 2).toLong(),
                ),
            )
            var okCount = 0
            for (r in starters) {
                repository.saveRule(currentUserId, r).onSuccess { okCount++ }
            }
            if (okCount > 0) {
                _toastEvents.tryEmit("$okCount aturan awal siap pakai ditambahkan.")
            } else {
                _toastEvents.tryEmit("Gagal menambahkan aturan awal.")
            }
        }
    }

    private companion object {
        const val TAG = "BotKuVM"
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
