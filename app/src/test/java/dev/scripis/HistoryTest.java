package dev.scripis;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import org.junit.*;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.*;

public class HistoryTest {
    @Rule public TemporaryFolder folder = new TemporaryFolder();
    final String a = UUID.randomUUID().toString(), b = UUID.randomUUID().toString();
    Path root, shared;
    File history;
    final Map<String, byte[]> packages = new HashMap<>();

    @Before public void setup() throws IOException {
        root = folder.newFolder().toPath();
        shared = Files.createDirectory(root.resolve("files")).resolve("shared");
        Files.write(shared, "original".getBytes());
        history = new File(folder.getRoot(), "history.zip");
    }

    void change(String id, boolean undo, boolean commit) throws IOException {
        File next = folder.newFile();
        var bytes = new ByteArrayOutputStream();
        try (var zip = new ZipOutputStream(bytes)) {
            for (String path : List.of("shared", id)) {
                zip.putNextEntry(new ZipEntry("files/" + path));
                zip.write(id.getBytes());
                zip.closeEntry();
            }
        }
        packages.put(id, bytes.toByteArray());
        try (var before = history.exists() ? new FileInputStream(history) : null;
             var out = new FileOutputStream(next)) {
            InstallService.install(new ByteArrayInputStream(bytes.toByteArray()), root, before, out, id, undo,
                    owner -> new ByteArrayInputStream(packages.get(owner)),
                    () -> commit && next.renameTo(history));
        }
    }

    @Test public void undoOlderPreservesNewerAndRemovesOnlyOwnFiles() throws Exception {
        change(a, false, true);
        change(b, false, true);
        change(a, true, true);
        assertEquals(Set.of(b), History.active(history));
        assertEquals(b, new String(Files.readAllBytes(shared)));
        assertFalse(Files.exists(shared.resolveSibling(a)));
        assertEquals(b, new String(Files.readAllBytes(shared.resolveSibling(b))));
        change(b, true, true);
        assertFalse(Files.exists(shared));
        assertTrue(History.active(history).isEmpty());
    }

    @Test public void reapplyMovesOwnerToTopWithoutLosingOriginal() throws Exception {
        change(a, false, true);
        change(b, false, true);
        change(a, false, true);
        assertEquals(a, new String(Files.readAllBytes(shared)));
        change(a, true, true);
        assertEquals(b, new String(Files.readAllBytes(shared)));
        change(b, true, true);
        assertFalse(Files.exists(shared));
    }

    @Test public void newHistoryContainsOnlyMetadata() throws Exception {
        change(a, false, true);
        try (var zip = new ZipFile(history)) {
            assertNull(zip.getEntry("original/files/shared"));
            assertNull(zip.getEntry(a + "/files/shared"));
            assertEquals(32, zip.getEntry("ref-" + a + "/files/shared").getSize());
        }
    }

    @Test public void damagedLowerPackageDoesNotDeleteTop() throws Exception {
        change(a, false, true);
        change(b, false, true);
        packages.put(a, new byte[0]);
        assertThrows(IOException.class, () -> change(b, true, true));
        assertEquals(b, new String(Files.readAllBytes(shared)));
        assertEquals(Set.of(a,b), History.active(history));
    }

    @Test public void legacyOriginalSurvivesNewOverlay() throws Exception {
        try (var zip = new ZipOutputStream(new FileOutputStream(history))) {
            zip.putNextEntry(new ZipEntry("Scripis-history-v1"));
            zip.putNextEntry(new ZipEntry("original/files/shared"));
            zip.write("original".getBytes());
            zip.putNextEntry(new ZipEntry("absent/files/" + a));
            for (String name : List.of("shared", a)) {
                zip.putNextEntry(new ZipEntry(a + "/files/" + name));
                zip.write(a.getBytes());
                Files.write(shared.resolveSibling(name), a.getBytes());
            }
        }
        change(b, false, true);
        change(a, true, true);
        change(b, true, true);
        assertEquals("original", new String(Files.readAllBytes(shared)));
    }

    @Test public void externalChangesStopRestore() throws Exception {
        change(a, false, true);
        Files.write(shared, "changed".getBytes());
        assertThrows(IOException.class, () -> change(a, true, true));
        assertEquals("changed", new String(Files.readAllBytes(shared)));
        assertTrue(Files.exists(shared.resolveSibling(a)));
        assertEquals(Set.of(a), History.active(history));
    }

    @Test public void failedPublishRollsBackBothDirections() throws Exception {
        assertThrows(IOException.class, () -> change(a, false, false));
        assertEquals("original", new String(Files.readAllBytes(shared)));
        assertFalse(Files.exists(shared.resolveSibling(a)));
        change(a, false, true);
        assertThrows(IOException.class, () -> change(a, true, false));
        assertEquals(a, new String(Files.readAllBytes(shared)));
        assertEquals(a, new String(Files.readAllBytes(shared.resolveSibling(a))));
        assertEquals(Set.of(a), History.active(history));
    }
}
