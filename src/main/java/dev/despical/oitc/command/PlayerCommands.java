/*
 * One in the Chamber - A one-shot archery minigame for Minecraft.
 * Copyright (C) 2026  Berke Akçen
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package dev.despical.oitc.command;

import dev.despical.commandframework.annotations.Command;
import dev.despical.oitc.api.event.player.PlayerLeaveGameEvent.LeaveReason;
import dev.despical.oitc.arena.Arena;
import dev.despical.oitc.menu.stats.StatsMenu;
import dev.despical.oitc.user.User;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

/**
 * @author Despical
 * <p>
 * Created at 17.06.2026
 */
public final class PlayerCommands extends CommandCategory {

    @Command(
        name = "oitc.join",
        aliases = "oneinthechamber.join",
        usage = "/%label% join [arena]",
        max = 1,
        senderType = Command.SenderType.PLAYER
    )
    public void joinCommand(User user, Arguments arguments) {
        if (arguments.isArgumentsEmpty()) {
            arenaManager.findLobby(null).ifPresentOrElse(
                lobby -> arenaManager.joinAttempt(user, lobby),
                () -> arguments.sendConfiguredMessage("no-open-lobby")
            );
            return;
        }

        Arena arena = arenaRegistry.getArena(arguments.getFirst());

        if (arena == null) {
            arguments.sendConfiguredMessage("no-arena-found-with-that-name");
            return;
        }

        arenaManager.joinAttempt(user, arena);
    }

    @Command(
        name = "oitc.leave",
        aliases = "oneinthechamber.leave",
        usage = "/%label% leave",
        senderType = Command.SenderType.PLAYER
    )
    public void leaveCommand(User user) {
        arenaManager.leaveAttempt(user, LeaveReason.LEAVE_COMMAND);
    }

    @Command(
        name = "oitc.stats",
        aliases = "oneinthechamber.stats",
        usage = "/%label% stats [player]",
        senderType = Command.SenderType.PLAYER
    )
    public void statsCommand(User user, Arguments arguments) {
        if (!user.isStatisticsLoaded()) {
            user.sendMessage("statistics-loading");
            return;
        }

        if (arguments.isArgumentsEmpty()) {
            new StatsMenu(user).open();
            return;
        }

        Player target = arguments.getPlayer(0).orElse(null);
        if (target != null) {
            new StatsMenu(user, userManager.getUser(target)).open();
            return;
        }

        OfflinePlayer offlinePlayer = Bukkit.getOfflinePlayerIfCached(arguments.getFirst());
        if (offlinePlayer == null) {
            arguments.sendConfiguredMessage("no-player-with-that-name");
            return;
        }

        plugin.getStatsCacheManager().fetch(offlinePlayer, stats -> {
            if (user.getPlayer() != null && userManager.getUser(user.getUUID()) == user) {
                new StatsMenu(user, offlinePlayer, stats).open();
            }
        });
    }
}
