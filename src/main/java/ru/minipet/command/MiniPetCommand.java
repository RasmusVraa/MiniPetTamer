package ru.minipet.command;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import ru.minipet.MiniPetTamerPlugin;
import ru.minipet.manager.PetManager;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

public final class MiniPetCommand implements CommandExecutor, TabCompleter {

    private static final List<String> PLAYER_SUBCOMMANDS = List.of("sit", "call", "release", "list", "name");
    private static final List<String> ALL_SUBCOMMANDS = List.of("sit", "call", "release", "list", "name", "reload");
    private static final List<String> PET_ACTIONS = List.of("sit", "call", "release");

    private final MiniPetTamerPlugin plugin;

    public MiniPetCommand(MiniPetTamerPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length > 0 && args[0].equalsIgnoreCase("reload")) {
            if (!sender.hasPermission("minipet.reload")) {
                sender.sendMessage(plugin.msg("no-permission"));
                return true;
            }
            plugin.reloadPlugin();
            sender.sendMessage(plugin.msg("reloaded"));
            return true;
        }

        if (!(sender instanceof Player player)) {
            sender.sendMessage("Только для игроков.");
            return true;
        }
        if (!player.hasPermission("minipet.command")) {
            player.sendMessage(plugin.msg("no-permission"));
            return true;
        }
        if (args.length == 0) {
            player.sendMessage(MiniPetTamerPlugin.color(
                    "&e/minipet &7— sit, call, release, list, name [ID/имя], reload"));
            return true;
        }

        PetManager pets = plugin.getPetManager();
        String sub = args[0].toLowerCase(Locale.ROOT);

