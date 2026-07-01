package letrongphuoc.storage;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.io.File;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

final class GuiManager implements Listener {
    private final storage plugin;
    private String title = "&bKho Khoang San";
    private int size = 54;
    private List<Decoration> decorations = List.of();
    private Button previous = new Button(48, Material.ARROW, "&eTrang truoc", List.of("&7Trang {page}/{pages}"));
    private Button next = new Button(50, Material.ARROW, "&eTrang sau", List.of("&7Trang {page}/{pages}"));
    private Button sort = new Button(45, Material.HOPPER, "&eSap xep", List.of("&7Dang: &f{sort-mode}", "&7Bam de doi cach sap xep."));
    private Button sell = new Button(47, Material.EMERALD, "&aBan kho", List.of("&7Mo menu ban item trong kho."));
    private Button info = new Button(53, Material.BOOK, "&eThong tin kho", List.of("&7Chu kho: &f{owner}", "&7So luong: &f{total}"));
    private Button filter = new Button(51, Material.HOPPER, "&cFilter kho", List.of("&7Xoa vat lieu custom khong can luu."));
    private SellMenu sellMenu = new SellMenu(
            "&aBan kho",
            InventoryType.CHEST,
            54,
            List.of(20, 21, 22, 23, 24, 29, 30, 31, 32, 33),
            List.of("&7Dang co: &f{balance}", "&7Gia/item: &a{price}", "&7Tong: &a{total}"),
            List.of(),
            new Button(45, Material.BARRIER, "&cQuay lai", List.of("&7Tro ve /kho.")),
            new Button(49, Material.EMERALD, "&aBan tat ca", List.of("&7Ban toan bo item co gia.")),
            new Button(51, Material.HOPPER, "&eSap xep", List.of("&7Dang: &f{sort-mode}")),
            new Button(48, Material.ARROW, "&eTrang truoc", List.of("&7Trang {previous-page}/{pages}")),
            new Button(50, Material.ARROW, "&eTrang sau", List.of("&7Trang {next-page}/{pages}"))
    );
    private FilterMenu filterMenu = new FilterMenu(
            "&cFilter kho",
            InventoryType.CHEST,
            54,
            List.of(20, 21, 22, 23, 24, 29, 30, 31, 32, 33),
            List.of("&7Dang co: &f{balance}", "", "&eClick: &fXoa neu so luong = 0", "&cShift Click: &fXoa toan bo"),
            List.of(),
            new Button(45, Material.BARRIER, "&cQuay lai", List.of("&7Tro ve /kho.")),
            new Button(49, Material.CHEST, "&aThem item vao kho", List.of("&7Mo menu them item vao kho.")),
            new Button(51, Material.HOPPER, "&eSap xep", List.of("&7Dang: &f{sort-mode}")),
            new Button(48, Material.ARROW, "&eTrang truoc", List.of("&7Trang {previous-page}/{pages}")),
            new Button(50, Material.ARROW, "&eTrang sau", List.of("&7Trang {next-page}/{pages}"))
    );
    private AddMenu addMenu = new AddMenu(
            "&aThem item vao kho",
            InventoryType.CHEST,
            27,
            Set.of(13),
            List.of(),
            new Button(22, Material.BARRIER, "&cQuay lai", List.of("&7Tro ve /kho."))
    );

    GuiManager(storage plugin) {
        this.plugin = plugin;
    }

    void reload() {
        YamlConfiguration yaml = yaml("menus/gui.yml");
        title = yaml.getString("gui.title", "&bKho Khoang San");
        size = size(yaml.getInt("gui.size", 54));
        decorations = decorations(yaml, "gui.decorations", size);
        previous = button(yaml, "gui.pages.previous", previous);
        next = button(yaml, "gui.pages.next", next);
        sort = button(yaml, "gui.buttons.sort", sort);
        sell = button(yaml, "gui.buttons.sell", sell);
        filter = button(yaml, "gui.buttons.filter", filter);
        info = button(yaml, "gui.buttons.info", info);
        addMenu = addMenu();
        sellMenu = sellMenu();
        filterMenu = filterMenu();
    }

    void open(Player player) {
        open(player, 0, SortMode.HIGH_TO_LOW);
    }

    void openSell(Player player) {
        openSell(player, 0, SortMode.HIGH_TO_LOW);
    }

    void openFilter(Player player) {
        openFilter(player, 0, SortMode.HIGH_TO_LOW);
    }

