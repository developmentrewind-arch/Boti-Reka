package com.example.data

import android.content.Context
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.tasks.await

class BotRepository(
    private val db: FirebaseFirestore,
    private val appContext: Context,
) {
    private val auth = Firebase.auth

    fun ensureRuntimeLoaded() {
        BotRuntimeStore.ensureLoaded(appContext)
    }

    fun clearActivityLogs() {
        BotRuntimeStore.clearLogs(appContext)
    }

    private fun requireUserId(expectedUserId: String): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Silakan masuk dengan Google terlebih dahulu.")
        check(uid == expectedUserId) { "Akun aktif berubah; operasi dibatalkan." }
        return uid
    }

    fun observeConfig(userId: String): Flow<BotConfig> {
        val docRef = db.collection("users").document(userId)
        return docRef.snapshots()
            .map { snapshot ->
                snapshot.toObject(
                    BotConfig::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: BotConfig(userId = userId)
            }
            .onEach { config ->
                BotRuntimeStore.saveConfig(appContext, config)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                    handleFirestoreError(exceptionToLog, OperationType.GET, docRef.path)
                }
                throw error
            }
    }

    fun observeRules(userId: String): Flow<List<BotRule>> {
        val colPath = "users/$userId/rules"
        return db.collection("users").document(userId).collection("rules")
            .orderBy("sortOrder", Query.Direction.ASCENDING)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    BotRule::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .onEach { rules ->
                BotRuntimeStore.saveRules(appContext, rules)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                    handleFirestoreError(exceptionToLog, OperationType.LIST, colPath)
                }
                throw error
            }
    }

    private fun isStarterSeeded(userId: String): Boolean =
        appContext.getSharedPreferences("botku_runtime_prefs", Context.MODE_PRIVATE)
            .getBoolean("starter_seeded_$userId", false)

    private fun markStarterSeeded(userId: String) {
        appContext.getSharedPreferences("botku_runtime_prefs", Context.MODE_PRIVATE)
            .edit()
            .putBoolean("starter_seeded_$userId", true)
            .apply()
    }

    /**
     * Automatically provisions a ready-to-use BotConfig (autoReplyEnabled = true)
     * and 3 starter reply rules the very first time a user signs in, so they can
     * start replying automatically right after granting Notification Access.
     */
    suspend fun ensureDefaultSetupIfEmpty(userId: String): Result<Boolean> {
        if (isStarterSeeded(userId)) return Result.success(false)
        return try {
            val uid = requireUserId(userId)
            val userDocRef = db.collection("users").document(uid)
            val userSnap = userDocRef.get().await()
            if (!userSnap.exists()) {
                val defaultConfig = BotConfig(
                    userId = uid,
                    botName = "BotKu WA",
                    welcome = "Halo! Terima kasih sudah menghubungi. Balas angka atau ketik kata kunci di bawah:",
                    helpText = "Ketik *menu* kapan saja untuk melihat daftar pilihan otomatis.",
                    tombol = true,
                    teksCadangan = true,
                    autoReplyEnabled = true,
                    replyInGroups = false,
                    cooldownSeconds = 3L,
                )
                userDocRef.set(defaultConfig.toCreateMap(uid)).await()
                BotRuntimeStore.saveConfig(appContext, defaultConfig)
            }

            val rulesColRef = userDocRef.collection("rules")
            val rulesSnap = rulesColRef.limit(1).get().await()
            if (rulesSnap.isEmpty) {
                val starters = listOf(
                    BotRule(
                        trigger = "info",
                        buttonLabel = "Info Layanan",
                        replyText = "Halo! Pesan Anda diterima otomatis. Admin akan segera menindaklanjuti jika diperlukan.",
                        matchType = "menu",
                        enabled = true,
                        sortOrder = 0L,
                    ),
                    BotRule(
                        trigger = "jam",
                        buttonLabel = "Jam Buka",
                        replyText = "Layanan kami aktif setiap hari pukul 08.00 - 21.00 WIB.",
                        matchType = "menu",
                        enabled = true,
                        sortOrder = 1L,
                    ),
                    BotRule(
                        trigger = "harga",
                        buttonLabel = "Tanya Harga",
                        replyText = "Silakan kirim detail barang/layanan yang Anda cari agar kami bisa segera kirimkan daftar harga.",
                        matchType = "contains",
                        enabled = true,
                        sortOrder = 2L,
                    ),
                )
                starters.forEach { rule ->
                    rulesColRef.document().set(rule.toCreateMap(uid)).await()
                }
            }
            markStarterSeeded(uid)
            Result.success(true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$userId")
            Result.failure(e)
        }
    }

    suspend fun saveConfig(userId: String, config: BotConfig): Result<Unit> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val cleanName = config.botName.trim()
            require(cleanName.isNotEmpty() && cleanName.length <= 60) {
                "Nama bot wajib 1–60 karakter."
            }
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(config.toUpdateMap()).await()
            } else {
                docRef.set(config.toCreateMap(uid)).await()
            }
            BotRuntimeStore.saveConfig(appContext, config.copy(userId = uid))
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun setAutoReplyEnabled(userId: String, enabled: Boolean, currentConfig: BotConfig): Result<Unit> {
        val updated = currentConfig.copy(autoReplyEnabled = enabled)
        BotRuntimeStore.saveConfig(appContext, updated)
        return saveConfig(userId, updated)
    }

    suspend fun saveRule(userId: String, rule: BotRule): Result<Unit> {
        val isNew = rule.id.isBlank()
        val colRef = db.collection("users").document(userId).collection("rules")
        val docPath = if (isNew) "users/$userId/rules" else "users/$userId/rules/${rule.id}"
        return try {
            val uid = requireUserId(userId)
            val cleanTrigger = rule.trigger.trim()
            val cleanReply = rule.replyText.trim()
            require(cleanTrigger.isNotEmpty() && cleanTrigger.length <= 60) {
                "Kata kunci wajib 1–60 karakter."
            }
            require(cleanReply.isNotEmpty() && cleanReply.length <= 1000) {
                "Isi balasan wajib 1–1000 karakter."
            }
            val normalizedRule = rule.copy(
                buttonLabel = rule.buttonLabel.trim().ifBlank {
                    cleanTrigger.replaceFirstChar { it.uppercase() }
                }.take(30)
            )
            if (isNew) {
                colRef.document().set(normalizedRule.toCreateMap(uid)).await()
            } else {
                colRef.document(rule.id).update(normalizedRule.toUpdateMap()).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleRule(userId: String, rule: BotRule, enabled: Boolean): Result<Unit> {
        val docPath = "users/$userId/rules/${rule.id}"
        return try {
            val uid = requireUserId(userId)
            require(rule.id.isNotBlank()) { "ID aturan tidak valid." }
            db.collection("users").document(uid).collection("rules").document(rule.id)
                .update(
                    mapOf(
                        "enabled" to enabled,
                        "updatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp(),
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteRule(userId: String, ruleId: String): Result<Unit> {
        val docPath = "users/$userId/rules/$ruleId"
        return try {
            val uid = requireUserId(userId)
            require(ruleId.isNotBlank()) { "ID aturan tidak valid." }
            db.collection("users").document(uid).collection("rules").document(ruleId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