        switch (sub) {
            case "name" -> handleName(player, pets, args);
            case "list" -> handleList(player, pets);
            case "call" -> handleCall(player, pets, args);
            case "sit" -> handleSit(player, pets, args);
            case "release" -> handleRelease(player, pets, args);
            default -> player.sendMessage(MiniPetTamerPlugin.color(
                    "&cНеизвестная подкоманда. &7sit, call, release, list, name, reload"));
        }
        return true;
    }

    private void handleName(Player player, PetManager pets, String[] args) {
        if (!player.hasPermission("minipet.name")) {
            player.sendMessage(plugin.msg("no-permission"));
            return;
        }

        LivingEntity pet = null;
        int nameArgStart = 1;

        if (args.length >= 2) {
            pet = pets.findPetBySelector(player, args[1]);
            if (pet != null) {
                nameArgStart = 2;
            }
        }
        if (pet == null) {
            pet = findLookedPet(player, pets);
        }

        if (pet == null) {
            player.sendMessage(plugin.msg("name-no-target"));
            return;
        }

        if (args.length <= nameArgStart) {
            String current = pets.getPetCustomName(pet);
            String id = pets.getPetId(pet);
            if (current != null && !current.isBlank()) {
                player.sendMessage(plugin.msg("name-current")
                        .replace("%name%", current)
                        .replace("%id%", id != null ? id : "?")
                        .replace("%mob%", pets.getMobDisplayName(pet)));
            } else {
                player.sendMessage(plugin.msg("name-usage"));
            }
            return;
        }

        if (args[nameArgStart].equalsIgnoreCase("clear") || args[nameArgStart].equalsIgnoreCase("сброс")) {
            pets.setPetCustomName(pet, null);
            player.sendMessage(plugin.msg("name-cleared")
                    .replace("%id%", pets.getPetId(pet))
                    .replace("%mob%", pets.getMobDisplayName(pet)));
            return;
        }

        String rawName = String.join(" ", Arrays.copyOfRange(args, nameArgStart, args.length)).trim();
        int maxLength = plugin.getConfig().getInt("pet-custom-name.max-length", 24);
        if (rawName.length() > maxLength) {
            player.sendMessage(plugin.msg("name-too-long").replace("%max%", String.valueOf(maxLength)));
            return;
        }

        String finalName = rawName;
        if (!player.hasPermission("minipet.name.color")) {
            finalName = stripColorCodes(rawName);
        }

        if (finalName.isBlank()) {
            player.sendMessage(plugin.msg("name-empty"));
            return;
        }

        pets.setPetCustomName(pet, finalName);
        player.sendMessage(plugin.msg("name-set")
                .replace("%name%", finalName)
                .replace("%id%", pets.getPetId(pet))
                .replace("%mob%", pets.getMobDisplayName(pet)));
    }

    private void handleList(Player player, PetManager pets) {
        List<LivingEntity> owned = pets.getPets(player);
        if (owned.isEmpty()) {
            player.sendMessage(plugin.msg("list-empty"));
            return;
        }
        player.sendMessage(plugin.msg("list-header").replace("%count%", String.valueOf(owned.size())));
        for (LivingEntity pet : owned) {
            pets.ensurePetId(pet, player);
            var loc = pet.getLocation();
            String custom = pets.getPetCustomName(pet);
            String id = pets.getPetId(pet);
            String mobLabel = pets.getMobDisplayName(pet);
            String line = plugin.getConfig().getString("messages.list-entry", "")
                    .replace("%id%", id != null ? id : "?")
                    .replace("%label%", pets.formatListLabel(pet, player))
                    .replace("%mob%", mobLabel)
                    .replace("%pet_name%", custom != null ? custom : "")
                    .replace("%mob_type%", pet.getType().name())
                    .replace("%world%", loc.getWorld().getName())
                    .replace("%x%", String.valueOf(loc.getBlockX()))
                    .replace("%y%", String.valueOf(loc.getBlockY()))
                    .replace("%z%", String.valueOf(loc.getBlockZ()));
            player.sendMessage(MiniPetTamerPlugin.color(line));
        }
    }

    private void handleCall(Player player, PetManager pets, String[] args) {
        LivingEntity selected = resolveTarget(player, pets, args);
        if (selected != null) {
            if (!selected.getWorld().equals(player.getWorld())
                    || selected.getLocation().distanceSquared(player.getLocation()) > 0.25) {
                pets.teleportPetSafely(selected, player);
                player.sendMessage(plugin.msg("called-one").replace("%id%", pets.getPetId(selected)));
            } else {
                player.sendMessage(plugin.msg("called-one-here").replace("%id%", pets.getPetId(selected)));
            }
            return;
        }
        if (args.length >= 2) {
            player.sendMessage(plugin.msg("pet-not-found").replace("%selector%", args[1]));
            return;
        }

        List<LivingEntity> owned = pets.getPets(player);
        int moved = 0;
        for (LivingEntity pet : owned) {
            if (!pet.getWorld().equals(player.getWorld())) {
                pets.teleportPetSafely(pet, player);
                moved++;
            } else if (pet.getLocation().distanceSquared(player.getLocation()) > 64) {
                pets.teleportPetSafely(pet, player);
                moved++;
            }
        }
        player.sendMessage(plugin.msg("called").replace("%count%", String.valueOf(moved)));
    }

    private void handleSit(Player player, PetManager pets, String[] args) {
        LivingEntity selected = resolveTarget(player, pets, args);
        if (selected != null) {
            boolean sitting = !pets.isSitting(selected);
            pets.setSitting(selected, sitting);
            player.sendMessage((sitting ? plugin.msg("sitting-one") : plugin.msg("standing-one"))
                    .replace("%id%", pets.getPetId(selected)));
            return;
        }
        if (args.length >= 2) {
            player.sendMessage(plugin.msg("pet-not-found").replace("%selector%", args[1]));
            return;
        }

        LivingEntity looked = findLookedPet(player, pets);
        if (looked != null) {
            boolean sitting = !pets.isSitting(looked);
            pets.setSitting(looked, sitting);
            player.sendMessage(plugin.msg(sitting ? "sitting" : "standing"));
            return;
        }

        boolean any = false;
        for (LivingEntity pet : pets.getPets(player)) {
            pets.setSitting(pet, true);
            any = true;
        }
        if (any) {
            player.sendMessage(plugin.msg("sitting"));
        } else {
            player.sendMessage(plugin.msg("list-empty"));
        }
    }

    private void handleRelease(Player player, PetManager pets, String[] args) {
        LivingEntity selected = resolveTarget(player, pets, args);
        if (selected != null) {
            String id = pets.getPetId(selected);
            pets.release(selected);
            player.sendMessage(plugin.msg("released-one").replace("%id%", id != null ? id : "?"));
            return;
        }
        if (args.length >= 2) {
            player.sendMessage(plugin.msg("pet-not-found").replace("%selector%", args[1]));
            return;
        }

        LivingEntity looked = findLookedPet(player, pets);
        if (looked != null) {
            pets.release(looked);
            player.sendMessage(plugin.msg("released"));
            return;
        }

        List<LivingEntity> owned = new ArrayList<>(pets.getPets(player));
        for (LivingEntity pet : owned) {
            pets.release(pet);
        }
        if (!owned.isEmpty()) {
            player.sendMessage(plugin.msg("released") + MiniPetTamerPlugin.color(" &7(" + owned.size() + ")"));
        } else {
            player.sendMessage(plugin.msg("list-empty"));
        }
    }

    private LivingEntity resolveTarget(Player player, PetManager pets, String[] args) {
        if (args.length >= 2) {
            LivingEntity bySelector = pets.findPetBySelector(player, args[1]);
            if (bySelector != null) {
                return bySelector;
            }
            return null;
        }
        return findLookedPet(player, pets);
    }

    private LivingEntity findLookedPet(Player player, PetManager pets) {
        Entity target = player.getTargetEntity(6);
        if (target instanceof LivingEntity living
                && pets.isPluginPet(living)
                && player.getUniqueId().equals(pets.getOwnerId(living))) {
            return living;
        }
        return null;
    }

    private static String stripColorCodes(String input) {
        return input.replaceAll("(?i)&[0-9a-fk-or]", "").replaceAll("(?i)§[0-9a-fk-or]", "").trim();
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            Stream<String> options = sender.hasPermission("minipet.reload")
                    ? ALL_SUBCOMMANDS.stream()
                    : PLAYER_SUBCOMMANDS.stream();
            return options.filter(s -> s.startsWith(prefix)).toList();
        }

        if (!(sender instanceof Player player)) {
            return List.of();
        }

        PetManager pets = plugin.getPetManager();
        String sub = args[0].toLowerCase(Locale.ROOT);

        if (args.length == 2) {
            String prefix = args[1].toLowerCase(Locale.ROOT);
            if (sub.equals("name")) {
                List<String> suggestions = new ArrayList<>(pets.getPetSelectors(player));
                suggestions.add("clear");
                return suggestions.stream().filter(s -> s.toLowerCase(Locale.ROOT).startsWith(prefix)).toList();
            }
            if (PET_ACTIONS.contains(sub)) {
                return pets.getPetSelectors(player).stream()
                        .filter(s -> s.toLowerCase(Locale.ROOT).startsWith(prefix))
                        .toList();
            }
        }

        if (args.length == 3 && sub.equals("name")) {
            String prefix = args[2].toLowerCase(Locale.ROOT);
            return List.of("clear").stream().filter(s -> s.startsWith(prefix)).toList();
        }

        return List.of();
    }
}