    private void open(Player player, int requestedPage, SortMode sort) {
        List<Mineral> visible = visibleMinerals(player, sort);
        int pages = pages(visible.size(), plugin.cfg().mineralSlots().size());
        int page = Math.max(0, Math.min(requestedPage, pages - 1));
        Map<String, String> placeholders = storagePlaceholders(player, page, pages, sort);
        StorageHolder holder = new StorageHolder(page, sort);
        Inventory inventory = Bukkit.createInventory(holder, size, ColorUtil.color(Items.replace(title, placeholders)));
        holder.inventory(inventory);

        drawDecorations(inventory, decorations);
        drawMinerals(inventory, player, page, visible);
        drawPages(inventory, page, pages);
        inventory.setItem(this.sort.slot(), this.sort.item(placeholders));
        inventory.setItem(sell.slot(), sell.item(placeholders));
        inventory.setItem(filter.slot(), filter.item(placeholders));
        inventory.setItem(info.slot(), info.item(placeholders));
        player.openInventory(inventory);
    }

    private void openAdd(Player player, int returnPage, SortMode sort) {
        AddHolder holder = new AddHolder(returnPage, sort, addMenu.inputSlots());
        Inventory inventory = addMenu.create(holder);
        holder.inventory(inventory);
        drawDecorations(inventory, addMenu.decorations());
        inventory.setItem(addMenu.back().slot(), addMenu.back().item(Map.of()));
        player.openInventory(inventory);
    }

    private void openSell(Player player, int requestedPage, SortMode sort) {
        List<Mineral> sellable = sellMinerals(player, sort);
        int pages = pages(sellable.size(), sellMenu.itemSlots().size());
        int page = Math.max(0, Math.min(requestedPage, pages - 1));
        Map<String, String> placeholders = sortPlaceholders(page, pages, sort);
        SellHolder holder = new SellHolder(page, sort);
        Inventory inventory = sellMenu.create(holder, placeholders);
        holder.inventory(inventory);
        drawDecorations(inventory, sellMenu.decorations());
        drawSellItems(inventory, player, page, sellable);
        drawSellButtons(inventory, page, pages, sort);
        player.openInventory(inventory);
    }

    private void openFilter(Player player, int requestedPage, SortMode sort) {
        List<Mineral> filtered = filterMinerals(player, sort);
        int pages = pages(filtered.size(), filterMenu.itemSlots().size());
        int page = Math.max(0, Math.min(requestedPage, pages - 1));
        Map<String, String> placeholders = sortPlaceholders(page, pages, sort);
        FilterHolder holder = new FilterHolder(page, sort);
        Inventory inventory = filterMenu.create(holder, placeholders);
        holder.inventory(inventory);
        drawDecorations(inventory, filterMenu.decorations());
        drawFilterItems(inventory, player, page, filtered);
        drawFilterButtons(inventory, page, pages, sort);
        player.openInventory(inventory);
    }

    @EventHandler
    public void click(InventoryClickEvent event) {
        Inventory top = event.getView().getTopInventory();
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (top.getHolder() instanceof AddHolder holder) {
            addClick(event, player, top, holder);
            return;
        }
        if (top.getHolder() instanceof SellHolder holder) {
            sellClick(event, player, holder);
            return;
        }
        if (top.getHolder() instanceof FilterHolder holder) {
            filterClick(event, player, holder);
            return;
        }
        if (!(top.getHolder() instanceof StorageHolder holder)) return;

        event.setCancelled(true);
        if (event.getRawSlot() < 0 || event.getRawSlot() >= top.getSize()) return;

        List<Mineral> visible = visibleMinerals(player, holder.sort());
        int pages = pages(visible.size(), plugin.cfg().mineralSlots().size());
        if (event.getRawSlot() == sort.slot()) {
            open(player, 0, holder.sort().next());
            return;
        }
        if (event.getRawSlot() == sell.slot()) {
            openSell(player);
            return;
        }
        if (event.getRawSlot() == filter.slot()) {
            if (!player.hasPermission("storage.filter")) {
                plugin.cfg().send(player, "no-permission", Map.of());
                return;
            }
            openFilter(player);
            return;
        }
        if (event.getRawSlot() == info.slot()) return;
        if (event.getRawSlot() == previous.slot() && holder.page() > 0) {
            open(player, holder.page() - 1, holder.sort());
            return;
        }
        if (event.getRawSlot() == next.slot() && holder.page() < pages - 1) {
            open(player, holder.page() + 1, holder.sort());
            return;
        }

        Mineral mineral = mineralAt(visible, plugin.cfg().mineralSlots(), holder.page(), event.getRawSlot());
        if (mineral == null) return;

        ClickType click = event.getClick();
        if (click == ClickType.LEFT) withdraw(player, top, holder.page(), holder.sort(), mineral, plugin.cfg().leftWithdraw());
        else if (click == ClickType.RIGHT) withdraw(player, top, holder.page(), holder.sort(), mineral, plugin.cfg().rightWithdraw());
        else if (click == ClickType.SHIFT_LEFT) withdraw(player, top, holder.page(), holder.sort(), mineral, plugin.cfg().shiftLeftWithdraw());
        else if (click == ClickType.SHIFT_RIGHT) deposit(player, top, holder.page(), holder.sort(), mineral, plugin.cfg().shiftRightDeposit());
    }

