package dev.eventinv;

import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldguard.WorldGuard;
import org.bukkit.Location;
import org.bukkit.inventory.ItemStack;

final class Zone {
    final String name;
    String world;
    String wgRegion; // null ise min/max kullanılır
    int[] min, max;
    boolean enabled = true, keepOnDeath = true, restoreOnQuit = true;
    String enterMessage = "&aEtkinlik envanteri verildi.";
    String leaveMessage = "&eNormal envanterin geri yüklendi.";
    Location respawn;
    ItemStack[] kit = new ItemStack[41];

    Zone(String name) { this.name = name; }

    boolean contains(Location l) {
        if (!enabled || l.getWorld() == null || !l.getWorld().getName().equals(world)) return false;
        int x = l.getBlockX(), y = l.getBlockY(), z = l.getBlockZ();
        if (wgRegion != null) {
            var manager = WorldGuard.getInstance().getPlatform().getRegionContainer()
                    .get(BukkitAdapter.adapt(l.getWorld()));
            var region = manager == null ? null : manager.getRegion(wgRegion);
            return region != null && region.contains(BlockVector3.at(x, y, z));
        }
        return x >= min[0] && x <= max[0] && y >= min[1] && y <= max[1] && z >= min[2] && z <= max[2];
    }
}
