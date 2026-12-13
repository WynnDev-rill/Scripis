package dev.scripis;

import android.content.*;
import android.content.pm.PackageManager;
import androidx.activity.ComponentActivity;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import android.net.Uri;
import android.os.*;
import android.provider.OpenableColumns;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import rikka.shizuku.Shizuku;
import com.iadb.Iadb;

public abstract class PackageActivity extends ComponentActivity {
    private static final int GRANT = 2, APPLY = 3;
    private boolean checking;
    private boolean iadb;
    private static final String IADB = "com.iadb.helper";
    private Iadb.UserServiceArgs iadbArgs;
    private final Iadb.OnBinderReceivedListener iadbConnected = this::render;
    private final Iadb.OnBinderDeadListener iadbDead = this::render;
    private final Iadb.OnRequestPermissionResultListener iadbPermission =
            (code, result) -> { if (iadb) permissionResult(code, result); };

    private String backend() { return iadb ? "iAdb" : "Shizuku"; }
    private boolean running() { return iadb ? Iadb.pingBinder() : Shizuku.pingBinder(); }
    private boolean allowed() {
        return (iadb ? Iadb.checkSelfPermission() : Shizuku.checkSelfPermission()) == PackageManager.PERMISSION_GRANTED;
    }
    private void ask(int code) {
        if (iadb) Iadb.requestPermission(code);
        else Shizuku.requestPermission(code);
    }