    @EventHandler
    public void drag(InventoryDragEvent event) {
        Inventory top = event.getView().getTopInventory();
        if (top.getHolder() instanceof StorageHolder) {
            event.setCancelled(true);
            return;
        }
        if (top.getHolder() instanceof SellHolder) {
            event.setCancelled(true);
            return;
        }
        if (top.getHolder() instanceof FilterHolder) {
            event.setCancelled(true);
            return;
        }
        if (!(top.getHolder() instanceof AddHolder holder)) return;
        boolean invalid = false;
        for (int slot : event.getRawSlots()) {
            if (slot < top.getSize() && !holder.inputSlots().contains(slot)) {
                invalid = true;
                break;
            }
        }
        if (invalid) event.setCancelled(true);
    }

    @EventHandler
    public void close(InventoryCloseEvent event) {
        Inventory inventory = event.getInventory();
        if (!(inventory.getHolder() instanceof AddHolder holder) || !(event.getPlayer() instanceof Player player)) return;
        if (holder.processed()) return;
        storeAddItems(player, inventory, holder);
    }

    private void addClick(InventoryClickEvent event, Player player, Inventory top, AddHolder holder) {
        int raw = event.getRawSlot();
        if (raw >= 0 && raw < top.getSize()) {
            if (raw == addMenu.back().slot()) {
                event.setCancelled(true);
                holder.markProcessed();
                storeAddItems(player, top, holder);
                Bukkit.getScheduler().runTask(plugin, () -> openFilter(player, holder.returnPage(), holder.sort()));
                return;
            }
            event.setCancelled(!holder.inputSlots().contains(raw));
            return;
        }
        if (event.isShiftClick()) event.setCancelled(true);
    }

    private void sellClick(InventoryClickEvent event, Player player, SellHolder holder) {
        event.setCancelled(true);
        int raw = event.getRawSlot();
        if (raw < 0 || raw >= event.getView().getTopInventory().getSize()) return;

        List<Mineral> sellable = sellMinerals(player, holder.sort());
        int pages = pages(sellable.size(), sellMenu.itemSlots().size());
        if (raw == sellMenu.back().slot()) {
            open(player);
            return;
        }
        if (raw == sellMenu.sellAll().slot()) {
            plugin.sell().sellAll(player);
            openSell(player, holder.page(), holder.sort());
            return;
        }
        if (raw == sellMenu.sort().slot()) {
            openSell(player, 0, holder.sort().next());
            return;
        }
        if (raw == sellMenu.previous().slot() && holder.page() > 0) {
            openSell(player, holder.page() - 1, holder.sort());
            return;
        }
        if (raw == sellMenu.next().slot() && holder.page() < pages - 1) {
            openSell(player, holder.page() + 1, holder.sort());
            return;
        }

        Mineral mineral = mineralAt(sellable, sellMenu.itemSlots(), holder.page(), raw);
        if (mineral == null) return;
        int amount = sellAmount(event.getClick());
        if (amount == 0) return;
        plugin.sell().sell(player, mineral.material(), amount);
        openSell(player, holder.page(), holder.sort());
    }

