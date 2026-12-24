package dev.eventinv;

import com.destroystokyo.paper.event.player.PlayerPostRespawnEvent;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.*;

final class LifecycleListener implements Listener {
    private final EventInvPlugin plugin;

    LifecycleListener(EventInvPlugin plugin) { this.plugin = plugin; }

    private void later(Runnable r) { Bukkit.getScheduler().runTask(plugin, r); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    void move(PlayerMoveEvent e) {
        if (e.hasChangedBlock()) plugin.sessions().reconcile(e.getPlayer(), e.getTo());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    void teleport(PlayerTeleportEvent e) {
        later(() -> plugin.sessions().reconcile(e.getPlayer()));
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    void death(PlayerDeathEvent e) {
        Player p = e.getPlayer();
        if (!plugin.sessions().isActive(p) && !plugin.sessions().hasBackup(p)) return;
        e.setKeepInventory(true);
        e.setKeepLevel(true);
        e.getDrops().clear();
        e.setDroppedExp(0);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    void respawnPoint(PlayerRespawnEvent e) {
        Zone z = plugin.sessions().zoneOf(e.getPlayer());
        if (z != null && z.respawn != null && z.respawn.getWorld() != null) e.setRespawnLocation(z.respawn);
    }

    @EventHandler
    void respawned(PlayerPostRespawnEvent e) {
        later(() -> {
            Player p = e.getPlayer();
            Zone before = plugin.sessions().zoneOf(p);
            plugin.sessions().reconcile(p);
            Zone after = plugin.sessions().zoneOf(p);
            if (after != null && after == before && !after.keepOnDeath) plugin.sessions().giveKit(p, after);
        });
    }

    @EventHandler(priority = EventPriority.LOWEST)
    void quit(PlayerQuitEvent e) {
        Player p = e.getPlayer();
        Zone z = plugin.sessions().zoneOf(p);
        // Ayar kapalıysa geri yükleme bir sonraki girişte yapılır.
        if (z == null || z.restoreOnQuit) plugin.sessions().restore(p);
        plugin.sessions().forget(p);
    }

    @EventHandler
    void join(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        boolean wasInEvent = plugin.sessions().hasBackup(p) || plugin.zones().at(p.getLocation()) != null;
        if (!wasInEvent || p.hasPermission("eventinv.bypass")) return;
        plugin.sessions().restore(p);
        later(() -> {
            if (p.isOnline() && !p.isDead()) p.teleport(plugin.hub());
        });
    }
}
