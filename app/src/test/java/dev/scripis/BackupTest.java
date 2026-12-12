package dev.scripis;

import org.junit.*;
import org.junit.rules.TemporaryFolder;

import java.io.*;
import java.nio.file.Files;
import java.util.*;
import java.util.zip.*;
import static org.junit.Assert.*;

public class BackupTest {
    @Rule public TemporaryFolder temp = new TemporaryFolder();

    private String script(File directory, String path) throws IOException {
        String id = UUID.randomUUID().toString();
        try (var output = new ZipOutputStream(new FileOutputStream(new File(directory, id + ".zip")))) {
            output.putNextEntry(new ZipEntry(path));
            output.write(new byte[]{0, 1, -1});
            output.closeEntry();
        }
        return id;
    }

    @Test public void roundTripWithSameTitlesAndRepeatRestore() throws Exception {
        File source = temp.newFolder();
        File target = temp.newFolder();
        File zip = temp.newFile();
        Map<String, String> names = new LinkedHashMap<>();
        names.put(script(source, "files/dragon2017/assets/UI/a"), "同名 / Élite");
        names.put(script(source, "files/dragon2017/assets/Art/b"), "同名 / Élite");
        Backup.exportAll(source, names, new FileOutputStream(zip));
        Map<String, String> restored = new HashMap<>();
        assertEquals(2, Backup.restore(zip, target, restored.keySet(), restored::putAll));
        assertEquals(names, restored);
        assertEquals(0, Backup.restore(zip, target, restored.keySet(), restored::putAll));
        for (String id : names.keySet()) {
            assertArrayEquals(Files.readAllBytes(source.toPath().resolve(id + ".zip")),
                    Files.readAllBytes(target.toPath().resolve(id + ".zip")));
        }
    }

    @Test public void invalidSecondPackageDoesNotPublishFirst() throws Exception {
        File source = temp.newFolder();
        File target = temp.newFolder();
        File zip = temp.newFile();
        Map<String, String> names = new LinkedHashMap<>();
        names.put(script(source, "files/a"), "Valid");
        names.put(script(source, "files/../escape"), "Invalid");
        Backup.exportAll(source, names, new FileOutputStream(zip));
        assertThrows(IOException.class, () -> Backup.restore(zip, target, Set.of(), items -> fail()));
        assertEquals(0, target.list().length);
    }

    @Test public void commitFailureCleansUpAndCanBeRetried() throws Exception {
        File source = temp.newFolder();
        File target = temp.newFolder();
        File zip = temp.newFile();
        String id = script(source, "files/a");
        Backup.exportAll(source, Map.of(id, "A"), new FileOutputStream(zip));
        assertThrows(IOException.class, () -> Backup.restore(zip, target, Set.of(), items -> {
            throw new IOException("Storage failure");
        }));
        assertEquals(0, target.list().length);
        assertEquals(1, Backup.restore(zip, target, Set.of(), items -> assertEquals("A", items.get(id))));
    }
}
