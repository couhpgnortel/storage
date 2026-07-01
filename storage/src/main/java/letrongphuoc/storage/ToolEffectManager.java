package letrongphuoc.storage;

import org.bukkit.NamespacedKey;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.io.File;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

abstract class ToolEffectManager {
    enum Result {
        SUCCESS,
        FAILED
    }

    private static final String LORE_SEPARATOR = "\u0001";
    protected final storage plugin;
    private final NamespacedKey levelKey;
    private final NamespacedKey loreKey;
    private List<String> lore;
    private String usage;
    private String playerOnly;
    private String invalidLevel;
    private String invalidTool;
    private String applied;
    private String removed;
    private boolean resetName;
    private int maxLevel = 1;

    ToolEffectManager(storage plugin, String key, List<String> lore, String usage, String playerOnly,
                      String invalidLevel, String invalidTool, String applied, String removed) {
        this.plugin = plugin;
        this.levelKey = new NamespacedKey(plugin, key);
        this.loreKey = new NamespacedKey(plugin, key + "_lore");
        this.lore = lore;
        this.usage = usage;
        this.playerOnly = playerOnly;
        this.invalidLevel = invalidLevel;
        this.invalidTool = invalidTool;
        this.applied = applied;
        this.removed = removed;
    }

    protected YamlConfiguration yaml(String file) {
        return YamlConfiguration.loadConfiguration(new File(plugin.getDataFolder(), file));
    }

    protected void loadBase(YamlConfiguration yaml) {
        List<String> loadedLore = yaml.getStringList("item.lore");
        if (!loadedLore.isEmpty()) lore = loadedLore;
        usage = yaml.getString("messages.usage", usage);
        playerOnly = yaml.getString("messages.player-only", playerOnly);
        invalidLevel = yaml.getString("messages.invalid-level", invalidLevel);
        invalidTool = yaml.getString("messages.invalid-tool", invalidTool);
        applied = yaml.getString("messages.applied", applied);
        removed = yaml.getString("messages.removed", removed);
        resetName = yaml.getBoolean("remove.reset-name", false);
    }

    protected void maxLevel(int maxLevel) {
        this.maxLevel = maxLevel;
    }

    abstract boolean missingLevel(int level);

    protected abstract Collection<Integer> levelKeys();

    protected abstract String replaceSpecific(String text, int level);

    int level(ItemStack item) {
        ItemMeta meta = meta(item);
        if (meta == null) return 0;
        Integer level = meta.getPersistentDataContainer().get(levelKey, PersistentDataType.INTEGER);
        return level == null || missingLevel(level) ? 0 : level;
    }

    Result applyTo(ItemStack item, int level) {
        if (!pickaxe(item) || missingLevel(level)) return Result.FAILED;
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return Result.FAILED;
        List<String> lines = cleanedLore(meta);
        List<String> effectLore = effectLore(level);
        lines.addAll(effectLore);
        meta.getPersistentDataContainer().set(levelKey, PersistentDataType.INTEGER, level);
        meta.getPersistentDataContainer().set(loreKey, PersistentDataType.STRING, String.join(LORE_SEPARATOR, effectLore));
        meta.setLore(lines);
        item.setItemMeta(meta);
        return Result.SUCCESS;
    }

    Result removeFrom(ItemStack item) {
        ItemMeta meta = meta(item);
        if (meta == null || !meta.getPersistentDataContainer().has(levelKey, PersistentDataType.INTEGER)) return Result.FAILED;
        meta.setLore(cleanedLore(meta));
        meta.getPersistentDataContainer().remove(levelKey);
        meta.getPersistentDataContainer().remove(loreKey);
        if (resetName) meta.setDisplayName(null);
        item.setItemMeta(meta);
        return Result.SUCCESS;
    }

    String usage() {
        return ColorUtil.color(usage);
    }

    String playerOnly() {
        return ColorUtil.color(playerOnly);
    }

    String invalidLevel() {
        return ColorUtil.color(invalidLevel.replace("{levels}", levelsText()));
    }

    String invalidTool() {
        return ColorUtil.color(invalidTool);
    }

    String applied(int level) {
        return ColorUtil.color(placeholders(applied, level));
    }

    String removed() {
        return ColorUtil.color(removed);
    }

    List<String> tabLevels() {
        List<String> values = new ArrayList<>(levelKeys().stream().sorted().map(String::valueOf).toList());
        values.add("remove");
        return values;
    }

    protected double chance(double raw) {
        return Math.max(0, Math.min(100, raw));
    }

    protected String plain(double value) {
        return value == Math.rint(value) ? String.valueOf((int) value) : String.valueOf(value);
    }

    protected int number(String raw) {
        try {
            return Integer.parseInt(raw);
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

    private List<String> cleanedLore(ItemMeta meta) {
        List<String> lines = meta.hasLore() && meta.getLore() != null ? new ArrayList<>(meta.getLore()) : new ArrayList<>();
        String stored = meta.getPersistentDataContainer().get(loreKey, PersistentDataType.STRING);
        if (stored == null || stored.isEmpty()) {
            for (int level : levelKeys()) lines.removeAll(effectLore(level));
            return lines;
        }
        for (String line : stored.split(LORE_SEPARATOR, -1)) lines.remove(line);
        return lines;
    }

    private List<String> effectLore(int level) {
        List<String> lines = new ArrayList<>(lore.size());
        for (String line : lore) lines.add(ColorUtil.color(placeholders(line, level)));
        return lines;
    }

    private String placeholders(String text, int level) {
        return replaceSpecific(text, level)
                .replace("{level}", String.valueOf(level))
                .replace("{max-level}", String.valueOf(maxLevel));
    }

    private String levelsText() {
        return String.join(", ", tabLevels());
    }

    private ItemMeta meta(ItemStack item) {
        return item == null || item.getType().isAir() || !item.hasItemMeta() ? null : item.getItemMeta();
    }

    private boolean pickaxe(ItemStack item) {
        return item != null && !item.getType().isAir() && item.getType().name().endsWith("_PICKAXE");
    }
}
