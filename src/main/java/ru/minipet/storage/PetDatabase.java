package ru.minipet.storage;

import org.bukkit.entity.EntityType;
import ru.minipet.MiniPetTamerPlugin;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.logging.Level;

public final class PetDatabase {

    private final MiniPetTamerPlugin plugin;
    private Connection connection;

    public PetDatabase(MiniPetTamerPlugin plugin) {
        this.plugin = plugin;
    }

    public void init() {
        try {
            File dataFolder = plugin.getDataFolder();
            if (!dataFolder.exists() && !dataFolder.mkdirs()) {
                plugin.getLogger().warning("Не удалось создать папку данных плагина.");
            }
            File dbFile = new File(dataFolder, "pets.db");
            connection = DriverManager.getConnection("jdbc:sqlite:" + dbFile.getAbsolutePath());
            try (Statement statement = connection.createStatement()) {
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS pets (
                            id INTEGER PRIMARY KEY AUTOINCREMENT,
                            owner_uuid TEXT NOT NULL,
                            pet_slot_id TEXT NOT NULL,
                            entity_type TEXT NOT NULL,
                            custom_name TEXT,
                            sitting INTEGER NOT NULL DEFAULT 0,
                            world_name TEXT NOT NULL,
                            x REAL NOT NULL,
                            y REAL NOT NULL,
                            z REAL NOT NULL,
                            entity_uuid TEXT,
                            UNIQUE(owner_uuid, pet_slot_id)
                        )
                        """);
                ensureColumn("baby_locked", "INTEGER NOT NULL DEFAULT 0");
            }
        } catch (SQLException e) {
            plugin.getLogger().log(Level.SEVERE, "Не удалось открыть базу данных питомцев", e);
        }
    }

    public void close() {
        if (connection == null) {
            return;
        }
        try {
            connection.close();
        } catch (SQLException e) {
            plugin.getLogger().log(Level.WARNING, "Ошибка закрытия базы данных", e);
        }
        connection = null;
    }

    public void insert(PetRecord record) {
        runUpdate("""
                INSERT OR REPLACE INTO pets (owner_uuid, pet_slot_id, entity_type, custom_name, sitting,
                                  world_name, x, y, z, entity_uuid, baby_locked)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                record.ownerUuid().toString(),
                record.petSlotId(),
                record.entityType().name(),
                record.customName(),
                record.sitting() ? 1 : 0,
                record.worldName(),
                record.x(),
                record.y(),
                record.z(),
                record.entityUuid() != null ? record.entityUuid().toString() : null,
                record.babyLocked() ? 1 : 0);
    }

    public void delete(UUID ownerUuid, String petSlotId) {
        runUpdate("DELETE FROM pets WHERE owner_uuid = ? AND pet_slot_id = ?",
                ownerUuid.toString(), petSlotId);
    }

    public void deleteByEntityUuid(UUID entityUuid) {
        if (entityUuid == null) {
            return;
        }
        runUpdate("DELETE FROM pets WHERE entity_uuid = ?", entityUuid.toString());
    }

    public List<PetRecord> findByOwner(UUID ownerUuid) {
        return query("SELECT * FROM pets WHERE owner_uuid = ?", ownerUuid.toString());
    }

    public PetRecord findByOwnerAndSlot(UUID ownerUuid, String petSlotId) {
        List<PetRecord> rows = query(
                "SELECT * FROM pets WHERE owner_uuid = ? AND pet_slot_id = ?",
                ownerUuid.toString(), petSlotId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public PetRecord findByEntityUuid(UUID entityUuid) {
        if (entityUuid == null) {
            return null;
        }
        List<PetRecord> rows = query("SELECT * FROM pets WHERE entity_uuid = ?", entityUuid.toString());
        return rows.isEmpty() ? null : rows.get(0);
    }

    public List<String> findPetSlotIds(UUID ownerUuid) {
        List<String> ids = new ArrayList<>();
        if (connection == null) {
            return ids;
        }
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT pet_slot_id FROM pets WHERE owner_uuid = ?")) {
            ps.setString(1, ownerUuid.toString());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ids.add(rs.getString("pet_slot_id"));
                }
            }
        } catch (SQLException e) {
            plugin.getLogger().log(Level.WARNING, "Ошибка чтения ID питомцев", e);
        }
        return ids;
    }

