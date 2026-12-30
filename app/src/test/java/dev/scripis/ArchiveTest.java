package dev.scripis;

import org.junit.*;
import org.junit.rules.TemporaryFolder;

import java.io.*;
import java.nio.file.Files;
import static java.nio.charset.StandardCharsets.UTF_8;
import java.util.zip.*;
import static org.junit.Assert.*;

public class ArchiveTest {
    @Rule public TemporaryFolder temp = new TemporaryFolder();

    @Test public void normalizesWrapperAddsFoldersAndPreservesBytes() throws Exception {
        File input = archive("Example/Android/data/com.mobile.legends/files/Resources/file.bin");
        byte[] before = Files.readAllBytes(input.toPath());
        File normalized = temp.newFile();
        Archive.normalize(input, normalized);
        assertArrayEquals(before, Files.readAllBytes(input.toPath()));
        try (ZipFile zip = new ZipFile(normalized)) {
            assertNotNull(zip.getEntry("files/"));
            assertNotNull(zip.getEntry("files/Resources/"));
            assertArrayEquals(new byte[]{0, (byte) 255, 42}, zip.getInputStream(
                    zip.getEntry("files/Resources/file.bin")).readAllBytes());
        }
    }

    @Test public void normalizesDragon2017AssetsWithoutChangingPayload() throws Exception {
        for (String root : new String[]{"files/", "Contoh/files/", "Contoh/", ""}) {
            String assets = root + "dragon2017/assets/";
            File input = archive(assets + "Art/a", assets + "UI/b", assets + "Audio/c");
            byte[] before = Files.readAllBytes(input.toPath());
            File normalized = temp.newFile();
            Archive.normalize(input, normalized);
            assertArrayEquals(before, Files.readAllBytes(input.toPath()));
            try (ZipFile zip = new ZipFile(normalized)) {
                String base = "files/dragon2017/assets/";
                assertNotNull(zip.getEntry("files/"));
                assertNotNull(zip.getEntry(base));
                for (String asset : new String[]{"Art/a", "UI/b", "Audio/c"}) {
                    assertArrayEquals(new byte[]{0, (byte) 255, 42},
                            zip.getInputStream(zip.getEntry(base + asset)).readAllBytes());
                }
            }
        }
    }

    @Test public void repairsMissingParentsAndInstallsOneCategory() throws Exception {
        String base = "files/dragon2017/assets/";
        for (String path : new String[]{"Art/item.bin", "Folder/files/assets/Art/item.bin",
                "com.mobile.legends/files/Art/item.bin", "dragon2017/Art/item.bin",
                "assets/dragon2017/Art/item.bin"}) {
            File input = archive(path);
            byte[] original = Files.readAllBytes(input.toPath());
            File normalized = temp.newFile();
            Archive.normalize(input, normalized);
            assertArrayEquals(original, Files.readAllBytes(input.toPath()));
            var target = temp.newFolder().toPath();
            try (var stream = new FileInputStream(normalized)) { InstallService.install(stream, target); }
            assertArrayEquals(new byte[]{0, (byte) 255, 42},
                    Files.readAllBytes(target.resolve(base + "Art/item.bin")));
            assertTrue(Files.isDirectory(target.resolve(base + "UI")));
            assertTrue(Files.isDirectory(target.resolve(base + "Audio")));
        }
    }

    @Test public void repairsEachCategoryIndependentlyAndPreservesUnclassifiedAssetPaths() throws Exception {
        File normalized = temp.newFile();
        Archive.normalize(archive("Sample/Art/a", "Sample/assets/UI/b",
                "Sample/files/Audio/c", "Sample/dragon2017/assets/other.bin"), normalized);
        try (ZipFile zip = new ZipFile(normalized)) {
            String base = "files/dragon2017/assets/";
            for (String path : new String[]{"Art/a", "UI/b", "Audio/c", "other.bin"}) {
                assertNotNull(zip.getEntry(base + path));
            }
        }
    }

    @Test public void refusesUnknownTraversalAmbiguousAndCollidingPaths() throws Exception {
        rejects("unknown/file.bin");
        rejects("files/../escape");
        rejects("files/a", "wrapper/com.mobile.legends/files/b");
        rejects("files/a", "files/a/b");
        rejects("files/A/file", "files/a/another");
        rejects("Art/a", "files/Art/a");
        rejects("first/Art/a", "second/UI/b");
        rejects("Audio/../escape");
    }

