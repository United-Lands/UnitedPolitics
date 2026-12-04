package org.unitedlands.politics.listeners;

import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.unitedlands.annotations.UnitedListener;
import org.bukkit.event.server.ServerLoadEvent;
import org.unitedlands.politics.UnitedPolitics;
import org.unitedlands.utils.United;

@UnitedListener
public class ServerEventListener implements Listener {

    @EventHandler
    public void onServerLoad(ServerLoadEvent event) {
        var plugin = UnitedPolitics.instance();
        if (!plugin.loadData()) {
            United.logger().error("Could not load data from the database, disabling UnitedPolitics.", "UnitedPolitics");
            Bukkit.getPluginManager().disablePlugin(plugin);
        }
    }
}
