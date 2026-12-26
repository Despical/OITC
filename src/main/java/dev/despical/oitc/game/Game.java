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
import dev.despical.oitc.api.event.game.GameStateChangeEvent;
import dev.despical.oitc.arena.Arena;
import dev.despical.oitc.arena.options.ArenaKeys;
import dev.despical.oitc.game.combat.CombatManager;
import dev.despical.oitc.bossbar.BossBarManager;
import dev.despical.oitc.game.messages.MessageTicker;
import dev.despical.oitc.game.messages.PlacementMessenger;
import dev.despical.oitc.game.scores.ScoreRegistry;
import dev.despical.oitc.game.spectator.SpectatorManager;
import dev.despical.oitc.game.states.*;
import dev.despical.oitc.game.visibility.VisibilityManager;
import dev.despical.oitc.option.IntOption;
import dev.despical.oitc.rewards.RoundRewards;
import dev.despical.oitc.scoreboard.ScoreboardManager;
import dev.despical.oitc.stats.Statistics;
import dev.despical.oitc.user.User;
import dev.despical.oitc.utils.ItemUtils;
import dev.despical.oitc.utils.Var;
import lombok.Getter;
import net.kyori.adventure.text.Component;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.*;

/**
 * @author Despical
 * <p>
 * Created at 17.06.2026
 */
public class Game extends BukkitRunnable {

    private static final OITC plugin = OITC.getInstance();

    @Getter
    private int timer;
    private int tick;
    private int peakActivePlayers;

    private boolean tickImmediately;

    private GameState gameState = GameState.INACTIVE;
    private GameStateHandler stateHandler;

    private final int period;

    private final @Getter Arena arena;
    private final @Getter VisibilityManager visibilityManager;
    private final @Getter ScoreboardManager scoreboardManager;
    private final @Getter ScoreRegistry scores;
    private final @Getter SpectatorManager spectatorManager;
    private final @Getter MessageTicker messageTicker;
    private final @Getter PlacementMessenger placementMessenger;
    private final @Getter BossBarManager bossBarManager;
    private final @Getter CombatManager combat;
    private final @Getter RoundRewards roundRewards;

    private final @Getter List<User> users;
    private final Set<UUID> roundParticipants;
    private final Map<UUID, PlayerMetadata> playerMetadata;
    private final Map<GameState, GameStateHandler> states;

    public Game(Arena arena, int tickPeriod) {
        this.arena = arena;
        this.period = tickPeriod;
        this.visibilityManager = new VisibilityManager(this);
        this.scoreboardManager = new ScoreboardManager(this);
        this.spectatorManager = new SpectatorManager(this);
        this.messageTicker = plugin.getGameManager().getMessageTicker();
        this.placementMessenger = new PlacementMessenger(this);
        this.bossBarManager = new BossBarManager(this);
        this.combat = new CombatManager(this);
        this.users = new ArrayList<>();
        this.roundParticipants = new HashSet<>();
        this.playerMetadata = new HashMap<>();
        this.scores = new ScoreRegistry(this);
        this.roundRewards = new RoundRewards(this, plugin.getRewardManager());
        this.states = Map.of(
            GameState.WAITING, new WaitingState(this),
            GameState.STARTING, new StartingState(this),
            GameState.IN_GAME, new InGameState(this),
            GameState.ENDING, new EndingState(this),
            GameState.RESTARTING, new RestartingState(this)
        );
    }

    @Override
    public void run() {

        boolean shouldRun = shouldTickImmediately() || (tick += period) >= 20;

        if (shouldRun) {
            tick = Math.max(0, tick - 20);
            stateHandler.tick();
            messageTicker.tick(this);
        }
    }

    private boolean shouldTickImmediately() {
        if (tickImmediately) {
            tickImmediately = false;
            return true;
        }

        return false;
    }

    public void tickImmediately() {
        tickImmediately = true;
    }

    public void resetTickProgress() {
        tick = 0;
    }

    public void broadcastMessage(String msgPath) {
        users.forEach(user -> user.sendMessage(msgPath));
    }

    public void broadcastMessage(String msgPath, Var... variables) {
        users.forEach(user -> user.sendMessage(msgPath, variables));
    }

    public void broadcastRawMessage(String message, Var... variables) {
        users.forEach(user -> plugin.getChatManager().sendRawMessage(user.getPlayer(), message, variables));
    }

    public void broadcastRawComponent(Component message, Var... variables) {
        users.forEach(user -> plugin.getChatManager().sendRawComponent(user.getPlayer(), message, variables));
    }

    public final void setTimer(int timer) {
        this.timer = timer;
        bossBarManager.refresh();

        scoreboardManager.updateAllScoreboards();
    }

    public final void setTimer(IntOption option) {
        setTimer(option.value());
    }

    public void joinAsPlayer(User user) {
        if (isPlayerLimitReached()) {
            user.sendMessage("arena-full");
            return;
        }

        join(user, users);
    }

    public boolean isPlayerLimitReached() {
        return users.size() >= arena.getOption(ArenaKeys.MAX_PLAYERS);
    }

    public void joinAsSpectator(User user) {
        if (!isState(GameState.IN_GAME)) {
            user.sendMessage("cannot-join-now");
            return;
        }

        if (!plugin.getPlayerStates().save(user.getPlayer(), arena)) {
            user.sendMessage("inventory-save-failed");
            return;
        }

        user.resetTemporaryStats();
        user.setSpectator(true);

        users.add(user);

        states.get(gameState).join(user);
        plugin.getRadio().addPlayer(arena, user.getPlayer());

        scoreboardManager.updateAllScoreboards();

        plugin.getSignManager().updateSigns(arena);
    }

