package ru.minipet.manager;

import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Ageable;
import org.bukkit.entity.Cat;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Fox;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Tameable;
import org.bukkit.entity.Wolf;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import ru.minipet.MiniPetTamerPlugin;
import ru.minipet.storage.PetDatabase;
import ru.minipet.storage.PetRecord;
import ru.minipet.util.SafeLocationUtil;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

public final class PetManager {

    private final MiniPetTamerPlugin plugin;
    private final PetDatabase database;
    private final NamespacedKey ownerKey;
    private final NamespacedKey sittingKey;
    private final NamespacedKey pluginPetKey;
    private final NamespacedKey customNameKey;
    private final NamespacedKey petIdKey;
    private final NamespacedKey babyLockedKey;
    private final Set<UUID> petEntityIds = new HashSet<>();

    public PetManager(MiniPetTamerPlugin plugin, PetDatabase database) {
        this.plugin = plugin;
        this.database = database;
        this.ownerKey = new NamespacedKey(plugin, "owner");
        this.sittingKey = new NamespacedKey(plugin, "sitting");
        this.pluginPetKey = new NamespacedKey(plugin, "pet");
        this.customNameKey = new NamespacedKey(plugin, "custom_name");
        this.petIdKey = new NamespacedKey(plugin, "pet_id");
        this.babyLockedKey = new NamespacedKey(plugin, "baby_locked");
    }

    public PetDatabase getDatabase() {
        return database;
    }

    public boolean isPluginPet(Entity entity) {
        if (!(entity instanceof LivingEntity living)) {
            return false;
        }
        return living.getPersistentDataContainer().has(pluginPetKey, PersistentDataType.BYTE);
    }

