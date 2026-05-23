package ru.minipet.util;

import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

public final class SafeLocationUtil {

    private static final int MAX_SEARCH_RADIUS = 24;

    private SafeLocationUtil() {
    }

    public static boolean isOwnerInAir(Player owner) {
        if (owner.isFlying() || owner.isGliding()) {
            return true;
        }
        if (owner.isOnGround()) {
            return false;
        }
        World world = owner.getWorld();
        Location loc = owner.getLocation();
        int groundY = world.getHighestBlockYAt(loc.getBlockX(), loc.getBlockZ(), HeightMap.MOTION_BLOCKING);
        return loc.getY() - groundY > 2.5;
    }

    public static Location getPetTeleportLocation(Player owner, LivingEntity pet) {
        Location dry = findDryLandNear(owner, pet);
        if (dry != null) {
            dry.setYaw(owner.getLocation().getYaw());
            dry.setPitch(0);
            return dry;
        }
        return owner.getLocation().clone();
    }

    public static Location getPetFollowTarget(Player owner, LivingEntity pet) {
        if (!isOwnerInAir(owner)) {
            Location near = findDryAt(owner.getWorld(),
                    owner.getLocation().getBlockX(), owner.getLocation().getBlockZ());
            return near != null ? near : owner.getLocation();
        }
        Location dry = findDryLandNear(owner, pet);
        return dry != null ? dry : owner.getLocation();
    }

    private static Location findDryLandNear(Player owner, LivingEntity pet) {
        World world = owner.getWorld();
        int centerX = owner.getLocation().getBlockX();
        int centerZ = owner.getLocation().getBlockZ();

        List<int[]> points = new ArrayList<>();
        points.add(new int[]{centerX, centerZ});
        for (int radius = 1; radius <= MAX_SEARCH_RADIUS; radius++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (Math.abs(dx) != radius && Math.abs(dz) != radius) {
                        continue;
                    }
                    points.add(new int[]{centerX + dx, centerZ + dz});
                }
            }
        }

        int start = 0;
        if (pet != null) {
            start = Math.floorMod(pet.getUniqueId().hashCode(), points.size());
        }

        Location best = null;
        double bestDist = Double.MAX_VALUE;
        for (int i = 0; i < points.size(); i++) {
            int[] point = points.get((start + i) % points.size());
            Location candidate = findDryAt(world, point[0], point[1]);
            if (candidate == null) {
                continue;
            }
            double dist = candidate.distanceSquared(owner.getLocation());
            if (dist < bestDist) {
                bestDist = dist;
                best = candidate;
            }
        }
        return best;
    }

    private static Location findDryAt(World world, int x, int z) {
        int topY = world.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING);
        int minY = world.getMinHeight() + 2;

        for (int y = topY; y >= minY; y--) {
            Location feet = new Location(world, x + 0.5, y + 1.0, z + 0.5);
            if (canStandDry(feet)) {
                return feet;
            }
        }
        return null;
    }

    private static boolean canStandDry(Location feet) {
        World world = feet.getWorld();
        int x = feet.getBlockX();
        int y = feet.getBlockY();
        int z = feet.getBlockZ();

        Block below = world.getBlockAt(x, y - 1, z);
        Block atFeet = world.getBlockAt(x, y, z);
        Block head = world.getBlockAt(x, y + 1, z);

        if (!below.getType().isSolid() || isDangerous(below.getType())) {
            return false;
        }
        return isDryPassable(atFeet) && isDryPassable(head);
    }

    private static boolean isDryPassable(Block block) {
        if (isFluid(block.getType())) {
            return false;
        }
        return block.isPassable();
    }

    private static boolean isFluid(Material material) {
        return material == Material.WATER
                || material == Material.LAVA
                || material == Material.BUBBLE_COLUMN
                || material == Material.KELP
                || material == Material.KELP_PLANT
                || material == Material.SEAGRASS
                || material == Material.TALL_SEAGRASS;
    }

    private static boolean isDangerous(Material material) {
        return material == Material.LAVA
                || material == Material.MAGMA_BLOCK
                || material == Material.FIRE
                || material == Material.SOUL_FIRE
                || material == Material.CACTUS
                || material == Material.SWEET_BERRY_BUSH
                || material == Material.WITHER_ROSE
                || material == Material.CAMPFIRE
                || material == Material.SOUL_CAMPFIRE;
    }
}
