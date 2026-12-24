package dev.eventinv;

import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

final class Gui implements Listener {
    private final EventInvPlugin plugin;
    private final Map<UUID, Consumer<String>> prompts = new ConcurrentHashMap<>();

    Gui(EventInvPlugin plugin) { this.plugin = plugin; }

    private static final class Menu implements InventoryHolder {
        Inventory inv;
        Zone zone;
        boolean editor;
        final Map<Integer, Consumer<ClickType>> buttons = new HashMap<>();

        @Override public Inventory getInventory() { return inv; }
    }

    private Menu menu(String title, int size) {
        Menu m = new Menu();
        m.inv = Bukkit.createInventory(m, size, EventInvPlugin.color(title));
        return m;
    }

    private void button(Menu m, int slot, Material type, String name, Consumer<ClickType> action, String... lore) {
        ItemStack i = new ItemStack(type);
        i.editMeta(meta -> {
            meta.displayName(EventInvPlugin.color(name));
            meta.lore(Arrays.stream(lore).map(EventInvPlugin::color).toList());
        });
        m.inv.setItem(slot, i);
        m.buttons.put(slot, action);
    }

    private void ask(Player p, String question, Consumer<String> answer) {
        p.closeInventory();
        plugin.msg(p, question + " (iptal: iptal)");
        prompts.put(p.getUniqueId(), answer);
    }

    void main(Player p) {
        Menu m = menu("Etkinlik Bölgeleri", 54);
        int slot = 0;
        for (Zone z : plugin.zones().all()) {
            if (slot >= 45) break; // fazlası için komutları kullanın
            button(m, slot++, z.enabled ? Material.CHEST : Material.BARRIER, "&b" + z.name, c -> zone(p, z));
        }
        button(m, 49, Material.EMERALD, "&aBölge oluştur", c -> ask(p, "Bölge adını yaz", name -> {
            String error = plugin.zones().create(p, name, null);
            plugin.msg(p, error == null ? "Oluşturuldu." : error);
            main(p);
        }), "&7Önce //wand ile alan seç");
        p.openInventory(m.inv);
    }

    void zone(Player p, Zone z) {
        if (plugin.zones().get(z.name) != z) { main(p); return; }
        Menu m = menu("Bölge: " + z.name, 27);
        button(m, 10, Material.CHEST, "&bEnvanteri düzenle", c -> editor(p, z));
        toggle(m, p, z, 11, "Bölge", z.enabled, () -> z.enabled = !z.enabled);
        toggle(m, p, z, 12, "Ölümde eşyaları koru", z.keepOnDeath, () -> z.keepOnDeath = !z.keepOnDeath);
        toggle(m, p, z, 13, "Çıkışta geri yükle", z.restoreOnQuit, () -> z.restoreOnQuit = !z.restoreOnQuit);
        button(m, 14, Material.OAK_SIGN, "&eGiriş mesajı", c -> ask(p, "Giriş mesajını yaz", s -> {
            z.enterMessage = s; plugin.zones().save(); zone(p, z);
        }), z.enterMessage);
        button(m, 15, Material.SPRUCE_SIGN, "&eÇıkış mesajı", c -> ask(p, "Çıkış mesajını yaz", s -> {
            z.leaveMessage = s; plugin.zones().save(); zone(p, z);
        }), z.leaveMessage);
        button(m, 16, Material.RED_BED, "&dDoğma noktası = konumun", c -> {
            z.respawn = p.getLocation(); plugin.zones().save(); zone(p, z);
        });
        button(m, 18, Material.ARROW, "Geri", c -> main(p));
        button(m, 22, Material.BOOK, "&fBilgi", c -> {}, info(z).toArray(new String[0]));
        button(m, 26, Material.TNT, "&cSil (Shift + tık)", c -> {
            if (c.isShiftClick()) { plugin.zones().delete(z.name); main(p); }
        });
        p.openInventory(m.inv);
    }

