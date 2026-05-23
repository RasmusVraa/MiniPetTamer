package ru.minipet.storage;

import org.bukkit.entity.EntityType;

import java.util.UUID;

public final class PetRecord {

    private final long rowId;
    private final UUID ownerUuid;
    private final String petSlotId;
    private final EntityType entityType;
    private final String customName;
    private final boolean sitting;
    private final String worldName;
    private final double x;
    private final double y;
    private final double z;
    private final UUID entityUuid;
    private final boolean babyLocked;

    public PetRecord(long rowId, UUID ownerUuid, String petSlotId, EntityType entityType,
                     String customName, boolean sitting, String worldName,
                     double x, double y, double z, UUID entityUuid, boolean babyLocked) {
        this.rowId = rowId;
        this.ownerUuid = ownerUuid;
        this.petSlotId = petSlotId;
        this.entityType = entityType;
        this.customName = customName;
        this.sitting = sitting;
        this.worldName = worldName;
        this.x = x;
        this.y = y;
        this.z = z;
        this.entityUuid = entityUuid;
        this.babyLocked = babyLocked;
    }

    public long rowId() {
        return rowId;
    }

    public UUID ownerUuid() {
        return ownerUuid;
    }

    public String petSlotId() {
        return petSlotId;
    }

    public EntityType entityType() {
        return entityType;
    }

    public String customName() {
        return customName;
    }

    public boolean sitting() {
        return sitting;
    }

    public String worldName() {
        return worldName;
    }

    public double x() {
        return x;
    }

    public double y() {
        return y;
    }

    public double z() {
        return z;
    }

    public UUID entityUuid() {
        return entityUuid;
    }

    public boolean babyLocked() {
        return babyLocked;
    }
}
