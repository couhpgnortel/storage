package letrongphuoc.storage;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

final class LuckyManager extends ToolEffectManager {
    private final Map<Integer, Level> levels = new HashMap<>();

    LuckyManager(storage plugin) {
        super(plugin, "lucky",
                List.of("&7Lucky: &fx{multiplier}", "&7Ti le: &f{chance}%"),
                "&cDung: /storage lucky <level/remove>",
                "&cLenh nay chi dung duoc trong game.",
                "&cLevel khong hop le. Co the dung: {levels}",
                "&cHay cam cup tren tay.",
                "&aDa gan Lucky {level} &7(x{multiplier}, {chance}%).",
                "&aDa xoa Lucky khoi cup.");
    }

    void reload() {
        YamlConfiguration yaml = yaml("lucky.yml");
        loadBase(yaml);

        levels.clear();
        ConfigurationSection section = yaml.getConfigurationSection("levels");
        if (section != null) {
            for (String raw : section.getKeys(false)) {
                int level = number(raw);
                double chance = chance(section.getDouble(raw + ".chance", 100));
                double multiplier = Math.max(1, section.getDouble(raw + ".multiplier", level + 1D));
                if (level > 0) levels.put(level, new Level(chance, multiplier));
            }
        }
        if (levels.isEmpty()) levels.put(1, new Level(10, 2));
        maxLevel(levels.keySet().stream().max(Integer::compareTo).orElse(1));
    }

    @Override
    boolean missingLevel(int level) {
        return !levels.containsKey(level);
    }

    long applyBonus(ItemStack item, long amount) {
        if (amount <= 0) return amount;
        Level data = levels.get(level(item));
        if (data == null || ThreadLocalRandom.current().nextDouble(100) >= data.chance()) return amount;
        return Math.max(amount, Math.round(amount * data.multiplier()));
    }

    @Override
    protected Collection<Integer> levelKeys() {
        return levels.keySet();
    }

    @Override
    protected String replaceSpecific(String text, int level) {
        Level data = levels.get(level);
        return text.replace("{chance}", data == null ? "0" : plain(data.chance()))
                .replace("{multiplier}", data == null ? "1" : plain(data.multiplier()));
    }

    private record Level(double chance, double multiplier) {
    }
}