    private void filterClick(InventoryClickEvent event, Player player, FilterHolder holder) {
        event.setCancelled(true);
        int raw = event.getRawSlot();
        if (raw < 0 || raw >= event.getView().getTopInventory().getSize()) return;

        List<Mineral> filtered = filterMinerals(player, holder.sort());
        int pages = pages(filtered.size(), filterMenu.itemSlots().size());
        if (raw == filterMenu.back().slot()) {
            open(player);
            return;
        }
        if (raw == filterMenu.add().slot()) {
            openAdd(player, holder.page(), holder.sort());
            return;
        }
        if (raw == filterMenu.sort().slot()) {
            openFilter(player, 0, holder.sort().next());
            return;
        }
        if (raw == filterMenu.previous().slot() && holder.page() > 0) {
            openFilter(player, holder.page() - 1, holder.sort());
            return;
        }
        if (raw == filterMenu.next().slot() && holder.page() < pages - 1) {
            openFilter(player, holder.page() + 1, holder.sort());
            return;
        }

        Mineral mineral = mineralAt(filtered, filterMenu.itemSlots(), holder.page(), raw);
        if (mineral == null) return;

        long balance = plugin.data().get(player.getUniqueId(), mineral.material());
        if (balance > 0 && !event.isShiftClick()) {
            plugin.cfg().send(player, "filter-has-balance", mineral, plugin.cfg().placeholders(mineral, 0, balance));
            return;
        }

        boolean configured = plugin.cfg().mineral(mineral.material()) != null;
        long removed = plugin.data().forget(player.getUniqueId(), mineral.material(), balance > 0, configured);
        if (removed > 0) {
            plugin.cfg().send(player, "filter-deleted", mineral, plugin.cfg().placeholders(mineral, removed, 0));
        } else {
            plugin.cfg().send(player, "filter-removed", mineral, plugin.cfg().placeholders(mineral, 0, 0));
        }
        openFilter(player, holder.page(), holder.sort());
    }

    private void storeAddItems(Player player, Inventory inventory, AddHolder holder) {
        Map<Mineral, Integer> stored = new LinkedHashMap<>();
        for (int slot : holder.inputSlots()) {
            ItemStack item = inventory.getItem(slot);
            if (item == null || item.getType().isAir()) continue;
            inventory.setItem(slot, null);

            Mineral mineral = plugin.cfg().addPlayerMaterial(player.getUniqueId(), item.getType());
            if (mineral == null) {
                giveOrDrop(player, item);
                plugin.cfg().send(player, "denied-item", Map.of("{item}", item.getType().name()));
                continue;
            }
            stored.merge(mineral, item.getAmount(), Integer::sum);
        }
        stored.forEach((mineral, amount) -> {
            plugin.data().add(player.getUniqueId(), mineral.material(), amount);
            long balance = plugin.data().get(player.getUniqueId(), mineral.material());
            plugin.cfg().send(player, "deposited", mineral, plugin.cfg().placeholders(mineral, amount, balance));
        });
    }

    private void withdraw(Player player, Inventory top, int page, SortMode sort, Mineral mineral, int requested) {
        long balance = plugin.data().get(player.getUniqueId(), mineral.material());
        int space = space(player.getInventory(), mineral.material());
        long amount = requested < 0 ? Math.min(balance, space) : Math.min(balance, requested);
        amount = Math.min(amount, space);

        if (balance <= 0) {
            plugin.cfg().send(player, "no-balance", mineral, plugin.cfg().placeholders(mineral, 0, balance));
            return;
        }
        if (space <= 0 || amount <= 0) {
            plugin.cfg().send(player, "no-space", mineral, plugin.cfg().placeholders(mineral, 0, balance));
            return;
        }

        give(player, mineral.material(), (int) amount);
        long removed = plugin.data().remove(player.getUniqueId(), mineral.material(), amount);
        long left = plugin.data().get(player.getUniqueId(), mineral.material());
        plugin.cfg().send(player, "withdrawn", mineral, plugin.cfg().placeholders(mineral, removed, left));
        drawMinerals(top, player, page, visibleMinerals(player, sort));
    }

    private void deposit(Player player, Inventory top, int page, SortMode sort, Mineral mineral, int requested) {
        int amount = take(player.getInventory(), mineral.material(), requested < 0 ? Integer.MAX_VALUE : requested);
        long balance = plugin.data().get(player.getUniqueId(), mineral.material());
        if (amount <= 0) {
            plugin.cfg().send(player, "no-item", mineral, plugin.cfg().placeholders(mineral, 0, balance));
            return;
        }

        plugin.data().add(player.getUniqueId(), mineral.material(), amount);
        long now = plugin.data().get(player.getUniqueId(), mineral.material());
        plugin.cfg().send(player, "deposited", mineral, plugin.cfg().placeholders(mineral, amount, now));
        drawMinerals(top, player, page, visibleMinerals(player, sort));
    }

