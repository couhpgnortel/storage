package letrongphuoc.storage;

import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.api.chat.TextComponent;
import net.md_5.bungee.api.chat.TranslatableComponent;
import org.bukkit.Material;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

final class ConfigManager {
    private final storage plugin;
    private final Map<Material, Mineral> minerals = new EnumMap<>(Material.class);
    private final List<Mineral> mineralList = new ArrayList<>();
    private final Set<Material> denied = EnumSet.noneOf(Material.class);
    private YamlConfiguration messages;
    private final Map<Material, Double> sellPrices = new EnumMap<>(Material.class);
    private List<Integer> mineralSlots = List.of();
    private List<String> mineralLore = List.of();
    private int leftWithdraw, rightWithdraw, shiftLeftWithdraw, shiftRightDeposit, saveDelayTicks;
    private int sellLeft, sellRight, sellShiftLeft, sellShiftRight;
    private boolean mining, pickup, sell, actionbar, title;
    private String actionbarText, titleText, subtitleText;
    private int fadeIn, stay, fadeOut;

    ConfigManager(storage plugin) {
        this.plugin = plugin;
    }

    void reload() {
        FileConfiguration c = plugin.getConfig();
        messages = YamlConfiguration.loadConfiguration(new File(plugin.getDataFolder(), "messages.yml"));
        minerals.clear();
        mineralList.clear();
        denied.clear();
        sellPrices.clear();

        saveDelayTicks = Math.max(1, c.getInt("settings.save-delay-ticks", 60));
        mining = c.getBoolean("settings.mining.enabled", true);
        pickup = c.getBoolean("settings.pickup.enabled", true);
        sell = c.getBoolean("sell.enabled", true);
        actionbar = c.getBoolean("settings.mining.actionbar.enabled", true);
        title = c.getBoolean("settings.mining.title.enabled", false);
        actionbarText = c.getString("settings.mining.actionbar.text", "&a+{amount} {mineral}");
        titleText = c.getString("settings.mining.title.title", "&a+{amount} {mineral}");
        subtitleText = c.getString("settings.mining.title.subtitle", "&7Da luu vao /kho");
        fadeIn = c.getInt("settings.mining.title.fade-in", 5);
        stay = c.getInt("settings.mining.title.stay", 20);
        fadeOut = c.getInt("settings.mining.title.fade-out", 5);

        leftWithdraw = c.getInt("actions.left-click.withdraw", 1);
        rightWithdraw = c.getInt("actions.right-click.withdraw", 64);
        shiftLeftWithdraw = c.getInt("actions.shift-left-click.withdraw", -1);
        shiftRightDeposit = c.getInt("actions.shift-right-click.deposit", -1);
        sellLeft = c.getInt("sell.actions.left-click", 1);
        sellRight = c.getInt("sell.actions.right-click", 64);
        sellShiftLeft = c.getInt("sell.actions.shift-left-click", -1);
        sellShiftRight = c.getInt("sell.actions.shift-right-click", -1);
        mineralLore = new ArrayList<>(c.getStringList("mineral-lore"));
        if (mineralLore.isEmpty()) mineralLore = defaultMineralLore();

        List<Integer> slots = new ArrayList<>(SlotUtil.parse(c.get("allow-minerals.mineral-slots"), 54));
        if (slots.isEmpty()) slots = new ArrayList<>(SlotUtil.parse("[20-25, 29-33]", 54));
        mineralSlots = List.copyOf(slots);
        loadDenied(c);
        loadMinerals(c);
        plugin.data().cleanFilters(Set.copyOf(minerals.keySet()), Set.copyOf(denied));
        loadSell(c);
    }

    private void loadDenied(FileConfiguration c) {
        for (String raw : c.getStringList("deny-minerals")) {
            Material material = material(raw);
            if (material != null && !material.isAir()) denied.add(material);
        }
    }

    private void loadMinerals(FileConfiguration c) {
        List<String> allowed = c.getStringList("allow-minerals.minerals");
        ConfigurationSection display = c.getConfigurationSection("display-minerals");
        for (String raw : allowed) {
            Material material = material(raw);
            if (material == null || material.isAir()) {
                plugin.getLogger().warning("Bo qua mineral '" + raw + "' vi material khong hop le.");
                continue;
            }
            if (denied.contains(material)) continue;
            String name = display == null ? "" : display.getString(material.name(), "");
            add(createMineral(material, name));
        }
    }

