package letrongphuoc.storage;

import org.bukkit.Material;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

final class Items {
    private static final ItemFlag[] FLAGS = ItemFlag.values();

    private Items() {
    }

    static ItemStack make(Material material, int amount, String name, List<String> lore, Map<String, String> placeholders) {
        ItemStack item = new ItemStack(material, Math.max(1, Math.min(amount, material.getMaxStackSize())));
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            String displayName = replace(name, placeholders);
            if (!displayName.isEmpty()) meta.setDisplayName(ColorUtil.color(displayName));
            meta.setLore(ColorUtil.color(replace(lore, placeholders)));
            meta.addItemFlags(FLAGS);
            item.setItemMeta(meta);
        }
        return item;
    }

    static ItemStack makeMineral(Mineral mineral, List<String> lore, Map<String, String> placeholders) {
        ItemStack item = new ItemStack(mineral.icon());
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            String displayName = replace(mineral.name(), placeholders);
            if (!displayName.isEmpty()) meta.setDisplayName(ColorUtil.color(displayName));
            meta.setLore(ColorUtil.color(replace(lore, placeholders)));
            meta.addItemFlags(FLAGS);
            item.setItemMeta(meta);
        }
        return item;
    }

    static String replace(String text, Map<String, String> placeholders) {
        String out = text == null ? "" : text;
        for (Map.Entry<String, String> entry : placeholders.entrySet()) out = out.replace(entry.getKey(), entry.getValue());
        return out;
    }

    private static List<String> replace(List<String> lines, Map<String, String> placeholders) {
        List<String> replaced = new ArrayList<>(lines.size());
        for (String line : lines) replaced.add(replace(line, placeholders));
        return replaced;
    }
}
