package letrongphuoc.storage;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;

import java.util.Set;

final class AddHolder implements InventoryHolder {
    private Inventory inventory;
    private final int returnPage;
    private final SortMode sort;
    private final Set<Integer> inputSlots;
    private boolean processed;

    AddHolder(int returnPage, SortMode sort, Set<Integer> inputSlots) {
        this.returnPage = returnPage;
        this.sort = sort;
        this.inputSlots = inputSlots;
    }

    void inventory(Inventory inventory) {
        this.inventory = inventory;
    }

    int returnPage() {
        return returnPage;
    }

    SortMode sort() {
        return sort;
    }

    Set<Integer> inputSlots() {
        return inputSlots;
    }

    boolean processed() {
        return processed;
    }

    void markProcessed() {
        processed = true;
    }

    @Override
    @NotNull
    public Inventory getInventory() {
        if (inventory == null) throw new IllegalStateException("Inventory chua duoc khoi tao.");
        return inventory;
    }
}
