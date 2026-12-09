# Thorium Minecraft plugin

The server-side plugin for [Thorium](https://thorium.ac), a cloud anti-cheat for
Minecraft. It streams the packets your server already handles to the Thorium
engine and applies the verdicts that come back.

This repository is public so you can see exactly what runs on your server and
what leaves it.

## What it sends

- Serverbound packets the server has already received: movement, input,
  interactions, inventory, block actions and similar, with text reduced to its
  length.
- Chat messages, which are sent and stored unless the network owner turns chat
  logging off on the dashboard. The plugin sends the final line after other
  plugins have filtered it, and flags lines that a mute or another plugin
  blocked. Commands and book contents are never sent.
- Clientbound state that affects the player: entity spawns and moves near them,
  velocity, effects, abilities, inventory contents, block changes, world border.
- Ping/pong transactions used to order the two streams.
- Optionally, when the engine enables it, the block sections around each player.
- Join, quit, teleport, damage and similar server events. Player IPs only when
  the network allows it on the dashboard (or `send-ip: true` before the first
  connection).
- Player reports made with `/report`, when the network has reports enabled.
- Staff actions from the moderation commands below, and the bans, mutes, warns
  and kicks that a detected ban plugin issues (see "Other ban plugins").
- With Advanced Analytics on: blocks broken and placed, kills and deaths,
  projectiles, items used, consumed, dropped, picked up, crafted and enchanted.

It has no client-side component and does not touch players' machines.

The engine that evaluates this data is closed source. This repository covers
the boundary: what leaves your server and what the plugin does with the
responses.

## Install

1. Drop `thorium-minecraft-<version>.jar` into `plugins/` and start the server.
2. Run `/thorium setup <code>` with a code from the dashboard, or put the
   dashboard's config file at `config/thorium.yml` and run `/thorium reconnect`.
   An old `plugins/Thorium/config.yml` is moved there on startup.

Runs on Spigot, Paper and Folia, Minecraft 1.8 through current, Java 8 or newer.
Dependencies are shaded under `ac.thorium.mc.libs`. See
[docs/plugin.md](docs/plugin.md) for configuration, commands and permissions.

## Moderation

Staff can ban, tempban, mute, warn and kick from in game. Thorium stores every
action in one network-wide history, which also shows on the dashboard, and
applies it on every server. A ban or mute issued on the dashboard takes effect
in game straight away.

| Command | Permission |
|---|---|
| `/ban <player> [reason]` | `thorium.ban` |
| `/tempban <player> <duration> [reason]` | `thorium.tempban` |
| `/unban <player> [reason]` | `thorium.unban` |
| `/mute <player> [duration] [reason]` | `thorium.mute` |
| `/unmute <player> [reason]` | `thorium.unmute` |
| `/warn <player> <reason>` | `thorium.warn` |
| `/kick <player> [reason]` | `thorium.kick` |
| `/history <player> [page]` | `thorium.history` |

- `thorium.moderator` grants all of these. Ops have it by default.
- A player with `thorium.mute.exempt` can chat while muted. No one has it by
  default, ops included.
- Durations combine units, as in `30m`, `1d2h`, `1w`, `1mo` and `1y`. `perm`
  means no expiry.
- The console can run every command, and the issuer is recorded as `Console`.
- If the plugin is not connected, a command fails at once with "Thorium is
  offline". If the engine does not answer within 10 seconds, it fails with
  "Thorium did not respond".

The `t`-prefixed names (`/tban`, `/ttempban`, `/tunban`, `/tmute`, `/tunmute`,
`/twarn`, `/tkick` and `/thistory`) always work. `commands.take-over` in
`config/thorium.yml` decides who gets the plain names. Thorium registers them
one tick after startup.

- `auto` (the default): Thorium takes a plain name only when no other plugin
  owns it. It does replace the vanilla `/ban` and `/kick`.
- `always`: Thorium takes every plain name.
- `never`: Thorium takes no plain names, so only the `t`-prefixed commands work.

Thorium no longer writes to the server's ban list. A banned player is kicked
with the network's ban screen, which shows the expiry for a tempban. The engine
turns the player away again on every join until the ban expires. Kick, ban,
tempban, mute and warn texts are set on the dashboard. Command feedback lives
under `messages:` in `config/thorium.yml`.

### Other ban plugins

When LiteBans, AdvancedBan or EssentialsX is installed, the plugin detects it.
The vanilla ban list is always watched. `/thorium status` shows which plugin
was detected.

- **Importing.** Bans, tempbans, unbans, mutes, unmutes, warns and kicks issued
  through that plugin are recorded in Thorium as "via LiteBans" (or the other
  plugin's name). They then apply on servers that do not run that plugin.
  - The vanilla ban list is checked every 30 seconds.
  - A vanilla kick is recorded only when it follows a `/kick` command.
- **Pushing.** A Thorium punishment is handed to that plugin through a console
  command. Exactly one server in the network runs it. The templates live under
  `punish-commands:`:

```yaml
punish-commands:
  presets: true      # fill empty templates for the detected plugin
  ban: ""            # e.g. "litebans:ban %player% %reason% -s"
  tempban: ""        # e.g. "litebans:tempban %player% %duration% %reason% -s"
  unban: ""
  mute: ""
  tempmute: ""       # used for a mute with an expiry, if set
  unmute: ""
  warn: ""
  kick: ""
```

  - Placeholders: `%player% %uuid% %reason% %issuer% %duration%` (compact, for
    example `2h30m`) and `%duration_seconds%`.
  - `ban-command` and `unban-command` still work as aliases of `ban` and
    `unban`.
  - Essentials' `/mute` toggles a mute on and off, so its preset does not push
    mutes.
  - After a push, the plugin ignores the other plugin's matching event for 10
    seconds, so the action is not recorded twice.

### Developer API

`ac.thorium.mc.api` is never relocated. Depend on the jar with `compileOnly`
and look the API up through the services manager:

```java
ThoriumApi thorium = Bukkit.getServicesManager().load(ThoriumApi.class);
thorium.isMuted(uuid);                         // mutes of players on this server
thorium.punish(new ThoriumApi.PunishRequest(uuid, null, ThoriumApi.Action.TEMPBAN,
        "x-ray", 7L * 24 * 3600 * 1000, "MyPlugin", null))
       .thenAccept(r -> getLogger().info(r.ok + " " + r.lines));
thorium.record(new ThoriumApi.RecordRequest(uuid, name, ThoriumApi.Action.BAN, reason,
        staffName, 0, "MyBans", myBanId));     // import from your own system
thorium.history(uuid).thenAccept(entries -> ...);
```

The plugin also fires these Bukkit events (`ac.thorium.mc.api.event`):

- `ThoriumPunishEvent` (cancellable) fires before Thorium applies a punishment
  on this server.
- `ThoriumPunishedEvent` fires after Thorium has applied it.
- `ThoriumChatLogEvent` (cancellable) fires before a chat line is logged. A
  plugin can cancel it to leave the line out, or call `setMessage` to redact
  it.

## Build

```sh
./gradlew build    # tests + build/libs/thorium-minecraft-<version>.jar
```

Use the jar without the `-plain` suffix; the plain jar is unshaded.

## Wire protocol

`proto/` holds the protobuf schema shared with the engine, and
[docs/wire-protocol.md](docs/wire-protocol.md) describes the transport. The
engine repository is the source of truth for the schema.

## Contributing

Issues and pull requests are welcome, especially compatibility reports for
server software and versions we do not test. Schema changes in `proto/` have to
land in the engine first, so a PR that only edits the schema cannot be merged.

Report security issues privately; see [SECURITY.md](SECURITY.md).

## License

The source is licensed under the Apache License 2.0; see [LICENSE](LICENSE).

The release jar bundles [packetevents](https://github.com/retrooper/packetevents),
which is GPL-3.0, so the jar as a whole is distributed under the GPL-3.0. Other
bundled libraries are MIT or BSD licensed. See [NOTICE](NOTICE) and
[licenses/](licenses).
