package letrongphuoc.storage;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

final class KhoCommand implements CommandExecutor, TabCompleter {
    private final storage plugin;

    KhoCommand(storage plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            plugin.cfg().send(sender, "only-player", Map.of());
            return true;
        }
        if (!player.hasPermission("storage.use")) {
            plugin.cfg().send(player, "no-permission", Map.of());
            return true;
        }
        if (args.length == 1) {
            if (args[0].equalsIgnoreCase("sell")) {
                if (!player.hasPermission("storage.sell")) {
                    plugin.cfg().send(player, "no-permission", Map.of());
                    return true;
                }
                plugin.gui().openSell(player);
                return true;
            }
            if (args[0].equalsIgnoreCase("filter")) {
                if (!player.hasPermission("storage.filter")) {
                    plugin.cfg().send(player, "no-permission", Map.of());
                    return true;
                }
                plugin.gui().openFilter(player);
                return true;
            }
            if (args[0].equalsIgnoreCase("toggle")) {
                boolean enabled = plugin.data().toggle(player.getUniqueId());
                plugin.cfg().send(player, enabled ? "storage-toggle-on" : "storage-toggle-off", Map.of());
                return true;
            }
        }
        plugin.gui().open(player);
        return true;
    }

    @Override
    @NotNull
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                      @NotNull String alias, @NotNull String[] args) {
        if (args.length != 1) return List.of();
        List<String> tabs = new ArrayList<>(2);
        if (sender.hasPermission("storage.sell")) tabs.add("sell");
        if (sender.hasPermission("storage.filter")) tabs.add("filter");
        tabs.add("toggle");
        String prefix = args[0].toLowerCase(Locale.ROOT);
        tabs.removeIf(tab -> !tab.startsWith(prefix));
        return tabs;
    }
}