    private void drawMinerals(Inventory inventory, Player player, int page, List<Mineral> visible) {
        List<Integer> slots = plugin.cfg().mineralSlots();
        for (int slot : slots) inventory.setItem(slot, null);
        int offset = page * slots.size();
        for (int i = 0; i < slots.size(); i++) {
            int index = offset + i;
            if (index >= visible.size()) break;
            Mineral mineral = visible.get(index);
            long balance = plugin.data().get(player.getUniqueId(), mineral.material());
            inventory.setItem(slots.get(i), plugin.cfg().item(mineral, balance));
        }
    }

    private void drawPages(Inventory inventory, int page, int pages) {
        drawPageButtons(inventory, page, pages, previous, next, pagePlaceholders(page, pages));
    }

    private void drawSellItems(Inventory inventory, Player player, int page, List<Mineral> sellable) {
        for (int slot : sellMenu.itemSlots()) inventory.setItem(slot, null);
        List<Integer> slots = sellMenu.itemSlots();
        int offset = page * slots.size();
        for (int i = 0; i < slots.size(); i++) {
            int index = offset + i;
            if (index >= sellable.size()) break;
            Mineral mineral = sellable.get(index);

            long balance = plugin.data().get(player.getUniqueId(), mineral.material());
            double price = plugin.cfg().sellPrice(mineral.material());
            inventory.setItem(slots.get(i), Items.makeMineral(mineral, sellMenu.itemLore(), Map.of(
                    "{mineral}", mineral.name().isEmpty() ? mineral.material().name() : mineral.name(),
                    "{balance}", String.valueOf(balance),
                    "{price}", plugin.economy().plain(price),
                    "{total}", plugin.economy().plain(price * balance),
                    "{sell-left}", plugin.cfg().amountText(plugin.cfg().sellLeft()),
                    "{sell-right}", plugin.cfg().amountText(plugin.cfg().sellRight()),
                    "{sell-shift-left}", plugin.cfg().amountText(plugin.cfg().sellShiftLeft()),
                    "{sell-shift-right}", plugin.cfg().amountText(plugin.cfg().sellShiftRight())
            )));
        }
    }

    private void drawFilterItems(Inventory inventory, Player player, int page, List<Mineral> filtered) {
        for (int slot : filterMenu.itemSlots()) inventory.setItem(slot, null);
        List<Integer> slots = filterMenu.itemSlots();
        int offset = page * slots.size();
        for (int i = 0; i < slots.size(); i++) {
            int index = offset + i;
            if (index >= filtered.size()) break;
            Mineral mineral = filtered.get(index);
            long balance = plugin.data().get(player.getUniqueId(), mineral.material());
            inventory.setItem(slots.get(i), Items.makeMineral(mineral, filterMenu.itemLore(), Map.of(
                    "{mineral}", mineral.name().isEmpty() ? mineral.material().name() : mineral.name(),
                    "{balance}", String.valueOf(balance)
            )));
        }
    }

    private void drawSellButtons(Inventory inventory, int page, int pages, SortMode sort) {
        Map<String, String> placeholders = sortPlaceholders(page, pages, sort);
        inventory.setItem(sellMenu.back().slot(), sellMenu.back().item(placeholders));
        inventory.setItem(sellMenu.sellAll().slot(), sellMenu.sellAll().item(placeholders));
        inventory.setItem(sellMenu.sort().slot(), sellMenu.sort().item(placeholders));
        drawPageButtons(inventory, page, pages, sellMenu.previous(), sellMenu.next(), placeholders);
    }

    private void drawFilterButtons(Inventory inventory, int page, int pages, SortMode sort) {
        Map<String, String> placeholders = sortPlaceholders(page, pages, sort);
        inventory.setItem(filterMenu.back().slot(), filterMenu.back().item(placeholders));
        inventory.setItem(filterMenu.add().slot(), filterMenu.add().item(placeholders));
        inventory.setItem(filterMenu.sort().slot(), filterMenu.sort().item(placeholders));
        drawPageButtons(inventory, page, pages, filterMenu.previous(), filterMenu.next(), placeholders);
    }

    private void drawPageButtons(Inventory inventory, int page, int pages, Button previous, Button next,
                                 Map<String, String> placeholders) {
        if (page > 0) inventory.setItem(previous.slot(), previous.item(placeholders));
        if (page < pages - 1) inventory.setItem(next.slot(), next.item(placeholders));
    }

