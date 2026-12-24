package dev.eventinv;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

import static java.nio.file.StandardOpenOption.*;

/** Gerçek envanterin diskteki yedeği. Var olan yedeğin üzerine asla yazılmaz. */
final class BackupStore {
    private final Path dir, history;

    BackupStore(EventInvPlugin plugin) {
        dir = plugin.getDataFolder().toPath().resolve("backups");
        history = plugin.getDataFolder().toPath().resolve("history");
    }

    boolean exists(UUID id) { return Files.exists(dir.resolve(id + ".yml")); }

    static String encode(ItemStack[] items) {
        return Base64.getEncoder().encodeToString(ItemStack.serializeItemsAsBytes(items));
    }

    static ItemStack[] decode(String s) {
        return ItemStack.deserializeItemsFromBytes(Base64.getDecoder().decode(s));
    }

    static void atomicWrite(Path target, String text) throws IOException {
        Files.createDirectories(target.getParent());
        Path tmp = target.resolveSibling(target.getFileName() + ".tmp");
        try (FileChannel ch = FileChannel.open(tmp, CREATE, WRITE, TRUNCATE_EXISTING)) {
            ByteBuffer buf = ByteBuffer.wrap(text.getBytes(StandardCharsets.UTF_8));
            while (buf.hasRemaining()) ch.write(buf);
            ch.force(true);
        }
        Files.move(tmp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
    }

    void save(Player p, ItemStack[] extra) throws IOException {
        if (exists(p.getUniqueId())) throw new IOException("Yedek zaten var");
        var y = new YamlConfiguration();
        y.set("contents", encode(p.getInventory().getContents()));
        y.set("extra", encode(extra));
        y.set("level", p.getLevel());
        y.set("exp", (double) p.getExp());
        y.set("total", p.getTotalExperience());
        y.set("held", p.getInventory().getHeldItemSlot());
        atomicWrite(dir.resolve(p.getUniqueId() + ".yml"), y.saveToString());
    }

    record Backup(ItemStack[] contents, ItemStack[] extra, int level, float exp, int total, int held) {}

    Backup load(UUID id) throws Exception {
        var y = new YamlConfiguration();
        y.load(dir.resolve(id + ".yml").toFile());
        return new Backup(decode(Objects.requireNonNull(y.getString("contents"))),
                decode(Objects.requireNonNull(y.getString("extra"))),
                y.getInt("level"), (float) y.getDouble("exp"), y.getInt("total"), y.getInt("held"));
    }

    /** Silmek yerine history klasörüne taşır (son yedek elde kalır). */
    void archive(UUID id) throws IOException {
        Files.createDirectories(history);
        Files.move(dir.resolve(id + ".yml"), history.resolve(id + ".yml"), StandardCopyOption.REPLACE_EXISTING);
    }
}
