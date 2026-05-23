package ru.minipet.listener;

import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Fox;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import ru.minipet.MiniPetTamerPlugin;
import ru.minipet.manager.PetManager;

import java.util.UUID;

public final class TameListener implements Listener {

    private final MiniPetTamerPlugin plugin;

    public TameListener(MiniPetTamerPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = false)
    public void onInteract(PlayerInteractEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }

        Player player = event.getPlayer();
        Entity clicked = event.getRightClicked();
        if (!(clicked instanceof LivingEntity living)) {
            return;
        }

        PetManager pets = plugin.getPetManager();

        if (pets.isPluginPet(living)) {
            UUID ownerId = pets.getOwnerId(living);
            if (player.getUniqueId().equals(ownerId)) {
                event.setCancelled(true);
                boolean sitting = !pets.isSitting(living);
                pets.setSitting(living, sitting);
                player.sendMessage(plugin.msg(sitting ? "sitting" : "standing"));
            }
            return;
        }

        if (!player.hasPermission("minipet.tame")) {
            return;
        }

        ConfigurationSection tameable = plugin.getConfig().getConfigurationSection("tameable");
        if (tameable == null || !tameable.contains(living.getType().name())) {
            return;
        }

        if (plugin.getConfig().getBoolean("babies-only", false) && living instanceof org.bukkit.entity.Ageable ageable) {
            if (ageable.isAdult()) {
                player.sendMessage(plugin.msg("not-tameable"));
                event.setCancelled(true);
                return;
            }
        }

        String itemName = tameable.getString(living.getType().name() + ".item");
        if (itemName == null) {
            return;
        }

        Material required;
        try {
            required = Material.valueOf(itemName.toUpperCase());
        } catch (IllegalArgumentException e) {
            plugin.getLogger().warning("Invalid item in config for " + living.getType() + ": " + itemName);
            return;
        }

        ItemStack hand = player.getInventory().getItemInMainHand();
        if (hand.getType() != required) {
            player.sendMessage(plugin.msg("wrong-item").replace("%item%", formatItem(required)));
            return;
        }

        event.setCancelled(true);

        int max = pets.getMaxPets(player);
        int count = pets.countPets(player);
        if (count >= max) {
            player.sendMessage(plugin.msg("limit-reached").replace("%max%", String.valueOf(max)));
            return;
        }

        if (hand.getAmount() > 1) {
            hand.setAmount(hand.getAmount() - 1);
        } else {
            player.getInventory().setItemInMainHand(null);
        }

        prepareEntity(living);
        pets.tame(living, player);

        living.getWorld().spawnParticle(Particle.HEART, living.getLocation().add(0, 1, 0), 8, 0.4, 0.4, 0.4, 0.02);
        living.getWorld().playSound(living.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.6f, 1.4f);

        String message = plugin.msg("tamed")
                .replace("%mob%", pets.getMobDisplayName(living))
                .replace("%count%", String.valueOf(count + 1))
                .replace("%max%", max == Integer.MAX_VALUE ? "∞" : String.valueOf(max));
        player.sendMessage(message);
    }

    private void prepareEntity(LivingEntity entity) {
        if (entity instanceof Fox fox) {
            fox.setCrouching(false);
            fox.setInterested(false);
            fox.setSitting(false);
        }
        if (entity instanceof org.bukkit.entity.Bee bee) {
            bee.setAnger(0);
            bee.setHasStung(false);
        }
    }

    private static String formatItem(Material material) {
        String name = material.name().toLowerCase().replace('_', ' ');
        if (name.length() > 0) {
            name = Character.toUpperCase(name.charAt(0)) + name.substring(1);
        }
        return name;
    }
}
