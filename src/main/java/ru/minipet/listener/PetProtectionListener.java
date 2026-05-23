package ru.minipet.listener;

import org.bukkit.entity.LivingEntity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import ru.minipet.MiniPetTamerPlugin;
import ru.minipet.manager.PetManager;

public final class PetProtectionListener implements Listener {

    private final MiniPetTamerPlugin plugin;

    public PetProtectionListener(MiniPetTamerPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (!plugin.getConfig().getBoolean("pet-immunity.drowning", true)) {
            return;
        }
        if (!(event.getEntity() instanceof LivingEntity living)) {
            return;
        }
        if (!plugin.getPetManager().isPluginPet(living)) {
            return;
        }

        EntityDamageEvent.DamageCause cause = event.getCause();
        if (cause == EntityDamageEvent.DamageCause.DROWNING) {
            event.setCancelled(true);
            refillAir(living);
        }
    }

    public static void refillAir(LivingEntity pet) {
        int max = pet.getMaximumAir();
        if (pet.getRemainingAir() < max) {
            pet.setRemainingAir(max);
        }
    }
}
