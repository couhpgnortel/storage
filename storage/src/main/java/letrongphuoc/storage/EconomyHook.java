package letrongphuoc.storage;

import net.milkbowl.vault.economy.Economy;
import org.bukkit.entity.Player;
import org.bukkit.plugin.RegisteredServiceProvider;

import java.text.DecimalFormat;

final class EconomyHook {
    private static final DecimalFormat PLAIN = new DecimalFormat("#,##0.##");
    private final storage plugin;
    private Economy economy;

    EconomyHook(storage plugin) {
        this.plugin = plugin;
    }

    void setup() {
        if (plugin.getServer().getPluginManager().getPlugin("Vault") == null) {
            economy = null;
            return;
        }
        RegisteredServiceProvider<Economy> provider = plugin.getServer().getServicesManager().getRegistration(Economy.class);
        economy = provider == null ? null : provider.getProvider();
    }

    boolean missing() {
        return economy == null;
    }

    boolean unavailable() {
        if (!missing()) return false;
        setup();
        return missing();
    }

    void deposit(Player player, double amount) {
        if (!missing() && amount > 0) economy.depositPlayer(player, amount);
    }

    String format(double amount) {
        return economy == null ? String.format("%.2f", amount) : economy.format(amount);
    }

    String plain(double amount) {
        return PLAIN.format(amount);
    }
}
