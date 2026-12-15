package dev.scripis;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.zip.*;

// Each path has one original (or missing marker), then its owners in apply order.
final class History {
    private static final String BASE = "original", EMPTY = "absent";

    private static final String FORMAT = "Scripis-history-v2", REF = "ref-";
    interface CollectionSource { InputStream open(String id) throws IOException; }

    private static boolean marker(String name) {
        return name.equals(FORMAT) || name.equals("Scripis-history-v1");
    }

    private static void validate(ZipFile zip) throws IOException {
        if (zip.getEntry(FORMAT) == null && zip.getEntry("Scripis-history-v1") == null) throw new IOException("Format riwayat tidak dikenali.");
    }

    static Set<String> active(File file) throws IOException {
        Set<String> ids = new HashSet<>();
        if (file.exists()) try (ZipFile zip = new ZipFile(file)) {
            validate(zip);
            for (var entry : Collections.list(zip.entries())) {
                if (marker(entry.getName())) continue;
                String owner = owner(entry);
                if (!owner.equals(BASE) && !owner.equals(EMPTY)) ids.add(owner);
            }
        }
        return ids;
    }

    private static String owner(ZipEntry entry) throws IOException {
        int slash = entry.getName().indexOf('/');
        if (slash < 1) throw new IOException("Riwayat rusak.");
        String key = entry.getName().substring(0, slash);
        return key.startsWith(REF) ? key.substring(REF.length()) : key;
    }

    static Set<String> prepare(Path root, Path fresh, List<Archive.Item> items,
            ZipFile old, OutputStream next, String id, boolean restore, CollectionSource source) throws IOException {
        if (!UUID.fromString(id).toString().equals(id)) throw new IOException("ID tidak valid.");
        Map<String, List<ZipEntry>> stacks = new LinkedHashMap<>();
        if (old != null) validate(old);
        if (old != null) for (var e : Collections.list(old.entries())) {
            if (marker(e.getName())) continue;
            String path = e.getName().substring(e.getName().indexOf('/') + 1);
            stacks.computeIfAbsent(path, k -> new ArrayList<>()).add(e);
        }
        Map<String, Map<String, ZipEntry>> needed = new HashMap<>();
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
                    writeFile(out, EMPTY + "/" + path, null);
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
                    if (!restore || kept.size() > 1) copy(old, kept, out);
                    if (restore) {
                        // Forget this owner even when the game replaced or removed its file.
                        // Only undo bytes still owned by the selected script.
                        if (!ownsTop || Files.notExists(target, LinkOption.NOFOLLOW_LINKS)) continue;
                        if (!Files.isRegularFile(target, LinkOption.NOFOLLOW_LINKS))
                            throw new IOException("File tidak dapat diperiksa: " + path);
                        if (!matches(old, top, target)) continue;
                        ZipEntry previous = kept.get(kept.size() - 1);
                        if (previous.getName().startsWith(REF)) {
                            needed.computeIfAbsent(owner(previous), k -> new HashMap<>()).put(path, previous);
                        } else if (!owner(previous).equals(EMPTY)) {
                            Path file = fresh.resolve(path);
                            Files.createDirectories(file.getParent());
                            try (var output = Files.newOutputStream(file)) { Archive.write(old, previous, output); }
                        }
                    }
                }
                if (!restore) {
                    out.putNextEntry(new ZipEntry(REF + id + "/" + path));
                    out.write(digest(fresh.resolve(path)));
                    out.closeEntry();
                }
                changes.add(path);
            }
            for (var untouched : stacks.values()) copy(old, untouched, out);
            out.finish();
            out.flush();
            if (outSize(next) > Backup.LIMIT) throw new IOException("Riwayat melebihi 8 GiB.");
        }
        // Read each overlapping package once, before touching any game file.
        for (var group : needed.entrySet()) {
            var paths = group.getValue();
            long remaining = Archive.LIMIT;
            try (var input = new ZipInputStream(new BufferedInputStream(source.open(group.getKey())))) {
                for (ZipEntry e; !paths.isEmpty() && (e = input.getNextEntry()) != null;) {
                    var expected = paths.remove(e.getName());
                    if (expected == null) continue;
                    Path file = fresh.resolve(e.getName());
                    Files.createDirectories(file.getParent());
                    try (var output = Files.newOutputStream(file)) {
                        remaining -= Archive.copy(input, output, remaining);
                    }
                    if (!matches(old, expected, file)) throw new IOException("Isi ZIP aktif berubah.");
                }
            }
            if (!paths.isEmpty()) throw new IOException("ZIP script aktif tidak lengkap.");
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

    private static byte[] digest(Path file) throws IOException {
        try {
            var sha = MessageDigest.getInstance("SHA-256");
            try (var in = Files.newInputStream(file)) {
                byte[] buffer = new byte[65536];
                for (int n; (n = in.read(buffer)) != -1;) sha.update(buffer, 0, n);
            }
            return sha.digest();
        } catch (NoSuchAlgorithmException e) { throw new AssertionError(e); }
    }

    private static boolean matches(ZipFile zip, ZipEntry entry, Path file) throws IOException {
        if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) return false;
        if (entry.getName().startsWith(REF)) {
            if (entry.getSize() != 32) throw new IOException("Riwayat rusak.");
            var hash = new ByteArrayOutputStream(32);
            Archive.write(zip, entry, hash);
            return MessageDigest.isEqual(hash.toByteArray(), digest(file));
        }
        if (Files.size(file) != entry.getSize()) return false;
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
