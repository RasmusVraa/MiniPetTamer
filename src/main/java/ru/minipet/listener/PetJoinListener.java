package ru.minipet.listener;

import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import ru.minipet.MiniPetTamerPlugin;

public final class PetJoinListener implements Listener {

    private final MiniPetTamerPlugin plugin;

    public PetJoinListener(MiniPetTamerPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        plugin.getServer().getScheduler().runTaskLater(plugin,
                () -> plugin.getPetManager().loadPetsForPlayer(event.getPlayer()), 20L);
    }
}
