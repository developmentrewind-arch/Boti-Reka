package com.example.data

import org.json.JSONArray
import org.json.JSONObject

/**
 * Generates real, ready-to-run Node.js + @rennzsync/baileys source files
 * and a single-paste Termux shell installer from the user's real BotConfig and BotRules.
 */
object BaileysScriptGenerator {

    fun generatePackageJson(): String = """
        {
          "name": "botku-whatsapp",
          "version": "1.0.0",
          "type": "module",
          "description": "Bot WhatsApp simpel dibuat dengan BotKu",
          "main": "index.js",
          "engines": {
            "node": ">=20"
          },
          "scripts": {
            "start": "node index.js"
          },
          "dependencies": {
            "@rennzsync/baileys": "^10.7.4",
            "pino": "^9.5.0",
            "qrcode-terminal": "^0.12.0"
          }
        }
    """.trimIndent()

    fun generateSettingJs(config: BotConfig): String {
        val botNum = BotConfig.sanitizePhone(config.nomorBot)
        val ownerNum = BotConfig.sanitizePhone(config.ownerNumber)
        val adminNum = BotConfig.sanitizePhone(config.adminWa)
        val ownersArray = if (ownerNum.isNotBlank()) "['${jsEscape(ownerNum)}']" else "[]"
        return """
            export default {
              botName: '${jsEscape(config.botName.ifBlank { "BotKu WA" })}',
              welcome: '${jsEscape(config.welcome)}',
              helpText: '${jsEscape(config.helpText)}',
              adminWa: '${jsEscape(adminNum)}',
              owners: $ownersArray,
              whatsapp: {
                nomorBot: '${jsEscape(botNum)}',
                tombol: ${config.tombol},
                teksCadangan: ${config.teksCadangan},
                replyAllEnabled: ${config.replyAllEnabled},
                defaultReply: '${jsEscape(config.defaultReply.ifBlank { BotConfig.DEFAULT_OFFLINE_REPLY })}',
                replyInGroups: ${config.replyInGroups},
                cooldownSeconds: ${config.cooldownSeconds.coerceIn(1L, 60L)},
              },
            };
        """.trimIndent()
    }

