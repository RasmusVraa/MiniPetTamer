package ru.minipet.listener;

import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.projectiles.ProjectileSource;
import ru.minipet.MiniPetTamerPlugin;
import ru.minipet.manager.PetManager;

public final class PetCombatListener implements Listener {

    private final MiniPetTamerPlugin plugin;

    public PetCombatListener(MiniPetTamerPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onTarget(EntityTargetLivingEntityEvent event) {
        if (!plugin.getConfig().getBoolean("friendly-pets", true)) {
            return;
        }

        Entity entity = event.getEntity();
        LivingEntity target = event.getTarget();
        if (!(entity instanceof LivingEntity living) || target == null) {
            return;
        }

        PetManager pets = plugin.getPetManager();
        if (pets.isPluginPet(living) && pets.isPluginPet(target)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent event) {
        if (!plugin.getConfig().getBoolean("friendly-pets", true)) {
            return;
        }

        LivingEntity victim = event.getEntity() instanceof LivingEntity le ? le : null;
        if (victim == null) {
            return;
        }

        LivingEntity damager = resolveDamager(event.getDamager());
        if (damager == null) {
            return;
        }

        PetManager pets = plugin.getPetManager();
        if (pets.isPluginPet(damager) && pets.isPluginPet(victim)) {
            event.setCancelled(true);
        }
    }

    private static LivingEntity resolveDamager(Entity damager) {
        if (damager instanceof LivingEntity living) {
            return living;
        }
        if (damager instanceof Projectile projectile) {
            ProjectileSource source = projectile.getShooter();
            if (source instanceof LivingEntity living) {
                return living;
            }
        }
        return null;
    }
}