    private Mineral mineralAt(List<Mineral> minerals, List<Integer> slots, int page, int slot) {
        int slotIndex = slots.indexOf(slot);
        if (slotIndex < 0 || slots.isEmpty()) return null;
        int index = page * slots.size() + slotIndex;
        return index >= 0 && index < minerals.size() ? minerals.get(index) : null;
    }

    private int sellAmount(ClickType click) {
        return switch (click) {
            case LEFT -> plugin.cfg().sellLeft();
            case RIGHT -> plugin.cfg().sellRight();
            case SHIFT_LEFT -> plugin.cfg().sellShiftLeft();
            case SHIFT_RIGHT -> plugin.cfg().sellShiftRight();
            default -> 0;
        };
    }

    private List<Mineral> sellMinerals(Player player, SortMode sort) {
        List<Mineral> minerals = new ArrayList<>();
        List<Material> materials = new ArrayList<>();
        for (Map.Entry<Material, Long> entry : plugin.data().values(player.getUniqueId()).entrySet()) {
            if (entry.getValue() > 0 && plugin.cfg().sellPrice(entry.getKey()) > 0) materials.add(entry.getKey());
        }
        materials.sort(null);
        for (Material material : materials) {
            Mineral mineral = plugin.cfg().storageMineral(material);
            if (mineral != null) minerals.add(mineral);
        }
        sortMinerals(player, minerals, sort);
        return minerals;
    }

    private List<Mineral> filterMinerals(Player player, SortMode sort) {
        List<Mineral> minerals = plugin.cfg().visibleMinerals(player.getUniqueId());
        sortMinerals(player, minerals, sort);
        return minerals;
    }

    private List<Mineral> visibleMinerals(Player player, SortMode sort) {
        List<Mineral> visible = plugin.cfg().visibleMinerals(player.getUniqueId());
        sortMinerals(player, visible, sort);
        return visible;
    }

    private void sortMinerals(Player player, List<Mineral> minerals, SortMode sort) {
        Map<Material, Long> balances = plugin.data().values(player.getUniqueId());
        Comparator<Mineral> comparator = Comparator.comparingLong(mineral -> balances.getOrDefault(mineral.material(), 0L));
        if (sort == SortMode.HIGH_TO_LOW) comparator = comparator.reversed();
        minerals.sort(comparator.thenComparing(mineral -> mineral.material().name()));
    }

    private void drawDecorations(Inventory inventory, List<Decoration> items) {
        for (Decoration decoration : items) {
            for (int slot : decoration.slots()) inventory.setItem(slot, decoration.item());
        }
    }

    private AddMenu addMenu() {
        YamlConfiguration yaml = yaml("menus/addgui.yml");
        InventoryType type = type(yaml.getString("add-gui.type", "CHEST"));
        int menuSize = type == InventoryType.CHEST ? size(yaml.getInt("add-gui.size", 27)) : type.getDefaultSize();
        Set<Integer> inputSlots = SlotUtil.parse(yaml.get("add-gui.input-slots"), menuSize);
        if (inputSlots.isEmpty() && menuSize > 0) inputSlots = Set.of(Math.min(13, menuSize - 1));
        return new AddMenu(
                yaml.getString("add-gui.title", "&aThem item vao kho"),
                type,
                menuSize,
                inputSlots,
                decorations(yaml, "add-gui.decorations", menuSize),
                button(yaml, "add-gui.buttons.back", addMenu.back())
        );
    }

    private SellMenu sellMenu() {
        YamlConfiguration yaml = yaml("menus/sellgui.yml");
        InventoryType type = type(yaml.getString("sell-gui.type", "CHEST"));
        int menuSize = type == InventoryType.CHEST ? size(yaml.getInt("sell-gui.size", 54)) : type.getDefaultSize();
        List<Integer> itemSlots = new ArrayList<>(SlotUtil.parse(yaml.get("sell-gui.item-slots"), menuSize));
        if (itemSlots.isEmpty()) itemSlots = List.of(Math.min(13, menuSize - 1));
        List<String> itemLore = yaml.getStringList("sell-gui.item-lore");
        if (itemLore.isEmpty()) itemLore = sellMenu.itemLore();
        return new SellMenu(
                yaml.getString("sell-gui.title", "&aBan kho"),
                type,
                menuSize,
                itemSlots,
                itemLore,
                decorations(yaml, "sell-gui.decorations", menuSize),
                button(yaml, "sell-gui.buttons.back", sellMenu.back()),
                button(yaml, "sell-gui.buttons.sell-all", sellMenu.sellAll()),
                button(yaml, "sell-gui.buttons.sort", sellMenu.sort()),
                button(yaml, "sell-gui.buttons.previous", sellMenu.previous()),
                button(yaml, "sell-gui.buttons.next", sellMenu.next())
        );
    }

