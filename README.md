<p align="center">
  <img src="https://docs.despical.dev/images/one-in-the-chamber/icon.svg" width="128" height="128" alt="One in the Chamber icon">
</p>

<h1 align="center">One in the Chamber</h1>

<p align="center"><a href="https://github.com/Despical/OITC">One in the Chamber</a> is a free-for-all archery game where every arrow kills in one hit and every kill earns another shot.</p>

<p align="center">
  <a href="https://github.com/Despical/OITC/actions/workflows/build.yml"><img src="https://github.com/Despical/OITC/actions/workflows/build.yml/badge.svg" alt="CI"></a>
  <img src="https://img.shields.io/badge/Java-25-007396.svg" alt="Java 25">
  <img src="https://img.shields.io/badge/Gradle-9.9.4-079ec0?logo=gradle&amp;logoColor=white" alt="Gradle 9.9.4">
  <img src="https://img.shields.io/badge/Paper-1.21.11--26.4-62b47a" alt="Paper 1.21.11-26.4">
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-GPLv3-blue.svg" alt="License: GPL v3"></a>
</p>

<p align="center"><a href="https://github.com/Despical/OITC/releases/latest">Download</a> · <a href="https://discord.gg/uXVU8jmtpU">Discord</a> · <a href="https://www.spigotmc.org/resources/81185/">SpigotMC</a> · <a href="https://bstats.org/plugin/bukkit/One%20In%20The%20Chamber/8118">bStats</a></p>

<p align="center">Read the <a href="https://docs.despical.dev/one-in-the-chamber/">documentation</a> for setup instructions, configuration guides and the public API.</p>

Each player starts with a bow, a wooden sword and one arrow. Miss your shot and you’ll have to close the distance for a sword kill to earn another arrow. When you die, you rejoin the fight at a spawn point away from opponents. The first player to reach 25 kills wins by default. If time runs out, the player with the most kills wins.

---

## Features