    private void add(Mineral mineral) {
        if (!minerals.containsKey(mineral.material())) {
            minerals.put(mineral.material(), mineral);
            mineralList.add(mineral);
        }
    }

    Mineral addPlayerMaterial(UUID uuid, Material material) {
        if (material == null || material.isAir() || denied.contains(material)) return null;
        Mineral mineral = minerals.get(material);
        if (mineral != null) return mineral;
        plugin.data().addFilterMaterial(uuid, material);
        return dynamic(material);
    }

    private Mineral createMineral(Material material, String name) {
        return new Mineral(material.name().toLowerCase(Locale.ROOT), material, material, name == null ? "" : name);
    }

    private void loadSell(FileConfiguration c) {
        ConfigurationSection section = c.getConfigurationSection("sell.prices");
        if (section == null) return;
        for (String raw : section.getKeys(false)) {
            Material material = material(raw);
            double price = section.getDouble(raw, 0);
            if (material != null && !material.isAir() && price > 0) sellPrices.put(material, price);
        }
    }

    ItemStack item(Mineral mineral, long balance) {
        return Items.makeMineral(mineral, mineralLore, placeholders(mineral, balance));
    }

    void send(CommandSender sender, String key, Map<String, String> placeholders) {
        String message = text(key, placeholders);
        if (!message.isBlank()) sender.sendMessage(message);
    }

    void send(Player player, String key, Mineral mineral, Map<String, String> placeholders) {
        String message = messages.getString(key, "");
        if (message.isBlank()) return;
        player.spigot().sendMessage(components(message, mineral, placeholders));
    }

    BaseComponent[] components(String message, Mineral mineral, Map<String, String> placeholders) {
        Map<String, String> map = new HashMap<>(placeholders);
        if (mineral.name().isEmpty()) {
            map.remove("{mineral}");
            return translatedMineralComponents(Items.replace(message, map), mineral.material());
        }
        map.put("{mineral}", mineral.name());
        return new BaseComponent[]{TextComponent.fromLegacy(ColorUtil.color(Items.replace(message, map)))};
    }

    String text(String key, Map<String, String> placeholders) {
        return ColorUtil.color(Items.replace(messages.getString(key, ""), placeholders));
    }

    Map<String, String> placeholders(Mineral mineral, long balance) {
        return Map.of(
                "{mineral}", mineralText(mineral),
                "{balance}", String.valueOf(balance),
                "{left}", amountText(leftWithdraw),
                "{right}", amountText(rightWithdraw)
        );
    }

    Map<String, String> placeholders(Mineral mineral, long amount, long balance) {
        Map<String, String> map = new HashMap<>(placeholders(mineral, balance));
        map.put("{amount}", String.valueOf(amount));
        return map;
    }

    Mineral mineral(Material material) {
        return denied.contains(material) ? null : minerals.get(material);
    }

    List<Material> storageMaterials() {
        List<Material> materials = new ArrayList<>(minerals.keySet());
        materials.sort(Comparator.comparing(Enum::name));
        return materials;
    }

    boolean storageMaterial(Material material) {
        return material != null && minerals.containsKey(material);
    }

    Material parseMaterial(String raw) {
        return material(raw);
    }

    Mineral mineral(UUID uuid, Material material) {
        if (plugin.data().filtered(uuid, material)) return null;
        Mineral mineral = mineral(material);
        if (mineral != null) return mineral;
        return plugin.data().filterMaterial(uuid, material) ? dynamic(material) : null;
    }

    Mineral storageMineral(Material material) {
        if (material == null || material.isAir() || denied.contains(material)) return null;
        Mineral mineral = minerals.get(material);
        return mineral == null ? dynamic(material) : mineral;
    }

    List<Integer> mineralSlots() {
        return mineralSlots;
    }

    int leftWithdraw() {
        return leftWithdraw;
    }

    int rightWithdraw() {
        return rightWithdraw;
    }

    int shiftLeftWithdraw() {
        return shiftLeftWithdraw;
    }

    int shiftRightDeposit() {
        return shiftRightDeposit;
    }

    int sellLeft() {
        return sellLeft;
    }

    int sellRight() {
        return sellRight;
    }

    int sellShiftLeft() {
        return sellShiftLeft;
    }

    int sellShiftRight() {
        return sellShiftRight;
    }

    int saveDelayTicks() {
        return saveDelayTicks;
    }

    boolean sellEnabled() {
        return sell;
    }

    double sellPrice(Material material) {
        return sellPrices.getOrDefault(material, 0D);
    }

