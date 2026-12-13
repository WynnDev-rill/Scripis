package dev.scripis;

import android.content.Context;
import android.os.Binder;
import android.os.ParcelFileDescriptor;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.zip.ZipFile;

public final class InstallService extends IPackageInstaller.Stub {
    private final int applicationUid;

    public InstallService(Context context) {
        applicationUid = context.getApplicationInfo().uid;
    }

    @Override public synchronized String apply(ParcelFileDescriptor source, ParcelFileDescriptor previous,
            ParcelFileDescriptor next, String id, boolean restore, ICommit commit) {
        try (var input = new ParcelFileDescriptor.AutoCloseInputStream(source);
             var before = previous == null ? null : new ParcelFileDescriptor.AutoCloseInputStream(previous);
             var after = new ParcelFileDescriptor.AutoCloseOutputStream(next)) {
            int caller = Binder.getCallingUid();
            if (caller != applicationUid) throw new SecurityException("Pemanggil tidak diizinkan.");
            Path storage = Paths.get("/storage/emulated", Integer.toString(caller / 100000));
            Path root = storage.resolve("Android/data/" + Archive.GAME);
            if (!Files.isDirectory(root) || !root.toRealPath().equals(storage.toRealPath()
                    .resolve("Android/data/" + Archive.GAME))) {
                throw new IOException("Folder Mobile Legends tidak tersedia untuk layanan yang dipilih.");
            }
            install(input, root, before, after, id, restore, owner -> {
                try {
                    var descriptor = commit.openPackage(owner);
                    if (descriptor == null) throw new IOException("ZIP script aktif tidak tersedia.");
                    return new ParcelFileDescriptor.AutoCloseInputStream(descriptor);
                } catch (android.os.RemoteException e) { throw new IOException(e); }
            }, () -> {
                try { return commit.publish(); }
                catch (android.os.RemoteException e) { throw new IOException(e); }
            });
            return null;
        } catch (Exception e) {
            return e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
        }
    }

    static void install(java.io.InputStream input, Path root) throws IOException {
        install(input, root, null, null, null, false, null, () -> true);
    }

    interface Publish { boolean run() throws IOException; }

    static void install(java.io.InputStream input, Path root, java.io.InputStream before,
            java.io.OutputStream after, String id, boolean restore, History.CollectionSource source, Publish publish) throws IOException {
        Path stage = Files.createTempDirectory(root, ".scripis-");
        List<Path> created = new ArrayList<>();
        Map<Path, Path> replaced = new LinkedHashMap<>();
        boolean keepStage = false;
        try {
            Path archive = stage.resolve("payload.zip");
            try (var output = Files.newOutputStream(archive)) {
                Archive.copy(input, output, Archive.LIMIT + 32 * 1024 * 1024);
            }
            Path fresh = Files.createDirectory(stage.resolve("new"));
            Path backup = Files.createDirectory(stage.resolve("backup"));
            Path history = stage.resolve("history.zip");
            if (before != null) try (var out = Files.newOutputStream(history)) {
                Archive.copy(before, out, Backup.LIMIT);
            }
            try (ZipFile oldHistory = before == null ? null : new ZipFile(history.toFile());
                 ZipFile zip = new ZipFile(archive.toFile())) {
                List<Archive.Item> items = Archive.inspect(zip, true);
                for (Archive.Item item : items) {
                    Path target = root.resolve(item.path());
                    checkTarget(root, target, item.entry() == null);
                    if (restore || item.entry() == null) continue;
                    Path file = fresh.resolve(item.path());
                    Files.createDirectories(file.getParent());
                    try (var output = Files.newOutputStream(file)) {
                        Archive.write(zip, item.entry(), output);
                    }
                }
                Set<String> changes = after == null ? null :
                        History.prepare(root, fresh, items, oldHistory, after, id, restore, source);
                for (Archive.Item item : items) {
                    if (restore && !changes.contains(item.path())) continue;
                    Path target = root.resolve(item.path());
                    checkTarget(root, target, item.entry() == null);
                    if (item.entry() == null) {
                        createDirectories(root, target, created);
                        continue;
                    }
                    createDirectories(root, target.getParent(), created);
                    if (Files.exists(target, LinkOption.NOFOLLOW_LINKS)) {
                        Path old = backup.resolve(Integer.toString(replaced.size()));
                        Files.copy(target, old, LinkOption.NOFOLLOW_LINKS);
                        replaced.put(target, old);
                    } else {
                        Files.move(fresh.resolve(item.path()), target);
                        created.add(target);
                        continue;
                    }
                    if (restore && !Files.exists(fresh.resolve(item.path()))) Files.delete(target);
                    else replace(fresh.resolve(item.path()), target);
                }
            }
            if (!publish.run()) throw new IOException("Riwayat gagal disimpan.");
        } catch (IOException | RuntimeException error) {
            IOException rollback = null;
            for (var entry : replaced.entrySet()) {
                try { replace(entry.getValue(), entry.getKey()); }
                catch (IOException e) { rollback = e; }
            }
            Collections.reverse(created);
            for (Path path : created) {
                try { Files.deleteIfExists(path); }
                catch (IOException e) { rollback = e; }
            }
            if (rollback != null) {
                keepStage = true;
                throw new IOException("Pemulihan tidak lengkap. Cadangan tersisa di " + stage, error);
            }
            throw error;
        } finally {
            if (!keepStage) removeStage(stage);
        }
    }

    private static void replace(Path from, Path to) throws IOException {
        Files.move(from, to, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
    }

    private static void checkTarget(Path root, Path target, boolean directory) throws IOException {
        for (Path path = target; !path.equals(root); path = path.getParent()) {
            if (!Files.exists(path, LinkOption.NOFOLLOW_LINKS)) continue;
            boolean folder = directory || !path.equals(target);
            boolean valid = folder ? Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS)
                    : Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS);
            if (!valid) throw new IOException("Konflik pada " + root.relativize(path));
        }
    }

    private static void createDirectories(Path root, Path directory, List<Path> created) throws IOException {
        Path current = root;
        for (Path part : root.relativize(directory)) {
            current = current.resolve(part);
            if (!Files.isDirectory(current, LinkOption.NOFOLLOW_LINKS)) {
                Files.createDirectory(current);
                created.add(current);
            }
        }
    }

    private static void removeStage(Path stage) {
        try (var walk = Files.walk(stage)) {
            for (Path path : walk.sorted(Comparator.reverseOrder()).collect(java.util.stream.Collectors.toList())) Files.deleteIfExists(path);
        } catch (IOException ignored) {
            // A failed cleanup must not turn a committed installation into a failed one.
        }
    }

    @Override public void destroyIadb() { destroy(); }

    @Override public void destroy() {
        int caller = Binder.getCallingUid();
        if (caller == applicationUid || caller == 0 || caller == 2000) System.exit(0);
    }
}
