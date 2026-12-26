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

package dev.despical.oitc;

import dev.despical.commandframework.CommandArguments;
import dev.despical.commandframework.CommandErrorMessage;
import dev.despical.commandframework.CommandFramework;
import dev.despical.commandframework.options.FrameworkOption;
import dev.despical.commons.util.UpdateChecker;
import dev.despical.fileitems.ItemManager;
import dev.despical.fileitems.ItemOption;
import dev.despical.oitc.api.EventManager;
import dev.despical.oitc.arena.Arena;
import dev.despical.oitc.arena.ArenaDataSaver;
import dev.despical.oitc.arena.ArenaRegistry;
import dev.despical.oitc.arena.ArenaManager;
import dev.despical.oitc.arena.options.ArenaKeys;
import dev.despical.oitc.chat.ChatManager;
import dev.despical.oitc.command.PlayingCommandPolicy;
import dev.despical.oitc.command.Arguments;
import dev.despical.oitc.database.Database;
import dev.despical.oitc.database.DatabaseType;
import dev.despical.oitc.database.FlatFileStorage;
import dev.despical.oitc.database.MySQLStorage;
import dev.despical.oitc.event.CommandBlockEvents;
import dev.despical.oitc.event.GameEvents;
import dev.despical.oitc.event.GameItemEvents;
import dev.despical.oitc.event.GeneralEvents;
import dev.despical.oitc.game.GameManager;
import dev.despical.oitc.migration.LegacyMigration;
import dev.despical.oitc.game.combat.ArrowManager;
import dev.despical.oitc.leaderboard.LeaderboardManager;
import dev.despical.oitc.music.ArenaSongValidator;
import dev.despical.oitc.music.Radio;
import dev.despical.oitc.music.impl.EmptyRadio;
import dev.despical.oitc.music.impl.NBAPIRadio;
import dev.despical.oitc.option.BooleanOption;
import dev.despical.oitc.option.ConfigOptions;
import dev.despical.oitc.papi.PlaceholderManager;
import dev.despical.oitc.rewards.RewardManager;
import dev.despical.oitc.sign.SignManager;
import dev.despical.oitc.sound.SoundManager;
import dev.despical.oitc.stats.offline.StatsCacheManager;
import dev.despical.oitc.user.PlayerStateStore;
import dev.despical.oitc.user.User;
import dev.despical.oitc.user.UserManager;
import dev.despical.oitc.utils.AutoSaveHandler;
import dev.despical.oitc.utils.ShutdownDetector;
import dev.despical.oitc.utils.Var;
import lombok.Getter;
import org.bstats.bukkit.Metrics;
import org.bstats.charts.SimplePie;
import org.bstats.charts.SingleLineChart;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Stream;

/**
 * @author Despical
 * <p>
 * Created at 10.07.2020
 */
@Getter
public class OITC extends JavaPlugin {

    @Getter
    private static OITC instance;

    private ConfigOptions options;
    private ItemManager itemManager;
    private ChatManager chatManager;
    private GameManager gameManager;
    private ArrowManager arrows;
    private EventManager eventManager;
    private ArenaRegistry arenaRegistry;
    private Database database;
    private StatsCacheManager statsCacheManager;
    private UserManager userManager;
    private PlayerStateStore playerStates;
    private ArenaManager arenaManager;
    private SignManager signManager;
    private LeaderboardManager leaderboardManager;
    private CommandFramework commandFramework;
    private PlayingCommandPolicy playingCommandPolicy;
    private SoundManager soundManager;
    private Radio radio;
    private RewardManager rewardManager;
    private ArenaDataSaver arenaDataSaver;
    private Metrics metrics;

