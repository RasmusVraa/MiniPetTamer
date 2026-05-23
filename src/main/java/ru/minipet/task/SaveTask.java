package ru.minipet.task;

import ru.minipet.MiniPetTamerPlugin;

public final class SaveTask extends org.bukkit.scheduler.BukkitRunnable {

    private final MiniPetTamerPlugin plugin;

    public SaveTask(MiniPetTamerPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void run() {
        plugin.getPetManager().saveAllToDatabase();
    }
}