    private FilterMenu filterMenu() {
        YamlConfiguration yaml = yaml("menus/filtergui.yml");
        InventoryType type = type(yaml.getString("filter-gui.type", "CHEST"));
        int menuSize = type == InventoryType.CHEST ? size(yaml.getInt("filter-gui.size", 54)) : type.getDefaultSize();
        List<Integer> itemSlots = new ArrayList<>(SlotUtil.parse(yaml.get("filter-gui.item-slots"), menuSize));
        if (itemSlots.isEmpty()) itemSlots = List.of(Math.min(13, menuSize - 1));
        List<String> itemLore = yaml.getStringList("filter-gui.item-lore");
        if (itemLore.isEmpty()) itemLore = filterMenu.itemLore();
        return new FilterMenu(
                yaml.getString("filter-gui.title", "&cFilter kho"),
                type,
                menuSize,
                itemSlots,
                itemLore,
                decorations(yaml, "filter-gui.decorations", menuSize),
                button(yaml, "filter-gui.buttons.back", filterMenu.back()),
                button(yaml, "filter-gui.buttons.add", filterMenu.add()),
                button(yaml, "filter-gui.buttons.sort", filterMenu.sort()),
                button(yaml, "filter-gui.buttons.previous", filterMenu.previous()),
                button(yaml, "filter-gui.buttons.next", filterMenu.next())
        );
    }

    private List<Decoration> decorations(YamlConfiguration yaml, String root, int inventorySize) {
        List<Decoration> loaded = new ArrayList<>();
        ConfigurationSection section = yaml.getConfigurationSection(root);
        if (section == null) return loaded;
        for (String id : section.getKeys(false)) {
            String path = root + "." + id + ".";
            Material material = material(yaml.getString(path + "material"), Material.GRAY_STAINED_GLASS_PANE);
            ItemStack item = Items.make(material, yaml.getInt(path + "amount", 1),
                    yaml.getString(path + "name", " "), yaml.getStringList(path + "lore"), Map.of());
            loaded.add(new Decoration(item, SlotUtil.parse(yaml.get(path + "slots"), inventorySize)));
        }
        return loaded;
    }

    private Button button(YamlConfiguration yaml, String path, Button fallback) {
        Material material = material(yaml.getString(path + ".material"), fallback.material());
        List<String> lore = yaml.getStringList(path + ".lore");
        return new Button(
                yaml.getInt(path + ".slot", fallback.slot()),
                material,
                yaml.getString(path + ".name", fallback.name()),
                lore.isEmpty() ? fallback.lore() : lore
        );
    }

    private YamlConfiguration yaml(String path) {
        return YamlConfiguration.loadConfiguration(new File(plugin.getDataFolder(), path));
    }

    private InventoryType type(String raw) {
        try {
            return InventoryType.valueOf(raw.toUpperCase(Locale.ROOT).replace('-', '_').replace(' ', '_'));
        } catch (IllegalArgumentException ex) {
            return InventoryType.CHEST;
        }
    }

    private Map<String, String> pagePlaceholders(int page, int pages) {
        return Map.of(
                "{page}", String.valueOf(page + 1),
                "{current-page}", String.valueOf(page + 1),
                "{previous-page}", String.valueOf(Math.max(1, page)),
                "{next-page}", String.valueOf(Math.min(pages, page + 2)),
                "{pages}", String.valueOf(pages)
        );
    }

    private Map<String, String> sortPlaceholders(int page, int pages, SortMode sort) {
        Map<String, String> placeholders = new LinkedHashMap<>(pagePlaceholders(page, pages));
        placeholders.put("{sort-mode}", sort.text());
        return placeholders;
    }

