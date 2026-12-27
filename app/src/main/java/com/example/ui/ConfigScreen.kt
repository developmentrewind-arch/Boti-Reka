package com.example.ui

import android.app.TimePickerDialog
import android.content.Context
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.BotConfig
import com.example.data.BotPresetMode
import java.util.Locale
import kotlin.math.roundToLong

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ConfigScreen(
    config: BotConfig,
    onSaveConfig: (BotConfig) -> Unit,
) {
    val context = LocalContext.current

    var activePreset by remember { mutableStateOf(config.parsedPreset) }
    var defaultReply by remember { mutableStateOf(config.defaultReply) }
    var cooldown by remember { mutableFloatStateOf(config.cooldownSeconds.toFloat().coerceIn(1f, 60f)) }

    var scheduleEnabled by remember { mutableStateOf(config.scheduleEnabled) }
    var startHour by remember { mutableIntStateOf(config.scheduleStartHour) }
    var startMinute by remember { mutableIntStateOf(config.scheduleStartMinute) }
    var endHour by remember { mutableIntStateOf(config.scheduleEndHour) }
    var endMinute by remember { mutableIntStateOf(config.scheduleEndMinute) }

    var newExcluded by remember { mutableStateOf("") }
    val excludedContacts = remember { mutableStateListOf<String>().apply { addAll(config.excludedContacts) } }

    var botName by remember { mutableStateOf(config.botName) }
    var welcome by remember { mutableStateOf(config.welcome) }
    var helpText by remember { mutableStateOf(config.helpText) }
    var replyInGroups by remember { mutableStateOf(config.replyInGroups) }

    LaunchedEffect(config.updatedAt) {
        activePreset = config.parsedPreset
        defaultReply = config.defaultReply
        cooldown = config.cooldownSeconds.toFloat().coerceIn(1f, 60f)
        scheduleEnabled = config.scheduleEnabled
        startHour = config.scheduleStartHour
        startMinute = config.scheduleStartMinute
        endHour = config.scheduleEndHour
        endMinute = config.scheduleEndMinute
        excludedContacts.clear()
        excludedContacts.addAll(config.excludedContacts)
        botName = config.botName
        welcome = config.welcome
        helpText = config.helpText
        replyInGroups = config.replyInGroups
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
            // 1. Mode & Auto-Reply Message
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
                            text = "Mode & Pesan Otomatis",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            BotPresetMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = activePreset == mode,
                                    onClick = {
                                        activePreset = mode
                                        if (mode.usesReplyAll) {
                                            defaultReply = mode.defaultMessage
                                        }
                                    },
                                    label = { Text(mode.label, maxLines = 1) },
                                )
                            }
                        }

                        if (activePreset.usesReplyAll) {
                            OutlinedTextField(
                                value = defaultReply,
                                onValueChange = { if (it.length <= 1000) defaultReply = it },
                                label = { Text("Pesan balasan untuk semua chat") },
                                minLines = 2,
                                maxLines = 5,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("config_default_reply_input"),
                            )
                        } else {
                            Text(
                                text = "Mode Kata Kunci aktif — bot membalas sesuai daftar di tab Aturan.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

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

            // 2. Automatic Schedule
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
                        SwitchRow(
                            title = "Jadwal Aktif Otomatis",
                            subtitle = "Bot hanya membalas di rentang jam yang dipilih (mendukung lewat tengah malam, mis. 21:00 – 07:00).",
                            checked = scheduleEnabled,
                            onCheckedChange = { scheduleEnabled = it },
                        )
                        if (scheduleEnabled) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        showTimePicker(context, startHour, startMinute) { h, m ->
                                            startHour = h
                                            startMinute = m
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("schedule_start_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Schedule,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Mulai ${formatTime(startHour, startMinute)}", maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = {
                                        showTimePicker(context, endHour, endMinute) { h, m ->
                                            endHour = h
                                            endMinute = m
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("schedule_end_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Schedule,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Selesai ${formatTime(endHour, endMinute)}", maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }

            // 3. Excluded Contacts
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
                            text = "Kontak Dikecualikan",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Ketik nama kontak WhatsApp yang tidak boleh dibalas otomatis (mis. Ibu, Bos).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedTextField(
                                value = newExcluded,
                                onValueChange = { if (it.length <= 60) newExcluded = it },
                                label = { Text("Nama kontak") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("excluded_contact_input"),
                            )
                            FilledTonalIconButton(
                                onClick = {
                                    val clean = newExcluded.trim()
                                    if (clean.isNotEmpty() && excludedContacts.none { it.equals(clean, ignoreCase = true) }) {
                                        excludedContacts.add(clean)
                                        newExcluded = ""
                                    }
                                },
                                modifier = Modifier.testTag("add_excluded_contact_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "Tambah kontak dikecualikan",
                                )
                            }
                        }
                        if (excludedContacts.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                excludedContacts.forEach { name ->
                                    InputChip(
                                        selected = false,
                                        onClick = { excludedContacts.remove(name) },
                                        label = { Text(name, maxLines = 1) },
                                        trailingIcon = {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Hapus $name",
                                                modifier = Modifier.size(16.dp),
                                            )
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 4. General & Menu Settings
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
                            text = "Setelan Umum",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        OutlinedTextField(
                            value = botName,
                            onValueChange = { if (it.length <= 60) botName = it },
                            label = { Text("Nama Bot (untuk menu)") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("config_bot_name_input"),
                        )
                        OutlinedTextField(
                            value = welcome,
                            onValueChange = { if (it.length <= 500) welcome = it },
                            label = { Text("Pesan sambutan menu") },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = helpText,
                            onValueChange = { if (it.length <= 500) helpText = it },
                            label = { Text("Pesan bantuan") },
                            minLines = 2,
                            maxLines = 3,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        SwitchRow(
                            title = "Balas pesan di Grup WhatsApp",
                            subtitle = "Default mati agar grup tidak penuh balasan otomatis.",
                            checked = replyInGroups,
                            onCheckedChange = { replyInGroups = it },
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
                                welcome = welcome.trim(),
                                helpText = helpText.trim(),
                                activePreset = activePreset.key,
                                replyAllEnabled = activePreset.usesReplyAll,
                                defaultReply = defaultReply.trim().ifBlank { BotConfig.DEFAULT_OFFLINE_REPLY },
                                replyInGroups = replyInGroups,
                                cooldownSeconds = cooldown.roundToLong().coerceIn(1L, 60L),
                                scheduleEnabled = scheduleEnabled,
                                scheduleStartHour = startHour,
                                scheduleStartMinute = startMinute,
                                scheduleEndHour = endHour,
                                scheduleEndMinute = endMinute,
                                excludedContacts = excludedContacts.toList(),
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

private fun formatTime(hour: Int, minute: Int): String =
    String.format(Locale.US, "%02d:%02d", hour.coerceIn(0, 23), minute.coerceIn(0, 59))

private fun showTimePicker(
    context: Context,
    hour: Int,
    minute: Int,
    onPicked: (Int, Int) -> Unit,
) {
    TimePickerDialog(
        context,
        { _, pickedHour, pickedMinute -> onPicked(pickedHour, pickedMinute) },
        hour,
        minute,
        true,
    ).show()
}
