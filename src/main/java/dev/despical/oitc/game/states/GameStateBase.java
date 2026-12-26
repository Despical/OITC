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

package dev.despical.oitc.game.states;

import dev.despical.fileitems.ItemManager;
import dev.despical.oitc.OITC;
import dev.despical.oitc.arena.Arena;
import dev.despical.oitc.arena.options.ArenaOption;
import dev.despical.oitc.chat.ChatManager;
import dev.despical.oitc.game.Game;
import dev.despical.oitc.game.visibility.VisibilityManager;
import dev.despical.oitc.option.BooleanOption;
import dev.despical.oitc.utils.ItemUtils;
import dev.despical.oitc.utils.Utils;
import org.bukkit.Location;
import org.bukkit.entity.Player;

/**
 * @author Despical
 * <p>
 * Created at 12.12.2025
 */
abstract sealed class GameStateBase permits GameStateHandler {

    protected static final OITC plugin = OITC.getInstance();
    protected static final ItemManager itemManager = plugin.getItemManager();
    protected static final ChatManager chatManager = plugin.getChatManager();

    protected final Game game;
    protected final Arena arena;
    protected final VisibilityManager visibilityManager;

    public GameStateBase(Game game) {
        this.game = game;
        this.arena = game.getArena();
        this.visibilityManager = game.getVisibilityManager();
    }

    public final Location getLocation(ArenaOption<Location> location) {
        return arena.getOption(location);
    }

    public final void handleLevelBarTimer(int timer) {
        if (BooleanOption.LEVEL_BAR_TIMER.value()) {
            game.getPlayers().forEach(player -> player.setLevel(timer));
        }
    }

    public void resetPlayerAttributes(Player player) {
        Utils.resetPlayerAttributes(player);
    }

    public final void clearInventory(Player player) {
        var inventory = player.getInventory();
        inventory.clear();
        inventory.setArmorContents(ItemUtils.EMPTY_ARMORS);
    }
}
