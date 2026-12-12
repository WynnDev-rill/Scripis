package dev.scripis;

import java.io.*;
import java.nio.file.Files;
import java.util.*;
import java.util.zip.*;

final class Backup {
    static final long LIMIT = 8L << 30;
    private static final long PACKAGE_LIMIT = Archive.LIMIT + (32L << 20);
    private static final String FORMAT = "Scripis/1";

    static void exportAll(File directory, Map<String, ?> library, OutputStream destination) throws IOException {
        if (library.isEmpty()) throw new IOException("Belum ada script.");
        if (library.size() > 20000) throw new IOException("Maksimum 20.000 script per cadangan.");
        try (ZipOutputStream zip = new ZipOutputStream(new BufferedOutputStream(destination))) {
            zip.setLevel(Deflater.NO_COMPRESSION);
            long remaining = LIMIT;
            for (var item : library.entrySet()) {
                String name = item.getKey() + ".zip";
                ZipEntry entry = new ZipEntry(name);
                entry.setComment(item.getValue().toString());
                zip.putNextEntry(entry);
                try (var input = new FileInputStream(new File(directory, name))) {
                    remaining -= Archive.copy(input, zip, Math.min(remaining, PACKAGE_LIMIT));
                }
                zip.closeEntry();
            }
            zip.setComment(FORMAT);
        }
    }

    interface Publisher {
        void publish(Map<String, String> names) throws IOException;
    }

    static int restore(File source, File directory, Set<String> existing, Publisher publisher) throws IOException {
        Map<String, String> names = new LinkedHashMap<>();
        Set<String> seen = new HashSet<>();
        List<File> created = new ArrayList<>();
        boolean committed = false;
        try {
            try (ZipFile zip = new ZipFile(source)) {
                if (!FORMAT.equals(zip.getComment()) || zip.size() == 0 || zip.size() > 20000) {
                    throw new IOException("Pilih ZIP cadangan Scripis yang lengkap.");
                }
                long remaining = LIMIT;
                for (ZipEntry entry : Collections.list(zip.entries())) {
                    String name = entry.getName();
                    String title = entry.getComment();
                    if (!name.matches("[a-f0-9]{8}(-[a-f0-9]{4}){3}-[a-f0-9]{12}\\.zip")
                            || !seen.add(name) || title == null || title.trim().isEmpty() || title.length() > 100
                            || entry.getSize() < 0 || entry.getSize() > Math.min(remaining, PACKAGE_LIMIT)) {
                        throw new IOException("Entri cadangan tidak valid.");
                    }
                    remaining -= entry.getSize();
                    String id = name.substring(0, name.length() - 4);
                    File target = new File(directory, name);
                    if (existing.contains(id) && target.isFile()) continue;
                    if (!target.createNewFile()) throw new IOException("File tujuan sudah ada.");
                    created.add(target);
                    try (var out = new FileOutputStream(target)) {
                        Archive.write(zip, entry, out);
                    }
                    try (ZipFile script = new ZipFile(target)) {
                        for (var item : Archive.inspect(script, true)) {
                            Archive.write(script, item.entry(), DISCARD);
                        }
                    }
                    names.put(id, title);
                }
            }
            publisher.publish(names);
            committed = true;
            return names.size();
        } finally {
            if (!committed) for (File file : created) Files.deleteIfExists(file.toPath());
        }
    }

    private static final OutputStream DISCARD = new OutputStream() {
        @Override public void write(int value) {}
        @Override public void write(byte[] bytes, int start, int length) {}
    };
}
