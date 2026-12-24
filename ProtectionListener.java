package dev.eventinv;

import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Player;
import org.bukkit.entity.Trident;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.*;
import org.bukkit.event.hanging.HangingPlaceEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.*;

import java.util.Locale;

/** Etkinlik eşyalarının dünyaya veya başka depolara sızmasını engeller. */
final class ProtectionListener implements Listener {
    private final EventInvPlugin plugin;

    ProtectionListener(EventInvPlugin plugin) { this.plugin = plugin; }

    private void block(Player p, Cancellable e) {
        if (p != null && plugin.sessions().isActive(p)) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true) void drop(PlayerDropItemEvent e) { block(e.getPlayer(), e); }
    @EventHandler(ignoreCancelled = true) void place(BlockPlaceEvent e) { block(e.getPlayer(), e); }
    @EventHandler(ignoreCancelled = true) void brk(BlockBreakEvent e) { block(e.getPlayer(), e); }
    @EventHandler(ignoreCancelled = true) void fill(PlayerBucketFillEvent e) { block(e.getPlayer(), e); }
    @EventHandler(ignoreCancelled = true) void empty(PlayerBucketEmptyEvent e) { block(e.getPlayer(), e); }
    @EventHandler(ignoreCancelled = true) void entity(PlayerInteractEntityEvent e) { block(e.getPlayer(), e); }
    @EventHandler(ignoreCancelled = true) void entityAt(PlayerInteractAtEntityEvent e) { block(e.getPlayer(), e); }
    @EventHandler(ignoreCancelled = true) void stand(PlayerArmorStandManipulateEvent e) { block(e.getPlayer(), e); }
    @EventHandler(ignoreCancelled = true) void placeEntity(EntityPlaceEvent e) { block(e.getPlayer(), e); }
    @EventHandler(ignoreCancelled = true) void hanging(HangingPlaceEvent e) { block(e.getPlayer(), e); }

    @EventHandler
    void interact(PlayerInteractEvent e) {
        if (!plugin.sessions().isActive(e.getPlayer()) || e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        e.setUseInteractedBlock(Event.Result.DENY);
        var item = e.getItem();
        if (item != null && (item.getType().isBlock() || item.getType().name().endsWith("_SPAWN_EGG")))
            e.setUseItemInHand(Event.Result.DENY);
    }

    @EventHandler(ignoreCancelled = true)
    void open(InventoryOpenEvent e) {
        if (e.getPlayer() instanceof Player p) block(p, e);
    }

    @EventHandler(ignoreCancelled = true)
    void pickup(EntityPickupItemEvent e) {
        if (e.getEntity() instanceof Player p) block(p, e);
    }

    @EventHandler(ignoreCancelled = true)
    void itemSpawn(ItemSpawnEvent e) {
        if (plugin.sessions().isEventItem(e.getEntity().getItemStack())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    void launch(ProjectileLaunchEvent e) {
        if (!(e.getEntity().getShooter() instanceof Player p) || !plugin.sessions().isActive(p)) return;
        if (e.getEntity() instanceof Trident) e.setCancelled(true);
        else if (e.getEntity() instanceof AbstractArrow a) a.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    void command(PlayerCommandPreprocessEvent e) {
        Player p = e.getPlayer();
        if (!plugin.sessions().isActive(p) || p.hasPermission("eventinv.admin")) return;
        String cmd = e.getMessage().substring(1).split(" ")[0].toLowerCase(Locale.ROOT);
        if (!plugin.getConfig().getStringList("allowed-commands").contains(cmd)) {
            e.setCancelled(true);
            plugin.msg(p, "&cEtkinlikte bu komut kapalı.");
        }
    }
}
