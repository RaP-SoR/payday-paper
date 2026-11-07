# Payday (Paper)

Zählt **individuelle aktive Spielzeit** und zahlt Belohnungen aus (Standard: Vault/Essentials-Economy). AFK pausiert den Fortschritt; bereits gesammelte Minuten bleiben erhalten.

Beispiel: 10 Minuten gespielt → AFK → zurück → es fehlen noch 50 Minuten bis zur Stunden-Auszahlung. Es zählt keine Server-Wanduhr, sondern nur aktive Spielerminuten.

## Anforderungen

| Komponente | Pflicht? | Rolle |
|---|---|---|
| Paper 26.2+ (Java 25) | ja | Server |
| Vault + Economy-Provider (z. B. EssentialsX Economy) | nein* | Auszahlung |
| Essentials | nein | optional AFK (`afk.mode: essentials` / `both`) |
| PlaceholderAPI | nein | `%payday_*%` für TAB/Scoreboard |
| LuckPerms | nein | nur normale Bukkit-Permissions |

\* Ohne Vault/Economy läuft Payday weiter (Zeit, Level, Befehle, API), Auszahlungen werden übersprungen. Die Konsole zeigt beim Start eine klare Warnung.

### Minimalbetrieb

Nur Paper + Payday:

- `storage.type: yaml`
- `afk.mode: internal`
- Keine Auszahlung, bis Vault + Economy vorhanden sind

### Empfohlener Stack

Vault + EssentialsX (Economy + AFK) + PlaceholderAPI + LuckPerms.

## Speicher

```yaml
storage:
  type: yaml    # oder sqlite
  save-interval-seconds: 60
  sqlite-file: payday.db
```

- **yaml** (Standard): `plugins/Payday/players/<uuid>.yml` — gut für kleine Server und Tests
- **sqlite**: eine Datei `plugins/Payday/payday.db`

Wechsel des Typs erfordert einen Server-Neustart (kein Auto-Migrate).

Beim Start/`/payday reload` schreibt das Plugin fehlende Keys in `config.yml` und `messages/*.yml` (bestehende Werte bleiben). Player-YAMLs mit `*-millis` werden einmalig auf `*-seconds` umgeschrieben.

## AFK

```yaml
afk:
  mode: both          # internal | essentials | both
  timeout-seconds: 180
```

- `internal` — eigene Idle-Erkennung (jede Positionsänderung, Chat, Interaktion, …)
- `essentials` — nur Essentials-AFK; fehlt Essentials → Fallback auf `internal` + Warning
- `both` — Essentials-AFK **oder** eigener Timeout

Während AFK wird kein Fortschritt gutgeschrieben. Der Stand bleibt stehen.

## Economy

```yaml
economy:
  provider: vault
```

Rewards in `interval` / `levels` nutzen `type: vault`. Weitere Provider können später ergänzt werden.

## Stats für andere Plugins

- **PlaceholderAPI:** `%payday_level%`, `%payday_count%`, `%payday_active_time%`, `%payday_progress%`, `%payday_progress_percent%`, `%payday_next%`, `%payday_next_amount%`, `%payday_currency%` / `%payday_currency_symbol%`, `%payday_afk%`
- Beträge nutzen Vault `format()` und das Essentials-`currency-symbol` (Prefix/Suffix wie in Essentials)
- **API:** `Bukkit.getServicesManager().load(PaydayApi.class)` — nur Lesen

## Befehle & Rechte

| Befehl | Recht | Beschreibung |
|---|---|---|
| `/payday` | `payday.use` | Eigener Fortschritt |
| `/payday top` | `payday.top` | Rangliste |
| `/payday playtime [spieler]` | `payday.use` / Admin für andere | Vanilla- vs. Payday-Spielzeit |
| `/payday sync <spieler>` | `payday.admin` | Absolut auf Server-Spielzeit setzen; nur **fehlende** Paydays + Geld (Spieler online) |
| `/payday set <spieler> <level> <count> <progressSeconds>` | `payday.admin` | Werte setzen (Zeit in **Sekunden**) |
| `/payday reload\|check\|pay\|reset` | `payday.admin` | Admin |

Spielzeit wird intern in **Sekunden** gespeichert (`active-seconds` / `progress-seconds`). Alte YAML-`*-millis`-Werte werden beim Laden automatisch umgerechnet.
| Auszahlungsnachricht | `payday.notify` | Chat/Actionbar |
| Keine Zählung | `payday.exempt` | z. B. Team |

## Build

```bat
gradlew.bat shadowJar
```

JAR: `build/libs/payday-0.1.0-SNAPSHOT.jar` → in `plugins/` auf dem Paper-Server legen und neu starten. Beim Enable erscheint die Abhängigkeitsübersicht in der Konsole.