    public UUID getOwnerId(Entity entity) {
        if (!(entity instanceof LivingEntity living)) {
            return null;
        }
        String raw = living.getPersistentDataContainer().get(ownerKey, PersistentDataType.STRING);
        if (raw == null) {
            return null;
        }
        try {
            return UUID.fromString(raw);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public Player getOwner(Entity entity) {
        UUID ownerId = getOwnerId(entity);
        if (ownerId == null) {
            return null;
        }
        return plugin.getServer().getPlayer(ownerId);
    }

    public PetRecord getRecordForEntity(LivingEntity entity) {
        PetRecord byEntity = database.findByEntityUuid(entity.getUniqueId());
        if (byEntity != null) {
            return byEntity;
        }
        UUID ownerId = getOwnerId(entity);
        String slotId = getPetId(entity);
        if (ownerId != null && slotId != null) {
            return database.findByOwnerAndSlot(ownerId, slotId);
        }
        return null;
    }

    public boolean isSitting(Entity entity) {
        if (!(entity instanceof LivingEntity living)) {
            return false;
        }
        Byte value = living.getPersistentDataContainer().get(sittingKey, PersistentDataType.BYTE);
        return value != null && value == 1;
    }

    public void setSitting(Entity entity, boolean sitting) {
        if (!(entity instanceof LivingEntity living)) {
            return;
        }
        PersistentDataContainer pdc = living.getPersistentDataContainer();
        if (sitting) {
            pdc.set(sittingKey, PersistentDataType.BYTE, (byte) 1);
        } else {
            pdc.remove(sittingKey);
        }
        applySittingState(living, sitting);
        persistState(living);
    }

    public void applySittingState(LivingEntity living, boolean sitting) {
        if (living instanceof Wolf wolf) {
            wolf.setSitting(sitting);
        } else if (living instanceof Cat cat) {
            cat.setSitting(sitting);
        } else if (living instanceof Fox fox) {
            fox.setSitting(sitting);
        }

        if (living instanceof Mob mob) {
            mob.setAware(!sitting);
            if (sitting) {
                mob.getPathfinder().stopPathfinding();
                living.setVelocity(living.getVelocity().zero());
            }
        }
    }

    public void tame(LivingEntity entity, Player owner) {
        String petSlotId = generatePetId(owner, entity.getType());
        boolean lockBaby = shouldLockBabySize(entity);
        applyTame(entity, owner, petSlotId, null, false, lockBaby);
        saveNewPetRecord(entity, owner.getUniqueId(), petSlotId);
    }

    public boolean shouldLockBabySize(LivingEntity entity) {
        if (!plugin.getConfig().getBoolean("lock-baby-size", true)) {
            return false;
        }
        if (!(entity instanceof Ageable ageable)) {
            return false;
        }
        return !ageable.isAdult();
    }

    public boolean isBabyLocked(LivingEntity entity) {
        Byte value = entity.getPersistentDataContainer().get(babyLockedKey, PersistentDataType.BYTE);
        return value != null && value == 1;
    }

    public void applyBabyLock(LivingEntity entity) {
        if (!(entity instanceof Ageable ageable)) {
            return;
        }
        ageable.setBaby();
        ageable.setAgeLock(true);
        entity.getPersistentDataContainer().set(babyLockedKey, PersistentDataType.BYTE, (byte) 1);
    }

    private void applyTame(LivingEntity entity, Player owner, String petSlotId,
                           String customName, boolean sitting, boolean babyLocked) {
        PersistentDataContainer pdc = entity.getPersistentDataContainer();
        pdc.set(pluginPetKey, PersistentDataType.BYTE, (byte) 1);
        pdc.set(ownerKey, PersistentDataType.STRING, owner.getUniqueId().toString());
        pdc.set(petIdKey, PersistentDataType.STRING, petSlotId);
        if (customName != null && !customName.isBlank()) {
            pdc.set(customNameKey, PersistentDataType.STRING, customName);
        } else {
            pdc.remove(customNameKey);
        }
        if (sitting) {
            pdc.set(sittingKey, PersistentDataType.BYTE, (byte) 1);
        } else {
            pdc.remove(sittingKey);
        }

        entity.setRemoveWhenFarAway(false);
        applySittingState(entity, sitting);
        if (babyLocked) {
            applyBabyLock(entity);
        }
        updateNametag(entity);

        if (entity instanceof Tameable tameable) {
            tameable.setTamed(true);
            tameable.setOwner(owner);
        }

        petEntityIds.add(entity.getUniqueId());
    }

    private void saveNewPetRecord(LivingEntity entity, UUID ownerUuid, String petSlotId) {
        Location loc = entity.getLocation();
        PetRecord record = new PetRecord(
                0,
                ownerUuid,
                petSlotId,
                entity.getType(),
                getPetCustomName(entity),
                isSitting(entity),
                loc.getWorld().getName(),
                loc.getX(),
                loc.getY(),
                loc.getZ(),
                entity.getUniqueId(),
                isBabyLocked(entity)
        );
        database.insert(record);
    }

    public void release(Entity entity) {
        if (!(entity instanceof LivingEntity living)) {
            return;
        }
        UUID ownerId = getOwnerId(living);
        String petSlotId = getPetId(living);
        if (ownerId != null && petSlotId != null) {
            database.delete(ownerId, petSlotId);
        } else {
            database.deleteByEntityUuid(living.getUniqueId());
        }
        clearEntityTags(living);
        petEntityIds.remove(entity.getUniqueId());
    }

    public void removePetFromDatabase(LivingEntity entity) {
        UUID ownerId = getOwnerId(entity);
        String petSlotId = getPetId(entity);
        if (ownerId != null && petSlotId != null) {
            database.delete(ownerId, petSlotId);
        } else {
            database.deleteByEntityUuid(entity.getUniqueId());
        }
    }

    public void untrackEntity(Entity entity) {
        petEntityIds.remove(entity.getUniqueId());
    }

    private void clearEntityTags(LivingEntity living) {
        PersistentDataContainer pdc = living.getPersistentDataContainer();
        pdc.remove(pluginPetKey);
        pdc.remove(ownerKey);
        pdc.remove(sittingKey);
        pdc.remove(customNameKey);
        pdc.remove(petIdKey);
        pdc.remove(babyLockedKey);
        living.setCustomNameVisible(false);
        living.customName(null);

        if (living instanceof Ageable ageable) {
            ageable.setAgeLock(false);
        }
        if (living instanceof Tameable tameable) {
            tameable.setTamed(false);
            tameable.setOwner(null);
        }
    }

    public List<LivingEntity> getPets(Player player) {
        List<LivingEntity> result = new ArrayList<>();
        for (World world : plugin.getServer().getWorlds()) {
            for (LivingEntity entity : world.getLivingEntities()) {
                if (!isPluginPet(entity)) {
                    continue;
                }
                UUID ownerId = getOwnerId(entity);
                if (player.getUniqueId().equals(ownerId)) {
                    result.add(entity);
                }
            }
        }
        return result;
    }

    public int countPets(Player player) {
        return database.findByOwner(player.getUniqueId()).size();
    }

    public int getMaxPets(Player player) {
        if (player.hasPermission("minipet.bypass-limit")) {
            return Integer.MAX_VALUE;
        }
        return plugin.getConfig().getInt("max-pets-per-player", 5);
    }

    public Iterable<UUID> getTrackedPetIds() {
        refreshCache();
        return petEntityIds;
    }

    public void refreshCache() {
        petEntityIds.removeIf(id -> {
            Entity entity = plugin.getServer().getEntity(id);
            return entity == null || !entity.isValid() || !isPluginPet(entity);
        });
        for (World world : plugin.getServer().getWorlds()) {
            for (LivingEntity entity : world.getLivingEntities()) {
                if (isPluginPet(entity)) {
                    petEntityIds.add(entity.getUniqueId());
                }
            }
        }
    }

    public void clearCache() {
        petEntityIds.clear();
    }

    public void saveAllToDatabase() {
        for (World world : plugin.getServer().getWorlds()) {
            for (LivingEntity entity : world.getLivingEntities()) {
                if (isPluginPet(entity)) {
                    persistState(entity);
                }
            }
        }
    }

    public void persistState(LivingEntity entity) {
        UUID ownerId = getOwnerId(entity);
        String petSlotId = getPetId(entity);
        if (ownerId == null || petSlotId == null) {
            return;
        }
        Location loc = entity.getLocation();
        database.updateLocation(ownerId, petSlotId, loc.getWorld().getName(), loc.getX(), loc.getY(), loc.getZ());
        database.updateEntityUuid(ownerId, petSlotId, entity.getUniqueId());
        database.updateSitting(ownerId, petSlotId, isSitting(entity));
        String custom = getPetCustomName(entity);
        database.updateCustomName(ownerId, petSlotId, custom);
        database.updateBabyLocked(ownerId, petSlotId, isBabyLocked(entity));
    }

    public void migrateWorldPetsToDatabase() {
        for (World world : plugin.getServer().getWorlds()) {
            for (LivingEntity entity : world.getLivingEntities()) {
                if (!isPluginPet(entity)) {
                    continue;
                }
                UUID ownerId = getOwnerId(entity);
                if (ownerId == null) {
                    continue;
                }
                ensurePetId(entity, ownerId);
                String petSlotId = getPetId(entity);
                if (petSlotId == null) {
                    continue;
                }
                if (database.findByOwnerAndSlot(ownerId, petSlotId) == null) {
                    saveNewPetRecord(entity, ownerId, petSlotId);
                } else {
                    persistState(entity);
                }
            }
        }
    }

    public void loadPetsForPlayer(Player player) {
        List<PetRecord> records = database.findByOwner(player.getUniqueId());
        for (PetRecord record : records) {
            if (isRecordAlive(record)) {
                LivingEntity existing = findEntity(record.entityUuid());
                if (existing != null) {
                    petEntityIds.add(existing.getUniqueId());
                    if (record.babyLocked()) {
                        applyBabyLock(existing);
                    }
                    continue;
                }
            }
            spawnFromRecord(record, player);
        }
    }

    private boolean isRecordAlive(PetRecord record) {
        if (record.entityUuid() == null) {
            return false;
        }
        Entity entity = plugin.getServer().getEntity(record.entityUuid());
        return entity instanceof LivingEntity living && living.isValid() && isPluginPet(living);
    }

    private LivingEntity findEntity(UUID uuid) {
        if (uuid == null) {
            return null;
        }
        Entity entity = plugin.getServer().getEntity(uuid);
        return entity instanceof LivingEntity living ? living : null;
    }

    private void spawnFromRecord(PetRecord record, Player owner) {
        Location spawnLoc = resolveSpawnLocation(record, owner);
        if (spawnLoc == null || spawnLoc.getWorld() == null) {
            return;
        }

        Entity spawned = spawnLoc.getWorld().spawnEntity(spawnLoc, record.entityType());
        if (!(spawned instanceof LivingEntity living)) {
            spawned.remove();
            return;
        }

        applyTame(living, owner, record.petSlotId(), record.customName(), record.sitting(), record.babyLocked());
        database.updateEntityUuid(owner.getUniqueId(), record.petSlotId(), living.getUniqueId());
        database.updateLocation(owner.getUniqueId(), record.petSlotId(),
                spawnLoc.getWorld().getName(), spawnLoc.getX(), spawnLoc.getY(), spawnLoc.getZ());
    }

    private Location resolveSpawnLocation(PetRecord record, Player owner) {
        World world = Bukkit.getWorld(record.worldName());
        if (world == null) {
            return SafeLocationUtil.getPetTeleportLocation(owner, null);
        }
        int groundY = world.getHighestBlockYAt((int) record.x(), (int) record.z());
        boolean savedInSky = record.y() - groundY > 3;
        if (savedInSky || SafeLocationUtil.isOwnerInAir(owner)) {
            return SafeLocationUtil.getPetTeleportLocation(owner, null);
        }
        return new Location(world, record.x(), record.y(), record.z());
    }

    public String generatePetId(Player owner, EntityType type) {
        int maxFromWorld = 0;
        String prefix = type.name();
        for (LivingEntity pet : getPets(owner)) {
            String id = getPetId(pet);
            if (id != null) {
                maxFromWorld = Math.max(maxFromWorld, parseSlotNumber(prefix, id));
            }
        }
        String fromDb = generatePetId(owner.getUniqueId(), type);
        int dbNum = parseSlotNumber(prefix, fromDb);
        return prefix + Math.max(maxFromWorld, dbNum);
    }

    public String generatePetId(UUID ownerUuid, EntityType type) {
        String prefix = type.name();
        int max = 0;
        for (String id : database.findPetSlotIds(ownerUuid)) {
            max = Math.max(max, parseSlotNumber(prefix, id));
        }
        return prefix + (max + 1);
    }

    private static int parseSlotNumber(String prefix, String slotId) {
        if (slotId == null || !slotId.regionMatches(true, 0, prefix, 0, prefix.length())) {
            return 0;
        }
        String numberPart = slotId.substring(prefix.length());
        if (numberPart.isEmpty()) {
            return 0;
        }
        try {
            return Integer.parseInt(numberPart);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    public String getPetId(LivingEntity entity) {
        return entity.getPersistentDataContainer().get(petIdKey, PersistentDataType.STRING);
    }

    public void ensurePetId(LivingEntity entity, Player owner) {
        ensurePetId(entity, owner.getUniqueId());
    }

    public void ensurePetId(LivingEntity entity, UUID ownerUuid) {
        if (getPetId(entity) != null) {
            return;
        }
        String generated = generatePetId(ownerUuid, entity.getType());
        entity.getPersistentDataContainer().set(petIdKey, PersistentDataType.STRING, generated);
        if (database.findByOwnerAndSlot(ownerUuid, generated) == null) {
            saveNewPetRecord(entity, ownerUuid, generated);
        }
    }

    public LivingEntity findPetBySelector(Player player, String selector) {
        if (selector == null || selector.isBlank()) {
            return null;
        }
        String query = selector.trim();

        List<LivingEntity> owned = getPets(player);
        LivingEntity byId = null;
        LivingEntity byName = null;
        List<LivingEntity> byType = new ArrayList<>();

        for (LivingEntity pet : owned) {
            ensurePetId(pet, player);
            String id = getPetId(pet);
            if (id != null && id.equalsIgnoreCase(query)) {
                byId = pet;
            }
            String custom = getPetCustomName(pet);
            if (custom != null && custom.equalsIgnoreCase(query)) {
                byName = pet;
            }
            if (pet.getType().name().equalsIgnoreCase(query)) {
                byType.add(pet);
            }
        }

        if (byId != null) {
            return byId;
        }
        if (byName != null) {
            return byName;
        }
        if (byType.size() == 1) {
            return byType.get(0);
        }
        return null;
    }

    public List<String> getPetSelectors(Player player) {
        List<String> selectors = new ArrayList<>();
        for (PetRecord record : database.findByOwner(player.getUniqueId())) {
            selectors.add(record.petSlotId());
            if (record.customName() != null && !record.customName().isBlank()) {
                selectors.add(record.customName());
            }
        }
        for (LivingEntity pet : getPets(player)) {
            String id = getPetId(pet);
            if (id != null && !selectors.contains(id)) {
                selectors.add(id);
            }
        }
        return selectors;
    }

    public String buildDisplayName(UUID ownerId, LivingEntity entity) {
        if (!plugin.getConfig().getBoolean("pet-nametag.enabled", true)) {
            return null;
        }

        String ownerName = Bukkit.getOfflinePlayer(ownerId).getName();
        if (ownerName == null) {
            ownerName = "???";
        }
        String mobLabel = getMobDisplayName(entity);
        String petName = getPetCustomName(entity);
        if (petName == null) {
            petName = "";
        }
        String petId = getPetId(entity);
        if (petId == null) {
            petId = "";
        }

        boolean hasCustomName = !petName.isBlank();
        String formatKey = hasCustomName ? "format-with-name" : "format-no-name";
        String format = plugin.getConfig().getString("pet-nametag." + formatKey);
        if (format == null || format.isBlank()) {
            format = hasCustomName ? "%pet_name%" : "%owner% %mob%";
        }

        String display = hasCustomName ? petName : (ownerName + " " + mobLabel);
        return MiniPetTamerPlugin.color(format
                .replace("%owner%", ownerName)
                .replace("%mob%", mobLabel)
                .replace("%pet_name%", petName)
                .replace("%display%", display)
                .replace("%id%", petId)
                .replace("%mob_type%", entity.getType().name()));
    }

    public String getPetCustomName(LivingEntity entity) {
        return entity.getPersistentDataContainer().get(customNameKey, PersistentDataType.STRING);
    }

    public void setPetCustomName(LivingEntity entity, String name) {
        PersistentDataContainer pdc = entity.getPersistentDataContainer();
        if (name == null || name.isBlank()) {
            pdc.remove(customNameKey);
        } else {
            pdc.set(customNameKey, PersistentDataType.STRING, name);
        }
        updateNametag(entity);
        persistState(entity);
    }

    public String getMobDisplayName(Entity entity) {
        ConfigurationSection names = plugin.getConfig().getConfigurationSection("mob-names");
        if (names != null) {
            String configured = names.getString(entity.getType().name());
            if (configured != null && !configured.isBlank()) {
                return configured;
            }
        }
        return defaultMobName(entity.getType());
    }

    public static String defaultMobName(EntityType type) {
        String name = type.name().toLowerCase(Locale.ROOT).replace('_', ' ');
        if (name.isEmpty()) {
            return type.name();
        }
        return Character.toUpperCase(name.charAt(0)) + name.substring(1);
    }

    public void updateNametag(LivingEntity entity) {
        UUID ownerId = getOwnerId(entity);
        if (ownerId == null) {
            return;
        }
        boolean enabled = plugin.getConfig().getBoolean("pet-nametag.enabled", true);
        String displayName = buildDisplayName(ownerId, entity);
        entity.setCustomNameVisible(enabled && displayName != null);
        if (displayName != null) {
            entity.customName(LegacyComponentSerializer.legacySection().deserialize(displayName));
        } else {
            entity.customName(null);
        }
    }

    public void refreshAllNametags() {
        for (World world : plugin.getServer().getWorlds()) {
            for (LivingEntity entity : world.getLivingEntities()) {
                if (!isPluginPet(entity)) {
                    continue;
                }
                Player owner = getOwner(entity);
                if (owner != null) {
                    ensurePetId(entity, owner);
                }
                updateNametag(entity);
            }
        }
    }

    public String formatListLabel(LivingEntity entity, Player owner) {
        String custom = getPetCustomName(entity);
        if (custom != null && !custom.isBlank()) {
            return custom;
        }
        return owner.getName() + " " + getMobDisplayName(entity);
    }

    public static String formatLocation(Location loc) {
        return String.format("%d, %d, %d",
                loc.getBlockX(), loc.getBlockY(), loc.getBlockZ());
    }

    public void teleportPetSafely(LivingEntity pet, Player owner) {
        Location safe = SafeLocationUtil.getPetTeleportLocation(owner, pet);
        pet.teleport(safe);
        pet.setFallDistance(0);
        if (pet instanceof Mob mob) {
            mob.getPathfinder().stopPathfinding();
        }
    }
}
