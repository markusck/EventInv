package dev.eventinv;

import com.sk89q.worldedit.IncompleteRegionException;
import com.sk89q.worldedit.WorldEdit;
import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldedit.regions.CuboidRegion;
import com.sk89q.worldguard.WorldGuard;
import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.util.*;

final class ZoneManager {
    private final EventInvPlugin plugin;
    private final File file;
    private Map<String, Zone> zones = new LinkedHashMap<>();

    ZoneManager(EventInvPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "zones.yml");
    }

    Collection<Zone> all() { return zones.values(); }
    Zone get(String name) { return name == null ? null : zones.get(name.toLowerCase(Locale.ROOT)); }

    Zone at(Location l) {
        for (Zone z : zones.values()) if (z.contains(l)) return z;
        return null;
    }

    /** Başarılıysa null, değilse hata mesajı döner. */
    String create(Player p, String rawName, String wgRegion) {
        String name = rawName.toLowerCase(Locale.ROOT);
        if (!name.matches("[a-z0-9_-]{1,24}")) return "Geçersiz isim (a-z, 0-9, _ -).";
        if (zones.containsKey(name)) return "Bu isim zaten var.";
        Zone z = new Zone(name);
        z.world = p.getWorld().getName();
        if (wgRegion != null) {
            var manager = WorldGuard.getInstance().getPlatform().getRegionContainer()
                    .get(BukkitAdapter.adapt(p.getWorld()));
            if (manager == null || manager.getRegion(wgRegion) == null) return "WorldGuard bölgesi bulunamadı.";
            z.wgRegion = wgRegion;
        } else {
            try {
                var session = WorldEdit.getInstance().getSessionManager().get(BukkitAdapter.adapt(p));
                var region = session.getSelection(BukkitAdapter.adapt(p.getWorld()));
                if (!(region instanceof CuboidRegion)) return "Küp seçim kullanın (//sel cuboid).";
                var a = region.getMinimumPoint();
                var b = region.getMaximumPoint();
                z.min = new int[]{a.x(), a.y(), a.z()};
                z.max = new int[]{b.x(), b.y(), b.z()};
            } catch (IncompleteRegionException e) {
                return "Önce //wand ile iki köşe seçin.";
            }
        }
        zones.put(name, z);
        save();
        return null;
    }

    void delete(String name) {
        zones.remove(name.toLowerCase(Locale.ROOT));
        save();
    }

    boolean load() {
        var y = new YamlConfiguration();
        Map<String, Zone> loaded = new LinkedHashMap<>();
        try {
            if (file.exists()) y.load(file);
            for (String name : y.getKeys(false)) {
                ConfigurationSection s = y.getConfigurationSection(name);
                Zone z = new Zone(name);
                z.world = s.getString("world");
                z.wgRegion = s.getString("wg");
                if (z.wgRegion == null) {
                    z.min = s.getIntegerList("min").stream().mapToInt(i -> i).toArray();
                    z.max = s.getIntegerList("max").stream().mapToInt(i -> i).toArray();
                }
                z.enabled = s.getBoolean("enabled", true);
                z.keepOnDeath = s.getBoolean("keep-on-death", true);
                z.restoreOnQuit = s.getBoolean("restore-on-quit", true);
                z.enterMessage = s.getString("enter-message", z.enterMessage);
                z.leaveMessage = s.getString("leave-message", z.leaveMessage);
                z.respawn = s.getLocation("respawn");
                String kit = s.getString("kit");
                if (kit != null) z.kit = BackupStore.decode(kit);
                loaded.put(name, z);
            }
        } catch (Exception e) {
            plugin.getLogger().severe("zones.yml hatası: " + e);
            return false;
        }
        zones = loaded;
        return true;
    }

    void save() {
        var y = new YamlConfiguration();
        for (Zone z : zones.values()) {
            var s = y.createSection(z.name);
            s.set("world", z.world);
            s.set("wg", z.wgRegion);
            if (z.wgRegion == null) {
                s.set("min", Arrays.stream(z.min).boxed().toList());
                s.set("max", Arrays.stream(z.max).boxed().toList());
            }
            s.set("enabled", z.enabled);
            s.set("keep-on-death", z.keepOnDeath);
            s.set("restore-on-quit", z.restoreOnQuit);
            s.set("enter-message", z.enterMessage);
            s.set("leave-message", z.leaveMessage);
            s.set("respawn", z.respawn);
            s.set("kit", BackupStore.encode(z.kit));
        }
        try {
            BackupStore.atomicWrite(file.toPath(), y.saveToString());
        } catch (Exception e) {
            plugin.getLogger().severe("zones.yml kaydedilemedi: " + e);
        }
    }
}