    boolean miningDisabled() {
        return !mining;
    }

    boolean pickupDisabled() {
        return !pickup;
    }

    boolean actionbar() {
        return actionbar;
    }

    boolean title() {
        return title;
    }

    String actionbarText() {
        return actionbarText;
    }

    String titleText() {
        return titleText;
    }

    String subtitleText() {
        return subtitleText;
    }

    int fadeIn() {
        return fadeIn;
    }

    int stay() {
        return stay;
    }

    int fadeOut() {
        return fadeOut;
    }

    private String mineralText(Mineral mineral) {
        return mineral.name().isEmpty() ? pretty(mineral.material()) : mineral.name();
    }

    private BaseComponent[] translatedMineralComponents(String message, Material material) {
        if (!message.contains("{mineral}")) {
            return new BaseComponent[]{TextComponent.fromLegacy(ColorUtil.color(message))};
        }

        String[] parts = message.split(Pattern.quote("{mineral}"), -1);
        List<BaseComponent> components = new ArrayList<>();
        String activeColors = "";
        for (int i = 0; i < parts.length; i++) {
            String colored = ColorUtil.color(activeColors + parts[i]);
            components.add(TextComponent.fromLegacy(colored));
            activeColors = org.bukkit.ChatColor.getLastColors(colored);
            if (i < parts.length - 1) components.add(translatedMineral(material, colored));
        }
        return components.toArray(BaseComponent[]::new);
    }

    private TranslatableComponent translatedMineral(Material material, String before) {
        TranslatableComponent component = new TranslatableComponent(translationKey(material));
        style(component, org.bukkit.ChatColor.getLastColors(before));
        return component;
    }

    private String translationKey(Material material) {
        return (material.isBlock() ? "block" : "item") + ".minecraft." + material.getKey().getKey();
    }

    private void style(BaseComponent component, String colors) {
        for (int i = 0; i < colors.length() - 1; i++) {
            if (colors.charAt(i) != org.bukkit.ChatColor.COLOR_CHAR) continue;
            char code = Character.toLowerCase(colors.charAt(++i));
            if (code == 'x' && i + 12 < colors.length()) {
                StringBuilder hex = new StringBuilder("#");
                for (int j = 0; j < 6; j++) hex.append(colors.charAt(i + 2 + j * 2));
                component.setColor(net.md_5.bungee.api.ChatColor.of(hex.toString()));
                i += 12;
                continue;
            }
            if ((code >= '0' && code <= '9') || (code >= 'a' && code <= 'f')) {
                component.setColor(net.md_5.bungee.api.ChatColor.getByChar(code));
                continue;
            }
            if (code == 'l') component.setBold(true);
            else if (code == 'm') component.setStrikethrough(true);
            else if (code == 'n') component.setUnderlined(true);
            else if (code == 'o') component.setItalic(true);
        }
    }

    List<Mineral> visibleMinerals(UUID uuid) {
        List<Mineral> visible = new ArrayList<>(mineralList.size());
        for (Mineral mineral : mineralList) {
            if (!plugin.data().filtered(uuid, mineral.material())) visible.add(mineral);
        }
        List<Material> custom = new ArrayList<>();
        for (Material material : plugin.data().filterMaterials(uuid)) {
            if (!denied.contains(material) && !minerals.containsKey(material) && !plugin.data().filtered(uuid, material)) {
                custom.add(material);
            }
        }
        custom.sort(Comparator.comparing(Enum::name));
        for (Material material : custom) visible.add(dynamic(material));
        return visible;
    }

    private Mineral dynamic(Material material) {
        return new Mineral(material.name().toLowerCase(Locale.ROOT), material, material, "");
    }

    String amountText(int amount) {
        return amount < 0 ? "tat ca" : String.valueOf(amount);
    }

    private Material material(String raw) {
        if (raw == null || raw.isBlank()) return null;
        return Material.matchMaterial(raw.trim().toUpperCase(Locale.ROOT).replace('-', '_').replace(' ', '_'));
    }

    private String pretty(Material material) {
        String name = material.name().toLowerCase(Locale.ROOT).replace('_', ' ');
        return Character.toUpperCase(name.charAt(0)) + name.substring(1);
    }

    private List<String> defaultMineralLore() {
        return List.of(
                "&7Dang co: &f{balance}",
                "",
                "&eLeft: &fRut {left}",
                "&eRight: &fRut {right}",
                "&eShift Left: &fRut day tui",
                "&eShift Right: &fCat tat ca"
        );
    }
}