    fun generateCoreJs(config: BotConfig, rules: List<BotRule>): String {
        val activeRules = rules.filter { it.enabled }.sortedBy { it.sortOrder }
        val rulesJson = JSONArray().apply {
            activeRules.forEachIndexed { idx, r ->
                put(
                    JSONObject().apply {
                        put("id", "rule_${idx + 1}")
                        put("trigger", r.trigger.trim().lowercase())
                        put("label", r.buttonLabel.trim().ifBlank { r.trigger }.take(30))
                        put("reply", r.replyText.trim())
                        put("matchType", r.parsedMatchType.key)
                    }
                )
            }
        }.toString(2)

        return """
            // lib/core.js — Logika Bot WhatsApp (dihasilkan oleh BotKu)
            const RULES = $rulesJson;

            export function createCore({ setting }) {
              const home = [{ id: 'menu', label: 'Menu Utama' }];
              const menuRules = RULES.filter((r) => r.matchType === 'menu');
              const cooldownMs = Math.max(1, (setting.whatsapp?.cooldownSeconds || 3)) * 1000;
              const lastSent = new Map();

              function toRows(list) {
                const rows = [];
                for (let i = 0; i < list.length; i += 2) {
                  rows.push(list.slice(i, i + 2).map((r) => ({ id: r.id, label: r.label })));
                }
                return rows;
              }

              function menuScreen(name) {
                const greeting = name ? `Halo *${'$'}{name}*!` : 'Halo!';
                const body = `${'$'}{greeting}\n*${'$'}{setting.botName}*\n${'$'}{setting.welcome}`;
                const buttons = menuRules.length > 0 ? toRows(menuRules) : [home];
                return { text: body, buttons };
              }

              function helpScreen() {
                const admin = setting.adminWa ? `\n\nAdmin: wa.me/${'$'}{setting.adminWa}` : '';
                return { text: `${'$'}{setting.helpText}${'$'}{admin}`, buttons: [home] };
              }

              function checkCooldown(uid) {
                const now = Date.now();
                const prev = lastSent.get(uid) || 0;
                if (now - prev < cooldownMs) return false;
                lastSent.set(uid, now);
                return true;
              }

              function matchRule(input) {
                const clean = input.trim().toLowerCase();
                for (const r of RULES) {
                  if ((r.matchType === 'exact' || r.matchType === 'menu') && clean === r.trigger) {
                    return r;
                  }
                }
                for (const r of RULES) {
                  if (r.matchType === 'contains' && r.trigger && clean.includes(r.trigger)) {
                    return r;
                  }
                }
                return null;
              }

              return {
                home,
                start() {
                  console.log(`[core] ${'$'}{setting.botName} aktif (${'$'}{RULES.length} aturan dimuat).`);
                },
                async button(uid, name, id) {
                  if (id === 'menu') return { screen: menuScreen(name) };
                  if (id === 'help') return { screen: helpScreen() };
                  const found = RULES.find((r) => r.id === id);
                  if (found) {
                    return { screen: { text: found.reply, buttons: [home] } };
                  }
                  return { error: 'Pilihan tidak ditemukan.' };
                },
                async text(uid, name, raw) {
                  if (!checkCooldown(uid)) return null;
                  if (setting.whatsapp?.replyAllEnabled && setting.whatsapp?.defaultReply) {
                    return { text: setting.whatsapp.defaultReply, buttons: [] };
                  }
                  const clean = raw.trim().toLowerCase();
                  if (['menu', 'start', 'halo', 'hi', 'p'].includes(clean)) {
                    return menuScreen(name);
                  }
                  if (clean === 'bantuan' || clean === 'help') {
                    return helpScreen();
                  }
                  const rule = matchRule(clean);
                  if (rule) {
                    return { text: rule.reply, buttons: [home] };
                  }
                  return menuScreen(name);
                },
              };
            }
        """.trimIndent()
    }

