package letrongphuoc.storage;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

final class ExplosionManager extends ToolEffectManager {
    private final Map<Integer, Level> levels = new HashMap<>();
    private boolean applyPhysics = true;

    ExplosionManager(storage plugin) {
        super(plugin, "explosion",
                List.of("&7Explosion: &f{size}x{size}", "&7Ti le no: &f{chance}%"),
                "&cDung: /storage explosion <level/remove>",
                "&cLenh nay chi dung duoc trong game.",
                "&cLevel khong hop le. Co the dung: {levels}",
                "&cHay cam cup tren tay.",
                "&aDa gan Explosion {level} &7({size}x{size}, {chance}%).",
                "&aDa xoa Explosion khoi cup.");
    }

    void reload() {
        YamlConfiguration yaml = yaml("explosions.yml");
        loadBase(yaml);
        applyPhysics = yaml.getBoolean("blocks.apply-physics", true);

        levels.clear();
        ConfigurationSection section = yaml.getConfigurationSection("levels");
        if (section != null) {
            for (String raw : section.getKeys(false)) {
                int level = number(raw);
                int radius = section.getInt(raw + ".radius", level);
                double chance = chance(section.getDouble(raw + ".chance", 100));
                if (level > 0 && radius > 0) levels.put(level, new Level(radius, chance));
            }
        }
        if (levels.isEmpty()) levels.put(1, new Level(1, 100));
        maxLevel(levels.keySet().stream().max(Integer::compareTo).orElse(1));
    }

    @Override
    boolean missingLevel(int level) {
        return !levels.containsKey(level);
    }

    int radius(int level) {
        Level data = levels.get(level);
        return data == null ? 0 : data.radius();
    }

    boolean activate(int level) {
        Level data = levels.get(level);
        return data != null && ThreadLocalRandom.current().nextDouble(100) < data.chance();
    }

    int size(int level) {
        int radius = radius(level);
        return radius <= 0 ? 0 : radius * 2 + 1;
    }

    boolean applyPhysics() {
        return applyPhysics;
    }

    @Override
    protected Collection<Integer> levelKeys() {
        return levels.keySet();
    }

    @Override
    protected String replaceSpecific(String text, int level) {
        Level data = levels.get(level);
        return text.replace("{radius}", String.valueOf(radius(level)))
                .replace("{size}", String.valueOf(size(level)))
                .replace("{chance}", data == null ? "0" : plain(data.chance()));
    }

    private record Level(int radius, double chance) {
    }
}
