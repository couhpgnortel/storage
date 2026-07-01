package letrongphuoc.storage;

import net.md_5.bungee.api.ChatMessageType;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

final class MineListener implements Listener {
    private static final long CONTEXT_TTL_NANOS = 500_000_000L;
    private final storage plugin;
    private final Map<BlockKey, MineContext> recent = new HashMap<>();
    private final Set<BlockKey> extraBreaks = new HashSet<>();

    MineListener(storage plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void trackBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        if (event.isCancelled()) return;
        if (extraBreaks.contains(BlockKey.of(event.getBlock().getLocation()))) return;
        if (plugin.cfg().miningDisabled() || player.getGameMode() == GameMode.CREATIVE) return;
        if (plugin.data().disabled(player.getUniqueId())) return;

        long now = System.nanoTime();
        cleanupExpired(now);
        BlockKey key = BlockKey.of(event.getBlock().getLocation());
        long expireAt = now + CONTEXT_TTL_NANOS;
        recent.put(key, new MineContext(player, expireAt));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void cleanupCancelledBreak(BlockBreakEvent event) {
        if (event.isCancelled()) recent.remove(BlockKey.of(event.getBlock().getLocation()));
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void explosion(BlockBreakEvent event) {
        if (extraBreaks.contains(BlockKey.of(event.getBlock().getLocation()))) return;
        Player player = event.getPlayer();
        if (plugin.cfg().miningDisabled() || player.getGameMode() == GameMode.CREATIVE) return;
        if (plugin.data().disabled(player.getUniqueId())) return;

        ItemStack tool = player.getInventory().getItemInMainHand();
        int level = plugin.explosions().level(tool);
        if (level <= 0) return;
        if (!plugin.explosions().activate(level)) return;

        Block origin = event.getBlock();
        int radius = plugin.explosions().radius(level);
        BlockFace facing = player.getFacing();
        boolean floor = Math.abs(player.getLocation().getPitch()) > 45;
        for (int first = -radius; first <= radius; first++) {
            for (int second = -radius; second <= radius; second++) {
                if (first == 0 && second == 0) continue;
                Block block = relative(origin, facing, floor, first, second);
                mineExtraBlock(player, block, tool);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void drop(BlockDropItemEvent event) {
        if (plugin.cfg().miningDisabled() || event.getPlayer().getGameMode() == GameMode.CREATIVE) return;
        if (plugin.data().disabled(event.getPlayer().getUniqueId())) return;
        store(event.getPlayer(), event.getItems().iterator());
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void spawn(ItemSpawnEvent event) {
        if (plugin.cfg().miningDisabled()) return;
        MineContext context = context(event.getEntity().getLocation());
        if (context == null || context.player().getGameMode() == GameMode.CREATIVE) return;
        if (plugin.data().disabled(context.player().getUniqueId())) return;

        ItemStack item = event.getEntity().getItemStack();
        Mineral mineral = plugin.cfg().mineral(context.player().getUniqueId(), item.getType());
        if (mineral == null) return;

        event.setCancelled(true);
        store(context.player(), mineral, item.getAmount(), true);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void pickup(EntityPickupItemEvent event) {
        if (plugin.cfg().pickupDisabled() || !(event.getEntity() instanceof Player player)) return;
        if (plugin.data().disabled(player.getUniqueId())) return;

        Item item = event.getItem();
        ItemStack stack = item.getItemStack();
        Mineral mineral = plugin.cfg().mineral(player.getUniqueId(), stack.getType());
        if (mineral == null) return;

        event.setCancelled(true);
        item.remove();
        store(player, mineral, stack.getAmount(), false);
    }

    private void store(Player player, Iterator<Item> drops) {
        Map<Mineral, Integer> stored = new LinkedHashMap<>();
        while (drops.hasNext()) {
            Item entity = drops.next();
            ItemStack drop = entity.getItemStack();
            if (!store(stored, player, drop)) continue;
            drops.remove();
            entity.remove();
        }
        stored.forEach((mineral, amount) -> store(player, mineral, amount, true));
    }

    private void mineExtraBlock(Player player, Block block, ItemStack tool) {
        Material material = block.getType();
        if (material.isAir() || block.isLiquid() || material.getHardness() < 0) return;
        Collection<ItemStack> drops = block.getDrops(tool);
        if (drops.isEmpty()) return;

        BlockKey key = BlockKey.of(block.getLocation());
        if (!extraBreaks.add(key)) return;
        recent.put(key, new MineContext(player, System.nanoTime() + CONTEXT_TTL_NANOS));
        try {
            BlockBreakEvent event = new BlockBreakEvent(block, player);
            Bukkit.getPluginManager().callEvent(event);
            if (event.isCancelled()) return;
        } finally {
            extraBreaks.remove(key);
        }

        boolean changedByPlugin = block.getType() != material;

        Map<Mineral, Integer> stored = new LinkedHashMap<>();
        List<ItemStack> loose = new ArrayList<>();
        boolean storable = false;
        for (ItemStack drop : drops) {
            if (store(stored, player, drop)) {
                storable = true;
            } else {
                loose.add(drop);
            }
        }
        if (!storable) return;

        if (!changedByPlugin) block.setType(Material.AIR, plugin.explosions().applyPhysics());
        loose.forEach(drop -> player.getWorld().dropItemNaturally(block.getLocation().add(0.5, 0.5, 0.5), drop));
        stored.forEach((mineral, amount) -> store(player, mineral, amount, true));
    }

    private boolean store(Map<Mineral, Integer> stored, Player player, ItemStack drop) {
        Mineral mineral = plugin.cfg().mineral(player.getUniqueId(), drop.getType());
        if (mineral == null) return false;
        stored.merge(mineral, drop.getAmount(), Integer::sum);
        return true;
    }

    private Block relative(Block origin, BlockFace facing, boolean floor, int first, int second) {
        if (floor) return origin.getRelative(first, 0, second);
        return switch (facing) {
            case EAST, WEST -> origin.getRelative(0, second, first);
            default -> origin.getRelative(first, second, 0);
        };
    }

    private void store(Player player, Mineral mineral, long amount, boolean lucky) {
        long stored = lucky ? plugin.lucky().applyBonus(player.getInventory().getItemInMainHand(), amount) : amount;
        plugin.data().add(player.getUniqueId(), mineral.material(), stored);
        long balance = plugin.data().get(player.getUniqueId(), mineral.material());
        notify(player, mineral, stored, balance);
    }

    private void notify(Player player, Mineral mineral, long amount, long balance) {
        Map<String, String> placeholders = plugin.cfg().placeholders(mineral, amount, balance);
        if (plugin.cfg().actionbar()) {
            actionbar(player, mineral, placeholders);
        }
        if (plugin.cfg().title()) {
            String title = ColorUtil.color(Items.replace(plugin.cfg().titleText(), placeholders));
            String subtitle = ColorUtil.color(Items.replace(plugin.cfg().subtitleText(), placeholders));
            player.sendTitle(title, subtitle, plugin.cfg().fadeIn(), plugin.cfg().stay(), plugin.cfg().fadeOut());
        }
    }

    private void actionbar(Player player, Mineral mineral, Map<String, String> placeholders) {
        player.spigot().sendMessage(ChatMessageType.ACTION_BAR,
                plugin.cfg().components(plugin.cfg().actionbarText(), mineral, placeholders));
    }

    private MineContext context(Location location) {
        long now = System.nanoTime();
        World world = location.getWorld();
        if (world == null) return null;

        UUID id = world.getUID();
        int x = location.getBlockX(), y = location.getBlockY(), z = location.getBlockZ();
        MineContext exact = validContext(new BlockKey(id, x, y, z), now);
        if (exact != null) return exact;

        for (int dx = -2; dx <= 2; dx++) {
            for (int dy = -2; dy <= 2; dy++) {
                for (int dz = -2; dz <= 2; dz++) {
                    if (dx == 0 && dy == 0 && dz == 0) continue;
                    if (dx * dx + dy * dy + dz * dz > 4) continue;
                    MineContext context = validContext(new BlockKey(id, x + dx, y + dy, z + dz), now);
                    if (context != null) return context;
                }
            }
        }
        return null;
    }

    private MineContext validContext(BlockKey key, long now) {
        MineContext context = recent.get(key);
        if (context == null) return null;
        if (!context.expired(now)) return context;
        recent.remove(key);
        return null;
    }

    private void cleanupExpired(long now) {
        recent.entrySet().removeIf(entry -> entry.getValue().expired(now));
    }

    private record MineContext(Player player, long expireAt) {
        private boolean expired(long now) {
            return now >= expireAt;
        }
    }

    private record BlockKey(UUID world, int x, int y, int z) {
        private static BlockKey of(Location location) {
            World world = location.getWorld();
            UUID id = world == null ? new UUID(0, 0) : world.getUID();
            return new BlockKey(id, location.getBlockX(), location.getBlockY(), location.getBlockZ());
        }
    }
}
