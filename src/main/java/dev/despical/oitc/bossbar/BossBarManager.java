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

package dev.despical.oitc.bossbar;

import dev.despical.oitc.OITC;
import dev.despical.oitc.arena.options.ArenaKeys;
import dev.despical.oitc.game.Game;
import dev.despical.oitc.game.GameState;
import dev.despical.oitc.option.IntOption;
import dev.despical.oitc.utils.Var;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

/**
 * @author Despical
 * <p>
 * Created at 18.06.2026
 */
public class BossBarManager {

    private final Game game;
    private final BossBar bossBar;
    private final BossBarConfig configProvider;

    public BossBarManager(Game game) {
        this.game = game;
        this.bossBar = BossBar.bossBar(Component.empty(), 1F, BossBar.Color.PURPLE, BossBar.Overlay.PROGRESS);
        this.configProvider = OITC.getInstance().getGameManager().getBossBarConfig();
    }

    public void update() {
        if (!isEnabled()) {
            removeAll();
            return;
        }

        var data = configProvider.getData(game.getState());
        if (data == null || !data.visible()) {
            removeAll();
            return;
        }

        refresh();
        bossBar.color(data.color());
        bossBar.overlay(data.overlay());

        showToAll();
    }

    /**
     * Shows progress toward the kill target during play and the remaining countdown
     * between rounds. All viewers in the same arena share one bar.
     */
    public void refresh() {
        if (!isEnabled() || game.getUsers().isEmpty()) return;

        var data = configProvider.getData(game.getState());
        if (data == null || !data.visible()) return;

        int minimum = game.getArena().getOption(ArenaKeys.MIN_PLAYERS);
        int target = game.getArena().getOption(ArenaKeys.WINNING_SCORE);
        int players = game.getUsers().size();
        int timer = game.getTimer();
        var leader = game.isState(GameState.IN_GAME, GameState.ENDING)
            ? game.getScores().getHighestScore().orElse(null) : null;
        int score = leader == null ? 0 : leader.score();

        float progress = switch (game.getState()) {
            case WAITING -> ratio(players, minimum);
            case STARTING -> ratio(timer, IntOption.PRE_GAME_WAITING_TIME.value());
            case IN_GAME -> ratio(score, target);
            case ENDING -> ratio(timer, IntOption.ENDING_TIME.value());
            default -> 0F;
        };

        bossBar.progress(progress);
        bossBar.name(OITC.getInstance().getChatManager().replaceVarsInComponent(data.title(),
            Var.of("%players%", players),
            Var.of("%min_players%", minimum),
            Var.of("%timer%", timer),
            Var.of("%formatted_timer%", "%02d:%02d".formatted(timer / 60, timer % 60)),
            Var.of("%leader%", leader == null ? "-" : leader.playerName()),
            Var.of("%leader_score%", score),
            Var.of("%target%", target)
        ));
    }

    static float ratio(int amount, int maximum) {
        return maximum <= 0 ? 0F : Math.clamp(amount / (float) maximum, 0F, 1F);
    }

    public void showToAll() {
        game.getPlayers().forEach(bossBar::addViewer);
    }

    public void removeAll() {
        game.getPlayers().forEach(bossBar::removeViewer);
    }

    public void addPlayer(Player player) {
        var data = configProvider.getData(game.getState());
        if (isEnabled() && data != null && data.visible()) {
            refresh();
            bossBar.addViewer(player);
        }
    }

    public void removePlayer(Player player) {
        bossBar.removeViewer(player);
    }

    private boolean isEnabled() {
        return configProvider.isEnabled() && game.getArena().getOption(ArenaKeys.ARENA_BOSSBAR_ENABLED);
    }
}
