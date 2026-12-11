# Payday Paper

Paper plugin that credits **online playtime** and pays rewards through **Vault**. There is no AFK detection and no real-world clock — time accrues while the player is online and does not have `payday.exempt`.

- **Plugin name:** `Payday` (folder `plugins/Payday/`)
- **Repository:** [payday-paper](https://github.com/RaP-SoR/payday-paper)
- **License:** [Apache License 2.0](LICENSE)

## Compatibility

| Target | Status |
|--------|--------|
| Paper **26.2** (api-version `26.2`, Java 25) | **Tested** — primary target |
| Paper **26.3+** | Likely compatible; not actively tested yet |

Build uses the **26.2** Paper API deliberately so the plugin matches servers still on 26.2.

## Features

- Online playtime tracking (per player, YAML storage)
- Payout modes: fixed **interval** or progressive **levels**
- Vault economy deposits and currency display via `Economy#format`
- `/payday` status, leaderboard, admin tools, vanilla playtime **sync**
- **DE / EN** player messages (`messages/de.yml`, `messages/en.yml`) — no hardcoded locale strings in Java
- Optional PlaceholderAPI placeholders and read-only `PaydayApi` service

Not included: AFK pause, SQLite, Essentials config parsing (currency goes through Vault only).

## Requirements

| Component | Required? | Role |
|-----------|-----------|------|
| Paper 26.2+ (Java 25) | yes | server |
| Vault + economy provider | no* | payouts and money formatting |
| PlaceholderAPI | no | `%payday_*%` |
| Permission plugin | no | Bukkit permissions |

\* Without Vault, progress still saves; payouts are skipped (console warning on startup).

Suggested stack: Vault, an economy plugin (e.g. EssentialsX Economy), PlaceholderAPI.

## Installation

1. Download the JAR for your **Paper line** (filename includes `paper-26.2` or `paper-26.3`, …) and copy it to `plugins/`.
2. Start the server — Payday creates `plugins/Payday/config.yml` and `messages/de.yml` / `messages/en.yml`.
3. Adjust rewards and interval, then `/payday reload`.

## Configuration

```yaml
config-version: 5

language-mode: player   # player | fixed
default-language: de    # de | en (when fixed, or fallback)

mode: interval          # interval | levels

interval:
  minutes: 60
  reward:
    type: vault
    amount: 100.0

levels:
  repeat-last: true
  stages:
    - required-minutes: 120
      reward:
        type: vault
        amount: 50.0

economy:
  provider: vault

storage:
  save-interval-seconds: 60

messages:
  payout-channel: chat  # chat | actionbar | both
```

### Keys

| Key | Description |
|-----|-------------|
| `language-mode` | `player` uses the client locale (de/en); `fixed` uses `default-language`. |
| `mode` | `interval` — same reward every N minutes; `levels` — staged requirements in `levels.stages`. |
| `interval.minutes` / `interval.reward` | Interval length and Vault reward. |
| `levels.repeat-last` | After the last stage, repeat its rules. |
| `messages.payout-channel` | Where payout notifications appear. |

**Upgrades:** When `config-version` in the jar is higher than on disk, Payday replaces `config.yml` with defaults and keeps `config.yml.bak-v<old>`. Re-apply your reward settings afterward.

**Player data:** `plugins/Payday/players/<uuid>.yml` (`active-seconds`, `progress-seconds`, payday count).

**Messages:** Edit `plugins/Payday/messages/en.yml` (or `de.yml`). On reload, new keys from the jar are merged; jar defaults may overwrite existing keys for known migration paths — back up custom text before upgrading.

## Commands

| Command | Permission | Description |
|---------|------------|-------------|
| `/payday` | `payday.use` | Your progress |
| `/payday top` | `payday.top` | Leaderboard |
| `/payday playtime [player]` | `payday.use` / `payday.admin` for others | Vanilla vs credited time |
| `/payday sync <player>` | `payday.admin` | Align to vanilla playtime; pay **missing** paydays only (player must be online) |
| `/payday set <player> <minutes>` | `payday.admin` | Set current interval progress (minutes) |
| `/payday pay <player>` | `payday.admin` | Force next payout |
| `/payday check <player>` | `payday.admin` | Show player status |
| `/payday reset <player>` | `payday.admin` | Reset stored data |
| `/payday reload` | `payday.admin` | Reload config and messages |

Alias: `/pd`.

| Permission | Default | Effect |
|------------|---------|--------|
| `payday.notify` | true | Payout chat/action bar |
| `payday.exempt` | false | Skip time tracking |
| `payday.admin` | op | Admin commands |

## PlaceholderAPI

| Placeholder | Meaning |
|-------------|---------|
| `%payday_level%` | Current level (levels mode) |
| `%payday_count%` | Completed paydays |
| `%payday_active_time%` | Total credited time (formatted) |
| `%payday_progress%` | Progress in current interval/stage |
| `%payday_progress_percent%` | Progress percent |
| `%payday_next%` | Time until next payday |
| `%payday_next_amount%` | Next reward (Vault format) |
| `%payday_currency%` / `%payday_currency_symbol%` | Vault currency name |

## API

```java
PaydayApi api = Bukkit.getServicesManager().load(PaydayApi.class);
```

Read-only: level, payday count, seconds, remaining time, next amount, `formatNextAmount`, `currencySymbol`.

## Localization

All player-visible text lives in `messages/*.yml`. Server logs and developer messages in code are **English**. To default to English for everyone, set `language-mode: fixed` and `default-language: en`.

## Build

Java 25, Gradle wrapper included.

```bash
./gradlew shadowJar
```

Windows:

```bat
gradlew.bat shadowJar
```

Output: `build/libs/payday-<version>-paper-<api-line>.jar` (e.g. `payday-0.1.0-SNAPSHOT-paper-26.2.jar`).  
The `paper-26.x` segment matches `api-version` in `plugin.yml` and the `paperApiLine` property in `build.gradle.kts`. Ship separate builds when you support multiple Paper lines.

bStats support is prepared but disabled until `MetricsService.BSTATS_PLUGIN_ID` is set from [bstats.org](https://bstats.org).

## Contributing

Forks and contributions are welcome under the Apache 2.0 terms. Do not distribute a modified build as if it were the official Payday Paper project without clear attribution and compliance with the license.