    public void updateCustomName(UUID ownerUuid, String petSlotId, String customName) {
        runUpdate("UPDATE pets SET custom_name = ? WHERE owner_uuid = ? AND pet_slot_id = ?",
                customName, ownerUuid.toString(), petSlotId);
    }

    public void updateSitting(UUID ownerUuid, String petSlotId, boolean sitting) {
        runUpdate("UPDATE pets SET sitting = ? WHERE owner_uuid = ? AND pet_slot_id = ?",
                sitting ? 1 : 0, ownerUuid.toString(), petSlotId);
    }

    public void updateLocation(UUID ownerUuid, String petSlotId, String world, double x, double y, double z) {
        runUpdate("UPDATE pets SET world_name = ?, x = ?, y = ?, z = ? WHERE owner_uuid = ? AND pet_slot_id = ?",
                world, x, y, z, ownerUuid.toString(), petSlotId);
    }

    public void updateEntityUuid(UUID ownerUuid, String petSlotId, UUID entityUuid) {
        runUpdate("UPDATE pets SET entity_uuid = ? WHERE owner_uuid = ? AND pet_slot_id = ?",
                entityUuid != null ? entityUuid.toString() : null,
                ownerUuid.toString(), petSlotId);
    }

    public void updateBabyLocked(UUID ownerUuid, String petSlotId, boolean babyLocked) {
        runUpdate("UPDATE pets SET baby_locked = ? WHERE owner_uuid = ? AND pet_slot_id = ?",
                babyLocked ? 1 : 0, ownerUuid.toString(), petSlotId);
    }

    public void clearEntityUuid(UUID entityUuid) {
        if (entityUuid == null) {
            return;
        }
        runUpdate("UPDATE pets SET entity_uuid = NULL WHERE entity_uuid = ?", entityUuid.toString());
    }

    private List<PetRecord> query(String sql, String... params) {
        List<PetRecord> result = new ArrayList<>();
        if (connection == null) {
            return result;
        }
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) {
                ps.setString(i + 1, params[i]);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            plugin.getLogger().log(Level.WARNING, "Ошибка запроса к базе данных", e);
        }
        return result;
    }

    private void runUpdate(String sql, Object... params) {
        if (connection == null) {
            return;
        }
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) {
                ps.setObject(i + 1, params[i]);
            }
            ps.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().log(Level.WARNING, "Ошибка записи в базу данных", e);
        }
    }

    private void ensureColumn(String column, String definition) throws SQLException {
        boolean exists = false;
        try (ResultSet columns = connection.getMetaData().getColumns(null, null, "pets", column)) {
            exists = columns.next();
        }
        if (!exists) {
            try (Statement statement = connection.createStatement()) {
                statement.executeUpdate("ALTER TABLE pets ADD COLUMN " + column + " " + definition);
            }
        }
    }

    private static PetRecord mapRow(ResultSet rs) throws SQLException {
        String entityUuidRaw = rs.getString("entity_uuid");
        UUID entityUuid = entityUuidRaw != null ? UUID.fromString(entityUuidRaw) : null;
        String customName = rs.getString("custom_name");
        boolean babyLocked = false;
        try {
            babyLocked = rs.getInt("baby_locked") == 1;
        } catch (SQLException ignored) {
            // старая база без колонки
        }
        return new PetRecord(
                rs.getLong("id"),
                UUID.fromString(rs.getString("owner_uuid")),
                rs.getString("pet_slot_id"),
                EntityType.valueOf(rs.getString("entity_type")),
                customName,
                rs.getInt("sitting") == 1,
                rs.getString("world_name"),
                rs.getDouble("x"),
                rs.getDouble("y"),
                rs.getDouble("z"),
                entityUuid,
                babyLocked
        );
    }
}
