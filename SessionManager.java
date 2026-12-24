package dev.eventinv;

import org.bukkit.GameMode;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.CraftingInventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.*;

final class SessionManager {
    private final EventInvPlugin plugin;
    private final BackupStore store;
    private final ZoneManager zones;
    private final Map<UUID, String> active = new HashMap<>();
    private final Set<UUID> broken = new HashSet<>();
    final NamespacedKey tag;

    SessionManager(EventInvPlugin plugin, BackupStore store, ZoneManager zones) {
        this.plugin = plugin;
        this.store = store;
        this.zones = zones;
        this.tag = new NamespacedKey(plugin, "event_item");
    }

    boolean isActive(Player p) { return active.containsKey(p.getUniqueId()); }
    Zone zoneOf(Player p) { return zones.get(active.get(p.getUniqueId())); }
    boolean hasBackup(Player p) { return store.exists(p.getUniqueId()); }

    boolean isEventItem(ItemStack i) {
        return i != null && !i.isEmpty() && i.hasItemMeta()
                && i.getItemMeta().getPersistentDataContainer().has(tag);
    }

    void reconcile(Player p) { reconcile(p, p.getLocation()); }

    void reconcile(Player p, org.bukkit.Location where) {
        if (!p.isOnline() || p.isDead()) return;
        Zone z = p.hasPermission("eventinv.bypass") || p.getGameMode() == GameMode.SPECTATOR
                ? null : zones.at(where);
        String current = active.get(p.getUniqueId());
        if (current == null) {
            if (hasBackup(p) && !restore(p)) return;
            if (z != null) enter(p, z);
        } else if (z == null) {
            Zone old = zones.get(current);
            if (restore(p) && old != null) plugin.msg(p, old.leaveMessage);
        } else if (!z.name.equals(current)) {
            clearTemporary(p);
            active.put(p.getUniqueId(), z.name);
            giveKit(p, z);
            plugin.msg(p, z.enterMessage);
        }
    }

    /** İmleç ve 2x2 üretim alanını boşaltıp içindekileri döndürür, ekranı kapatır. */
    private ItemStack[] clearTemporary(Player p) {
        List<ItemStack> taken = new ArrayList<>();
        var view = p.getOpenInventory();
        if (!view.getCursor().isEmpty()) taken.add(view.getCursor().clone());
        view.setCursor(null);
        if (view.getTopInventory() instanceof CraftingInventory craft) {
            for (ItemStack i : craft.getMatrix()) if (i != null && !i.isEmpty()) taken.add(i.clone());
            craft.setMatrix(new ItemStack[craft.getMatrix().length]);
        }
        p.closeInventory();
        return taken.toArray(new ItemStack[0]);
    }

    private void enter(Player p, Zone z) {
        ItemStack[] extra = clearTemporary(p);
        try {
            store.save(p, extra);
        } catch (Exception e) {
            // Yedek yoksa envantere dokunma.
            plugin.getLogger().severe(p.getName() + " yedeklenemedi: " + e);
            for (ItemStack left : p.getInventory().addItem(extra).values())
                p.getWorld().dropItem(p.getLocation(), left);
            return;
        }
        active.put(p.getUniqueId(), z.name);
        p.setLevel(0);
        p.setExp(0);
        p.setTotalExperience(0);
        giveKit(p, z);
        plugin.msg(p, z.enterMessage);
    }

    void giveKit(Player p, Zone z) {
        if (!isActive(p)) return;
        p.getInventory().clear();
        for (int i = 0; i < z.kit.length && i < p.getInventory().getSize(); i++) {
            if (z.kit[i] == null || z.kit[i].isEmpty()) continue;
            ItemStack copy = z.kit[i].clone();
            copy.editMeta(m -> m.getPersistentDataContainer().set(tag, PersistentDataType.BYTE, (byte) 1));
            p.getInventory().setItem(i, copy);
        }
    }

    /** true: oyuncunun üzerinde artık gerçek envanteri var. */
    boolean restore(Player p) {
        UUID id = p.getUniqueId();
        if (!store.exists(id)) return !active.containsKey(id);
        // Ölü oyuncuya yazma: yeniden doğunca geri yüklenir.
        if (p.isDead()) return false;
        try {
            var b = store.load(id);
            clearTemporary(p);
            p.getInventory().clear();
            p.getInventory().setContents(b.contents());
            p.getInventory().setHeldItemSlot(b.held());
            p.setLevel(b.level());
            p.setExp(b.exp());
            p.setTotalExperience(b.total());
            for (ItemStack extra : b.extra()) {
                if (extra == null || extra.isEmpty()) continue;
                for (ItemStack left : p.getInventory().addItem(extra).values())
                    p.getWorld().dropItem(p.getLocation(), left);
            }
            p.saveData();
            store.archive(id);
            active.remove(id);
            broken.remove(id);
            return true;
        } catch (Exception e) {
            if (broken.add(id)) {
                plugin.getLogger().severe(p.getName() + " geri yüklenemedi, yedek korunuyor: " + e);
                plugin.msg(p, "&cEnvanterin geri yüklenemedi. Yetkiliye haber ver.");
            }
            return false;
        }
    }

    /** Quit sonrası bellekteki durumu temizler; disk yedeği kalır. */
    void forget(Player p) {
        active.remove(p.getUniqueId());
        broken.remove(p.getUniqueId());
    }
}
