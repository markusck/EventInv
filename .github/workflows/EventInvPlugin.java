package dev.eventinv;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public final class EventInvPlugin extends JavaPlugin {
    private ZoneManager zones;
    private SessionManager sessions;
    private Gui gui;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        zones = new ZoneManager(this);
        if (!zones.load()) {
            getLogger().severe("zones.yml okunamadı. Dosyayı düzeltin; eklenti kapatılıyor.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        sessions = new SessionManager(this, new BackupStore(this), zones);
        gui = new Gui(this);
        var pm = getServer().getPluginManager();
        pm.registerEvents(new LifecycleListener(this), this);
        pm.registerEvents(new ProtectionListener(this), this);
        pm.registerEvents(gui, this);
        var cmd = new EventInvCommand(this);
        getCommand("eventinv").setExecutor(cmd);
        getCommand("eventinv").setTabCompleter(cmd);
        Bukkit.getScheduler().runTaskTimer(this,
                () -> Bukkit.getOnlinePlayers().forEach(sessions::reconcile), 1L, 5L);
    }

    @Override
    public void onDisable() {
        if (gui != null) gui.closeAll();
        if (sessions != null) Bukkit.getOnlinePlayers().forEach(sessions::restore);
    }

    ZoneManager zones() { return zones; }
    SessionManager sessions() { return sessions; }
    Gui gui() { return gui; }

    static Component color(String s) {
        return LegacyComponentSerializer.legacyAmpersand().deserialize(s);
    }

    void msg(Player p, String s) {
        p.sendMessage(color("&8[&bEventInv&8] &7" + s));
    }

    Location hub() {
        Location l = getConfig().getLocation("hub");
        return l != null && l.getWorld() != null ? l : Bukkit.getWorlds().get(0).getSpawnLocation();
    }
}
