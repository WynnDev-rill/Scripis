package dev.scripis;

import java.io.*;
import java.util.*;
import java.util.zip.*;

final class Archive {
    static final String GAME = "com.mobile.legends";
    static final long LIMIT = 512L * 1024 * 1024;
    private static final int ENTRIES = 20_000;

    record Item(String path, ZipEntry entry) {}
    private static final String[] SCAFFOLD = {"files", "dragon2017", "assets"};
    private static final String ASSETS = "files/dragon2017/assets/";
    private static final Set<String> CATEGORIES = Set.of("Art", "UI", "Audio", "AstcInPack");

    private record Location(String wrapper, String path) {}

    static void normalize(File input, File output) throws IOException {
        try (ZipFile zip = new ZipFile(input);
             ZipOutputStream result = new ZipOutputStream(new FileOutputStream(output))) {
            for (Item item : inspect(zip, false)) {
                result.putNextEntry(new ZipEntry(item.path()));
                write(zip, item.entry(), result);
                result.closeEntry();
            }
        }
    }

    static List<Item> inspect(ZipFile zip, boolean normalized) throws IOException {
        Map<String, ZipEntry> entries = new TreeMap<>();
        Set<String> inputNames = new HashSet<>();
        List<String> directories = new ArrayList<>();
        Set<String> ancestors = new HashSet<>();
        String wrapper = null;
        boolean assetPackage = false;
        boolean unmapped = false;
        long total = 0;
        if (zip.size() > ENTRIES) throw new IOException("Terlalu banyak entri ZIP.");
        for (ZipEntry entry : Collections.list(zip.entries())) {
            String name = safeName(entry.getName());
            // Finder may mirror the category tree in hidden AppleDouble sidecars.
            if (!normalized && (name.equals(".DS_Store") || name.endsWith("/.DS_Store")
                    || (name.equals("__MACOSX") || name.startsWith("__MACOSX/"))
                    && (entry.isDirectory() || name.substring(name.lastIndexOf('/') + 1).startsWith("._")))) {
                continue;
            }
            if (!inputNames.add(name.toLowerCase(Locale.ROOT))) {
                throw new IOException("Nama entri ZIP bertabrakan.");
            }
            if (entry.isDirectory()) {
                directories.add(name);
                continue;
            }
            long size = entry.getSize();
            if (size < 0 || size > LIMIT - total) throw new IOException("Isi ZIP melebihi 512 MiB.");
            total += size;
            Location location = locate(name, normalized);
            if (location == null) {
                // An optional sibling may appear before the first asset.
                unmapped = true;
                continue;
            }
            if (wrapper != null && !wrapper.equals(location.wrapper())) {
                throw new IOException("ZIP memiliki lebih dari satu direktori tujuan. Periksa " + name + ".");
            }
            wrapper = location.wrapper();
            for (int slash = name.lastIndexOf('/'); slash >= 0; slash = name.lastIndexOf('/', slash - 1)) {
                if (!ancestors.add(name.substring(0, slash))) break;
            }
            assetPackage |= location.path().startsWith(ASSETS);
            if (entries.putIfAbsent(location.path(), entry) != null) {
                throw new IOException("Dua file ZIP menuju jalur yang sama.");
            }
        }
        boolean allowExtras = !normalized && assetPackage;
        if (unmapped && !allowExtras) {
            throw new IOException("Tujuan file ZIP tidak dikenali. Cari folder files, dragon2017, assets, Art, UI, Audio, atau AstcInPack.");
        }
        if (entries.isEmpty()) throw new IOException("ZIP tidak memiliki file script.");
        for (String directory : directories) {
            Location location = locate(directory + "/", normalized);
            if (location != null && wrapper.equals(location.wrapper())) {
                entries.putIfAbsent(location.path(), null);
            } else if (!ancestors.contains(directory) && !(allowExtras && location == null)) {
                throw new IOException("Tujuan folder ZIP tidak dikenali.");
            }
        }
        if (!normalized && assetPackage) {
            for (String category : CATEGORIES) {
                if (!category.equals("AstcInPack")) entries.putIfAbsent(ASSETS + category + "/", null);
            }
        }
        Map<String, String> paths = new HashMap<>();
        for (String path : new ArrayList<>(entries.keySet())) {
            register(paths, path);
            int end = path.endsWith("/") ? path.length() - 1 : path.length();
            for (int slash = path.lastIndexOf('/', end - 1); slash >= 0;
                 slash = path.lastIndexOf('/', slash - 1)) {
                String parent = path.substring(0, slash + 1);
                register(paths, parent);
                entries.putIfAbsent(parent, null);
            }
        }
        if (entries.size() > ENTRIES) throw new IOException("Terlalu banyak entri ZIP.");
        List<Item> result = new ArrayList<>();
        entries.forEach((path, entry) -> result.add(new Item(path, entry)));
        return result;
    }

