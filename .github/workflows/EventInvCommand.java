package dev.eventinv;

import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.*;

final class EventInvCommand implements TabExecutor {
    private static final List<String> SUBS =
            List.of("menu", "create", "delete", "edit", "set", "info", "list", "reload", "sethub", "setrespawn");
    private final EventInvPlugin plugin;

    EventInvCommand(EventInvPlugin plugin) { this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player p)) { sender.sendMessage("Oyun içinden kullanın."); return true; }
        if (!p.hasPermission("eventinv.admin")) { plugin.msg(p, "&cYetkin yok."); return true; }
        String sub = args.length == 0 ? "menu" : args[0].toLowerCase(Locale.ROOT);
        var zones = plugin.zones();
        switch (sub) {
            case "menu" -> plugin.gui().main(p);
            case "list" -> plugin.msg(p, "Bölgeler: "
                    + String.join(", ", zones.all().stream().map(z -> z.name).toList()));
            case "sethub" -> {
                plugin.getConfig().set("hub", p.getLocation());
                plugin.saveConfig();
                plugin.msg(p, "Hub kaydedildi.");
            }
            case "reload" -> {
                plugin.gui().closeAll();
                plugin.reloadConfig();
                plugin.msg(p, zones.load() ? "Yenilendi." : "&czones.yml hatalı; eski ayarlar duruyor.");
            }
            case "create" -> {
                if (args.length < 2) return false;
                String error = zones.create(p, args[1], args.length > 2 ? args[2] : null);
                plugin.msg(p, error == null ? "Oluşturuldu." : error);
            }
            case "delete", "edit", "set", "info", "setrespawn" -> {
                Zone z = args.length < 2 ? null : zones.get(args[1]);
                if (z == null) { plugin.msg(p, "Bölge bulunamadı."); return true; }
                switch (sub) {
                    case "delete" -> { plugin.gui().closeAll(); zones.delete(z.name); plugin.msg(p, "Silindi."); }
                    case "edit" -> plugin.gui().editor(p, z);
                    case "info" -> plugin.gui().info(z).forEach(line -> plugin.msg(p, line));
                    case "setrespawn" -> { z.respawn = p.getLocation(); zones.save(); plugin.msg(p, "Kaydedildi."); }
                    default -> {
                        if (plugin.sessions().isActive(p)) { plugin.msg(p, "Bölgenin dışında kullan."); return true; }
                        plugin.gui().closeAll();
                        ItemStack[] kit = new ItemStack[41];
                        for (int i = 0; i < 41; i++) {
                            ItemStack item = p.getInventory().getItem(i);
                            kit[i] = item == null ? null : item.clone();
                        }
                        z.kit = kit;
                        zones.save();
                        plugin.msg(p, "Envanterin kit olarak kaydedildi.");
                    }
                }
            }
            default -> { return false; }
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String label, String[] args) {
        if (!s.hasPermission("eventinv.admin")) return List.of();
        List<String> options = args.length == 1 ? SUBS
                : args.length == 2 && List.of("delete", "edit", "set", "info", "setrespawn").contains(args[0])
                ? plugin.zones().all().stream().map(z -> z.name).toList() : List.of();
        String typed = args[args.length - 1].toLowerCase(Locale.ROOT);
        return options.stream().filter(o -> o.startsWith(typed)).toList();
    }
}
