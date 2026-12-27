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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BotConfig
import com.example.data.BotRule
import com.example.data.MatchType
import com.example.ui.theme.JetBrainsMono

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RulesScreen(
    config: BotConfig,
    rules: List<BotRule>,
    onSaveRule: (BotRule) -> Unit,
    onToggleRule: (BotRule, Boolean) -> Unit,
    onDeleteRule: (String) -> Unit,
    onAddStarterTemplates: (Int) -> Unit,
) {
    var editingRule by remember { mutableStateOf<BotRule?>(null) }
    var showSheet by remember { mutableStateOf(false) }

    val menuRules = remember(rules) {
        rules.filter { it.enabled && it.parsedMatchType == MatchType.MENU }
            .sortedBy { it.sortOrder }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 16.dp,
                bottom = 96.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (config.replyAllEnabled) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "Saat ini Mode ${config.parsedPreset.label} sedang aktif (balas semua chat). Ganti ke Mode \"Kata Kunci\" di Beranda agar daftar aturan di bawah digunakan.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                }
            }

            // Live menu preview derived strictly from the user's real saved rules
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Forum,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = "Tampilan Menu Angka (*menu*)",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            val previewText = buildString {
                                append("*").append(config.botName.ifBlank { "BotKu WA" }).append("*")
                                if (config.welcome.isNotBlank()) {
                                    append("\n").append(config.welcome)
                                }
                                if (menuRules.isNotEmpty()) {
                                    append("\n\n*Balas angka:*\n")
                                    append(
                                        menuRules.mapIndexed { idx, r ->
                                            "*${idx + 1}.* ${r.buttonLabel.ifBlank { r.trigger }}"
                                        }.joinToString("\n")
                                    )
                                } else {
                                    append("\n\n(Tambahkan aturan bertipe \"Menu & Tombol\" agar tampil di daftar angka.)")
                                }
                            }
                            Text(
                                text = previewText,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                }
            }

            if (rules.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(36.dp),
                            )
                            Text(
                                text = "Belum Ada Aturan Balasan",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Tambahkan kata kunci dan balasan Anda sendiri, atau mulai dengan 3 aturan dasar yang bisa langsung diubah.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Button(
                                onClick = { onAddStarterTemplates(0) },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.testTag("add_starter_rules_button"),
                            ) {
                                Text("Isi 3 Aturan Awal")
                            }
                        }
                    }
                }
            } else {
                items(rules.sortedBy { it.sortOrder }, key = { it.id }) { rule ->
                    RuleItemCard(
                        rule = rule,
                        onToggle = { enabled -> onToggleRule(rule, enabled) },
                        onEdit = {
                            editingRule = rule
                            showSheet = true
                        },
                        onDelete = { onDeleteRule(rule.id) },
                    )
                }
            }
        }

        FloatingActionButton(
            onClick = {
                editingRule = BotRule(sortOrder = rules.size.toLong())
                showSheet = true
            },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("add_rule_fab"),
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "Tambah aturan baru",
            )
        }
    }

    if (showSheet && editingRule != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showSheet = false },
            sheetState = sheetState,
        ) {
            RuleEditorSheetContent(
                initial = editingRule!!,
                onDismiss = { showSheet = false },
                onSave = { updated ->
                    onSaveRule(updated)
                    showSheet = false
                },
            )
        }
    }
}

@Composable
private fun RuleItemCard(
    rule: BotRule,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Text(
                            text = rule.trigger,
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    ) {
                        Text(
                            text = rule.parsedMatchType.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            maxLines = 1,
                        )
                    }
                }
                Switch(
                    checked = rule.enabled,
                    onCheckedChange = onToggle,
                    modifier = Modifier.testTag("toggle_rule_switch"),
                )
            }

            if (rule.buttonLabel.isNotBlank()) {
                Text(
                    text = "Label tombol: ${rule.buttonLabel}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            Text(
                text = rule.replyText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.testTag("edit_rule_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = "Ubah aturan",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("delete_rule_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "Hapus aturan",
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}

@Composable
private fun RuleEditorSheetContent(
    initial: BotRule,
    onDismiss: () -> Unit,
    onSave: (BotRule) -> Unit,
) {
    var trigger by remember(initial) { mutableStateOf(initial.trigger) }
    var buttonLabel by remember(initial) { mutableStateOf(initial.buttonLabel) }
    var replyText by remember(initial) { mutableStateOf(initial.replyText) }
    var matchType by remember(initial) { mutableStateOf(initial.parsedMatchType) }
    var errorText by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = if (initial.id.isBlank()) "Tambah Aturan Bot" else "Ubah Aturan Bot",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )

        OutlinedTextField(
            value = trigger,
            onValueChange = { if (it.length <= 60) trigger = it },
            label = { Text("Kata kunci pemicu") },
            placeholder = { Text("contoh: info, harga, alamat") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("rule_trigger_input"),
        )

        OutlinedTextField(
            value = buttonLabel,
            onValueChange = { if (it.length <= 30) buttonLabel = it },
            label = { Text("Label tombol / menu angka (opsional)") },
            placeholder = { Text("contoh: Info Toko") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("rule_label_input"),
        )

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Cara Pencocokan",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MatchType.entries.forEach { option ->
                    FilterChip(
                        selected = matchType == option,
                        onClick = { matchType = option },
                        label = {
                            Text(
                                text = when (option) {
                                    MatchType.MENU -> "Menu"
                                    MatchType.EXACT -> "Persis"
                                    MatchType.CONTAINS -> "Mengandung"
                                },
                                maxLines = 1,
                            )
                        },
                    )
                }
            }
        }

        OutlinedTextField(
            value = replyText,
            onValueChange = { if (it.length <= 1000) replyText = it },
            label = { Text("Isi balasan WhatsApp") },
            placeholder = { Text("Tulis balasan yang akan dikirim bot...") },
            minLines = 3,
            maxLines = 6,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("rule_reply_input"),
        )

        if (errorText != null) {
            Text(
                text = errorText.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f),
            ) {
                Text("Batal")
            }
            Button(
                onClick = {
                    val cleanTrigger = trigger.trim()
                    val cleanReply = replyText.trim()
                    if (cleanTrigger.isEmpty()) {
                        errorText = "Kata kunci tidak boleh kosong."
                        return@Button
                    }
                    if (cleanReply.isEmpty()) {
                        errorText = "Isi balasan tidak boleh kosong."
                        return@Button
                    }
                    onSave(
                        initial.copy(
                            trigger = cleanTrigger,
                            buttonLabel = buttonLabel.trim(),
                            replyText = cleanReply,
                            matchType = matchType.key,
                        )
                    )
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("save_rule_button"),
            ) {
                Text("Simpan")
            }
        }
    }
}
