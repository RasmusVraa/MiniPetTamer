package ru.minipet.task;

import org.bukkit.Location;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import ru.minipet.MiniPetTamerPlugin;
import ru.minipet.manager.PetManager;
import ru.minipet.listener.PetProtectionListener;
import ru.minipet.util.SafeLocationUtil;

import java.util.UUID;

public final class FollowTask extends org.bukkit.scheduler.BukkitRunnable {

    private final MiniPetTamerPlugin plugin;

    public FollowTask(MiniPetTamerPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void run() {
        PetManager pets = plugin.getPetManager();
        double followDistance = plugin.getConfig().getDouble("follow-distance", 10);
        double teleportDistance = plugin.getConfig().getDouble("teleport-distance", 32);

        for (UUID entityId : pets.getTrackedPetIds()) {
            Entity raw = plugin.getServer().getEntity(entityId);
            if (!(raw instanceof LivingEntity pet) || !pet.isValid()) {
                continue;
            }
            if (plugin.getConfig().getBoolean("pet-immunity.refill-air", true)) {
                PetProtectionListener.refillAir(pet);
            }
            if (pets.isBabyLocked(pet) && pet instanceof org.bukkit.entity.Ageable ageable && ageable.isAdult()) {
                pets.applyBabyLock(pet);
            }

            if (pets.isSitting(pet)) {
                pets.applySittingState(pet, true);
                continue;
            }

            UUID ownerId = pets.getOwnerId(pet);
            if (ownerId == null) {
                continue;
            }

            Player owner = plugin.getServer().getPlayer(ownerId);
            if (owner == null || !owner.isOnline()) {
                continue;
            }
            if (!owner.getWorld().equals(pet.getWorld())) {
                continue;
            }

            Location ownerLoc = owner.getLocation();
            Location petLoc = pet.getLocation();
            double dist = ownerLoc.distance(petLoc);

            if (dist > teleportDistance) {
                pets.teleportPetSafely(pet, owner);
                continue;
            }

            if (dist <= 2.5) {
                if (pet instanceof Mob mob) {
                    mob.getPathfinder().stopPathfinding();
                }
                continue;
            }

            Location followTarget = SafeLocationUtil.getPetFollowTarget(owner, pet);
            if (dist > followDistance) {
                moveToward(pet, followTarget);
            } else if (pet instanceof Mob mob) {
                mob.getPathfinder().moveTo(followTarget, 1.0);
            }
        }
    }

    private void moveToward(LivingEntity pet, Location target) {
        Vector direction = target.toVector().subtract(pet.getLocation().toVector());
        direction.setY(0);
        if (direction.lengthSquared() < 0.01) {
            return;
        }
        direction.normalize();

        double speed = 0.25;
        if (pet.getAttribute(Attribute.GENERIC_MOVEMENT_SPEED) != null) {
            speed = Math.min(0.35, pet.getAttribute(Attribute.GENERIC_MOVEMENT_SPEED).getValue() * 1.2);
        }
        pet.setVelocity(direction.multiply(speed).setY(pet.getVelocity().getY()));
    }
}