    private static Location locate(String path, boolean normalized) {
        if (normalized) return path.startsWith("files/") ? new Location("", path) : null;
        // A category at the root owns its entire subtree, even if a child
        // happens to contain a second game-like path.
        int first = path.indexOf('/');
        if (first > 0) {
            String root = path.substring(0, first).trim();
            for (String category : CATEGORIES) {
                if (category.equalsIgnoreCase(root)) return new Location("", ASSETS + category + path.substring(first));
            }
        }
        String directWrapper = null;
        if (path.startsWith("files/")) {
            directWrapper = "";
        } else {
            int game = ("/" + path).indexOf("/" + GAME + "/files/");
            if (game >= 0) directWrapper = path.substring(0, game + GAME.length() + 1);
        }
        int start = directWrapper == null ? 0 : directWrapper.length();
        int cursor = start;
        int deepest = -1;
        int seen = 0;
        while (cursor < path.length()) {
            int slash = path.indexOf('/', cursor);
            if (slash < 0) break;
            String folder = path.substring(cursor, slash);
            // Only canonicalize the scaffold. Everything below a category is payload.
            for (String category : CATEGORIES) {
                if (category.equalsIgnoreCase(folder)) {
                    return new Location(path.substring(0, start), ASSETS + category + path.substring(slash));
                }
            }
            int level = switch (folder.toLowerCase(Locale.ROOT)) {
                case "file" -> deepest < 0 ? 0 : -1;
                case "files" -> 0;
                case "dragon2017" -> 1;
                case "assets" -> 2;
                default -> -1;
            };
            if (level >= 0) {
                if ((seen & (1 << level)) != 0) break;
                seen |= 1 << level;
                deepest = Math.max(deepest, level);
            } else if (deepest < 0 && directWrapper == null) {
                start = slash + 1;
            } else {
                break;
            }
            cursor = slash + 1;
        }
        if (deepest >= 0) {
            String parent = String.join("/", Arrays.copyOf(SCAFFOLD, deepest + 1)) + "/";
            return new Location(path.substring(0, start), parent + path.substring(cursor));
        }
        return directWrapper == null ? null : new Location(directWrapper, path.substring(directWrapper.length()));
    }

    private static void register(Map<String, String> paths, String path) throws IOException {
        String name = path.endsWith("/") ? path.substring(0, path.length() - 1) : path;
        String previous = paths.putIfAbsent(name.toLowerCase(Locale.ROOT), path);
        if (previous != null && !previous.equals(path)) {
            throw new IOException("File atau folder ZIP bertabrakan di " + name + ".");
        }
    }

    private static String safeName(String path) throws IOException {
        if (path.endsWith("/")) path = path.substring(0, path.length() - 1);
        if (path.length() > 1024 || path.contains("\\") || path.contains(":")
                || path.chars().anyMatch(Character::isISOControl)) {
            throw new IOException("Nama entri ZIP tidak aman.");
        }
        for (String part : path.split("/", -1)) {
            if (part.isEmpty() || part.equals(".") || part.equals("..")) {
                throw new IOException("Jalur ZIP tidak aman.");
            }
        }
        return path;
    }

    static void write(ZipFile zip, ZipEntry entry, OutputStream output) throws IOException {
        if (entry == null) return;
        CRC32 crc = new CRC32();
        try (InputStream stream = new CheckedInputStream(zip.getInputStream(entry), crc)) {
            long count = copy(stream, output, entry.getSize());
            if (count != entry.getSize() || crc.getValue() != entry.getCrc()) {
                throw new IOException("Isi ZIP rusak.");
            }
        }
    }

    static long copy(InputStream input, OutputStream output, long limit) throws IOException {
        long total = 0;
        byte[] buffer = new byte[64 * 1024];
        for (int count; (count = input.read(buffer)) != -1;) {
            total += count;
            if (total > limit) throw new IOException("Ukuran paket melebihi batas.");
            output.write(buffer, 0, count);
        }
        return total;
    }
}