    private Map<String, String> storagePlaceholders(Player player, int page, int pages, SortMode sort) {
        Map<String, String> placeholders = new LinkedHashMap<>(pagePlaceholders(page, pages));
        long total = 0, sellable = 0;
        int types = 0, sellableTypes = 0;
        for (Map.Entry<Material, Long> entry : plugin.data().values(player.getUniqueId()).entrySet()) {
            Material material = entry.getKey();
            long amount = entry.getValue();
            if (amount <= 0) continue;
            total += amount;
            types++;
            if (plugin.cfg().sellPrice(material) > 0) {
                sellable += amount;
                sellableTypes++;
            }
        }
        int filterCount = plugin.cfg().visibleMinerals(player.getUniqueId()).size();
        placeholders.put("{owner}", player.getName());
        placeholders.put("{player}", player.getName());
        placeholders.put("{uuid}", player.getUniqueId().toString());
        placeholders.put("{total}", String.valueOf(total));
        placeholders.put("{types}", String.valueOf(types));
        placeholders.put("{sellable}", String.valueOf(sellable));
        placeholders.put("{sellable-types}", String.valueOf(sellableTypes));
        placeholders.put("{filter}", String.valueOf(filterCount));
        placeholders.put("{filter-count}", String.valueOf(filterCount));
        placeholders.put("{sort-mode}", sort.text());
        return placeholders;
    }

    private int pages(int items, int slots) {
        return slots <= 0 ? 1 : Math.max(1, (items + slots - 1) / slots);
    }

    private int space(PlayerInventory inventory, Material material) {
        ItemStack sample = new ItemStack(material);
        int max = material.getMaxStackSize(), space = 0;
        for (ItemStack item : inventory.getStorageContents()) {
            if (item == null || item.getType().isAir()) space += max;
            else if (item.isSimilar(sample)) space += Math.max(0, max - item.getAmount());
        }
        return space;
    }

    private void give(Player player, Material material, int amount) {
        int max = material.getMaxStackSize();
        while (amount > 0) {
            int give = Math.min(max, amount);
            player.getInventory().addItem(new ItemStack(material, give));
            amount -= give;
        }
    }

    private void giveOrDrop(Player player, ItemStack item) {
        player.getInventory().addItem(item).values()
                .forEach(left -> player.getWorld().dropItemNaturally(player.getLocation(), left));
    }

    private int take(PlayerInventory inventory, Material material, int limit) {
        ItemStack[] contents = inventory.getStorageContents();
        int taken = 0;
        for (int i = 0; i < contents.length && taken < limit; i++) {
            ItemStack item = contents[i];
            if (item == null || item.getType() != material) continue;
            int take = Math.min(item.getAmount(), limit - taken);
            item.setAmount(item.getAmount() - take);
            if (item.getAmount() <= 0) contents[i] = null;
            taken += take;
        }
        inventory.setStorageContents(contents);
        return taken;
    }

    private int size(int raw) {
        return Math.max(9, Math.min(54, ((raw + 8) / 9) * 9));
    }

    private Material material(String raw, Material fallback) {
        if (raw == null || raw.isBlank()) return fallback;
        Material material = Material.matchMaterial(raw.trim().toUpperCase(Locale.ROOT).replace('-', '_').replace(' ', '_'));
        return material == null ? fallback : material;
    }

    private record Button(int slot, Material material, String name, List<String> lore) {
        private ItemStack item(Map<String, String> placeholders) {
            return Items.make(material, 1, name, lore, placeholders);
        }
    }

    private record AddMenu(String title, InventoryType type, int size, Set<Integer> inputSlots,
                           List<Decoration> decorations, Button back) {
        private Inventory create(AddHolder holder) {
            String coloredTitle = ColorUtil.color(title);
            return type == InventoryType.CHEST
                    ? Bukkit.createInventory(holder, size, coloredTitle)
                    : Bukkit.createInventory(holder, type, coloredTitle);
        }
    }

    private record SellMenu(String title, InventoryType type, int size, List<Integer> itemSlots, List<String> itemLore,
                            List<Decoration> decorations, Button back, Button sellAll, Button sort,
                            Button previous, Button next) {
        private Inventory create(SellHolder holder, Map<String, String> placeholders) {
            String coloredTitle = ColorUtil.color(Items.replace(title, placeholders));
            return type == InventoryType.CHEST
                    ? Bukkit.createInventory(holder, size, coloredTitle)
                    : Bukkit.createInventory(holder, type, coloredTitle);
        }
    }

    private record FilterMenu(String title, InventoryType type, int size, List<Integer> itemSlots,
                              List<String> itemLore, List<Decoration> decorations, Button back,
                              Button add, Button sort, Button previous, Button next) {
        private Inventory create(FilterHolder holder, Map<String, String> placeholders) {
            String coloredTitle = ColorUtil.color(Items.replace(title, placeholders));
            return type == InventoryType.CHEST
                    ? Bukkit.createInventory(holder, size, coloredTitle)
                    : Bukkit.createInventory(holder, type, coloredTitle);
        }
    }
}