    @Override
    public void onEnable() {
        ShutdownDetector.init();

        instance = this;

        try {
            if (new LegacyMigration(getDataFolder().toPath()).migrate()) {
                getLogger().info("Imported OITC 2.x. Review the original settings in legacy-2.x before opening your arenas.");
            }
        } catch (Exception exception) {
            getLogger().log(Level.SEVERE, "OITC migration failed. Check the data folder before restarting.", exception);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        createConfigFiles();
        initializeClasses();
    }

    @Override
    public void onDisable() {
        if (arenaDataSaver != null) arenaDataSaver.saveAllArenas();
        if (arenaManager != null) arenaManager.handleDisable();
        if (arrows != null) arrows.shutdown();
        if (radio != null) radio.shutdown();
        if (database != null && userManager != null) database.shutdown();
        if (metrics != null) metrics.shutdown();
    }

    private void createConfigFiles() {
        saveDefaultConfig();
        saveResourceIfMissing("mysql.yml");
        saveResourceIfMissing("signs.yml");
        saveResourceIfMissing("scoreboard.yml");
        saveResourceIfMissing("rewards.yml");

        new File(getDataFolder(), "musics").mkdirs();
    }

    private void initializeClasses() {
        this.loadItemManager();

        options = new ConfigOptions(this);
        radio = createRadio();
        chatManager = new ChatManager(this);
        gameManager = new GameManager(this);
        arrows = new ArrowManager(this);
        eventManager = new EventManager(this);
        rewardManager = new RewardManager(this);
        arenaRegistry = new ArenaRegistry(this);
        database = createDatabase();
        statsCacheManager = new StatsCacheManager(this);
        playerStates = new PlayerStateStore(this);
        userManager = new UserManager(this);
        arenaManager = new ArenaManager(this);
        signManager = new SignManager(this);
        leaderboardManager = new LeaderboardManager(this);
        playingCommandPolicy = new PlayingCommandPolicy(this);
        soundManager = new SoundManager(this);
        arenaDataSaver = new ArenaDataSaver(this);

        new ArenaSongValidator(this).validate();

        registerCommands();
        registerEvents();
        getServer().getOnlinePlayers().forEach(playerStates::restore);
        registerPlaceholderManager();
        runAutoSave();
        initializeMetrics();
        checkUpdates();
    }

    private void runAutoSave() {
        new AutoSaveHandler(this).runTaskTimer(this, 20, 20 * 60 * 5);
    }

    public void loadItemManager() {
        itemManager = new ItemManager(this, _ -> ItemOption.enableOptions(ItemOption.GLOW, ItemOption.AMOUNT));

        registerItems();
    }

    public void registerItems() {
        itemManager.registerItems("items", "items");
        itemManager.registerItems("menu/setup-menu", "items");
        itemManager.registerItems("stats-menu-items", "items", "menu/stats-menu");
        itemManager.registerItems("spectator-settings-menu-items", "items", "menu/spectator-settings-menu");
        itemManager.registerItems("spectator-teleporter-menu-items", "items", "menu/spectator-teleporter-menu");
    }

    private Database createDatabase() {
        String databaseType = getConfig().getString("database");

        return switch (DatabaseType.getByName(databaseType)) {
            case FLAT_FILE -> new FlatFileStorage();
            case MYSQL -> new MySQLStorage();
            case null -> {
                getLogger().warning("Invalid database type. Using flat file storage.");
                yield new FlatFileStorage();
            }
        };
    }

    private Radio createRadio() {
        if (!isPluginEnabled("NoteBlockAPI")) {
            return new EmptyRadio();
        }

        return new NBAPIRadio(this);
    }

    private void registerCommands() {
        commandFramework = new CommandFramework(this);

        if (BooleanOption.DEBUG.value()) {
            commandFramework.options().enableOptions(FrameworkOption.DEBUG);
        }

        commandFramework.addCustomParameter(Player.class, CommandArguments::getSender);
        commandFramework.addCustomParameter(User.class, args -> userManager.getUser(args.<Player>getSender()));
        commandFramework.addCustomParameter(Arena.class, args -> arenaRegistry.getArena(args.getFirst()));
        commandFramework.setDefaultArguments(Arguments::new);
        commandFramework.registerAllInPackage("dev.despical.oitc.command");

        var messages = Stream.of(CommandErrorMessage.SHORT_ARG_SIZE, CommandErrorMessage.LONG_ARG_SIZE);
        messages.forEach(message -> message.setHandler((cmd, args) -> {
            chatManager.sendMessage(args, "correct-usage", Var.of("%usage%", cmd.usage().replace("%label%", args.getLabel())));
            return true;
        }));
    }

    private void registerEvents() {
        new GeneralEvents();
        new CommandBlockEvents();
        new GameEvents();
        new GameItemEvents();
    }

    private void registerPlaceholderManager() {
        if (!isPluginEnabled("PlaceholderAPI")) {
            return;
        }

        PlaceholderManager manager = new PlaceholderManager(this);
        manager.register();
    }

    private void initializeMetrics() {
        metrics = new Metrics(this, 8118);
        metrics.addCustomChart(new SimplePie("database_enabled",
            () -> database instanceof MySQLStorage ? "yes" : "no"));
        metrics.addCustomChart(new SimplePie("update_notifier",
            () -> BooleanOption.UPDATE_NOTIFIER.value() ? "yes" : "no"));
        metrics.addCustomChart(new SimplePie("placeholderapi_enabled", () -> isPluginEnabled("PlaceholderAPI") ? "yes" : "no"));
        metrics.addCustomChart(new SingleLineChart("arenas_total", () -> arenaRegistry.getArenas().size()));
        metrics.addCustomChart(new SingleLineChart("arenas_ready", () -> (int) arenaRegistry.getArenas().stream().filter(arena -> arena.getOption(ArenaKeys.READY)).count()));
    }

    private void checkUpdates() {
        if (!BooleanOption.UPDATE_NOTIFIER.value()) {
            return;
        }

        UpdateChecker.init(this, 81185).onNewUpdate(_ -> {
            Logger logger = getLogger();
            logger.log(Level.INFO, "An update for One in the Chamber ({0}) is available at:", getPluginMeta().getVersion());
            logger.log(Level.INFO, "https://www.spigotmc.org/resources/one-in-the-chamber.81185/");
        });
    }

    private boolean isPluginEnabled(String pluginName) {
        return getServer().getPluginManager().isPluginEnabled(pluginName);
    }

    private void saveResourceIfMissing(String resourcePath) {
        File targetFile = new File(getDataFolder(), resourcePath);

        if (targetFile.exists()) {
            return;
        }

        saveResource(resourcePath, false);
    }
}
