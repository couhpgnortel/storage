package letrongphuoc.storage;

import org.bukkit.inventory.ItemStack;

import java.util.Set;

record Decoration(ItemStack item, Set<Integer> slots) {
}
