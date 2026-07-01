package letrongphuoc.storage;

import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandSendEvent;

final class CommandVisibilityListener implements Listener {
    @EventHandler
    public void commandSend(PlayerCommandSendEvent event) {
        if (event.getPlayer().hasPermission("storage.admin")) return;
        event.getCommands().removeIf(command ->
                command.equalsIgnoreCase("storage") || command.toLowerCase(java.util.Locale.ROOT).endsWith(":storage"));
    }
}
