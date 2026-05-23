package ru.minipet;

import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import ru.minipet.command.MiniPetCommand;
import ru.minipet.listener.PetCombatListener;
import ru.minipet.listener.PetDeathListener;
import ru.minipet.listener.PetJoinListener;
import ru.minipet.listener.PetProtectionListener;
import ru.minipet.listener.TameListener;
import ru.minipet.manager.PetManager;
import ru.minipet.storage.PetDatabase;
import ru.minipet.task.FollowTask;
import ru.minipet.task.SaveTask;

public final class MiniPetTamerPlugin extends JavaPlugin {

    private PetDatabase database;
    private PetManager petManager;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        database = new PetDatabase(this);
        database.init();
        petManager = new PetManager(this, database);

        getServer().getPluginManager().registerEvents(new TameListener(this), this);
        getServer().getPluginManager().registerEvents(new PetCombatListener(this), this);
        getServer().getPluginManager().registerEvents(new PetProtectionListener(this), this);
        getServer().getPluginManager().registerEvents(new PetDeathListener(this), this);
        getServer().getPluginManager().registerEvents(new PetJoinListener(this), this);

        petManager.migrateWorldPetsToDatabase();
        for (Player player : getServer().getOnlinePlayers()) {
            petManager.loadPetsForPlayer(player);
        }
        petManager.refreshAllNametags();

        getCommand("minipet").setExecutor(new MiniPetCommand(this));
        getCommand("minipet").setTabCompleter(new MiniPetCommand(this));

        int interval = Math.max(1, getConfig().getInt("follow-interval-ticks", 10));
        new FollowTask(this).runTaskTimer(this, interval, interval);

        int saveInterval = Math.max(20, getConfig().getInt("database.save-interval-ticks", 1200));
        new SaveTask(this).runTaskTimer(this, saveInterval, saveInterval);
    }

    @Override
    public void onDisable() {
        if (petManager != null) {
            petManager.saveAllToDatabase();
            petManager.clearCache();
        }
        if (database != null) {
            database.close();
        }
    }

    public PetManager getPetManager() {
        return petManager;
    }

    public void reloadPlugin() {
        reloadConfig();
        petManager.saveAllToDatabase();
        petManager.refreshCache();
        petManager.refreshAllNametags();
    }

    public String msg(String key) {
        String prefix = getConfig().getString("messages.prefix", "");
        String body = getConfig().getString("messages." + key, key);
        return color(prefix + body);
    }

    public static String color(String text) {
        return text == null ? "" : text.replace('&', '\u00a7');
    }
}
