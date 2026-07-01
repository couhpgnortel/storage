package letrongphuoc.storage;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;

final class StorageHolder implements InventoryHolder {
    private Inventory inventory;
    private final int page;
    private final SortMode sort;

    StorageHolder(int page, SortMode sort) {
        this.page = page;
        this.sort = sort;
    }

    void inventory(Inventory inventory) {
        this.inventory = inventory;
    }

    int page() {
        return page;
    }

    SortMode sort() {
        return sort;
    }

    @Override
    @NotNull
    public Inventory getInventory() {
        if (inventory == null) throw new IllegalStateException("Inventory chua duoc khoi tao.");
        return inventory;
    }
}
