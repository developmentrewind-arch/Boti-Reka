package com.example.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.BotConfig
import androidx.compose.material.icons.rounded.Terminal
import kotlin.math.roundToLong

@Composable
fun ConfigScreen(
    config: BotConfig,
    onSaveConfig: (BotConfig) -> Unit,
    onOpenAdvancedTermux: () -> Unit,
) {
    var botName by remember { mutableStateOf(config.botName) }
    var nomorBot by remember { mutableStateOf(config.nomorBot) }
    var ownerNumber by remember { mutableStateOf(config.ownerNumber) }
    var adminWa by remember { mutableStateOf(config.adminWa) }
    var welcome by remember { mutableStateOf(config.welcome) }
    var helpText by remember { mutableStateOf(config.helpText) }
    var tombol by remember { mutableStateOf(config.tombol) }
    var teksCadangan by remember { mutableStateOf(config.teksCadangan) }
    var replyAllEnabled by remember { mutableStateOf(config.replyAllEnabled) }
    var defaultReply by remember { mutableStateOf(config.defaultReply) }
    var replyInGroups by remember { mutableStateOf(config.replyInGroups) }
    var cooldown by remember { mutableFloatStateOf(config.cooldownSeconds.toFloat().coerceIn(1f, 60f)) }

    LaunchedEffect(config.updatedAt, config.botName, config.nomorBot) {
        botName = config.botName
        nomorBot = config.nomorBot
        ownerNumber = config.ownerNumber
        adminWa = config.adminWa
        welcome = config.welcome
        helpText = config.helpText
        tombol = config.tombol
        teksCadangan = config.teksCadangan
        replyAllEnabled = config.replyAllEnabled
        defaultReply = config.defaultReply
        replyInGroups = config.replyInGroups
        cooldown = config.cooldownSeconds.toFloat().coerceIn(1f, 60f)
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "Identitas & Nomor (setting.js)",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        OutlinedTextField(
                            value = botName,
                            onValueChange = { if (it.length <= 60) botName = it },
                            label = { Text("Nama Bot") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("config_bot_name_input"),
                        )
                        OutlinedTextField(
                            value = nomorBot,
                            onValueChange = { if (it.length <= 20) nomorBot = it },
                            label = { Text("Nomor WA Bot (format 628xxx)") },
                            supportingText = { Text("Dipakai untuk Pairing Code Baileys & tombol Buka WA. Kosongkan jika ingin login QR.") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("config_nomor_bot_input"),
                        )
                        OutlinedTextField(
                            value = ownerNumber,
                            onValueChange = { if (it.length <= 20) ownerNumber = it },
                            label = { Text("Nomor WA Pemilik (owners)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = adminWa,
                            onValueChange = { if (it.length <= 20) adminWa = it },
                            label = { Text("Nomor WA Admin Bantuan (opsional)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "Pesan Sambutan & Bantuan",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        OutlinedTextField(
                            value = welcome,
                            onValueChange = { if (it.length <= 500) welcome = it },
                            label = { Text("Pesan sambutan (ketika user ketik menu)") },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = helpText,
                            onValueChange = { if (it.length <= 500) helpText = it },
                            label = { Text("Pesan bantuan (ketika user ketik bantuan)") },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "Perilaku Bot",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        SwitchRow(
                            title = "Balas semua chat masuk",
                            subtitle = "Jika aktif, setiap pesan masuk langsung dibalas dengan pesan otomatis di bawah.",
                            checked = replyAllEnabled,
                            onCheckedChange = { replyAllEnabled = it },
                        )
                        if (replyAllEnabled) {
                            OutlinedTextField(
                                value = defaultReply,
                                onValueChange = { if (it.length <= 1000) defaultReply = it },
                                label = { Text("Pesan balasan untuk semua chat") },
                                minLines = 2,
                                maxLines = 4,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("config_default_reply_input"),
                            )
                        }
                        SwitchRow(
                            title = "Balas pesan di Grup WhatsApp",
                            subtitle = "Secara default dimatikan agar grup tidak penuh balasan otomatis.",
                            checked = replyInGroups,
                            onCheckedChange = { replyInGroups = it },
                        )
                        SwitchRow(
                            title = "Tombol interaktif (mode Baileys)",
                            subtitle = "Mengirim tombol klasik WhatsApp (maks. 3 per pesan).",
                            checked = tombol,
                            onCheckedChange = { tombol = it },
                        )
                        SwitchRow(
                            title = "Teks cadangan berangka",
                            subtitle = "Selalu kirim daftar 1, 2, 3 agar user tetap bisa membalas jika tombol tidak tampil.",
                            checked = teksCadangan,
                            onCheckedChange = { teksCadangan = it },
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Jeda balasan per kontak",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "${cooldown.roundToLong()} detik",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Slider(
                            value = cooldown,
                            onValueChange = { cooldown = it },
                            valueRange = 1f..60f,
                        )
                    }
                }
            }

            item {
                Button(
                    onClick = {
                        onSaveConfig(
                            config.copy(
                                botName = botName.trim().ifBlank { "BotKu WA" },
                                nomorBot = BotConfig.sanitizePhone(nomorBot),
                                ownerNumber = BotConfig.sanitizePhone(ownerNumber),
                                adminWa = BotConfig.sanitizePhone(adminWa),
                                welcome = welcome.trim(),
                                helpText = helpText.trim(),
                                tombol = tombol,
                                teksCadangan = teksCadangan,
                                replyAllEnabled = replyAllEnabled,
                                defaultReply = defaultReply.trim().ifBlank { BotConfig.DEFAULT_OFFLINE_REPLY },
                                replyInGroups = replyInGroups,
                                cooldownSeconds = cooldown.roundToLong().coerceIn(1L, 60L),
                            )
                        )
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("save_config_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Save,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Simpan Pengaturan")
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Terminal,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Mode Lanjutan (Opsional)",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Tidak wajib. Buka jika suatu saat ingin ekspor skrip Node.js / Termux.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        OutlinedButton(
                            onClick = onOpenAdvancedTermux,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("open_advanced_termux_button"),
                        ) {
                            Text("Buka")
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
