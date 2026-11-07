# Payday (Paper)

Zählt **Online-Spielzeit** (ohne `payday.exempt`) und zahlt Belohnungen aus (Standard: Vault/Essentials-Economy). Es zählt keine Server-Wanduhr, sondern nur die Zeit, während der Spieler online ist.

## Anforderungen

| Komponente | Pflicht? | Rolle |
|---|---|---|
| Paper 26.2+ (Java 25) | ja | Server |
| Vault + Economy-Provider (z. B. EssentialsX Economy) | nein* | Auszahlung |
| Essentials | nein | Währungssymbol aus `plugins/Essentials/config.yml` |
| PlaceholderAPI | nein | `%payday_*%` für TAB/Scoreboard |
| LuckPerms | nein | nur normale Bukkit-Permissions |

\* Ohne Vault/Economy läuft Payday weiter (Zeit, Level, Befehle, API), Auszahlungen werden übersprungen. Die Konsole zeigt beim Start eine klare Warnung.

### Empfohlener Stack

Vault + EssentialsX Economy + PlaceholderAPI + LuckPerms.

## Speicher

YAML-Dateien unter `plugins/Payday/players/<uuid>.yml`. Speichern im Intervall `storage.save-interval-seconds`.

Beim Upgrade auf eine neue `config-version` wird `config.yml` (mit Backup) durch eine saubere Default-Datei ersetzt. Player-YAMLs mit `*-millis` werden einmalig auf `*-seconds` umgeschrieben.

## Economy

```yaml
economy:
  provider: vault
```

Rewards in `interval` / `levels` nutzen `type: vault`. Beträge werden ohne Nachkommastellen mit Essentials-`currency-symbol` formatiert (Leerzeichen dazwischen).

## Stats für andere Plugins

- **PlaceholderAPI:** `%payday_level%`, `%payday_count%`, `%payday_active_time%`, `%payday_progress%`, `%payday_progress_percent%`, `%payday_next%`, `%payday_next_amount%`, `%payday_currency%` / `%payday_currency_symbol%`
- **API:** `Bukkit.getServicesManager().load(PaydayApi.class)` — nur Lesen

## Befehle & Rechte

| Befehl | Recht | Beschreibung |
|---|---|---|
| `/payday` | `payday.use` | Eigener Fortschritt |
| `/payday top` | `payday.top` | Rangliste |
| `/payday playtime [spieler]` | `payday.use` / Admin für andere | Vanilla- vs. Payday-Spielzeit |
| `/payday sync <spieler>` | `payday.admin` | Absolut auf Server-Spielzeit setzen; nur **fehlende** Paydays + Geld (Spieler online) |
| `/payday set <spieler> <minuten>` | `payday.admin` | Intervall-Fortschritt setzen (in **Minuten**) |
| `/payday reload\|check\|pay\|reset` | `payday.admin` | Admin |
| Auszahlungsnachricht | `payday.notify` | Chat/Actionbar |
| Keine Zählung | `payday.exempt` | z. B. Team |

Spielzeit wird intern in **Sekunden** gespeichert (`active-seconds` / `progress-seconds`).

## Build

```bat
gradlew.bat shadowJar
```

JAR: `build/libs/payday-0.1.0-SNAPSHOT.jar` → in `plugins/` auf dem Paper-Server legen und neu starten. Beim Enable erscheint die Abhängigkeitsübersicht in der Konsole.