- Configurable arenas with an in-game setup menu, join signs, player limits and individual kill targets.
- Custom [arrow trails](https://docs.despical.dev/one-in-the-chamber/features/arrow-trails/), spawn protection, health regeneration and healing on kill.
- Quick join, spectator tools and a rematch queue at the end of each round.
- Arena music with separate lobby, in-game and end-game songs through NoteBlockAPI.
- Customizable messages, scoreboards, boss bars, sounds, items and menus.
- Player statistics, kill streaks, arena records and leaderboard support.
- Command rewards for kills, podium placements and milestones.
- Flat-file storage by default, with optional MySQL persistence.
- Public API for game state changes, player kills, joins, leaves and statistic updates.

---

## Installation

One in the Chamber supports [Paper](https://papermc.io/downloads/paper) and compatible forks for Minecraft **1.21.11 through 26.4.x**. Use **Java 25** to run your server and build the project.

> [!IMPORTANT]
> **Upgrading from 2.x?** Back up your plugin folder, JAR, worlds and database. Follow the [migration guide](https://docs.despical.dev/one-in-the-chamber/upgrade/) on a test copy before upgrading a live server.

1. Download the plugin JAR from [GitHub Releases](https://github.com/Despical/OITC/releases/latest).
2. Stop the server and place `one-in-the-chamber-<version>.jar` in its `plugins/` directory. Remove any previous OITC JAR.
3. Install any optional integrations you want to use, such as PlaceholderAPI or NoteBlockAPI.
4. Start the server and check the console for a successful OITC startup.

Missing settings are installed under `plugins/OITC/`.

## Getting started

```text
/oitc create <arena_id>
/oitc edit <arena_id>
/oitc join <arena_id>
```

Set a lobby, at least two distinct spawn points in the same world and an end location. Select **Register the Arena**, then have two players join. Use `/oitc join` to find an open lobby. The [interactive arena setup guide](https://docs.despical.dev/one-in-the-chamber/arena-setup/) walks you through the editor.

---

## Requirements

- Java 25
- A Paper-compatible Minecraft server (1.21.11 - 26.4.x)

---

## Resources

- [Documentation](https://docs.despical.dev/one-in-the-chamber/)
- [Javadocs](https://javadoc.despical.dev/one-in-the-chamber/)
- [SpigotMC](https://www.spigotmc.org/resources/81185/)
- [Releases](https://github.com/Despical/OITC/releases)
- [Changelog](CHANGELOG.md)

---

## Building

### Clone the repository

```bash
git clone https://github.com/Despical/OITC.git
cd OITC
```

### Package the plugin

```bash
./gradlew shadowJar
```

On Windows

```cmd
gradlew.bat shadowJar
```

The packaged jar is created under `build/libs/`.

### Run the CI checks

```bash
./gradlew build javadoc
```

On Windows

```cmd
gradlew.bat build javadoc
```

---

## Configuration

Configuration files are bundled in `src/main/resources` and copied to the plugin data folder on first startup.

- `config.yml` controls combat, arrow trails, timers, storage, chat and commands.
- `arenas.yml` stores map settings, spawn points, score targets and sign locations.
- `messages.yml`, `scoreboard.yml`, `bossbar.yml`, `signs.yml`, `sounds.yml` and `items.yml` control presentation.
- `mysql.yml` configures the optional MySQL connection.
- `rewards.yml` configures reward commands, kill bonuses and milestones. Examples are disabled by default.
- `musics/` holds the `.nbs` songs you supply for NoteBlockAPI.
- `menu/` contains menu layouts for setup, statistics and spectator screens.

Run `/oitc reload` after changing messages or arrow trails. Restart the server after changing storage.

---

## API

One in the Chamber exposes Bukkit events under `dev.despical.oitc.api.event`. Use `PlayerKillEvent` to track the killer, victim and score. See the [developer guide](https://docs.despical.dev/one-in-the-chamber/api/oitc-api/) for a working listener.

Download the [release JAR](https://github.com/Despical/OITC/releases/latest) into your project's `libs/` directory. Compile against it with Java 25 and the Paper API.

### Gradle

```gradle
dependencies {
    compileOnly files('libs/one-in-the-chamber-3.0.1.jar')
}
```

### Maven

Install the JAR into your local Maven repository.

```bash
mvn install:install-file -Dfile=libs/one-in-the-chamber-3.0.1.jar -DgroupId=dev.despical -DartifactId=oitc -Dversion=3.0.1 -Dpackaging=jar
```

```xml
<dependency>
    <groupId>dev.despical</groupId>
    <artifactId>oitc</artifactId>
    <version>3.0.1</version>
    <scope>provided</scope>
</dependency>
```

Declare `depend: [OITC]` in your add-on's `plugin.yml`. Rebuild 2.x add-ons against the new `dev.despical.oitc` package.

---

## Integrations

The plugin declares these optional integrations in `plugin.yml`.

- PlaceholderAPI
- NoteBlockAPI
- WorldGuard
- Multiverse-Core
- SlimeWorldManager
- SlimeWorldPlugin
- MultiWorld
- My_Worlds

---

## Security

We prioritize user privacy and application integrity. Please do not open public issues for discovered vulnerabilities.

Read our [SECURITY.md](SECURITY.md) for responsible disclosure reporting.

---

## Contributing

We welcome Pull Requests from the community. To help us maintain clean project history and formatting, please follow these guidelines.

* **No tabs:** Use spaces exclusively for indentation.
* **Style consistency:** Respect the established code architecture and style templates.
* **Version control cleanliness:** Do not increment project version numbers in example configurations within your PR.
* **Minimal diffs:** Disable automated reformat-on-save settings that affect untouched files.

Learn more via our formal [Contribution Guidelines](CONTRIBUTING.md).

Please also follow our [Code of Conduct](CODE_OF_CONDUCT.md) when participating in the project.

---

## License

This project is licensed under the [GPL-3.0 License](http://www.gnu.org/licenses/gpl-3.0.html).

See the [LICENSE](LICENSE) file for comprehensive copyright notices and third-party attributions.
