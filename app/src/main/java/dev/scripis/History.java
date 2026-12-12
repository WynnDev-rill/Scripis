package dev.scripis;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

// Each path has one original (or missing marker), then its owners in apply order.
final class History {
    private static final String BASE = "original", EMPTY = "absent";

    private static final String FORMAT = "Scripis-history-v1";

    private static void validate(ZipFile zip) throws IOException {
        if (zip.getEntry(FORMAT) == null) throw new IOException("Format riwayat tidak dikenali.");
    }

    static Set<String> active(File file) throws IOException {
        Set<String> ids = new HashSet<>();
        if (file.exists()) try (ZipFile zip = new ZipFile(file)) {
            validate(zip);
            for (var entry : Collections.list(zip.entries())) {
                if (entry.getName().equals(FORMAT)) continue;
                String owner = owner(entry);
                if (!owner.equals(BASE) && !owner.equals(EMPTY)) ids.add(owner);
            }
        }
        return ids;
    }

    private static String owner(ZipEntry entry) throws IOException {
        int slash = entry.getName().indexOf('/');
        if (slash < 1) throw new IOException("Riwayat rusak.");
        return entry.getName().substring(0, slash);
    }

    static Set<String> prepare(Path root, Path fresh, List<Archive.Item> items,
            ZipFile old, OutputStream next, String id, boolean restore) throws IOException {
        if (!UUID.fromString(id).toString().equals(id)) throw new IOException("ID tidak valid.");
        Map<String, List<ZipEntry>> stacks = new LinkedHashMap<>();
        if (old != null) validate(old);
        if (old != null) for (var e : Collections.list(old.entries())) {
            if (e.getName().equals(FORMAT)) continue;
            String path = e.getName().substring(owner(e).length() + 1);
            stacks.computeIfAbsent(path, k -> new ArrayList<>()).add(e);
        }
        Set<String> changes = new HashSet<>();
        Map<String, String> casing = new HashMap<>();
        for (String path : stacks.keySet()) casing.put(path.toLowerCase(Locale.ROOT), path);
        try (var out = new ZipOutputStream(new BufferedOutputStream(next))) {
            out.setLevel(1);
            writeFile(out, FORMAT, null);
            for (var item : items) {
                if (item.entry() == null) continue;
                String path = item.path();
                if (!path.equals(casing.getOrDefault(path.toLowerCase(Locale.ROOT), path)))
                    throw new IOException("Kapitalisasi jalur berbeda: " + path);
                Path target = root.resolve(path);
                List<ZipEntry> layers = stacks.remove(path);
                if (layers == null) {
                    if (restore) throw new IOException("Cadangan tidak ditemukan.");
                    boolean exists = Files.exists(target, LinkOption.NOFOLLOW_LINKS);
                    writeFile(out, (exists ? BASE : EMPTY) + "/" + path, exists ? target : null);
                } else {
                    ZipEntry top = layers.get(layers.size() - 1);
                    boolean ownsTop = owner(top).equals(id);
                    boolean found = false;
                    List<ZipEntry> kept = new ArrayList<>();
                    for (var layer : layers) {
                        if (owner(layer).equals(id)) found = true;
                        else kept.add(layer);
                    }
                    if (kept.isEmpty() || restore && !found) throw new IOException("Riwayat tidak lengkap.");
                    if (!restore || ownsTop) {
                        if (!matches(old, top, target)) throw new IOException("File berubah di luar Scripis: " + path);
                        if (restore) {
                            ZipEntry previous = kept.get(kept.size() - 1);
                            if (!owner(previous).equals(EMPTY)) {
                                Path file = fresh.resolve(path);
                                Files.createDirectories(file.getParent());
                                try (var output = Files.newOutputStream(file)) { Archive.write(old, previous, output); }
                            }
                        }
                    }
                    if (!restore || kept.size() > 1) copy(old, kept, out);
                    if (restore && !ownsTop) continue;
                }
                if (!restore) writeFile(out, id + "/" + path, fresh.resolve(path));
                changes.add(path);
            }
            for (var untouched : stacks.values()) copy(old, untouched, out);
            out.finish();
            out.flush();
            if (outSize(next) > Backup.LIMIT) throw new IOException("Riwayat melebihi 8 GiB.");
        }
        return changes;
    }

    private static long outSize(OutputStream stream) throws IOException {
        if (stream instanceof FileOutputStream file) {
            file.getFD().sync();
            return file.getChannel().size();
        }
        return 0;
    }

    private static boolean matches(ZipFile zip, ZipEntry entry, Path file) throws IOException {
        if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS) || Files.size(file) != entry.getSize()) return false;
        try (var expected = zip.getInputStream(entry); var current = new DataInputStream(Files.newInputStream(file))) {
            byte[] a = new byte[65536], b = new byte[65536];
            for (int n; (n = expected.read(a)) != -1;) {
                current.readFully(b, 0, n);
                for (int i = 0; i < n; i++) if (a[i] != b[i]) return false;
            }
            return current.read() == -1;
        }
    }

    private static void writeFile(ZipOutputStream out, String name, Path file) throws IOException {
        out.putNextEntry(new ZipEntry(name));
        if (file != null) Files.copy(file, out);
        out.closeEntry();
    }

    private static void copy(ZipFile zip, List<ZipEntry> layers, ZipOutputStream out) throws IOException {
        for (var entry : layers) {
            out.putNextEntry(new ZipEntry(entry.getName()));
            Archive.write(zip, entry, out);
            out.closeEntry();
        }
    }
}
