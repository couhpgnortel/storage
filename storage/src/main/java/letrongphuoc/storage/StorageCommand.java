package letrongphuoc.storage;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

final class StorageCommand implements CommandExecutor, TabCompleter {
    private final storage plugin;

    StorageCommand(storage plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (args.length == 1 && args[0].equalsIgnoreCase("reload")) {
            if (!sender.hasPermission("storage.admin")) {
                plugin.cfg().send(sender, "no-permission", Map.of());
                return true;
            }
            plugin.reloadPlugin(true);
            plugin.cfg().send(sender, "reloaded", Map.of());
            return true;
        }
        if (args.length == 4 && args[0].equalsIgnoreCase("add")) {
            if (!sender.hasPermission("storage.admin")) {
                plugin.cfg().send(sender, "no-permission", Map.of());
                return true;
            }
            add(sender, args);
            return true;
        }
        if (args.length == 4 && args[0].equalsIgnoreCase("remove")) {
            if (!sender.hasPermission("storage.admin")) {
                plugin.cfg().send(sender, "no-permission", Map.of());
                return true;
            }
            remove(sender, args);
            return true;
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("explosion")) {
            if (!sender.hasPermission("storage.admin")) {
                plugin.cfg().send(sender, "no-permission", Map.of());
                return true;
            }
            explosion(sender, args[1]);
            return true;
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("lucky")) {
            if (!sender.hasPermission("storage.admin")) {
                plugin.cfg().send(sender, "no-permission", Map.of());
                return true;
            }
            lucky(sender, args[1]);
            return true;
        }
        if (args.length > 0 && args[0].equalsIgnoreCase("add")) {
            plugin.cfg().send(sender, "storage-add-usage", Map.of());
            return true;
        }
        if (args.length > 0 && args[0].equalsIgnoreCase("remove")) {
            plugin.cfg().send(sender, "storage-remove-usage", Map.of());
            return true;
        }
        if (args.length > 0 && args[0].equalsIgnoreCase("explosion")) {
            sender.sendMessage(plugin.explosions().usage());
            return true;
        }
        if (args.length > 0 && args[0].equalsIgnoreCase("lucky")) {
            sender.sendMessage(plugin.lucky().usage());
            return true;
        }
        plugin.cfg().send(sender, "usage", Map.of());
        return true;
    }