    @Test public void appliesOnlyPackagePathsAndReplacesExistingFile() throws Exception {
        File zip = archive("files/new", "files/existing");
        var target = temp.newFolder().toPath();
        var files = Files.createDirectory(target.resolve("files"));
        Files.write(files.resolve("existing"), "old".getBytes(UTF_8));
        Files.write(files.resolve("untouched"), "keep".getBytes(UTF_8));
        try (var input = new FileInputStream(zip)) { InstallService.install(input, target); }
        assertArrayEquals(new byte[]{0, (byte) 255, 42}, Files.readAllBytes(files.resolve("existing")));
        assertTrue(Files.isRegularFile(files.resolve("new")));
        assertEquals("keep", new String(Files.readAllBytes(files.resolve("untouched")), UTF_8));
    }

    @Test public void leavesExistingFilesAloneOnTargetConflict() throws Exception {
        File zip = archive("files/a", "files/z");
        var target = temp.newFolder().toPath();
        var files = Files.createDirectory(target.resolve("files"));
        Files.write(files.resolve("a"), "old".getBytes(UTF_8));
        Files.createDirectory(files.resolve("z"));
        try (var input = new FileInputStream(zip)) {
            assertThrows(IOException.class, () -> InstallService.install(input, target));
        }
        assertEquals("old", new String(Files.readAllBytes(files.resolve("a")), UTF_8));
    }

    @Test public void importsNamedLayersWithExplicitDirectoriesAndMixedCase() throws Exception {
        String root = "nama isuwhwj/Paket 01/";
        for (String prefix : new String[]{"files/dragon2017/assets/", "File/Dragon2017/Assets/",
                "ASSETS/", "", "files/ASSETS/"}) {
            String path = root + prefix;
            var names = new java.util.ArrayList<String>();
            for (int i = 0; i < path.length(); i++) {
                if (path.charAt(i) == '/') names.add(path.substring(0, i + 1));
            }
            names.addAll(java.util.List.of(path + "art/", path + "art/Skin/UI/a",
                    path + "ui/b", path + "audio/c"));
            File input = archive(names.toArray(String[]::new));
            byte[] before = Files.readAllBytes(input.toPath());
            File output = temp.newFile();
            LockedZip.normalize(input, output, null);
            assertArrayEquals(before, Files.readAllBytes(input.toPath()));
            try (var zip = new ZipFile(output)) {
                Archive.inspect(zip, true);
                for (String tail : new String[]{"Art/Skin/UI/a", "UI/b", "Audio/c"}) {
                    assertArrayEquals(new byte[]{0, (byte) 255, 42}, zip.getInputStream(
                            zip.getEntry("files/dragon2017/assets/" + tail)).readAllBytes());
                }
            }
        }
    }

    @Test public void importsThreeRootCategoriesThroughInstall() throws Exception {
        checkRoot("Art/hero/a", "Audio/sound/b", "UI/icon/c");
    }

    @Test public void preservesOptionalAstcInPackAcrossSupportedLayouts() throws Exception {
        String base = "files/dragon2017/assets/";
        for (String prefix : new String[]{"", "Paket/", "Paket/assets/",
                "Paket/File/Dragon2017/Assets/", "Android/data/com.mobile.legends/files/dragon2017/assets/"}) {
            File input = archive(prefix + "AstcInPack/", prefix + "AstcInPack/Art/texture.bin",
                    prefix + "Art/skin.bin", prefix + "Audio/sound.bin", prefix + "UI/icon.bin");
            byte[] original = Files.readAllBytes(input.toPath());
            File normalized = temp.newFile();
            LockedZip.normalize(input, normalized, null);
            assertArrayEquals(original, Files.readAllBytes(input.toPath()));
            try (var zip = new ZipFile(normalized)) {
                Archive.inspect(zip, true);
                assertEquals(4, zip.stream().filter(e -> !e.isDirectory()).count());
                assertArrayEquals(new byte[]{0, (byte) 255, 42},
                        zip.getInputStream(zip.getEntry(base + "AstcInPack/Art/texture.bin")).readAllBytes());
                var folders = zip.stream().map(ZipEntry::getName).filter(n -> n.matches(
                        base + "(Art|AstcInPack|Audio|UI)/")).toList();
                assertEquals(java.util.List.of(base + "Art/", base + "AstcInPack/",
                        base + "Audio/", base + "UI/"), folders);
            }
            var target = temp.newFolder().toPath();
            try (var stream = new FileInputStream(normalized)) { InstallService.install(stream, target); }
            assertArrayEquals(new byte[]{0, (byte) 255, 42},
                    Files.readAllBytes(target.resolve(base + "AstcInPack/Art/texture.bin")));
        }
    }

