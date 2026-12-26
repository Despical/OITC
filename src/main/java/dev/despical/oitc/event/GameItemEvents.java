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

package dev.despical.oitc.event;

import dev.despical.fileitems.SpecialItem;
import dev.despical.oitc.api.event.player.PlayerLeaveGameEvent;
import dev.despical.oitc.arena.Arena;
import dev.despical.oitc.game.GameState;
import dev.despical.oitc.game.states.EndingState;
import dev.despical.oitc.menu.spectator.SpectatorSettingsMenu;
import dev.despical.oitc.menu.spectator.SpectatorTeleportMenu;
import dev.despical.oitc.option.BooleanOption;
import dev.despical.oitc.user.User;
import dev.despical.oitc.utils.Var;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.player.PlayerInteractEvent;

import java.util.List;
import java.util.Optional;

/**
 * @author Despical
 * <p>
 * Created at 21.05.2023
 */
public class GameItemEvents extends ListenerAdapter {

    @EventHandler
    public void onSpectatorMenuItem(PlayerInteractEvent event) {
        if (!event.getAction().isRightClick()) return;
        if (event.getItem() == null) return;

        SpecialItem matchingItem = getSpectatorMenuItem(event);
        if (matchingItem == null) {
            return;
        }

        User user = userManager.getUser(event.getPlayer());
        Arena arena = user.getArena();

        if (arena == null || !arena.isState(GameState.IN_GAME, GameState.ENDING) || !user.isSpectator()) {
            return;
        }

        event.setCancelled(true);
        if ("spectator-teleporter".equals(matchingItem.getKey())) {
            new SpectatorTeleportMenu(user).open();
            return;
        }

        new SpectatorSettingsMenu(user).open();
    }

    private SpecialItem getSpectatorMenuItem(PlayerInteractEvent event) {
        SpecialItem settingsItem = itemManager.getItemFromCategory("spectator-settings-menu-items", "spectator-settings");
        if (settingsItem != null && settingsItem.getOriginalItemStack().isSimilar(event.getItem())) {
            return settingsItem;
        }

        SpecialItem teleporterItem = itemManager.getItemFromCategory("spectator-teleporter-menu-items", "spectator-teleporter");
        if (teleporterItem != null && teleporterItem.getOriginalItemStack().isSimilar(event.getItem())) {
            return teleporterItem;
        }

        return null;
    }

    @EventHandler
    public void onPlayAgainItem(PlayerInteractEvent event) {
        if (!event.getAction().isRightClick()) return;

        SpecialItem playAgainItem = getPlayAgainItem(event);
        if (playAgainItem == null) {
            return;
        }

        Player player = event.getPlayer();
        Arena currentArena = arenaRegistry.getArena(player);
        if (currentArena == null || !currentArena.isState(GameState.ENDING)) {
            return;
        }

        event.setCancelled(true);

        User user = userManager.getUser(player);
        Optional<Arena> targetArena = arenaManager.findLobby(currentArena);
        EndingState ending = currentArena.getGame().getHandler(GameState.ENDING);
        if (targetArena.isEmpty() || ending.isQueued(user)) {
            ending.toggleRematch(user);
            return;
        }

        Arena target = targetArena.get();
        user.sendMessage("play-again.transferring", Var.of("%arena%", target.getId()));

        arenaManager.leaveAttempt(user, PlayerLeaveGameEvent.LeaveReason.LEAVE_ITEM);
        arenaManager.joinAttempt(user, target);
    }

    private SpecialItem getPlayAgainItem(PlayerInteractEvent event) {
        SpecialItem item = itemManager.getItem("play-again");
        return item != null && item.getOriginalItemStack().isSimilar(event.getItem()) ? item : null;
    }

    @EventHandler
    public void onLeaveItem(PlayerInteractEvent event) {
        if (!event.getAction().isRightClick()) return;

        SpecialItem leaveItem = this.getLeaveItem(event);
        if (leaveItem == null) {
            return;
        }

        Player player = event.getPlayer();
        Arena arena = arenaRegistry.getArena(player);

        if (arena == null) {
            return;
        }

        event.setCancelled(true);

        User user = userManager.getUser(player);
        if (options.isEnabled(BooleanOption.INSTANT_LEAVE)) {
            arenaManager.leaveAttempt(user, PlayerLeaveGameEvent.LeaveReason.LEAVE_ITEM);
            return;
        }

        if (user.cancelLeave()) {
            sendItemMessage(player, leaveItem, "teleport-cancelled");
            return;
        }

        if (arena.isState(GameState.ENDING)) {
            EndingState ending = arena.getGame().getHandler(GameState.ENDING);
            ending.leave(user);
        }

        sendItemMessage(player, leaveItem, "returning-lobby");
        user.scheduleLeave(() -> {
            if (player.isOnline() && user.getArena() == arena) {
                arenaManager.leaveAttempt(user, PlayerLeaveGameEvent.LeaveReason.LEAVE_ITEM);
            }
        });
    }

    private SpecialItem getLeaveItem(PlayerInteractEvent event) {
        SpecialItem item = itemManager.getItem("leave-item");
        return item != null && item.getOriginalItemStack().isSimilar(event.getItem()) ? item : null;
    }

    private void sendItemMessage(Player player, SpecialItem item, String key) {
        Object message = item.getCustomKey(key);

        if (message instanceof List<?> messages) {
            messages.stream()
                .map(String::valueOf)
                .forEach(line -> chatManager.sendRawMessage(player, line));
            return;
        }

        if (message != null) {
            chatManager.sendRawMessage(player, String.valueOf(message));
        }
    }
}
