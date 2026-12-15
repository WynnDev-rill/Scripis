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
        var bytes = new ByteArrayOutputStream();
        try (var zip = new ZipOutputStream(bytes)) {
            for (String path : List.of("shared", id)) {
                zip.putNextEntry(new ZipEntry("files/" + path));
                zip.write(id.getBytes());
                zip.closeEntry();
            }
        }
        runPackage(id, undo, commit, bytes.toByteArray());
    }

    void runPackage(String id, boolean undo, boolean commit, byte[] data) throws IOException {
        File next = folder.newFile();
        packages.put(id, data);
        try (var before = history.exists() ? new FileInputStream(history) : null;
             var out = new FileOutputStream(next)) {
            InstallService.install(new ByteArrayInputStream(data), root, before, out, id, undo,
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

    @Test public void wrappedPackagesInstallAndReapplyAfterGameUpdate() throws Exception {
        String asset = "Art/android/zzp1_b/zzp1_buff_exposure_add.unity3d";
        Path target = root.resolve("files/dragon2017/assets/" + asset);
        for (String prefix : List.of("", "file/", "files/", "dragon2017/", "assets/",
                "files/dragon2017/assets/", "Subfolder/file/assets/")) {
            File source = folder.newFile(), normalized = folder.newFile();
            try (var zip = new ZipOutputStream(new FileOutputStream(source))) {
                for (String path : List.of(asset, "Audio/sound", "UI/icon")) {
                    zip.putNextEntry(new ZipEntry("Nama paket/" + prefix + path));
                    zip.write(path.getBytes());
                }
            }
            LockedZip.normalize(source, normalized, null);
            byte[] data = Files.readAllBytes(normalized.toPath());
            runPackage(a, false, true, data);
            assertEquals(asset, new String(Files.readAllBytes(target)));
            Files.write(target, "game update".getBytes());
            runPackage(a, false, true, data);
            assertEquals(asset, new String(Files.readAllBytes(target)));
            assertTrue(Files.exists(root.resolve("files/dragon2017/assets/UI/icon")));
            assertTrue(Files.exists(root.resolve("files/dragon2017/assets/Audio/sound")));
            runPackage(a, true, true, data);
            assertFalse(Files.exists(target));
        }
    }

    @Test public void changedFileRollbackAndOverlay() throws Exception {
        change(a, false, true);
        Files.write(shared, "game update".getBytes());
        assertThrows(IOException.class, () -> change(b, false, false));
        assertEquals("game update", new String(Files.readAllBytes(shared)));
        assertEquals(Set.of(a), History.active(history));
        change(b, false, true);
        assertEquals(b, new String(Files.readAllBytes(shared)));
        change(b, true, true);
        assertEquals(a, new String(Files.readAllBytes(shared)));
        Files.delete(shared);
        change(a, false, true);
        assertEquals(a, new String(Files.readAllBytes(shared)));
    }

    @Test public void detachKeepsExternalChangesAndRemovesMatchingFiles() throws Exception {
        change(a, false, true);
        Files.write(shared, "changed".getBytes());
        change(a, true, true);
        assertEquals("changed", new String(Files.readAllBytes(shared)));
        assertFalse(Files.exists(shared.resolveSibling(a)));
        assertTrue(History.active(history).isEmpty());
    }

    @Test public void detachAfterGameRemovedFilesClearsStatus() throws Exception {
        change(a, false, true);
        Files.delete(shared);
        Files.delete(shared.resolveSibling(a));
        change(a, true, true);
        assertFalse(Files.exists(shared));
        assertTrue(History.active(history).isEmpty());
    }

    @Test public void externalChangeSurvivesBothOverlappingDetaches() throws Exception {
        change(a, false, true);
        change(b, false, true);
        Files.write(shared, "new game resource".getBytes());
        change(b, true, true);
        assertEquals(Set.of(a), History.active(history));
        assertEquals("new game resource", new String(Files.readAllBytes(shared)));
        change(a, true, true);
        assertTrue(History.active(history).isEmpty());
        assertEquals("new game resource", new String(Files.readAllBytes(shared)));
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
