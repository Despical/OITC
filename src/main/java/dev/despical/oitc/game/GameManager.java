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

package dev.despical.oitc.game;

import dev.despical.oitc.OITC;
import dev.despical.oitc.arena.Arena;
import dev.despical.oitc.bossbar.BossBarConfig;
import dev.despical.oitc.game.messages.MessageTicker;
import dev.despical.oitc.game.visibility.VisibilityManager;
import dev.despical.oitc.user.User;
import lombok.AccessLevel;
import lombok.Getter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * @author Despical
 * <p>
 * Created at 17.06.2026
 */
@Getter
public class GameManager {

    @Getter(AccessLevel.NONE)
    private final OITC plugin;
    private final MessageTicker messageTicker;
    private final BossBarConfig bossBarConfig;

    public GameManager(OITC plugin) {
        this.plugin = plugin;
        this.messageTicker = new MessageTicker();
        this.bossBarConfig = new BossBarConfig(plugin);
    }

    public void startGame(Game game) {
        if (game.isState(GameState.WAITING, GameState.STARTING) && !game.getUsers().isEmpty()) {
            game.setGameState(GameState.IN_GAME);
        }
    }

    public void stopGame(Game game, StopReason reason) {
        if (game == null) return;

        game.getCombat().clear();
        game.getRoundRewards().clear();
        game.getScoreboardManager().removeAllScoreboards();
        game.getBossBarManager().removeAll();
        game.broadcastMessage(reason.getMessagePath());

        VisibilityManager visibilityManager = game.getVisibilityManager();
        visibilityManager.showPlayersToEachOther();

        Arena arena = game.getArena();
        plugin.getRadio().removeArena(arena);

        List<User> users = new ArrayList<>(game.getUsers());
        List<UUID> stoppedPlayers = users.stream()
            .map(User::getUUID)
            .toList();

        users.forEach(user -> {
            user.cancelLeave();
            plugin.getDatabase().saveData(user);
            Player player = user.getPlayer();
            if (player == null) {
                return;
            }

            game.getScoreboardManager().removeScoreboard(player);
            game.getBossBarManager().removePlayer(player);

            player.clearTitle();
            player.sendActionBar(net.kyori.adventure.text.Component.empty());
            plugin.getPlayerStates().restore(player);

            user.setSpectator(false);
            visibilityManager.showPlayerOutsideTheGame(player);
        });
        game.getUsers().clear();

        plugin.getEventManager().gameStop(game, reason, stoppedPlayers);
        game.setGameState(GameState.RESTARTING);
    }

    public List<Game> getGames() {
        return plugin.getArenaRegistry().getArenas()
            .stream()
            .filter(Arena::isGameNonnull)
            .map(Arena::getGame)
            .toList();
    }

    public void reload() {
        plugin.getArrows().reload();
        bossBarConfig.load();
        messageTicker.reload();

        getGames().forEach(game -> {
            game.getScoreboardManager().loadContents();
            game.getPlayers().forEach(game.getScoreboardManager()::createScoreboard);
            game.getScoreboardManager().updateNameTagsVisibility();
            game.getBossBarManager().update();
        });
    }

}