    private void join(User user, List<User> list) {
        if (!isState(GameState.WAITING, GameState.STARTING)) {
            user.sendMessage("cannot-join-now");
            return;
        }

        if (!plugin.getPlayerStates().save(user.getPlayer(), arena)) {
            user.sendMessage("inventory-save-failed");
            return;
        }

        user.resetTemporaryStats();
        user.setSpectator(false);

        list.add(user);
        states.get(gameState).join(user);
        plugin.getRadio().addPlayer(arena, user.getPlayer());

        scoreboardManager.updateAllScoreboards();

        plugin.getSignManager().updateSigns(arena);
        plugin.getRewardManager().joined(this, user);
    }

    public void leaveUser(User user) {
        if (!users.remove(user)) return;
        user.cancelLeave();
        combat.remove(user);

        states.get(gameState).leave(user);
        user.setSpectator(false);

        plugin.getSignManager().updateSigns(arena);
        plugin.getDatabase().saveData(user);

        Player player = user.getPlayer();
        if (player != null) {
            plugin.getRadio().removePlayer(arena, player);
        }

        if (player != null && player.isOnline()) {
            scoreboardManager.removeScoreboard(player);
            bossBarManager.removePlayer(player);
            bossBarManager.refresh();

            player.clearTitle();
            player.sendActionBar(Component.empty());
            plugin.getPlayerStates().restore(player);

            visibilityManager.hidePlayerFromGame(player);
            visibilityManager.showPlayerOutsideTheGame(player);
        }

        scoreboardManager.updateAllScoreboards();
    }

    public boolean isPlaying(User user) {
        return users.contains(user);
    }

    public boolean isPlaying(Player player) {
        UUID uuid = player.getUniqueId();
        return users.stream().anyMatch(user -> user.getUUID().equals(uuid));
    }

    public void setGameState(GameState newState) {
        if (this.gameState == newState) return;

        GameStateChangeEvent event = plugin.getEventManager().gameStateChange(this, this.gameState, newState);
        if (event.isCancelled()) return;

        if (this.gameState == GameState.IN_GAME) combat.clear();
        this.gameState = newState;
        this.bossBarManager.update();

        Optional.ofNullable(plugin.getSignManager())
            .ifPresent(manager -> manager.updateSigns(arena));

        plugin.getRadio().gameStateChanged(arena, newState);

        stateHandler = states.get(newState);
        stateHandler.firstTick();
    }

    public GameState getState() {
        return gameState;
    }

    public PlayerMetadata getPlayerMetadata(UUID uuid) {
        return playerMetadata.get(uuid);
    }

    public void updatePlayerMetadata(User user) {
        playerMetadata.put(user.getUUID(), new PlayerMetadata(user.getName(),
            user.getStatistic(Statistics.LOCAL_KILLS), user.getStatistic(Statistics.LOCAL_DEATHS)));
    }

    public void clearPlayerMetadata() {
        playerMetadata.clear();
    }

    public List<Player> getPlayers() {
        return users.stream().map(User::getPlayer).filter(Objects::nonNull).toList();
    }

    public Location getStartLocation() {
        return arena.getOption(ArenaKeys.SPAWNS).getFirst().clone();
    }

    public Set<User> getPlayersLeft() {
        return users.stream().filter(user -> !user.isSpectator()).collect(java.util.stream.Collectors.toSet());
    }

    public void startRound() {
        roundParticipants.clear();
        getPlayersLeft().stream().map(User::getUUID).forEach(roundParticipants::add);
        peakActivePlayers = roundParticipants.size();
        scores.resetScores();
        combat.start();
        users.forEach(this::updatePlayerMetadata);
    }

    public boolean isRoundParticipant(User user) {
        return roundParticipants.contains(user.getUUID());
    }

    public boolean removeRoundParticipant(User user) {
        return roundParticipants.remove(user.getUUID());
    }

    public void finishIfLastPlayer() {
        if (!isState(GameState.IN_GAME) || peakActivePlayers < 2 || roundParticipants.size() > 1) {
            return;
        }

        getPlayersLeft().stream().findFirst().ifPresent(scores::setWinner);
        setGameState(GameState.ENDING);
    }

    public void prepareSpectator(User user, boolean teleportToStart) {
        Player player = user.getPlayer();
        if (player == null) {
            return;
        }

        PlayerInventory inventory = player.getInventory();
        inventory.clear();
        inventory.setArmorContents(ItemUtils.EMPTY_ARMORS);

        if (teleportToStart) {
            player.teleport(getStartLocation());
        }

        player.setGameMode(GameMode.ADVENTURE);
        player.setAllowFlight(true);
        player.setFlying(true);
        player.setInvulnerable(true);
        player.setFireTicks(0);
        player.sendActionBar(Component.empty());

        visibilityManager.hidePlayerToOutsideGame(player);
        spectatorManager.giveItems(player);
        spectatorManager.applySettings(user);
        spectatorManager.updateVisibility();
        scoreboardManager.createScoreboard(player);
        bossBarManager.addPlayer(player);

        user.sendMessage("you-are-spectator-now");
    }

    public void applySpectatorSettings(User user) {
        spectatorManager.applySettings(user);
    }

    public void updateSpectatorVisibility() {
        spectatorManager.updateVisibility();
    }

    @SuppressWarnings("unchecked")
    public <T extends GameStateHandler> T getHandler(GameState gameState) {
        return (T) states.get(gameState);
    }

    public boolean isState(GameState gameState, GameState... states) {
        if (this.gameState == gameState) return true;

        for (GameState state : states) {
            if (this.gameState == state) return true;
        }

        return false;
    }

    @Override
    public String toString() {
        return "Game[state=%s, players=%d]".formatted(gameState, users.size());
    }

    public record PlayerMetadata(String name, int kills, int deaths) {
    }
}
