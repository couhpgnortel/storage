package letrongphuoc.storage;

import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.Map;

final class SellService {
    private final storage plugin;

    SellService(storage plugin) {
        this.plugin = plugin;
    }

    void sell(Player player, Material material, long requested) {
        if (blocked(player)) return;

        double price = plugin.cfg().sellPrice(material);
        long balance = plugin.data().get(player.getUniqueId(), material);
        long amount = requested < 0 ? balance : Math.min(balance, requested);
        if (price <= 0 || amount <= 0) {
            plugin.cfg().send(player, "no-sell-items", Map.of());
            return;
        }

        long removed = plugin.data().remove(player.getUniqueId(), material, amount);
        double money = removed * price;
        plugin.economy().deposit(player, money);
        Map<String, String> placeholders = Map.of(
                "{amount}", String.valueOf(removed),
                "{money}", plugin.economy().format(money)
        );
        Mineral mineral = plugin.cfg().storageMineral(material);
        if (mineral == null) plugin.cfg().send(player, "sold", placeholders);
        else plugin.cfg().send(player, "sold", mineral, placeholders);
    }

    void sellAll(Player player) {
        if (blocked(player)) return;

        long soldItems = 0;
        double money = 0;
        for (Map.Entry<Material, Long> entry : plugin.data().values(player.getUniqueId()).entrySet()) {
            Material material = entry.getKey();
            double price = plugin.cfg().sellPrice(material);
            long amount = entry.getValue();
            if (price <= 0 || amount <= 0) continue;

            long removed = plugin.data().remove(player.getUniqueId(), material, amount);
            soldItems += removed;
            money += removed * price;
        }

        if (soldItems <= 0 || money <= 0) {
            plugin.cfg().send(player, "no-sell-items", Map.of());
            return;
        }

        plugin.economy().deposit(player, money);
        plugin.cfg().send(player, "sold", Map.of(
                "{amount}", String.valueOf(soldItems),
                "{money}", plugin.economy().format(money)
        ));
    }

    private boolean blocked(Player player) {
        if (!plugin.cfg().sellEnabled()) {
            plugin.cfg().send(player, "sell-disabled", Map.of());
            return true;
        }
        if (plugin.economy().unavailable()) {
            plugin.cfg().send(player, "no-economy", Map.of());
            return true;
        }
        return false;
    }
}
