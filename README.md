<p align="center">
  <img src=".github/oitc.svg" width="128" height="128" alt="One in the Chamber icon">
</p>

<h1 align="center">One in the Chamber</h1>

<p align="center">Start with one arrow. A hit scores a kill and earns another shot. Miss and you’ll have to use your sword to reload.</p>

<p align="center">
  <a href="https://github.com/Despical/OITC/actions/workflows/build.yml"><img src="https://github.com/Despical/OITC/actions/workflows/build.yml/badge.svg?branch=main" alt="CI"></a>
  <a href="https://github.com/Despical/OITC/releases/latest"><img src="https://img.shields.io/github/v/release/Despical/OITC" alt="Latest release"></a>
  <img src="https://img.shields.io/badge/Java-25-007396.svg" alt="Java 25">
  <img src="https://img.shields.io/badge/Paper-1.21.11--26.4.x-62b47a" alt="Paper 1.21.11 through 26.4.x">
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-GPLv3-blue.svg" alt="GPL v3"></a>
</p>

<p align="center"><a href="https://github.com/Despical/OITC/releases/latest">Download</a> · <a href="https://docs.despical.dev/one-in-the-chamber/">Documentation</a> · <a href="https://javadoc.despical.dev/one-in-the-chamber/">Javadocs</a> · <a href="https://www.spigotmc.org/resources/81185/">SpigotMC</a> · <a href="https://bstats.org/plugin/bukkit/One%20In%20The%20Chamber/8118">bStats</a></p>

The first player to reach 25 kills wins. You can change the target for each map, host several matches on one server and start your first round with two players.

## Installation

Use **Java 25** and **Paper 1.21.11 through 26.4.x**.

> [!IMPORTANT]
> **Upgrading from 2.x?** Follow the [migration guide](https://docs.despical.dev/one-in-the-chamber/upgrade/) on a test copy first. Back up the old JAR, plugin folder, worlds and database. The file format, API and supported server versions have changed.

1. Download `one-in-the-chamber-<version>.jar` from [GitHub Releases](https://github.com/Despical/OITC/releases/latest).
2. Stop the server. Place one copy of the plugin in `plugins/` and start the server.
3. As an operator, create a map and open the arena editor.

```text
/oitc create courtyard
/oitc edit courtyard
```

Set a lobby, at least two distinct spawn points in the same world and an end location. Select **Register the Arena**. Have two players run `/oitc join courtyard` or use `/oitc join` to find an open lobby.

[Try the interactive arena editor](https://docs.despical.dev/one-in-the-chamber/arena-setup/) · [Command reference](https://docs.despical.dev/one-in-the-chamber/commands/arena/)

## Features

- Set player limits, a kill target and spawn locations for each arena. Respawns favor the spot farthest from the nearest opponent.
- Customize [arrow trails](https://docs.despical.dev/one-in-the-chamber/features/arrow-trails/), spawn protection, healing and regeneration. Only nearby players in the same match see the trail.
- Join through signs or commands, spectate a running game and queue for another round from the results screen.
- Edit MiniMessage text, scoreboard lines, boss bars, sounds, items, menus and [command rewards](https://docs.despical.dev/one-in-the-chamber/configuration/rewards/).
- Track personal bests and arena records with file storage by default or [MySQL](https://docs.despical.dev/one-in-the-chamber/configuration/mysql/).
- Connect [PlaceholderAPI](https://docs.despical.dev/one-in-the-chamber/placeholders/general/) or add your own arena songs with [NoteBlockAPI](https://docs.despical.dev/one-in-the-chamber/features/music/). Both integrations are optional.

## Building and contributing

Use JDK 25 and the included Gradle wrapper. Run `./gradlew clean build javadoc` on Linux or macOS, or `.\gradlew.bat clean build javadoc` in PowerShell. Find the plugin in `build/libs/` and the API reference in `build/docs/javadoc/`.

The [developer guide](https://docs.despical.dev/one-in-the-chamber/api/oitc-api/) covers the `dev.despical.oitc` API and event listeners. Read the [contribution guide](CONTRIBUTING.md) before opening a pull request.

## Support

[Report a bug](https://github.com/Despical/OITC/issues/new/choose) · [Patreon](https://www.patreon.com/despical) · [Buy Me a Coffee](https://www.buymeacoffee.com/despical)

One in the Chamber is licensed under the [GNU General Public License v3.0](LICENSE).
