package ru.minipet.listener;

import org.bukkit.Bukkit;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import ru.minipet.MiniPetTamerPlugin;
import ru.minipet.manager.PetManager;
import ru.minipet.storage.PetRecord;

import java.util.UUID;

public final class PetDeathListener implements Listener {

    private final MiniPetTamerPlugin plugin;

    public PetDeathListener(MiniPetTamerPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPetDeath(EntityDeathEvent event) {
        LivingEntity entity = event.getEntity();
        PetManager pets = plugin.getPetManager();
        if (!pets.isPluginPet(entity)) {
            return;
        }

        PetRecord record = pets.getRecordForEntity(entity);
        UUID ownerId = pets.getOwnerId(entity);
        String petSlotId = pets.getPetId(entity);
        String customName = pets.getPetCustomName(entity);
        String mobLabel = pets.getMobDisplayName(entity);

        String display = (customName != null && !customName.isBlank()) ? customName : mobLabel;
        if (petSlotId == null && record != null) {
            petSlotId = record.petSlotId();
        }

        if (ownerId != null) {
            Player online = Bukkit.getPlayer(ownerId);
            if (online != null) {
                String message = plugin.msg("pet-died")
                        .replace("%id%", petSlotId != null ? petSlotId : "?")
                        .replace("%name%", display)
                        .replace("%mob%", mobLabel);
                online.sendMessage(message);
            }
        }

        pets.removePetFromDatabase(entity);
        pets.untrackEntity(entity);
    }
}
