# One in the Chamber

## 3.0.1 · 2026-12-26

### Join sign fixes

- Fixed the error when linking or removing a standing or hanging sign. Wall signs still report their facing direction.
- A cancelled break now keeps the sign linked. Replacing a sign with another block no longer interrupts arena updates or saves.
- Locations in temporarily unavailable sign worlds stay in `arenas.yml`. Sign layouts are limited to the four visible lines.

[Download 3.0.1](https://github.com/Despical/OITC/releases/tag/v3.0.1). Existing 3.0.0 installations can keep their settings.

## 3.0.0 · 2026-12-26

**One arrow, one hit.** Every kill earns another shot. Miss and you can fight your way back with the sword. The first to 25 wins by default.

### Before installing

Use **Java 25** with **Paper 1.21.11 through 26.4.x**. Download `one-in-the-chamber-3.0.0.jar` from [GitHub Releases](https://github.com/Despical/OITC/releases/tag/v3.0.0), stop the server, place it in `plugins/` and start the server.

**Coming from 2.x?** Back up the old JAR, plugin folder, worlds and database. Test on a copy with a separate database first. [Read the migration guide](https://docs.despical.dev/one-in-the-chamber/upgrade/) before replacing the old JAR.

### What’s new

- Create arenas in game, set individual kill targets and player limits, and place spawns with a click. Respawns favor positions away from opponents.
- Follow each shot with an arena-specific particle trail. Customize the particle, count and interval, or switch trails off.
- Find an open lobby with `/oitc join`, spectate a running match or queue for a rematch.
- Personalize MiniMessage text, scoreboards, boss bars, menus, rewards and match sounds.
- Track arrow kills, streaks and arena records. Use built-in file storage or MySQL. PlaceholderAPI and NoteBlockAPI are optional.
- Build add-ons with the new `dev.despical.oitc` API and listen to `PlayerKillEvent`.

### First match

Run `/oitc create courtyard` and `/oitc edit courtyard`. Save a lobby, two different spawn points in the same world and an end location. Register the arena. Have two players run `/oitc join courtyard`.

[Interactive arena setup](https://docs.despical.dev/one-in-the-chamber/arena-setup/) · [Arrow trails](https://docs.despical.dev/one-in-the-chamber/features/arrow-trails/) · [Javadocs](https://javadoc.despical.dev/one-in-the-chamber/)

### Breaking changes

Compatible 2.x arenas, settings and six lifetime statistics are imported. Keep the `legacy-2.x/` backup private. A MySQL upgrade keeps the original table and creates a separate `_v3` table. Review permissions and reapply custom messages, translations, items and rewards. The old BungeeCord mode, Oraxen kit hooks and automatic locale downloads are no longer included. Rebuild add-ons for the new package.