    protected void chooseAccess(boolean useIadb) {
        if (busy || (useIadb && Build.VERSION.SDK_INT < 30)) return;
        iadb = useIadb;
        getSharedPreferences("appearance", MODE_PRIVATE).edit().putBoolean("iadb", iadb).apply();
        feedback("", false);
        if (!running() || !allowed()) openAccess();
    }
    private final ActivityResultLauncher<String[]> zipPicker =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), this::importArchive);
    private final ActivityResultLauncher<String> backupWriter = registerForActivityResult(
            new ActivityResultContracts.CreateDocument("application/zip"), uri -> transfer(uri, false));
    private final ActivityResultLauncher<String[]> backupReader = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(), uri -> transfer(uri, true));
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable bindTimeout = () -> finishInstall(backend() + " tidak merespons.");
    private final Shizuku.OnBinderReceivedListener connected = this::render;
    private final Shizuku.OnBinderDeadListener disconnected = this::render;
    private final Shizuku.OnRequestPermissionResultListener permission = (code, result) -> { if (!iadb) permissionResult(code, result); };

    private SharedPreferences library;
    private File packages;
    private List<PackageCard> cachedCards;
    private Map<String, ?> cachedNames;
    private boolean settings;
    private boolean busy;
    private boolean bound;
    private boolean restoring;
    private List<String> removeAfterDetach;
    private File history;
    private volatile Set<String> active = Set.of();
    private volatile boolean historyError;

    private void readHistory() {
        try { active = History.active(history); historyError = false; }
        catch (IOException e) { historyError = true; }
    }

    protected long historyBytes() { return history.length(); }

    private String change(IPackageInstaller service, String id, boolean undo) throws Exception {
        if (historyError) return "Riwayat tidak dapat dibaca.";
        File temp = File.createTempFile("history-", ".tmp", getFilesDir());
        try (var descriptor = ParcelFileDescriptor.open(file(id), ParcelFileDescriptor.MODE_READ_ONLY);
             var before = !history.exists() ? null : ParcelFileDescriptor.open(history, ParcelFileDescriptor.MODE_READ_ONLY);
             var after = ParcelFileDescriptor.open(temp, ParcelFileDescriptor.MODE_WRITE_ONLY)) {
            return service.apply(descriptor, before, after, id, undo, new ICommit.Stub() {
                @Override public ParcelFileDescriptor openPackage(String owner) {
                    if (Binder.getCallingUid() != 2000 && Binder.getCallingUid() != 0) return null;
                    if (!active.contains(owner) || !UUID.fromString(owner).toString().equals(owner)) return null;
                    try { return ParcelFileDescriptor.open(file(owner), ParcelFileDescriptor.MODE_READ_ONLY); }
                    catch (FileNotFoundException e) { return null; }
                }
                @Override public boolean publish() {
                    if (Binder.getCallingUid() != 2000 && Binder.getCallingUid() != 0) return false;
                    return temp.renameTo(history);
                }
            });
        } finally {
            temp.delete();
            readHistory();
        }
    }
    private List<String> pending;
    private String status = "";
    private boolean statusError;
    private Shizuku.UserServiceArgs serviceArgs;

    private final ServiceConnection connection = new ServiceConnection() {
        @Override public void onServiceConnected(ComponentName name, IBinder binder) {
            main.removeCallbacks(bindTimeout);
            List<String> ids = pending;
            if (!bound || !busy || ids == null) return;
            pending = null;
            var service = IPackageInstaller.Stub.asInterface(binder);
            boolean undo = restoring;
            var removing = removeAfterDetach;
            removeAfterDetach = null;
            worker.execute(() -> {
                Batch.Result result = Batch.execute(ids, id -> change(service, id, undo));
                main.post(() -> {
                    cachedNames = null;
                    releaseService();
                    if (removing != null && result.error() == null) {
                        busy = false;
                        deleteScripts(removing);
                        return;
                    }
                    report(ids, result, undo ? "dilepas" : "diterapkan");
                });
            });
        }

        @Override public void onServiceDisconnected(ComponentName name) {
            if (pending != null && busy) finishInstall("Koneksi " + backend() + " terputus.");
        }
    };

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        packages = new File(getFilesDir(), "packages");
        packages.mkdirs();
        history = new File(getFilesDir(), "history.zip");
        readHistory();
        library = getSharedPreferences("library", MODE_PRIVATE);
        settings = state != null && state.getBoolean("settings");
        serviceArgs = new Shizuku.UserServiceArgs(new ComponentName(this, InstallService.class))
                .daemon(false).processNameSuffix("installer").version(BuildConfig.VERSION_CODE);
        if (Build.VERSION.SDK_INT >= 30) {
            iadb = getSharedPreferences("appearance", MODE_PRIVATE).getBoolean("iadb", false);
            iadbArgs = new Iadb.UserServiceArgs(new ComponentName(this, InstallService.class))
                    .daemon(false).processNameSuffix("iadb_installer").version(BuildConfig.VERSION_CODE);
            Iadb.addBinderReceivedListener(iadbConnected);
            Iadb.addBinderDeadListener(iadbDead);
            Iadb.addRequestPermissionResultListener(iadbPermission);
        }
        Shizuku.addBinderReceivedListener(connected);
        Shizuku.addBinderDeadListener(disconnected);
        Shizuku.addRequestPermissionResultListener(permission);
        render();
        var prefs = getSharedPreferences("appearance", MODE_PRIVATE);
        if (prefs.getBoolean("automatic", false)
                && System.currentTimeMillis() - prefs.getLong("lastCheck", 0) >= TimeUnit.DAYS.toMillis(1)) {
            checkUpdate(true);
        }
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        state.putBoolean("settings", settings);
        super.onSaveInstanceState(state);
    }

    @Override protected void onResume() {
        super.onResume();
        if (library != null) render();
    }

    @Override protected void onDestroy() {
        if (iadbArgs != null) {
            Iadb.removeBinderReceivedListener(iadbConnected);
            Iadb.removeBinderDeadListener(iadbDead);
            Iadb.removeRequestPermissionResultListener(iadbPermission);
        }
        Shizuku.removeBinderReceivedListener(connected);
        Shizuku.removeBinderDeadListener(disconnected);
        Shizuku.removeRequestPermissionResultListener(permission);
        main.removeCallbacks(bindTimeout);
        if (pending != null || !busy) releaseService();
        worker.shutdown();
        super.onDestroy();
    }

    public record PackageCard(String id, String title, long bytes, long added, boolean active) {}
    public record ScreenState(boolean settings, boolean busy, String status, boolean error,
                              boolean iadb, boolean installed, boolean running, boolean allowed, List<PackageCard> packages) {
        public boolean showAccess(boolean hidden) { return !allowed || !hidden; }

        public String backend() { return iadb ? "iAdb" : "Shizuku"; }
        public String accessAction() {
            if (!installed) return "Unduh " + backend();
            if (!running) return "Buka " + backend();
            return allowed ? "Tutup" : "Minta izin";
        }
    }

    protected abstract void showState(ScreenState state);
    protected abstract void showRelease(String tag, String url, boolean automatic);

    private void render() {
        if (isDestroyed() || library == null) return;
        Map<String, ?> names = library.getAll();
        if (!names.equals(cachedNames)) {
            var cards = new ArrayList<PackageCard>();
            names.forEach((id, title) -> {
                File script = file(id);
                if (script.isFile()) {
                    cards.add(new PackageCard(id, title.toString(), script.length(), script.lastModified(), active.contains(id)));
                }
            });
            cards.sort(Comparator.comparing(PackageCard::title, String.CASE_INSENSITIVE_ORDER));
            cachedNames = names;
            cachedCards = cards;
        }
        boolean running = running();
        boolean allowed = running && allowed();
        showState(new ScreenState(settings, busy, status, statusError, iadb, running || getPackageManager().getLaunchIntentForPackage(iadb ? IADB : SHIZUKU) != null, running, allowed, cachedCards));
    }

    protected void selectTab(boolean selected) {
        if (selected != settings) status = "";
        settings = selected;
        render();
    }

    private static final String SHIZUKU = "moe.shizuku.privileged.api";

    protected void downloadAccess() {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=" + (iadb ? IADB : SHIZUKU)))
                    .setPackage("com.android.vending"));
        } catch (ActivityNotFoundException e) {
            browse("https://play.google.com/store/apps/details?id=" + (iadb ? IADB : SHIZUKU));
        }
    }

    protected abstract void accessFailed();

    protected void openAccess() {
        if (busy) return;
        try {
            if (running()) {
                ask(GRANT);
            } else {
                var open = getPackageManager().getLaunchIntentForPackage(iadb ? IADB : SHIZUKU);
                if (open == null) downloadAccess();
                else startActivity(open);
            }
        } catch (RuntimeException e) {
            feedback("Gagal. " + message(e), true);
        }
    }

    protected void exportBackup() {
        if (!busy) backupWriter.launch("Scripis-backup.zip");
    }

    protected void restoreBackup() {
        if (!busy) backupReader.launch(new String[]{"*/*"});
    }

    private void transfer(Uri uri, boolean restore) {
        if (uri == null || busy) return;
        begin();
        worker.execute(() -> {
            File temporary = null;
            try {
                if (restore) {
                    temporary = File.createTempFile("restore-", ".zip", getCacheDir());
                    try (var input = getContentResolver().openInputStream(uri);
                         var output = new FileOutputStream(temporary)) {
                        if (input == null) throw new IOException("Cadangan tidak dapat dibuka.");
                        Archive.copy(input, output, Backup.LIMIT + (64L << 20));
                    }
                    int count = Backup.restore(temporary, packages, library.getAll().keySet(), names -> {
                        var editor = library.edit();
                        names.forEach(editor::putString);
                        if (!editor.commit()) {
                            var rollback = library.edit();
                            names.keySet().forEach(rollback::remove);
                            rollback.commit();
                            throw new IOException("Daftar script gagal disimpan.");
                        }
                    });
                    main.post(() -> {
                        cachedNames = null;
                        feedback(count == 0 ? "Semua script sudah ada." : count + " script dipulihkan.", false);
                    });
                } else {
                    try (var output = getContentResolver().openOutputStream(uri, "wt")) {
                        if (output == null) throw new IOException("Cadangan tidak dapat dibuat.");
                        Backup.exportAll(packages, library.getAll(), output);
                    }
                    main.post(() -> feedback("Cadangan ZIP disimpan.", false));
                }
            } catch (Exception error) {
                main.post(() -> feedback("Cadangan gagal. " + message(error), true));
            } finally {
                if (temporary != null) temporary.delete();
            }
        });
    }

    protected void pick() {
        if (!busy) zipPicker.launch(new String[]{"*/*"});
    }

    private void importArchive(Uri uri) { importArchive(uri, null); }

    protected abstract void requestPassword(Uri uri, boolean retry);

    protected void importArchive(Uri uri, char[] password) {
        if (uri == null || busy) return;
        begin();
        worker.execute(() -> {
            String id = UUID.randomUUID().toString();
            File imported = null;
            File normalized = null;
            String failure = null;
            try {
                String name = displayName(uri);
                imported = File.createTempFile("import-", ".zip", getCacheDir());
                normalized = File.createTempFile("normalized-", ".tmp", packages);
                try (InputStream stream = getContentResolver().openInputStream(uri);
                     var output = new FileOutputStream(imported)) {
                    if (stream == null) throw new IOException("Berkas tidak dapat dibuka.");
                    Archive.copy(stream, output, Archive.LIMIT + 32 * 1024 * 1024);
                }
                LockedZip.normalize(imported, normalized, password);
                if (!normalized.renameTo(file(id))) throw new IOException("Paket tidak dapat disimpan.");
                if (!library.edit().putString(id, name).commit()) {
                    file(id).delete();
                    throw new IOException("Daftar paket tidak dapat disimpan.");
                }
            } catch (LockedZip.PasswordRequired e) {
                main.post(() -> {
                    feedback("", false);
                    requestPassword(uri, password != null);
                });
                return;
            } catch (Exception e) {
                failure = message(e);
            } finally {
                if (password != null) java.util.Arrays.fill(password, (char) 0);
                if (imported != null) imported.delete();
                if (normalized != null) normalized.delete();
            }
            String problem = failure;
            main.post(() -> feedback(problem == null ? "Paket siap pakai." : "Impor gagal. " + problem, problem != null));
        });
    }

    private String displayName(Uri uri) {
        try (var cursor = getContentResolver().query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                String name = cursor.getString(0);
                if (name != null) {
                    name = name.replaceFirst("(?i)\\.zip$", "").trim();
                    if (!name.isEmpty()) return name.substring(0, Math.min(100, name.length()));
                }
            }
        }
        return "Paket script";
    }

    private File file(String id) { return new File(packages, id + ".zip"); }

    protected void rename(String id, String name) {
        String value = name.trim();
        if (busy || value.isEmpty() || value.length() > 100 || !file(id).isFile()) return;
        library.edit().putString(id, value).apply();
        render();
    }

    private void report(List<String> ids, Batch.Result result, String action) {
        String summary = result.completed() + " dari " + ids.size() + " script " + action + ".";
        if (result.error() == null) {
            feedback("Berhasil. " + summary, false);
        } else {
            String failed = library.getString(ids.get(result.completed()), "Script");
            feedback(summary + " Gagal pada “" + failed + "”. " + result.error(), true);
        }
    }

    protected void deleteScripts(List<String> ids) {
        if (historyError || !Collections.disjoint(ids, active)) {
            feedback("Lepas script aktif sebelum menghapusnya.", true);
            return;
        }
        if (busy || ids.isEmpty()) return;
        begin();
        worker.execute(() -> {
            var editor = library.edit();
            Batch.Result result = Batch.execute(ids, id -> {
                File script = file(id);
                if (script.exists() && !script.delete()) return "File tidak dapat dihapus.";
                editor.remove(id);
                return null;
            });
            boolean saved = editor.commit();
            main.post(() -> {
                if (saved) report(ids, result, "dihapus");
                else feedback("Daftar script gagal disimpan.", true);
            });
        });
    }

    protected void requestApply(List<String> ids) { requestChange(ids, false, null); }
    protected void requestRestore(List<String> ids) { requestChange(ids, true, null); }

    protected void requestRemoval(List<String> ids, List<String> applied) {
        requestChange(applied, true, new ArrayList<>(ids));
    }

    private void requestChange(List<String> ids, boolean undo, List<String> removing) {
        if (busy || ids.isEmpty()) return;
        if (!running()) {
            render();
            accessFailed();
            return;
        }
        restoring = undo;
        removeAfterDetach = removing;
        pending = new ArrayList<>(ids);
        begin();
        try {
            if (allowed()) bind();
            else ask(APPLY);
        } catch (RuntimeException e) {
            finishInstall(message(e));
        }
    }

    private void permissionResult(int code, int result) {
        if (code == APPLY && pending != null) {
            if (result == PackageManager.PERMISSION_GRANTED) bind();
            else {
                pending = null;
                feedback("", false);
                accessFailed();
            }
        } else if (code == GRANT) {
            feedback(result == PackageManager.PERMISSION_GRANTED ? "" : "Izin ditolak. Aktifkan Scripis di " + backend() + ".",
                    result != PackageManager.PERMISSION_GRANTED);
        }
    }

    private void bind() {
        try {
            bound = true;
            main.postDelayed(bindTimeout, 15_000);
            if (iadb) Iadb.bindUserService(iadbArgs, connection);
            else Shizuku.bindUserService(serviceArgs, connection);
        } catch (RuntimeException e) { finishInstall(message(e)); }
    }

    private void releaseService() {
        if (!bound) return;
        bound = false;
        try {
            if (iadb) Iadb.unbindUserService(iadbArgs, connection, true);
            else Shizuku.unbindUserService(serviceArgs, connection, true);
        } catch (RuntimeException ignored) {
            // Shizuku may have already stopped.
        }
    }

    private void finishInstall(String error) {
        main.removeCallbacks(bindTimeout);
        pending = null;
        releaseService();
        feedback(error == null ? "Berhasil menerapkan script." : "Gagal. " + error, error != null);
    }

    protected abstract void updateResult(String result);

    protected void checkUpdate(boolean automatic) {
        if (checking) return;
        checking = true;
        if (!automatic) updateResult("Memeriksa versi…");
        worker.execute(() -> {
            try {
                String tag = Releases.latest(Releases.PAGE);
                getSharedPreferences("appearance", MODE_PRIVATE).edit()
                        .putLong("lastCheck", System.currentTimeMillis()).apply();
                main.post(() -> {
                    checking = false;
                    if (isDestroyed() || isFinishing()) return;
                    if (tag != null && Releases.newer(tag, BuildConfig.VERSION_NAME)) {
                        updateResult("Versi " + tag + " tersedia");
                        showRelease(tag, Releases.PAGE + "/tag/" + tag, automatic);
                    } else {
                        updateResult(tag == null ? "Belum ada rilis publik" : "Versi sudah terbaru");
                    }
                });
            } catch (Exception error) {
                main.post(() -> {
                    checking = false;
                    updateResult("GitHub belum bisa dijangkau. Ketuk untuk mencoba lagi.");
                });
            }
        });
    }

    protected void browse(String url) {
        try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); }
        catch (ActivityNotFoundException e) { feedback("Browser tidak tersedia.", true); }
    }

    private void begin() { busy = true; status = ""; render(); }
    private void feedback(String text, boolean error) {
        busy = false;
        status = text;
        statusError = error;
        render();
    }

    private static String message(Exception error) {
        return error.getMessage() == null ? error.getClass().getSimpleName() : error.getMessage();
    }

}