    fun generateIndexJs(): String = """
        // index.js — Adapter WhatsApp Baileys (dihasilkan oleh BotKu)
        import fs from 'node:fs';
        import path from 'node:path';
        import makeWASocket, {
          useMultiFileAuthState,
          DisconnectReason,
          fetchLatestBaileysVersion,
          isJidGroup,
          buildButtonsMessage,
          sendClassicMessage,
        } from '@rennzsync/baileys';
        import pino from 'pino';
        import qrcode from 'qrcode-terminal';
        import setting from './setting.js';
        import { createCore } from './lib/core.js';

        const W = setting.whatsapp || {};
        const DATA_DIR = path.resolve('data');
        fs.mkdirSync(DATA_DIR, { recursive: true });
        const JID_FILE = path.join(DATA_DIR, 'jids.json');

        let jids = {};
        try { jids = JSON.parse(fs.readFileSync(JID_FILE, 'utf8')); } catch {}
        let saveTimer = null;
        function saveJids() {
          clearTimeout(saveTimer);
          saveTimer = setTimeout(() => {
            const tmp = JID_FILE + '.tmp';
            fs.writeFileSync(tmp, JSON.stringify(jids, null, 2));
            fs.renameSync(tmp, JID_FILE);
          }, 500);
        }

        const menus = new Map();
        const acks = new Map();
        let sock = null;
        let ready = false;
        let started = false;
        let btnFails = 0;

        function userOf(key) {
          const alt = key.remoteJidAlt || '';
          const raw = alt.endsWith('@s.whatsapp.net') ? alt : (key.remoteJid || '');
          const uid = raw.split('@')[0].split(':')[0].replace(/\D/g, '');
          if (uid && key.remoteJid) {
            jids[uid] = key.remoteJid;
            saveJids();
          }
          return uid;
        }

        function jidOf(uid) {
          return jids[uid] || `${'$'}{uid}@s.whatsapp.net`;
        }

        function numbered(uid, rows) {
          const flat = (rows || []).flat().filter(Boolean);
          menus.set(uid, flat.map((b) => b.id));
          if (!flat.length) return '';
          return '\n\n*Balas angka:*\n' + flat.map((b, i) => `*${'$'}{i + 1}.* ${'$'}{b.label}`).join('\n');
        }

        function watchAck(id, jid, fallback) {
          if (!id) return;
          const t = setTimeout(() => acks.delete(id), 15000);
          acks.set(id, () => {
            clearTimeout(t);
            acks.delete(id);
            btnFails++;
            if (fallback) sock.sendMessage(jid, { text: fallback }).catch(() => {});
          });
        }

        async function sendButtons(jid, text, rows) {
          const flat = (rows || []).flat().filter(Boolean);
          const ids = [];
          for (let i = 0; i < flat.length; i += 3) {
            const chunk = flat.slice(i, i + 3).map((b) => ({ id: b.id, displayText: b.label }));
            const msg = buildButtonsMessage({
              text: i === 0 ? text : 'Pilihan lainnya:',
              buttons: chunk,
            });
            const sent = await sendClassicMessage(sock, jid, msg);
            if (sent?.key?.id) ids.push(sent.key.id);
          }
          return ids;
        }

        async function send(uid, screen) {
          if (!sock || !ready || !screen) return;
          const jid = jidOf(uid);
          const text = String(screen.text || '');
          const rows = screen.buttons || [];
          const fallback = text + (rows.length ? numbered(uid, rows) : '');
          const canBtn = Boolean(W.tombol) && btnFails < 3 && rows.length > 0;
          if (!canBtn) {
            await sock.sendMessage(jid, { text: fallback });
            return;
          }
          if (W.teksCadangan) {
            await sock.sendMessage(jid, { text: fallback });
          }
          try {
            const ids = await sendButtons(jid, text, rows);
            ids.forEach((id) => watchAck(id, jid, W.teksCadangan ? null : fallback));
          } catch {
            btnFails++;
            if (!W.teksCadangan) await sock.sendMessage(jid, { text: fallback });
          }
        }

        const core = createCore({
          setting,
          platform: 'wa',
          dataFile: path.join(DATA_DIR, 'database.json'),
          notify: (uid, screen) => send(uid, screen),
        });

        function pickButton(m) {
          return (
            m?.buttonsResponseMessage?.selectedButtonId ||
            m?.listResponseMessage?.singleSelectReply?.selectedRowId ||
            m?.templateButtonReplyMessage?.selectedId ||
            (() => {
              const p = m?.interactiveResponseMessage?.nativeFlowResponseMessage?.paramsJson;
              if (!p) return null;
              try { return JSON.parse(p).id || null; } catch { return null; }
            })()
          );
        }

        async function onMessage(msg) {
          try {
            if (!msg.message || msg.key.fromMe) return;
            const jid = msg.key.remoteJid || '';
            if (jid === 'status@broadcast' || jid.endsWith('@newsletter') || jid.endsWith('@broadcast')) return;
            if (isJidGroup(jid) && !W.replyInGroups) return;

            let m = msg.message;
            if (m.ephemeralMessage) m = m.ephemeralMessage.message;
            if (m.viewOnceMessage) m = m.viewOnceMessage.message;

            const uid = userOf(msg.key);
            if (!uid) return;
            const name = msg.pushName || '';
            const rawText = (
              m.conversation ||
              m.extendedTextMessage?.text ||
              m.imageMessage?.caption ||
              m.videoMessage?.caption ||
              ''
            ).trim();

            let btn = pickButton(m);
            if (!btn && /^\d{1,2}${'$'}/.test(rawText)) {
              const list = menus.get(uid);
              const idx = Number(rawText) - 1;
              if (list && list[idx]) btn = list[idx];
            }

            await sock.readMessages([msg.key]).catch(() => {});

            if (btn) {
              const r = await core.button(uid, name, btn);
              if (r?.error) await send(uid, { text: r.error, buttons: [core.home] });
              else if (r?.alert) await send(uid, { text: r.alert, buttons: [core.home] });
              else if (r?.screen) await send(uid, r.screen);
            } else if (rawText) {
              const r = await core.text(uid, name, rawText);
              if (r) await send(uid, r);
            }
          } catch (e) {
            console.error('[msg]', e?.message || e);
          }
        }

        async function connect() {
          const { state, saveCreds } = await useMultiFileAuthState('session');
          const { version } = await fetchLatestBaileysVersion();
          sock = makeWASocket({
            version,
            auth: state,
            logger: pino({ level: 'silent' }),
            printQRInTerminal: false,
            browser: ['BotKu', 'Android', '1.0'],
          });
          sock.ev.on('creds.update', saveCreds);

          const pairNo = String(W.nomorBot || '').replace(/\D/g, '');
          if (!state.creds.registered && pairNo.length >= 10) {
            setTimeout(async () => {
              try {
                const code = await sock.requestPairingCode(pairNo);
                console.log(`\n[WhatsApp] KODE PAIRING: ${'$'}{code}\n`);
              } catch (e) {
                console.error('[pairing] gagal:', e?.message || e);
              }
            }, 3000);
          }

          sock.ev.on('connection.update', ({ connection, lastDisconnect, qr }) => {
            if (qr && !pairNo) {
              console.log('\n[WhatsApp] Scan QR di bawah ini:');
              qrcode.generate(qr, { small: true });
            }
            if (connection === 'open') {
              ready = true;
              console.log('[WhatsApp] terhubung sebagai', sock.user?.id?.split(':')[0] || pairNo);
              if (!started) {
                started = true;
                core.start();
              }
            }
            if (connection === 'close') {
              ready = false;
              const code = lastDisconnect?.error?.output?.statusCode;
              if (code === DisconnectReason.loggedOut) {
                console.log('[WhatsApp] Logout. Hapus folder session lalu jalankan ulang.');
                process.exit(0);
              }
              setTimeout(connect, code === DisconnectReason.restartRequired ? 500 : 4000);
            }
          });

          sock.ev.on('messages.update', (updates) => {
            for (const u of updates) {
              if (u.update?.status === 0 && acks.has(u.key?.id)) acks.get(u.key.id)();
            }
          });

          sock.ev.on('messages.upsert', ({ messages, type }) => {
            if (type !== 'notify') return;
            for (const msg of messages) onMessage(msg);
          });
        }

        connect();
    """.trimIndent()

