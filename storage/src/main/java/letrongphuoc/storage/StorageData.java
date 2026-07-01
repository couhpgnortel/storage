package letrongphuoc.storage;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

final class StorageData {
    private final storage plugin;
    private final File file;
    private final Map<UUID, Map<Material, Long>> data = new HashMap<>();
    private final Map<UUID, Set<Material>> filterMaterials = new HashMap<>();
    private final Map<UUID, Set<Material>> filtered = new HashMap<>();
    private final Set<UUID> disabled = new java.util.HashSet<>();
    private boolean dirty;
    private int saveTask = -1;

    StorageData(storage plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "playerdata.yml");
        load();
    }

    void load() {
        data.clear();
        filterMaterials.clear();
        filtered.clear();
        disabled.clear();
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection players = yaml.getConfigurationSection("players");
        if (players == null) return;

        for (String uuidText : players.getKeys(false)) {
            try {
                UUID uuid = UUID.fromString(uuidText);
                ConfigurationSection section = players.getConfigurationSection(uuidText);
                if (section == null) continue;
                Map<Material, Long> values = new EnumMap<>(Material.class);
                for (String name : section.getKeys(false)) {
                    Material material = Material.matchMaterial(name.toUpperCase(Locale.ROOT));
                    long amount = section.getLong(name);
                    if (material != null && amount > 0) values.put(material, amount);
                }
                if (!values.isEmpty()) data.put(uuid, values);
                Set<Material> materials = materials(section.getStringList("filter-materials"));
                materials.addAll(materials(section.getStringList("custom-materials")));
                if (!materials.isEmpty()) filterMaterials.put(uuid, materials);
                Set<Material> filters = materials(section.getStringList("filtered-materials"));
                if (!filters.isEmpty()) filtered.put(uuid, filters);
                if (!section.getBoolean("storage-enabled", true)) disabled.add(uuid);
            } catch (IllegalArgumentException ignored) {
            }
        }
        dirty = false;
    }

    long get(UUID uuid, Material material) {
        Map<Material, Long> values = data.get(uuid);
        return values == null ? 0 : values.getOrDefault(material, 0L);
    }

    Map<Material, Long> values(UUID uuid) {
        Map<Material, Long> values = data.get(uuid);
        return values == null ? Map.of() : new EnumMap<>(values);
    }

    boolean filtered(UUID uuid, Material material) {
        Set<Material> materials = filtered.get(uuid);
        return materials != null && materials.contains(material);
    }

    Set<Material> filterMaterials(UUID uuid) {
        Set<Material> materials = filterMaterials.get(uuid);
        if (materials == null) return Set.of();
        Set<Material> copy = EnumSet.noneOf(Material.class);
        copy.addAll(materials);
        return copy;
    }

    boolean filterMaterial(UUID uuid, Material material) {
        Set<Material> materials = filterMaterials.get(uuid);
        return materials != null && materials.contains(material);
    }

    void addFilterMaterial(UUID uuid, Material material) {
        if (material == null || material.isAir()) return;
        unfilter(uuid, material);
        if (filterMaterials.computeIfAbsent(uuid, id -> EnumSet.noneOf(Material.class)).add(material)) markDirty();
    }

    long forget(UUID uuid, Material material, boolean clearBalance, boolean configured) {
        long removed = clearBalance ? remove(uuid, material, Long.MAX_VALUE) : 0;
        Set<Material> custom = filterMaterials.get(uuid);
        if (custom != null && custom.remove(material)) {
            if (custom.isEmpty()) filterMaterials.remove(uuid);
            markDirty();
        }
        if (configured) {
            if (filtered.computeIfAbsent(uuid, id -> EnumSet.noneOf(Material.class)).add(material)) markDirty();
        } else unfilter(uuid, material);
        return removed;
    }

    void cleanFilters(Set<Material> configured, Set<Material> denied) {
        int beforeFilters = filteredSize();
        filtered.values().removeIf(materials -> {
            materials.removeIf(material -> !configured.contains(material));
            return materials.isEmpty();
        });

        int beforeFilterMaterials = filterMaterialsSize();
        filterMaterials.values().removeIf(materials -> {
            materials.removeIf(material -> configured.contains(material) || denied.contains(material));
            return materials.isEmpty();
        });
        if (filteredSize() != beforeFilters || filterMaterialsSize() != beforeFilterMaterials) markDirty();
    }

    void add(UUID uuid, Material material, long amount) {
        if (amount <= 0) return;
        unfilter(uuid, material);
        data.computeIfAbsent(uuid, id -> new EnumMap<>(Material.class)).merge(material, amount, Long::sum);
        markDirty();
    }

    boolean disabled(UUID uuid) {
        return disabled.contains(uuid);
    }

    boolean toggle(UUID uuid) {
        boolean enabled;
        if (disabled.remove(uuid)) enabled = true;
        else {
            disabled.add(uuid);
            enabled = false;
        }
        markDirty();
        return enabled;
    }

    long remove(UUID uuid, Material material, long amount) {
        long take = Math.min(amount, get(uuid, material));
        if (take <= 0) return 0;

        Map<Material, Long> values = data.get(uuid);
        long left = values.get(material) - take;
        if (left > 0) values.put(material, left);
        else values.remove(material);
        if (values.isEmpty()) data.remove(uuid);

        markDirty();
        return take;
    }

    void saveNow() {
        if (saveTask != -1 && plugin.isEnabled()) Bukkit.getScheduler().cancelTask(saveTask);
        saveTask = -1;
        if (!dirty) return;

        YamlConfiguration yaml = new YamlConfiguration();
        data.forEach((uuid, values) -> values.forEach((material, amount) -> {
            if (amount > 0) yaml.set("players." + uuid + "." + material.name(), amount);
        }));
        filterMaterials.forEach((uuid, materials) -> {
            if (!materials.isEmpty()) yaml.set("players." + uuid + ".filter-materials", names(materials));
        });
        filtered.forEach((uuid, materials) -> {
            if (!materials.isEmpty()) yaml.set("players." + uuid + ".filtered-materials", names(materials));
        });
        for (UUID uuid : disabled) yaml.set("players." + uuid + ".storage-enabled", false);

        try {
            if (!plugin.getDataFolder().exists() && !plugin.getDataFolder().mkdirs()) {
                plugin.getLogger().severe("Khong the tao thu muc data plugin.");
                return;
            }
            yaml.save(file);
            dirty = false;
        } catch (IOException ex) {
            plugin.getLogger().severe("Khong the luu playerdata.yml: " + ex.getMessage());
        }
    }

    private void markDirty() {
        dirty = true;
        if (saveTask != -1 || !plugin.isEnabled()) return;
        saveTask = Bukkit.getScheduler().runTaskLater(plugin, () -> {
            saveTask = -1;
            saveNow();
        }, plugin.cfg().saveDelayTicks()).getTaskId();
    }

    private void unfilter(UUID uuid, Material material) {
        Set<Material> materials = filtered.get(uuid);
        if (materials == null || !materials.remove(material)) return;
        if (materials.isEmpty()) filtered.remove(uuid);
        markDirty();
    }

    private int filteredSize() {
        int size = 0;
        for (Set<Material> materials : filtered.values()) size += materials.size();
        return size;
    }

    private int filterMaterialsSize() {
        int size = 0;
        for (Set<Material> materials : filterMaterials.values()) size += materials.size();
        return size;
    }

    private Set<Material> materials(Iterable<String> names) {
        Set<Material> materials = EnumSet.noneOf(Material.class);
        for (String name : names) {
            Material material = Material.matchMaterial(name.toUpperCase(Locale.ROOT));
            if (material != null && !material.isAir()) materials.add(material);
        }
        return materials;
    }

    private java.util.List<String> names(Set<Material> materials) {
        java.util.List<String> names = new ArrayList<>(materials.size());
        for (Material material : materials) names.add(material.name());
        names.sort(String::compareTo);
        return names;
    }
}
