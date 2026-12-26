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

package dev.despical.oitc.setup.pages;

import dev.despical.oitc.arena.options.ArenaKeys;
import dev.despical.oitc.arena.options.ArenaOption;
import dev.despical.oitc.setup.SetupMenu;
import dev.despical.oitc.setup.SetupPage;
import dev.despical.inventoryframework.Gui;
import dev.despical.inventoryframework.GuiItem;
import dev.despical.inventoryframework.pane.PaginatedPane;
import dev.despical.inventoryframework.pane.StaticPane;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import dev.despical.oitc.utils.ItemUtils;
import dev.despical.oitc.utils.Var;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * @author Despical
 * <p>
 * Created at 18.06.2026
 */
public class LocationsPage extends SetupPage {

    public LocationsPage(SetupMenu menu) {
        super(menu);
    }

    @Override
    public void beforeOpening(Gui gui) {
        gui.setRows(4);
    }

    @Override
    public void injectItems(PaginatedPane paginatedPane) {
        StaticPane pane = new StaticPane(9, 4);
        paginatedPane.addPane(0, pane);

        pane.addItem(createGuiItemFor(ArenaKeys.LOBBY_LOCATION), 2, 1);
        pane.addItem(createSpawnItem(), 4, 1);
        pane.addItem(createGuiItemFor(ArenaKeys.END_LOCATION), 6, 1);
        pane.addItem(createGoBackItem(), 8, 3);
    }

    private GuiItem createSpawnItem() {
        var item = itemManager.getItem("spawns");
        var icon = ItemUtils.formatItemStack(item, Var.of("%count%", arena.getOption(ArenaKeys.SPAWNS).size()));

        return GuiItem.of(icon, event -> {
            Player player = (Player) event.getWhoClicked();
            List<Location> spawns = new ArrayList<>(arena.getOption(ArenaKeys.SPAWNS));
            Location target = player.getLocation();

            if (event.isRightClick()) {
                if (spawns.size() <= (arena.isGameNonnull() ? 2 : 0)) {
                    chatManager.sendMessage(player, "setup.cannot-remove-spawn");
                    return;
                }

                spawns.removeLast();
                chatManager.sendMessage(player, "setup.removed-spawn", Var.of("%count%", spawns.size()));
            } else if (event.isLeftClick()) {
                if (event.isShiftClick()) {
                    target.setX(target.getBlockX() + 0.5);
                    target.setZ(target.getBlockZ() + 0.5);
                }

                if (spawns.stream().anyMatch(point -> point.getWorld() != target.getWorld()
                    || point.toBlockKey() == target.toBlockKey())) {
                    chatManager.sendMessage(player, "setup.invalid-spawn");
                    return;
                }

                spawns.add(target);
                chatManager.sendMessage(player, "setup.added-spawn", Var.of("%count%", spawns.size()));
            } else {
                return;
            }

            arena.setOption(ArenaKeys.SPAWNS, List.copyOf(spawns));
            plugin.getArenaDataSaver().saveAllArenas();
            player.playSound(target, Sound.BLOCK_LODESTONE_PLACE, 1f, 1f);
            menu.close();
        });
    }

    private GuiItem createGuiItemFor(ArenaOption<Location> option) {
        var item = itemManager.getItem(option.getKey());

        Consumer<InventoryClickEvent> eventConsumer = event -> {
            Player player = (Player) event.getWhoClicked();
            Location location = player.getLocation();

            player.playSound(location, Sound.BLOCK_LODESTONE_PLACE, 1f, 1f);
            chatManager.sendRawMessage(player, item.getCustomKey("message"));

            Location targetLocation = event.isShiftClick()
                ? location.getBlock().getLocation().add(0.5, 0, 0.5)
                : location.clone();

            targetLocation.setYaw(location.getYaw());
            targetLocation.setPitch(0);

            arena.setOption(option, targetLocation);
            plugin.getArenaDataSaver().saveAllArenas();

            menu.close();
        };

        return GuiItem.of(item.getItemStack(), eventConsumer);
    }
}
