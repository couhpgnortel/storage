package letrongphuoc.storage;

import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;

public final class storage extends JavaPlugin {
    private ConfigManager config;
    private StorageData data;
    private GuiManager gui;
    private EconomyHook economy;
    private SellService sell;
    private ExplosionManager explosions;
    private LuckyManager lucky;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        saveMissing("menus/gui.yml");
        saveMissing("menus/addgui.yml");
        saveMissing("menus/sellgui.yml");
        saveMissing("menus/filtergui.yml");
        saveMissing("messages.yml");
        saveMissing("explosions.yml");
        saveMissing("lucky.yml");

        config = new ConfigManager(this);
        data = new StorageData(this);
        gui = new GuiManager(this);
        economy = new EconomyHook(this);
        sell = new SellService(this);
        explosions = new ExplosionManager(this);
        lucky = new LuckyManager(this);
        reloadPlugin(false);

        KhoCommand khoCommand = new KhoCommand(this);
        PluginCommand kho = getCommand("kho");
        if (kho != null) {
            kho.setExecutor(khoCommand);
            kho.setTabCompleter(khoCommand);
        }

        StorageCommand storageCommand = new StorageCommand(this);
        PluginCommand storage = getCommand("storage");
        if (storage != null) {
            storage.setExecutor(storageCommand);
            storage.setTabCompleter(storageCommand);
        }

        getServer().getPluginManager().registerEvents(gui, this);
        getServer().getPluginManager().registerEvents(new MineListener(this), this);
        getServer().getPluginManager().registerEvents(new CommandVisibilityListener(), this);
        getServer().getScheduler().runTaskLater(this, () -> economy.setup(), 20L);
    }

    @Override
    public void onDisable() {
        if (data != null) data.saveNow();
    }

    void reloadPlugin(boolean reloadData) {
        saveMissing("menus/gui.yml");
        saveMissing("menus/addgui.yml");
        saveMissing("menus/sellgui.yml");
        saveMissing("menus/filtergui.yml");
        saveMissing("messages.yml");
        saveMissing("explosions.yml");
        saveMissing("lucky.yml");
        if (reloadData) {
            data.saveNow();
            data.load();
        }
        reloadConfig();
        economy.setup();
        config.reload();
        explosions.reload();
        lucky.reload();
        gui.reload();
        if (reloadData) data.saveNow();
    }

    ConfigManager cfg() {
        return config;
    }

    StorageData data() {
        return data;
    }

    GuiManager gui() {
        return gui;
    }

    EconomyHook economy() {
        return economy;
    }

    SellService sell() {
        return sell;
    }

    ExplosionManager explosions() {
        return explosions;
    }

    LuckyManager lucky() {
        return lucky;
    }

    private void saveMissing(String name) {
        File file = new File(getDataFolder(), name);
        if (!file.exists()) saveResource(name, false);
    }
}
