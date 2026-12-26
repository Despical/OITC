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
import dev.despical.oitc.game.Game;
import dev.despical.oitc.game.StopReason;
import dev.despical.oitc.option.BooleanOption;
import dev.despical.oitc.user.User;
import dev.despical.oitc.utils.Var;
import org.bukkit.entity.Player;

/**
 * @author Despical
 * <p>
 * Created at 17.06.2026
 */
public final class AdminCommands extends CommandCategory {

    @Command(
        name = "oitc",
        aliases = "oneinthechamber",
        fallbackPrefix = "theoitc",
        usage = "/oitc help",
        desc = "Main command of the One in the Chamber."
    )
    public void mainCommand(Arguments arguments) {
        if (arguments.isArgumentsEmpty()) {
            arguments.sendConfiguredMessage("welcome", Var.of("%version%", plugin.getPluginMeta().getVersion()));
            if (arguments.hasPermission("oitc.arena.create") && arenaRegistry.getArenas().isEmpty()) {
                arguments.sendConfiguredMessage("first-arena");
            }

            return;
        }

        arguments.sendConfiguredMessage("unrecognized-arguments", Var.of("%label%", arguments.getLabel()), Var.of("%arguments%", arguments.concatArguments()));
    }

    @Command(
        name = "oitc.reload",
        aliases = "oneinthechamber.reload",
        permission = "oitc.admin.reload",
        usage = "/%label% reload",
        desc = "Reloads configuration files."
    )
    public void reloadCommand(Arguments arguments) {
        chatManager.loadFile();
        plugin.getOptions().reloadOptions();
        plugin.getPlayingCommandPolicy().reload();
        plugin.registerItems();
        plugin.getSoundManager().reload();
        plugin.getRewardManager().reload();
        plugin.getEventManager().reload();
        plugin.getSignManager().reload();
        gameManager.reload();

        arguments.sendConfiguredMessage("reloaded-configuration");
    }

    @Command(
        name = "oitc.stop",
        aliases = "oneinthechamber.stop",
        permission = "oitc.admin.stop",
        usage = "/%label% stop [arena]",
        desc = "Stops the current or specified arena game.",
        max = 1
    )
    public void stopCommand(Arguments arguments) {
        boolean isConsoleSender = arguments.isSenderConsole();

        if (arguments.isArgumentsEmpty()) {
            if (isConsoleSender) {
                arguments.sendConfiguredMessage("stop-command.correct-usage", Var.of("%label%", arguments.getLabel()));
                return;
            }

            Player player = arguments.getSender();
            Arena arena = arenaRegistry.getArena(player);

            if (arena == null) {
                arguments.sendConfiguredMessage("not-playing");
                return;
            }

            gameManager.stopGame(arena.getGame(), StopReason.STOP_COMMAND);
            return;
        }

        Arena arena = arenaRegistry.getArena(arguments.getFirst());

        if (arena == null) {
            arguments.sendConfiguredMessage("no-arena-found-with-that-name");
            return;
        }

        Game game = arena.getGame();

        if (game == null) {
            arguments.sendConfiguredMessage("stop-command.not-playing");
            return;
        }

        gameManager.stopGame(game, StopReason.STOP_COMMAND);

        if (!isConsoleSender && game.isPlaying(arguments.<Player>getSender())) {
            return;
        }

        arguments.sendConfiguredMessage("stop-command.stopped");
    }

    @Command(
        name = "oitc.start",
        aliases = "oneinthechamber.start",
        permission = "oitc.admin.start",
        usage = "/%label% start [arena]",
        desc = "Starts the current or specified arena game.",
        max = 1
    )
    public void startCommand(Arguments arguments) {
        boolean isConsoleSender = arguments.isSenderConsole();

        if (arguments.isArgumentsEmpty()) {
            if (isConsoleSender) {
                arguments.sendConfiguredMessage("start-command.correct-usage", Var.of("%label%", arguments.getLabel()));
                return;
            }

            Player player = arguments.getSender();
            Arena arena = arenaRegistry.getArena(player);

            if (arena == null) {
                arguments.sendConfiguredMessage("start-command.you-are-not-playing");
                return;
            }

            Game game = arena.getGame();
            if (game.getUsers().isEmpty()) {
                arguments.sendConfiguredMessage("start-command.no-players");
                return;
            }

            gameManager.startGame(arena.getGame());
            return;
        }

        Arena arena = arenaRegistry.getArena(arguments.getFirst());
        if (arena == null) {
            arguments.sendConfiguredMessage("no-arena-found-with-that-name");
            return;
        }

        Game game = arena.getGame();
        if (game == null) {
            arguments.sendConfiguredMessage("game-instance-not-present");
            return;
        }

        if (game.getUsers().isEmpty()) {
            arguments.sendConfiguredMessage("start-command.no-players");
            return;
        }

        gameManager.startGame(arena.getGame());

        if (!isConsoleSender && game.isPlaying(arguments.<Player>getSender())) {
            return;
        }

        arguments.sendConfiguredMessage("start-command.started");
    }

    @Command(
        name = "oitc.help",
        aliases = "oneinthechamber.help",
        permission = "oitc.command.help",
        usage = "/%label% help"
    )
    public void helpCommand(Arguments arguments) {
        Var var = Var.of("%label%", arguments.getLabel());
        arguments.sendConfiguredMessage("help-message", var);

        if (arguments.hasPermission("oitc.admin.help")) {
            arguments.sendBlankMessage();
            arguments.sendConfiguredMessage("admin-help-message", var);
            arguments.sendBlankMessage();

            if (BooleanOption.DEBUG.value()) {
                arguments.sendConfiguredMessage("debug-help-message", var);
            }
        }
    }

    @Command(
        name = "oitc.kick",
        aliases = "oneinthechamber.kick",
        permission = "oitc.admin.kick",
        usage = "/%label% kick <player>",
        desc = "Removes a player from game and teleports them to the arena's end location.",
        min = 1,
        max = 1,
        senderType = Command.SenderType.PLAYER
    )
    public void kickCommand(Arguments arguments) {
        Player targetPlayer = arguments.getPlayer(0)
            .orElseGet(() -> {
                arguments.sendConfiguredMessage("no-player-with-that-name");
                return null;
            });

        if (targetPlayer == null) {
            return;
        }

        User targetUser = userManager.getUser(targetPlayer);
        Arena playerArena = targetUser.getArena();

        if (playerArena == null) {
            arguments.sendConfiguredMessage("kick-command.not-playing", Var.ofPlayer(targetPlayer));
            return;
        }

        arenaManager.leaveAttempt(targetUser, LeaveReason.KICK);

        arguments.sendConfiguredMessage("kick-command.kicked",
            Var.ofPlayer(targetPlayer),
            Var.of("%arena%", playerArena.getId())
        );
    }
}