    private void toggle(Menu m, Player p, Zone z, int slot, String label, boolean on, Runnable flip) {
        button(m, slot, on ? Material.LIME_DYE : Material.GRAY_DYE, label + ": " + (on ? "&aAçık" : "&cKapalı"), c -> {
            flip.run(); plugin.zones().save(); zone(p, z);
        });
    }

    List<String> info(Zone z) {
        return List.of("Dünya: " + z.world,
                z.wgRegion != null ? "WorldGuard: " + z.wgRegion
                        : "Alan: " + Arrays.toString(z.min) + " - " + Arrays.toString(z.max),
                "Açık: " + z.enabled, "Ölümde koru: " + z.keepOnDeath, "Çıkışta yükle: " + z.restoreOnQuit,
                "Eşya sayısı: " + Arrays.stream(z.kit).filter(i -> i != null && !i.isEmpty()).count());
    }

    void editor(Player p, Zone z) {
        if (plugin.sessions().isActive(p)) { plugin.msg(p, "Bölgedeyken düzenleyemezsin."); return; }
        for (Player other : Bukkit.getOnlinePlayers()) {
            if (other.getOpenInventory().getTopInventory().getHolder() instanceof Menu o && o.editor && o.zone == z) {
                plugin.msg(p, "Başka bir yetkili düzenliyor."); return;
            }
        }
        Menu m = menu("Kit: " + z.name, 45);
        m.editor = true;
        m.zone = z;
        for (int i = 0; i < 41 && i < z.kit.length; i++) m.inv.setItem(i, z.kit[i]);
        for (int i = 41; i < 45; i++) button(m, i, Material.BLACK_STAINED_GLASS_PANE, " ", c -> {});
        p.openInventory(m.inv);
        plugin.msg(p, "0-8 hotbar, 9-35 çanta, 36-39 bot-pantolon-zırh-kask, 40 sol el. Kapatınca kaydedilir.");
    }

    void closeAll() {
        for (Player p : Bukkit.getOnlinePlayers())
            if (p.getOpenInventory().getTopInventory().getHolder() instanceof Menu) p.closeInventory();
    }

    @EventHandler
    void click(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof Menu m)) return;
        if (m.editor) {
            if (e.getClickedInventory() == m.inv && e.getSlot() >= 41) e.setCancelled(true);
            if (e.getClick() == ClickType.DOUBLE_CLICK) e.setCancelled(true);
            return;
        }
        e.setCancelled(true);
        var action = m.buttons.get(e.getRawSlot());
        if (action != null && e.getWhoClicked() instanceof Player p && p.hasPermission("eventinv.admin"))
            Bukkit.getScheduler().runTask(plugin, () -> action.accept(e.getClick()));
    }

    @EventHandler
    void drag(InventoryDragEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof Menu m)) return;
        if (!m.editor || e.getRawSlots().stream().anyMatch(s -> s >= 41 && s < 45)) e.setCancelled(true);
    }

    @EventHandler
    void close(InventoryCloseEvent e) {
        if (!(e.getInventory().getHolder() instanceof Menu m) || !m.editor) return;
        ItemStack[] kit = new ItemStack[41];
        for (int i = 0; i < 41; i++) {
            ItemStack item = m.inv.getItem(i);
            kit[i] = item == null ? null : item.clone();
        }
        m.zone.kit = kit;
        plugin.zones().save();
    }

    @EventHandler(priority = EventPriority.LOWEST)
    void chat(AsyncChatEvent e) {
        var answer = prompts.remove(e.getPlayer().getUniqueId());
        if (answer == null) return;
        e.setCancelled(true);
        String text = PlainTextComponentSerializer.plainText().serialize(e.message()).trim();
        if (!text.equalsIgnoreCase("iptal"))
            Bukkit.getScheduler().runTask(plugin, () -> answer.accept(text));
    }

    @EventHandler
    void quit(PlayerQuitEvent e) { prompts.remove(e.getPlayer().getUniqueId()); }
}