    @Override
    @NotNull
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                      @NotNull String alias, @NotNull String[] args) {
        if (!sender.hasPermission("storage.admin")) return List.of();
        if (args.length == 1) return matches(List.of("reload", "add", "remove", "explosion", "lucky"), args[0]);
        if (args[0].equalsIgnoreCase("explosion")) {
            return args.length == 2 ? matches(plugin.explosions().tabLevels(), args[1]) : List.of();
        }
        if (args[0].equalsIgnoreCase("lucky")) {
            return args.length == 2 ? matches(plugin.lucky().tabLevels(), args[1]) : List.of();
        }
        if (!args[0].equalsIgnoreCase("add") && !args[0].equalsIgnoreCase("remove")) return List.of();
        if (args.length == 2) {
            Set<String> materials = new LinkedHashSet<>();
            materials.add("*");
            for (Material material : plugin.cfg().storageMaterials()) materials.add(material.name());
            if (args[0].equalsIgnoreCase("remove")) {
                for (Player player : Bukkit.getOnlinePlayers()) {
                    for (Material material : plugin.data().values(player.getUniqueId()).keySet()) materials.add(material.name());
                }
            }
            return matches(new ArrayList<>(materials), args[1]);
        }
        if (args.length == 3) {
            List<String> amounts = args[0].equalsIgnoreCase("remove")
                    ? List.of("*", "1", "64", "1000")
                    : List.of("1", "64", "1000");
            return matches(amounts, args[2]);
        }
        if (args.length == 4) {
            List<String> players = new ArrayList<>();
            players.add("*");
            for (Player player : Bukkit.getOnlinePlayers()) players.add(player.getName());
            return matches(players, args[3]);
        }
        return List.of();
    }

    private void add(CommandSender sender, String[] args) {
        List<Material> materials = materials(args[1]);
        if (materials.isEmpty()) {
            plugin.cfg().send(sender, "storage-add-invalid-material", Map.of());
            return;
        }

        long amount = amount(args[2]);
        if (amount <= 0) {
            plugin.cfg().send(sender, "storage-add-invalid-amount", Map.of());
            return;
        }

        List<Player> players = players(args[3]);
        if (players.isEmpty()) {
            plugin.cfg().send(sender, "storage-add-no-player", Map.of());
            return;
        }

        for (Player player : players) {
            for (Material material : materials) {
                plugin.data().add(player.getUniqueId(), material, amount);
            }
        }
        plugin.cfg().send(sender, "storage-add-done", Map.of(
                "{amount}", String.valueOf(amount),
                "{materials}", args[1].equals("*") ? String.valueOf(materials.size()) : materials.get(0).name(),
                "{players}", String.valueOf(players.size())
        ));
    }

    private void remove(CommandSender sender, String[] args) {
        List<Player> players = players(args[3]);
        if (players.isEmpty()) {
            plugin.cfg().send(sender, "storage-remove-no-player", Map.of());
            return;
        }

        long amount = amountOrAll(args[2]);
        if (amount == 0) {
            plugin.cfg().send(sender, "storage-remove-invalid-amount", Map.of());
            return;
        }

        Set<Material> materials = removeMaterials(args[1], players);
        if (materials.isEmpty()) {
            plugin.cfg().send(sender, "storage-remove-invalid-material", Map.of());
            return;
        }

        long removed = 0;
        for (Player player : players) {
            for (Material material : materials) {
                long take = amount < 0 ? plugin.data().get(player.getUniqueId(), material) : amount;
                removed += plugin.data().remove(player.getUniqueId(), material, take);
            }
        }

        if (removed <= 0) {
            plugin.cfg().send(sender, "storage-remove-empty", Map.of());
            return;
        }
        plugin.cfg().send(sender, "storage-remove-done", Map.of(
                "{amount}", String.valueOf(removed),
                "{materials}", args[1].equals("*") ? String.valueOf(materials.size()) : materials.iterator().next().name(),
                "{players}", String.valueOf(players.size())
        ));
    }

    private void explosion(CommandSender sender, String rawLevel) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(plugin.explosions().playerOnly());
            return;
        }

        ItemStack item = player.getInventory().getItemInMainHand();
        if (rawLevel.equalsIgnoreCase("remove")) {
            if (plugin.explosions().removeFrom(item) == ToolEffectManager.Result.FAILED) {
                sender.sendMessage(plugin.explosions().invalidTool());
                return;
            }
            sender.sendMessage(plugin.explosions().removed());
            return;
        }

        int level = (int) amount(rawLevel);
        if (plugin.explosions().missingLevel(level)) {
            sender.sendMessage(plugin.explosions().invalidLevel());
            return;
        }

        if (plugin.explosions().applyTo(item, level) == ToolEffectManager.Result.FAILED) {
            sender.sendMessage(plugin.explosions().invalidTool());
            return;
        }
        sender.sendMessage(plugin.explosions().applied(level));
    }

    private void lucky(CommandSender sender, String rawLevel) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(plugin.lucky().playerOnly());
            return;
        }

        ItemStack item = player.getInventory().getItemInMainHand();
        if (rawLevel.equalsIgnoreCase("remove")) {
            if (plugin.lucky().removeFrom(item) == ToolEffectManager.Result.FAILED) {
                sender.sendMessage(plugin.lucky().invalidTool());
                return;
            }
            sender.sendMessage(plugin.lucky().removed());
            return;
        }

        int level = (int) amount(rawLevel);
        if (plugin.lucky().missingLevel(level)) {
            sender.sendMessage(plugin.lucky().invalidLevel());
            return;
        }

        if (plugin.lucky().applyTo(item, level) == ToolEffectManager.Result.FAILED) {
            sender.sendMessage(plugin.lucky().invalidTool());
            return;
        }
        sender.sendMessage(plugin.lucky().applied(level));
    }

    private List<Material> materials(String raw) {
        if (raw.equals("*")) return plugin.cfg().storageMaterials();
        Material material = plugin.cfg().parseMaterial(raw);
        return plugin.cfg().storageMaterial(material) ? List.of(material) : List.of();
    }

    private List<Player> players(String raw) {
        if (raw.equals("*")) return new ArrayList<>(Bukkit.getOnlinePlayers());
        Player player = Bukkit.getPlayerExact(raw);
        return player == null ? List.of() : List.of(player);
    }

    private Set<Material> removeMaterials(String raw, List<Player> players) {
        Set<Material> materials = new LinkedHashSet<>();
        if (raw.equals("*")) {
            for (Player player : players) materials.addAll(plugin.data().values(player.getUniqueId()).keySet());
            return materials;
        }
        Material material = plugin.cfg().parseMaterial(raw);
        if (plugin.cfg().storageMineral(material) != null) materials.add(material);
        return materials;
    }

    private long amount(String raw) {
        try {
            return Long.parseLong(raw);
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

    private long amountOrAll(String raw) {
        return raw.equals("*") ? -1 : amount(raw);
    }

    private List<String> matches(List<String> values, String prefix) {
        String lower = prefix.toLowerCase(Locale.ROOT);
        List<String> matches = new ArrayList<>();
        for (String value : values) {
            if (value.toLowerCase(Locale.ROOT).startsWith(lower)) matches.add(value);
        }
        return matches;
    }
}