    @Test public void keepsAstcInPackOptionalAndValidatesItsPaths() throws Exception {
        String base = "files/dragon2017/assets/";
        for (String[] paths : new String[][]{
                {"Art/a"}, {"Art/a", "AstcInPack/"}, {"astcinpack/texture.bin"}}) {
            File output = temp.newFile();
            Archive.normalize(archive(paths), output);
            try (var zip = new ZipFile(output)) {
                if (paths.length == 1 && paths[0].equals("Art/a")) {
                    assertNull(zip.getEntry(base + "AstcInPack/"));
                } else {
                    assertNotNull(zip.getEntry(base + "AstcInPack/"));
                    if (paths[0].startsWith("astcinpack")) {
                        assertNotNull(zip.getEntry(base + "AstcInPack/texture.bin"));
                    }
                }
            }
        }
        rejects("Art/a", "AstcInPack/../escape");
        rejects("AstcInPack/a", "Other/Art/b");
        rejects("AstcInPack/a", "AstcInPack/a/b");
    }

    @Test public void nestedGamePathCannotOverrideCategory() throws Exception {
        checkRoot("Art/com.mobile.legends/files/a", "Audio/b", "UI/c");
    }

    @Test public void ignoresFinderSidecarsWithoutCreatingSecondRoot() throws Exception {
        checkRoot("Art/a", "Audio/b", "UI/c", "__MACOSX/", "__MACOSX/Art/",
                "__MACOSX/Art/._a", ".DS_Store");
    }

    private void checkRoot(String art, String audio, String ui, String... extras) throws Exception {
        var paths = new java.util.ArrayList<>(java.util.List.of("Art/", "Audio/", "UI/", art, audio, ui));
        paths.addAll(java.util.List.of(extras));
        File input = archive(paths.toArray(String[]::new));
        byte[] original = Files.readAllBytes(input.toPath());
        File output = temp.newFile();
        LockedZip.normalize(input, output, null);
        assertArrayEquals(original, Files.readAllBytes(input.toPath()));
        try (var zip = new ZipFile(output)) {
            assertEquals(3, zip.stream().filter(e -> !e.isDirectory()).count());
        }
        var target = temp.newFolder().toPath();
        try (var stream = new FileInputStream(output)) { InstallService.install(stream, target); }
        for (String file : new String[]{art, audio, ui}) {
            assertArrayEquals(new byte[]{0, (byte) 255, 42},
                    Files.readAllBytes(target.resolve("files/dragon2017/assets/" + file)));
        }
    }

    @Test public void ignoresUnmappedFourthFolderAndEmptySiblings() throws Exception {
        checkRoot("Art/a", "Audio/b", "UI/c", "Bonus/", "Bonus/info.txt", "Kosong/");
        rejects("Art/a", "Bonus/../escape");
        rejects("Bonus/info.txt", "Kosong/");
    }

    @Test public void acceptsExtrasBeforeWrappedCategoriesAndKeepsExplicitDestinations() throws Exception {
        for (String root : new String[]{"Paket/", ""}) {
            File source = archive("Catatan/baca.txt", root + "Bonus/", root + "Bonus/info.txt",
                    root + "files/Resources/x", root + "dragon2017/Extra/y",
                    root + "assets/Other/z", root + "Art/a", root + "UI/b", root + "Audio/c");
            File output = temp.newFile();
            LockedZip.normalize(source, output, null);
            try (var zip = new ZipFile(output)) {
                Archive.inspect(zip, true);
                assertEquals(6, zip.stream().filter(e -> !e.isDirectory()).count());
                for (String path : new String[]{"files/Resources/x", "files/dragon2017/Extra/y",
                        "files/dragon2017/assets/Other/z", "files/dragon2017/assets/Art/a",
                        "files/dragon2017/assets/UI/b", "files/dragon2017/assets/Audio/c"}) {
                    assertArrayEquals(new byte[]{0, (byte) 255, 42}, zip.getInputStream(zip.getEntry(path)).readAllBytes());
                }
            }
        }
    }

    private void rejects(String... names) throws Exception {
        File input = archive(names);
        File output = temp.newFile();
        assertThrows(IOException.class, () -> Archive.normalize(input, output));
    }

    private File archive(String... names) throws IOException {
        File file = temp.newFile();
        try (var zip = new ZipOutputStream(new FileOutputStream(file))) {
            for (String path : names) {
                zip.putNextEntry(new ZipEntry(path));
                if (!path.endsWith("/")) zip.write(new byte[]{0, (byte) 255, 42});
                zip.closeEntry();
            }
        }
        return file;
    }
}
