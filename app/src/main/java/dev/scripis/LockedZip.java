package dev.scripis;

import java.io.*;
import java.util.zip.*;
import net.lingala.zip4j.ZipFile;

final class LockedZip {
    static final class PasswordRequired extends IOException {}

    static void normalize(File source, File output, char[] password) throws IOException {
        try (ZipFile zip = new ZipFile(source)) {
            if (!zip.isEncrypted()) {
                Archive.normalize(source, output);
                return;
            }
            if (password == null) throw new PasswordRequired();
            zip.setPassword(password);
            File plain = File.createTempFile("unlocked-", ".zip", source.getParentFile());
            try {
                long remaining = Archive.LIMIT;
                if (zip.getFileHeaders().size() > 20000) throw new IOException("Terlalu banyak entri.");
                try (var out = new ZipOutputStream(new BufferedOutputStream(new FileOutputStream(plain)))) {
                    for (var header : zip.getFileHeaders()) {
                        out.putNextEntry(new ZipEntry(header.getFileName()));
                        try (var stream = zip.getInputStream(header)) {
                            remaining -= Archive.copy(stream, out, remaining);
                        } catch (net.lingala.zip4j.exception.ZipException e) {
                            throw new PasswordRequired();
                        }
                        out.closeEntry();
                    }
                }
                Archive.normalize(plain, output);
            } finally {
                plain.delete();
            }
        }
    }
}