    fun generateTermuxInstallerScript(config: BotConfig, rules: List<BotRule>): String {
        val pkg = generatePackageJson()
        val setting = generateSettingJs(config)
        val core = generateCoreJs(config, rules)
        val index = generateIndexJs()
        return buildString {
            appendLine("#!/data/data/com.termux/files/usr/bin/bash")
            appendLine("set -e")
            appendLine("echo \"==> Menyiapkan BotKu di Termux...\"")
            appendLine("if ! command -v node >/dev/null 2>&1; then")
            appendLine("  pkg update -y && pkg install nodejs-lts -y")
            appendLine("fi")
            appendLine("mkdir -p ~/bot-wa/lib")
            appendLine("cd ~/bot-wa")
            appendLine()
            appendLine("cat <<'BOTKU_EOF_PKG' > package.json")
            appendLine(pkg)
            appendLine("BOTKU_EOF_PKG")
            appendLine()
            appendLine("cat <<'BOTKU_EOF_SETTING' > setting.js")
            appendLine(setting)
            appendLine("BOTKU_EOF_SETTING")
            appendLine()
            appendLine("cat <<'BOTKU_EOF_CORE' > lib/core.js")
            appendLine(core)
            appendLine("BOTKU_EOF_CORE")
            appendLine()
            appendLine("cat <<'BOTKU_EOF_INDEX' > index.js")
            appendLine(index)
            appendLine("BOTKU_EOF_INDEX")
            appendLine()
            appendLine("echo \"==> Mengunduh library Baileys...\"")
            appendLine("npm install")
            appendLine("echo \"==> Menyalakan BotKu...\"")
            appendLine("npm start")
        }
    }

    private fun jsEscape(value: String): String = value
        .replace("\\", "\\\\")
        .replace("'", "\\'")
        .replace("\r", "")
        .replace("\n", "\\n")
}
