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

package dev.despical.oitc.api.event.player;

import dev.despical.oitc.game.Game;
import lombok.Getter;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

/**
 * Called once after a kill is credited, before checking the winning score.
 * <p>
 * The inherited player is the killer. Environmental deaths do not fire this event.
 *
 * @author Despical
 * <p>
 * Created at 26.12.2026
 */
@Getter
public class PlayerKillEvent extends PlayerEvent {

    private static final HandlerList HANDLER_LIST = new HandlerList();

    private final Player victim;
    private final Game game;
    private final boolean arrow;
    private final int score;

    /**
     * Constructs a new PlayerKillEvent.
     *
     * @param player the player credited with the kill
     * @param victim the player who was killed
     * @param game   the game in which the kill occurred
     * @param arrow  whether the kill was made with an arrow
     * @param score  the killer's score after the kill
     */
    public PlayerKillEvent(Player player, Player victim, Game game, boolean arrow, int score) {
        super(player);
        this.victim = victim;
        this.game = game;
        this.arrow = arrow;
        this.score = score;
    }

    @NotNull
    @Override
    public HandlerList getHandlers() {
        return HANDLER_LIST;
    }

    public static HandlerList getHandlerList() {
        return HANDLER_LIST;
    }
}
