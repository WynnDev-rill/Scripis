package dev.scripis

import android.os.Bundle
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.clickable
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

private val Ink = Color(0xfff3f6ff)
private val Muted = Color(0xffc1bfc6)
private val Background = Color(0xff121214)
private val Panel = Color(0xff252527)
private val Mint = Color(0xff9cf3ce)
private val Line = Color(0xff414144)
private val Red = Color(0xffffa9b1)
private val CardShape = RoundedCornerShape(22.dp)
private val CardGradient = Brush.horizontalGradient(
    listOf(Color(0xff332948), Color(0xff202e4a), Color(0xff153e41))
)

private val ScripisColors = darkColorScheme(
    primary = Mint, onPrimary = Background, background = Background, onBackground = Ink,
    surface = Panel, onSurface = Ink, onSurfaceVariant = Muted, error = Red,
    secondaryContainer = Mint, onSecondaryContainer = Background, outline = Line
)

class MainActivity : PackageActivity() {
    private var state by mutableStateOf<ScreenState?>(null)
    private var updateMessage by mutableStateOf("Cari versi stabil terbaru")
    override fun updateResult(result: String) { updateMessage = result }
    private var available by mutableStateOf<Pair<String, String>?>(null)
    private var release by mutableStateOf<Pair<String, String>?>(null)

    private var locked by mutableStateOf<Pair<android.net.Uri, Boolean>?>(null)
    override fun requestPassword(uri: android.net.Uri, retry: Boolean) { locked = uri to retry }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val darkBar = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = darkBar, navigationBarStyle = darkBar)
        setContent {
            MaterialTheme(colorScheme = ScripisColors) {
                state?.let { Screen(it) }
                locked?.let { (uri, retry) ->
                    var password by remember { mutableStateOf("") }
                    AlertDialog(
                        onDismissRequest = { locked = null },
                        title = { Text("ZIP terkunci") },
                        text = {
                            Column {
                                Text(if (retry) "Kata sandi salah atau ZIP rusak. Coba lagi."
                                    else "Salinan di Scripis dan hasil ekspor tidak dienkripsi. Kata sandi tidak disimpan.")
                                OutlinedTextField(password, { password = it }, singleLine = true,
                                    label = { Text("Kata sandi") }, isError = retry && password.isEmpty(),
                                    visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Password))
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = {
                                locked = null
                                importArchive(uri, password.toCharArray())
                                password = ""
                            }, enabled = password.isNotEmpty()) { Text("Buka ZIP") }
                        },
                        dismissButton = { TextButton({ locked = null }) { Text("Batal") } }
                    )
                }
                release?.let { (tag, url) ->
                    Confirm(
                        title = "Pembaruan ${tag}",
                        detail = "Buka GitHub Releases untuk mengunduh APK pembaruan.",
                        confirm = "Buka rilis",
                        close = { release = null },
                        action = { browse(url) }
                    )
                }
            }
        }
    }

    override fun showState(state: ScreenState) { this.state = state }
    private var accessError by mutableStateOf(false)
    override fun accessFailed() { accessError = true }

    override fun showRelease(tag: String, url: String, automatic: Boolean) {
        available = tag to url
        if (!automatic) release = available
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun Screen(state: ScreenState) {
        var menu by remember { mutableStateOf<PackageCard?>(null) }
        var dialog by remember { mutableStateOf<Pair<PackageCard, String>?>(null) }

        val preferences = remember { getSharedPreferences("appearance", MODE_PRIVATE) }
        var hideAccess by rememberSaveable(state.iadb(), state.allowed()) { mutableStateOf(false) }
        var hiddenTag by rememberSaveable { mutableStateOf("") }
        val update = available?.takeUnless { it.first == hiddenTag }
        var motion by remember { mutableStateOf(preferences.getBoolean("motion", true)) }
        var compact by remember { mutableStateOf(preferences.getBoolean("compact", false)) }
        fun save(key: String, value: Boolean) { preferences.edit().putBoolean(key, value).apply() }
        var black by remember { mutableStateOf(preferences.getBoolean("black", false)) }
        var colorful by remember { mutableStateOf(preferences.getBoolean("colorful", true)) }
        var borders by remember { mutableStateOf(preferences.getBoolean("borders", true)) }
        var automatic by remember { mutableStateOf(preferences.getBoolean("automatic", false)) }
        var page by rememberSaveable { mutableStateOf(Page.Settings) }
        if (accessError) {
            AlertDialog(onDismissRequest = { accessError = false },
                title = { Text("Akses ${state.backend()} diperlukan") },
                text = { Text(when {
                    !state.installed() -> "Pasang ${state.backend()} untuk mengubah file game."
                    !state.running() -> "${state.backend()} belum berjalan. Jalankan layanan di ${state.backend()}, lalu coba lagi."
                    state.allowed() -> "Akses sudah aktif. Silakan coba lagi."
                    else -> "Izin ${state.backend()} ditolak. Izinkan Scripis, lalu coba lagi."
                }) },
                confirmButton = { TextButton({
                    accessError = false
                    if (!state.allowed()) openAccess()
                }) { Text(state.accessAction()) } },
                dismissButton = { TextButton({
                    accessError = false
                    page = Page.Guide
                    selectTab(true)
                }) { Text("Panduan") } })
        }
        val current = if (state.settings()) page else Page.Scripts
        val nested = current != Page.Settings && current != Page.Scripts
        var query by rememberSaveable { mutableStateOf("") }
        var searching by rememberSaveable { mutableStateOf(false) }
        var filters by remember { mutableStateOf(false) }
        var sort by rememberSaveable { mutableIntStateOf(2) }
        var range by rememberSaveable { mutableIntStateOf(0) }
        var grouped by rememberSaveable { mutableStateOf(false) }
        val listState = rememberLazyListState()
        val settingsState = rememberLazyListState()
        val downloadIcon = ImageVector.vectorResource(R.drawable.ic_download)
        val cards = state.packages()
        var previousCount by remember { mutableIntStateOf(cards.size) }
        LaunchedEffect(cards.size) {
            if (cards.size > previousCount) {
                query = ""
                range = 0
                sort = 2
                listState.scrollToItem(0)
            }
            previousCount = cards.size
        }
        val usage = remember(cards) { cards.sumOf { it.bytes() } }
        val rememberedLargest = remember(cards) { cards.sortedByDescending { it.bytes() }.take(5) }
        val visible = remember(cards, query, sort, range, grouped) {
            val filtered = cards.filter {
                it.title().contains(query.trim(), ignoreCase = true) && when (range) {
                    1 -> it.bytes() < 10L * 1024 * 1024
                    2 -> it.bytes() >= 10L * 1024 * 1024
                    else -> true
                }
            }
            scriptGroups(filtered, sort, grouped)
        }
        val candidates = remember(visible) { visible.values.flatten().map { it.id() } }
        var selection by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
        var onlySelected by rememberSaveable { mutableStateOf(false) }
        var batchAction by remember { mutableStateOf<String?>(null) }
        val selectedIds = remember(selection) { selection.toHashSet() }
        val activeIds = remember(cards) { cards.filter { it.active() }.map { it.id() }.toSet() }
        val restorable = selection.filter { it in activeIds }
        val selecting = selection.isNotEmpty()
        val focusManager = LocalFocusManager.current
        fun clearSelection() {
            selection = arrayListOf()
            onlySelected = false
            batchAction = null
        }
        fun toggle(id: String) {
            focusManager.clearFocus()
            val next = ArrayList(selection)
            if (!next.remove(id)) next.add(id)
            if (next.isEmpty()) clearSelection() else selection = next
        }
        val displayed = remember(visible, onlySelected, selectedIds) {
            if (onlySelected) visible.mapValues { (_, group) -> group.filter { it.id() in selectedIds } }
                .filterValues { it.isNotEmpty() } else visible
        }
        LaunchedEffect(query, sort, range, grouped, onlySelected) { listState.scrollToItem(0) }
        fun closeSearch() {
            query = ""
            searching = false
        }
        fun go(target: Page) {
            closeSearch()
            page = target
        }
        BackHandler(selecting || searching || state.settings()) {
            when {
                selecting -> clearSelection()
                searching -> closeSearch()
                nested -> go(Page.Settings)
                else -> selectTab(false)
            }
        }
        Box(Modifier.fillMaxSize().background(if (black) Color.Black else Background)) {
            if (!black) Ambient(motion)
            Scaffold(
                containerColor = Color.Transparent, contentColor = Ink,
                topBar = {
                    Column(Modifier.statusBarsPadding().padding(horizontal = 18.dp)) {
                        AnimatedContent(searching && !selecting, label = "Pencarian") { active ->
                            Row(Modifier.fillMaxWidth().heightIn(min = 72.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (active) {
                                    val focus = remember { FocusRequester() }
                                    LaunchedEffect(Unit) { focus.requestFocus() }
                                    OutlinedTextField(query, { query = it }, Modifier.weight(1f).focusRequester(focus),
                                        shape = CircleShape, singleLine = true,
                                        placeholder = { Text(if (state.settings()) "Cari pengaturan" else "Cari script") },
                                        leadingIcon = { Icon(Icons.Default.Search, null) },
                                        trailingIcon = { IconButton(::closeSearch) { Icon(Icons.Default.Close, "Tutup pencarian") } })
                                } else if (state.settings()) {
                                    if (nested) IconButton({ go(Page.Settings) }) {
                                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Kembali")
                                    }
                                    Text(if (current == Page.Guide) "Panduan ${state.backend()}" else current.title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold)
                                    if (!nested) RoundAction("Cari pengaturan", false, { searching = true }) {
                                        Icon(Icons.Default.Search, null)
                                    }
                                } else {
                                    Image(painterResource(R.drawable.ic_launcher), null,
                                        Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)))
                                    Text("Scripis", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold)
                                    if (!state.settings() && !selecting) {
                                        RoundAction("Urutkan dan saring", sort != 0 || range != 0 || grouped,
                                            { filters = true }) { FilterGlyph() }
                                        RoundAction("Cari script", false, { searching = true }) {
                                            Icon(Icons.Default.Search, null)
                                        }
                                        RoundAction("Pilih ZIP", true, ::pick, !state.busy()) {
                                            Icon(Icons.Default.Add, null)
                                        }
                                    }
                                }
                            }
                        }
                        AnimatedVisibility(state.busy()) {
                            LinearProgressIndicator(Modifier.fillMaxWidth())
                        }
                        AnimatedContent(state.status(), label = "Hasil") { message ->
                            if (message.isNotEmpty()) Text(message,
                                Modifier.padding(vertical = 6.dp).semantics { liveRegion = LiveRegionMode.Polite },
                                color = if (state.error()) Red else Mint)
                        }
                    }
                },
                bottomBar = {
                    AnimatedVisibility(selecting, enter = slideInVertically { it } + fadeIn(),
                        exit = slideOutVertically { it } + fadeOut()) {
                        val all = selectedIds.size == candidates.size
                        SelectionPanel(selection.size, onlySelected, all, restorable.size, { batchAction = "Lepas" },
                            showSelection = { onlySelected = !onlySelected },
                            selectAll = {
                                if (all) clearSelection()
                                else selection = ArrayList(selection + candidates.filterNot { it in selectedIds })
                            },
                            close = ::clearSelection,
                            applyScripts = { batchAction = "Terapkan" },
                            deleteScripts = { batchAction = "Hapus" })
                    }
                    if (!nested && !selecting) BottomTabs(state.settings()) {
                        closeSearch()
                        selectTab(it)
                    }
                }
            ) { insets ->
                AnimatedContent(current, Modifier.padding(insets).consumeWindowInsets(insets),
                    transitionSpec = {
                        val direction = if (targetState.ordinal > initialState.ordinal) 1 else -1
                        (slideInHorizontally(tween(270)) { direction * it / 6 } + fadeIn(tween(240)))
                            .togetherWith(slideOutHorizontally(tween(190)) { -direction * it / 7 } + fadeOut(tween(170)))
                    }, label = "Halaman") { destination ->
                    val settings = destination != Page.Scripts
                    LazyColumn(
                        state = when (destination) {
                            Page.Scripts -> listState
                            Page.Settings -> settingsState
                            else -> rememberLazyListState()
                        },
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(if (compact && !settings) 7.dp else 12.dp)
                    ) {
                        if (settings) {
                            val matches = { terms: String -> terms.contains(query.trim(), ignoreCase = true) }
                            val access = when {
                                state.allowed() -> "Terhubung dan diizinkan"
                                state.running() -> "Ketuk untuk memberi izin"
                                else -> "Buka ${state.backend()} untuk mengaktifkan akses"
                            }
                            when (destination) {
                                Page.Settings -> {
                                    val groups = listOf(
                                        Group("Unduhan", "Unduh script MLBB Mobile Legends skin recall Scripis Web katalog", downloadIcon),
                                        Group("Umum", "Tampilan warna gerakan latar tema daftar ringkas garis tepi hitam ukuran kartu", Icons.Default.Settings),
                                        Group("Pemasangan", "Akses izin Shizuku iAdb panduan unduh debugging", Icons.Default.Lock),
                                        Group("Pembaruan", "Periksa pembaruan otomatis versi GitHub rilis", Icons.Default.Refresh),
                                        Group("File", "Pengelola penyimpanan cadangan ekspor unduh pulihkan ZIP", Icons.AutoMirrored.Filled.List),
                                        Group("Tentang", "Scripis bantuan info catatan perubahan kredit versi", Icons.Default.Info)
                                    ).filter { matches(it.title + " " + it.terms) }
                                    if (groups.isEmpty()) item { Text("Pengaturan tidak ditemukan", color = Muted) }
                                    items(groups, key = { it.title }) { group ->
                                        Section(group.title, group.icon) {
                                            when (group.title) {
                                                "Unduhan" -> Entry(downloadIcon, "Unduh script MLBB",
                                                    "Buka katalog skin dan recall di Scripis Web") {
                                                    browse("https://scripis-web.vercel.app/")
                                                }
                                                "Umum" -> Entry(Icons.Default.Settings, "Tampilan", "Tema, warna kartu, dan animasi") { go(Page.Look) }
                                                "Pemasangan" -> {
                                                    Entry(Icons.Default.Lock, "Akses Shizuku",
                                                        if (!state.iadb()) access else "Ketuk untuk memakai Shizuku",
                                                        enabled = !state.busy(), action = if (!state.iadb() && state.allowed()) null else ({ chooseAccess(false) }))
                                                    if (android.os.Build.VERSION.SDK_INT >= 30) {
                                                        Entry(Icons.Default.Lock, "Akses iAdb",
                                                            if (state.iadb()) access else "Ketuk untuk memakai iAdb sebagai pengganti Shizuku",
                                                            enabled = !state.busy(), action = if (state.iadb() && state.allowed()) null else ({ chooseAccess(true) }))
                                                    }
                                                    Entry(Icons.Default.Info, "Panduan ${state.backend()}", "Unduh, jalankan, dan beri izin") { go(Page.Guide) }
                                                }
                                                "Pembaruan" -> {
                                                    Entry(Icons.Default.Refresh, "Periksa pembaruan", updateMessage,
                                                        enabled = !state.busy()) { checkUpdate(false) }
                                                    OptionSwitch(Icons.Default.Notifications, "Pemeriksaan otomatis",
                                                        "Sekali sehari saat aplikasi dibuka", automatic) {
                                                        automatic = it
                                                        save("automatic", it)
                                                        if (it) checkUpdate(false)
                                                    }
                                                }
                                                "File" -> Entry(Icons.AutoMirrored.Filled.List, "Pengelola penyimpanan",
                                                    "${cards.size} script · ${sizeLabel(usage)} · Ekspor dan pulihkan") { go(Page.Storage) }
                                                "Tentang" -> {
                                                    Entry(Icons.Default.Info, "Scripis", "Versi ${BuildConfig.VERSION_NAME}") { go(Page.About) }
                                                    Entry(Icons.Default.AccountCircle, "Bantuan & info", "Panduan, perubahan, dan kredit") { go(Page.Help) }
                                                }
                                            }
                                        }
                                    }
                                }
                                Page.Guide -> {
                                    item { Section("Persiapan", Icons.Default.Lock) {
                                        Entry(Icons.Default.Add, "Unduh ${state.backend()}", "Buka Google Play Store", action = ::downloadAccess)
                                    } }
                                    item { SetupSteps(state.iadb()) }
                                    item { Section("Akses Scripis", Icons.Default.Check) {
                                        Entry(Icons.Default.Lock, if (state.allowed()) "Akses ${state.backend()}" else state.accessAction(),
                                            access, enabled = !state.busy(), action = if (state.allowed()) null else ::openAccess)
                                        if (!state.iadb()) Entry(Icons.Default.Info, "Panduan resmi", "Lihat cara lain menjalankan Shizuku") {
                                            browse("https://shizuku.rikka.app/guide/setup/")
                                        }
                                    } }
                                }
                                Page.Storage -> {
                                    item {
                                        Column(Modifier.fillMaxWidth().clip(CardShape).background(Panel).padding(20.dp),
                                            verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                            Text(sizeLabel(usage), style = MaterialTheme.typography.headlineMedium,
                                                fontWeight = FontWeight.Bold)
                                            Text("Digunakan oleh ${cards.size} script", color = Muted)
                                            if (usage > 0) {
                                                val small = cards.filter { it.bytes() < 10485760 }.sumOf { it.bytes() }
                                                LinearProgressIndicator(progress = { small.toFloat() / usage },
                                                    modifier = Modifier.fillMaxWidth().height(10.dp).clip(CircleShape),
                                                    color = Color(0xff89b5ff), trackColor = Color(0xffca9aed))
                                                Text("Di bawah 10 MiB   ·   ${sizeLabel(small)}", color = Color(0xffa6c8ff))
                                                Text("10 MiB ke atas   ·   ${sizeLabel(usage - small)}", color = Color(0xffe3baff))
                                            }
                                        }
                                    }
                                    if (activeIds.isNotEmpty()) item { Section("Script aktif", Icons.Default.Refresh) {
                                        Entry(Icons.Default.Refresh, "Lepas semua script",
                                            "${activeIds.size} aktif · Riwayat lokal ${sizeLabel(historyBytes())}", !state.busy()) {
                                            batchAction = "Lepas semua"
                                        }
                                    } }
                                    item { Section("Koleksi script", Icons.AutoMirrored.Filled.List) {
                                        Entry(Icons.Default.KeyboardArrowDown, "Unduh semua script",
                                            "Simpan seluruh koleksi dalam satu ZIP", !state.busy() && cards.isNotEmpty(), ::exportBackup)
                                        Entry(Icons.Default.KeyboardArrowUp, "Pulihkan dari ZIP",
                                            "Tambahkan script dari ekspor Scripis. ID yang sudah ada dilewati.",
                                            !state.busy(), ::restoreBackup)
                                    } }
                                    if (cards.isNotEmpty()) {
                                        item { Text("Script terbesar", color = Muted) }
                                        items(rememberedLargest, key = { it.id() }) { card ->
                                            Surface(shape = CardShape, color = Panel) {
                                                Entry(Icons.AutoMirrored.Filled.List, card.title(), sizeLabel(card.bytes()), !state.busy()) {
                                                    menu = card
                                                }
                                            }
                                        }
                                    }
                                }
                                Page.Look -> {
                                    item { Section("Tema", Icons.Default.Settings) {
                                        OptionSwitch(Icons.Default.Star, "Hitam pekat", "Gunakan latar hitam polos", black) {
                                            black = it
                                            save("black", it)
                                        }
                                        OptionSwitch(Icons.Default.Face, "Gerakan latar",
                                            if (black) "Tersedia pada tema gelap" else "Gerakan lembut di belakang konten",
                                            motion && !black, !black) {
                                            motion = it
                                            save("motion", it)
                                        }
                                    } }
                                    item { Section("Daftar script", Icons.AutoMirrored.Filled.List) {
                                        OptionSwitch(Icons.AutoMirrored.Filled.List, "Daftar ringkas", "Perkecil jarak antarkartu", compact) {
                                            compact = it
                                            save("compact", it)
                                        }
                                        OptionSwitch(Icons.Default.CheckCircle, "Garis tepi", "Tampilkan batas pada kartu", borders) {
                                            borders = it
                                            save("borders", it)
                                        }
                                        OptionSwitch(Icons.Default.Favorite, "Warna kartu", "Gunakan gradasi untuk setiap script", colorful) {
                                            colorful = it
                                            save("colorful", it)
                                        }
                                    } }
                                    item {
                                        PackageRow(PackageCard("preview", "Pratinjau script", 7864320, 0, false), false,
                                            compact, Modifier, colorful, borders) {}
                                    }
                                }
                                Page.About -> item {
                                    Column(Modifier.fillMaxWidth().padding(vertical = 32.dp, horizontal = 16.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                        Image(painterResource(R.drawable.ic_launcher), null, Modifier.size(82.dp).clip(CardShape))
                                        Heading("Scripis")
                                        Text("Versi ${BuildConfig.VERSION_NAME}", color = Muted)
                                        Text("Pengelola script Mobile Legends untuk menyiapkan ZIP, menyimpan koleksi, dan menerapkan script melalui Shizuku atau iAdb.",
                                            textAlign = TextAlign.Center)
                                        OutlinedButton({ browse(Releases.PAGE) }) { Text("GitHub Releases") }
                                        TextButton({ browse("https://github.com/WynnDev-rill/Scripis") }) { Text("Repositori Scripis") }
                                    }
                                }
                                Page.Help -> {
                                    item { Section("Panduan", Icons.Default.Info) {
                                        Entry(Icons.Default.Add, "Impor script", "Ketuk + di tab Script dan pilih ZIP. Scripis merapikan salinan paket.")
                                        Entry(Icons.Default.Info, "Geser cepat", "Tutup game. Geser kanan untuk menerapkan atau kiri untuk melepas. Angkat jari setelah tanda centang muncul. Tindakan langsung berjalan tanpa konfirmasi. Geser kartu terpilih untuk menjalankan pilihan sekaligus.")
                                        Entry(Icons.Default.PlayArrow, "Terapkan script", "Tutup game, jalankan ${state.backend()}, lalu ketuk ⋮ pada script dan pilih Terapkan Script.")
                                        Entry(Icons.Default.Refresh, "Lepas Script", "Tutup game dan aktifkan layanan akses. Ketuk ⋮ pada script aktif, lalu pilih Lepas Script. ZIP tetap di koleksi. Buka Mobile Legends dan periksa resource yang perlu diunduh ulang.")
                                        Entry(Icons.Default.Refresh, "Pindahkan koleksi", "Ekspor ZIP di Pengelola penyimpanan, lalu pulihkan ZIP utuh di perangkat lain.")
                                    } }
                                    item { Section("Proyek", Icons.Default.Star) {
                                        Entry(Icons.AutoMirrored.Filled.List, "Catatan perubahan", "Versi 1.6.3 menambahkan menu Unduhan di bagian atas Pengaturan untuk membuka Scripis Web.")
                                        Entry(Icons.Default.AccountCircle, "Kredit", "WynnDev-rill · Kotlin · Jetpack Compose · Material 3")
                                        Entry(Icons.Default.Lock, "iAdb API", "FileContainer · Lisensi MIT") { browse("https://github.com/FileContainer/iAdb-api") }
                                        Entry(Icons.Default.Lock, "Shizuku API", "RikkaApps · Lisensi MIT") { browse("https://github.com/RikkaApps/Shizuku-API") }
                                    } }
                                }
                                Page.Scripts -> Unit
                            }
                        } else {
                            if (!selecting && (state.showAccess(hideAccess) || update != null)) {
                                item(key = "notices") {
                                    Notices(state, hideAccess, update?.first, ::openAccess,
                                        { hideAccess = true }, { release = update }, { hiddenTag = update?.first.orEmpty() })
                                }
                            }
                            if (visible.isEmpty()) item { Heading("Script") }
                            if (cards.isEmpty()) item {
                                Column(Modifier.fillMaxWidth().gradientCard().padding(22.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Text("Belum ada script", style = MaterialTheme.typography.titleLarge)
                                    Text("Pilih ZIP dari perangkat untuk menyiapkan script Mobile Legends.")
                                    Button(::pick, enabled = !state.busy()) { Text("Pilih ZIP") }
                                }
                            } else if (visible.isEmpty()) item {
                                Text("Script tidak ditemukan", color = Muted)
                                TextButton({ query = ""; range = 0 }) { Text("Tampilkan semua") }
                            }
                            val counts = displayed.entries.groupBy { it.key.first }
                                .mapValues { (_, groups) -> groups.sumOf { it.value.size } }
                            val rendered = mutableSetOf<Boolean>()
                            displayed.forEach { (key, group) ->
                                val (active, letter) = key
                                if (rendered.add(active)) item("section-$active") {
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        Box(Modifier.weight(1f)) { if (active) Heading("Script") else Heading("Belum dipasang", .8f) }
                                        val total = if (active) activeIds.size else cards.size - activeIds.size
                                        val count = counts.getValue(active)
                                        Text(if (count == total) "$count" else "$count dari $total", color = Muted)
                                    }
                                }
                                if (letter.isNotEmpty()) item("group-$active-$letter") {
                                    Text(letter, color = Mint, fontWeight = FontWeight.Bold)
                                }
                                items(group, key = { it.id() }) { card ->
                                    val checked = card.id() in selectedIds
                                    SwipeScript(
                                        modifier = Modifier.animateItem(),
                                        enabled = !state.busy() && (!selecting || checked),
                                        applyCount = if (selecting) selection.size else 1,
                                        detachCount = if (selecting) restorable.size else if (card.active()) 1 else 0,
                                        run = { action ->
                                            val ids = when {
                                                !selecting -> listOf(card.id())
                                                action == SwipeAction.Detach -> restorable
                                                else -> selection.toList()
                                            }
                                            if (selecting) clearSelection()
                                            if (action == SwipeAction.Detach) requestRestore(ids) else requestApply(ids)
                                        }
                                    ) { slide ->
                                        PackageRow(card, !state.busy(), compact, slide, colorful, borders,
                                            selecting = selecting, checked = checked, longPress = { toggle(card.id()) }) {
                                            if (selecting) toggle(card.id()) else menu = card
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        batchAction?.let { action ->
            val ids = if (action == "Lepas semua") activeIds.toList() else if (action == "Lepas") restorable else selection.toList()
            val deleting = action == "Hapus"
            val names = cards.associate { it.id() to it.title() }
            val preview = ids.take(4).mapIndexed { i, id -> "${i + 1}. ${names[id]}" }.joinToString("\n")
            val suffix = if (ids.size > 4) "\n+ ${ids.size - 4} lainnya" else ""
            val detach = deleting && restorable.isNotEmpty()
            val detail = if (detach) REMOVE_ACTIVE
                else if (deleting) "Hanya salinan dalam koleksi Scripis yang akan dihapus."
                else if (action.startsWith("Lepas")) "Tutup Mobile Legends. File yang sudah berubah atau hilang akan dilewati. Game mungkin perlu mengunduh ulang resource."
                else "$APPLY_WARNING Jika jalur sama, script terakhir yang berlaku."
            Confirm("$action ${ids.size} script?", "$detail\n\n$preview$suffix", if (detach) "Lepas dan hapus" else action,
                { batchAction = null }, deleting) {
                clearSelection()
                closeSearch()
                if (detach) requestRemoval(ids, restorable) else if (deleting) deleteScripts(ids) else if (action.startsWith("Lepas")) requestRestore(ids) else requestApply(ids)
            }
        }
        if (filters) ModalBottomSheet(onDismissRequest = { filters = false }, containerColor = Panel) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 22.dp).padding(bottom = 20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Urutkan dan saring", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                    IconButton({ sort = 2; range = 0; grouped = false }) { Icon(Icons.Default.Refresh, "Atur ulang") }
                    IconButton({ filters = false }) { Icon(Icons.Default.Close, "Tutup") }
                }
                ChoiceLine(Icons.AutoMirrored.Filled.List, "Urutkan", listOf("A–Z", "Z–A", "Terbaru", "Terbesar"), sort) { sort = it }
                ChoiceLine(Icons.Default.Search, "Ukuran", listOf("Semua", "< 10 MiB", "≥ 10 MiB"), range) { range = it }
                ChoiceLine(Icons.Default.Star, "Kelompok", listOf("Tidak ada", "Huruf awal"), if (grouped) 1 else 0) { grouped = it == 1 }
            }
        }

        menu?.let { card ->
            ModalBottomSheet(onDismissRequest = { menu = null }, containerColor = Panel) {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(start = 18.dp, end = 18.dp, bottom = 20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).padding(start = 8.dp)) {
                            Text(card.title(), style = MaterialTheme.typography.titleMedium, maxLines = 2,
                                overflow = TextOverflow.Ellipsis)
                            Text("${if (card.active()) "Diterapkan" else "Siap pakai"} · ${sizeLabel(card.bytes())}", color = Muted, style = MaterialTheme.typography.bodySmall)
                        }
                        RoundAction("Tutup", false, { menu = null }) { Icon(Icons.Default.Close, null) }
                    }
                    Spacer(Modifier.height(10.dp))
                    fun choose(action: String) {
                        menu = null
                        dialog = card to action
                    }
                    ActionLine(Icons.Default.PlayArrow, if (card.active()) "Terapkan ulang" else "Terapkan Script") { choose("Terapkan Script") }
                    ActionLine(Icons.Default.Edit, "Ubah nama") { choose("Ubah nama") }
                    if (card.active()) ActionLine(Icons.Default.Refresh, "Lepas Script", Mint) { choose("Lepas Script") }
                    HorizontalDivider(color = Line)
                    ActionLine(Icons.Default.Delete, "Hapus", Red) { choose("Hapus") }
                }
            }
        }

        dialog?.let { (card, action) ->
            val close = { dialog = null }
            when (action) {
                "Terapkan Script" -> Confirm("Terapkan Script?",
                    "$APPLY_WARNING Setelah script dilepas, resource mungkin perlu diunduh ulang.",
                    "Terapkan", close) { requestApply(listOf(card.id())) }
                "Lepas Script" -> Confirm("Lepas script?",
                    "Tutup Mobile Legends. Lepas “${card.title()}”. File yang sudah berubah atau hilang akan dilewati. Periksa resource game setelahnya.",
                    "Lepas", close) { requestRestore(listOf(card.id())) }
                "Hapus" -> if (card.active()) Confirm("Hapus “${card.title()}”?", REMOVE_ACTIVE,
                    "Lepas dan hapus", close, destructive = true) {
                    requestRemoval(listOf(card.id()), listOf(card.id()))
                } else Confirm("Hapus paket?", "Salinan “${card.title()}” akan dihapus dari Scripis.",
                    "Hapus", close, destructive = true) { deleteScripts(listOf(card.id())) }
                "Ubah nama" -> RenameDialog(card, close)
            }
        }
    }

    @Composable
    private fun RenameDialog(card: PackageCard, close: () -> Unit) {
        var value by remember(card.id()) { mutableStateOf(card.title()) }
        AlertDialog(
            onDismissRequest = close,
            title = { Text("Ubah nama") },
            text = { OutlinedTextField(value, { if (it.length <= 100) value = it },
                label = { Text("Nama paket") }, singleLine = true) },
            dismissButton = { TextButton(close) { Text("Batal") } },
            confirmButton = {
                TextButton({ rename(card.id(), value); close() }, enabled = value.isNotBlank()) {
                    Text("Simpan")
                }
            }
        )
    }
}

@Composable
private fun Heading(text: String, scale: Float = 1f) {
    val style = MaterialTheme.typography.headlineMedium
    Text(text, style = style, fontSize = style.fontSize * scale, lineHeight = style.lineHeight * scale, fontWeight = FontWeight.Bold)
}

private fun Modifier.gradientCard() = clip(CardShape).background(CardGradient).border(1.dp, Line, CardShape)

@Composable
private fun Ambient(motion: Boolean) {
    val phase = if (motion && android.animation.ValueAnimator.areAnimatorsEnabled()) {
        rememberInfiniteTransition(label = "Latar").animateFloat(0f, 1f,
            infiniteRepeatable(tween(18000, easing = LinearEasing), RepeatMode.Reverse), label = "Cahaya")
    } else null
    Canvas(Modifier.fillMaxSize()) {
        val t = phase?.value ?: 0.4f
        drawCircle(Color(0xff1c1b1f), size.width * .68f, Offset(size.width * (t * .5f - .2f), size.height * .18f))
        drawCircle(Color(0xff181c1e), size.width * .8f, Offset(size.width * 1.2f, size.height * (.55f + t * .3f)))
    }
}

@Composable
private fun BottomTabs(settings: Boolean, select: (Boolean) -> Unit) {
    val position by animateFloatAsState(if (settings) 1f else 0f, spring(stiffness = 450f), label = "Tab")
    Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(vertical = 10.dp, horizontal = 24.dp),
        contentAlignment = Alignment.Center) {
        BoxWithConstraints(Modifier.widthIn(max = 340.dp).fillMaxWidth().clip(CircleShape)
            .background(Panel).border(1.dp, Line, CircleShape).padding(5.dp)) {
            val half = maxWidth / 2
            Box(Modifier.matchParentSize().offset { IntOffset((half.toPx() * position).roundToInt(), 0) }) {
                Box(Modifier.width(half).fillMaxHeight().background(Mint, CircleShape))
            }
            Row(Modifier.selectableGroup()) {
                for (tab in listOf(false, true)) {
                    val color by animateColorAsState(if (settings == tab) Background else Muted, label = "Warna tab")
                    Column(Modifier.weight(1f).clip(CircleShape).selectable(settings == tab,
                        role = Role.Tab, onClick = { select(tab) }).padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(if (tab) Icons.Default.Settings else Icons.AutoMirrored.Filled.List, null, tint = color)
                        Text(if (tab) "Pengaturan" else "Script", color = color,
                            style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun RoundAction(title: String, active: Boolean, click: () -> Unit, enabled: Boolean = true,
                        content: @Composable () -> Unit) {
    FilledIconButton(click, Modifier.size(48.dp).semantics { contentDescription = title }, enabled,
        colors = IconButtonDefaults.filledIconButtonColors(
            containerColor = if (active) Mint else Panel, contentColor = if (active) Background else Ink)) {
        content()
    }
}

@Composable
private fun FilterGlyph() {
    val color = LocalContentColor.current
    Canvas(Modifier.size(20.dp)) {
        for (i in 0..2) {
            val y = size.height * (.2f + i * .3f)
            drawLine(color, Offset(0f, y), Offset(size.width * (1f - i * .3f), y),
                2.dp.toPx(), StrokeCap.Round)
        }
    }
}

private const val APPLY_WARNING = "Tutup Mobile Legends. File tujuan akan ditimpa tanpa cadangan baru, termasuk yang berubah di luar Scripis."
private const val REMOVE_ACTIVE = "Tutup Mobile Legends dan aktifkan layanan akses. Script aktif akan dilepas sebelum pilihan dihapus dari koleksi. ZIP asli tetap ada. Game mungkin perlu mengunduh ulang resource."

private enum class Page(val title: String) {
    Scripts("Script"), Settings("Pengaturan"), Look("Tampilan"), Storage("Pengelola penyimpanan"),
    Guide("Panduan Shizuku"), About("Scripis"), Help("Bantuan & info")
}

private data class Group(val title: String, val terms: String, val icon: ImageVector)

@Composable
private fun Entry(icon: ImageVector, title: String, detail: String, enabled: Boolean = true,
                  action: (() -> Unit)? = null) {
    val clickable = if (action == null) Modifier else Modifier.clickable(enabled = enabled, onClick = action)
    Row(Modifier.fillMaxWidth().then(clickable).padding(horizontal = 16.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Icon(icon, null, Modifier.size(22.dp), tint = if (enabled) Ink else Muted)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = if (enabled) Ink else Muted)
            Text(detail, color = Muted, style = MaterialTheme.typography.bodySmall)
        }
        if (action != null) Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Muted)
    }
}

@Composable
private fun OptionSwitch(icon: ImageVector, title: String, detail: String, checked: Boolean,
                         enabled: Boolean = true, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().toggleable(checked, enabled, Role.Switch, change).padding(end = 12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) { Entry(icon, title, detail, enabled) }
        Switch(checked, null, enabled = enabled,
            thumbContent = { Icon(if (checked) Icons.Default.Check else Icons.Default.Close, null, Modifier.size(15.dp)) },
            colors = SwitchDefaults.colors(checkedTrackColor = Ink, checkedThumbColor = Background,
                checkedIconColor = Ink, uncheckedTrackColor = Line, uncheckedThumbColor = Muted))
    }
}

@Composable
private fun ActionLine(icon: ImageVector, title: String, color: Color = Ink, click: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = click).heightIn(min = 56.dp).padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = color)
        Text(title, color = color)
    }
}

@Composable
private fun ChoiceLine(icon: ImageVector, label: String, choices: List<String>, index: Int, select: (Int) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().clickable { expanded = true }.heightIn(min = 58.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(icon, null)
        Text(label, Modifier.weight(1f))
        Box {
            Text(choices[index], color = Muted)
            DropdownMenu(expanded, { expanded = false }) {
                choices.forEachIndexed { i, title ->
                    DropdownMenuItem(text = { Text(title) }, onClick = { select(i); expanded = false },
                        trailingIcon = { if (index == i) Icon(Icons.Default.Check, null) })
                }
            }
        }
        Icon(Icons.Default.KeyboardArrowDown, null)
    }
}

@Composable
private fun Section(title: String, icon: ImageVector, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(icon, null, Modifier.size(18.dp), tint = Muted)
            Text(title, color = Muted, style = MaterialTheme.typography.titleSmall)
        }
        Column(Modifier.fillMaxWidth().clip(CardShape).background(Panel), verticalArrangement = Arrangement.spacedBy(2.dp), content = content)
    }
}

private fun sizeLabel(bytes: Long) = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1048576 -> "%.1f KiB".format(bytes / 1024.0)
    else -> "%.1f MiB".format(bytes / 1048576.0)
}

@Composable
private fun PackageRow(card: PackageActivity.PackageCard, enabled: Boolean, compact: Boolean,
                       modifier: Modifier, colorful: Boolean, borders: Boolean,
                       selecting: Boolean = false, checked: Boolean = false,
                       longPress: (() -> Unit)? = null, open: () -> Unit) {
    val accent = listOf(0xff852a55, 0xff5b4097, 0xff934030, 0xff29605e, 0xff485a96)
        .map { Color(it) }[(card.id().hashCode() and Int.MAX_VALUE) % 5]
    val brush = remember(accent) { Brush.horizontalGradient(listOf(accent, Color(0xff253654), Color(0xff10565c))) }
    val opacity by animateFloatAsState(if (selecting && !checked) .58f else 1f, label = "Pilihan")
    Row(modifier.fillMaxWidth().alpha(opacity).clip(CardShape)
        .semantics { if (selecting) selected = checked }
        .then(if (colorful) Modifier.background(brush) else Modifier.background(Panel))
        .then(if (borders) Modifier.border(1.dp, Color(0x33ffffff), CardShape) else Modifier)
        .combinedClickable(enabled = enabled, onClickLabel = if (selecting) "Ubah pilihan" else "Buka opsi", onLongClickLabel = "Pilih script",
            onLongClick = longPress, onClick = open).padding(start = 14.dp, end = 4.dp,
            top = if (compact) 6.dp else 14.dp, bottom = if (compact) 6.dp else 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(if (compact) 38.dp else 48.dp).background(Color(0x44ffffff), CircleShape)
            .border(1.dp, Color(0x50ffffff), CircleShape), contentAlignment = Alignment.Center) {
            Text(card.title().take(1).uppercase(), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(card.title(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                maxLines = if (compact) 1 else 2, overflow = TextOverflow.Ellipsis)
            Text("${if (card.active()) "Diterapkan" else "Siap pakai"}  ·  ${sizeLabel(card.bytes())}", color = Color(0xffdcf4f4),
                style = MaterialTheme.typography.labelMedium)
        }
        if (selecting) {
            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.size(26.dp).border(2.dp, if (checked) Ink else Muted, CircleShape)
                    .background(if (checked) Ink else Color.Transparent, CircleShape), contentAlignment = Alignment.Center) {
                    if (checked) Icon(Icons.Default.Check, null, Modifier.size(18.dp), tint = Background)
                }
            }
        } else {
            IconButton(open, enabled = enabled) { Icon(Icons.Default.MoreVert, "Opsi ${card.title()}") }
        }
    }
}

@Composable
private fun SelectionPanel(
    count: Int,
    onlySelected: Boolean,
    allSelected: Boolean,
    restoreCount: Int, restore: () -> Unit,
    showSelection: () -> Unit,
    selectAll: () -> Unit,
    close: () -> Unit,
    applyScripts: () -> Unit,
    deleteScripts: () -> Unit
) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
        .background(Brush.verticalGradient(listOf(Color(0xff203036), Background)))
        .navigationBarsPadding().padding(horizontal = 18.dp, vertical = 8.dp)) {
        Box(Modifier.align(Alignment.CenterHorizontally).size(32.dp, 4.dp).background(Line, CircleShape))
        Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("$count dipilih", Modifier.weight(1f), fontWeight = FontWeight.Bold)
            RoundAction(if (onlySelected) "Tampilkan semua" else "Lihat pilihan", onlySelected, showSelection) {
                Icon(Icons.AutoMirrored.Filled.List, null)
            }
            RoundAction(if (allSelected) "Batalkan semua" else "Pilih semua yang terlihat", allSelected, selectAll) {
                Icon(Icons.Default.Done, null)
            }
            RoundAction("Keluar dari mode pilihan", false, close) { Icon(Icons.Default.Close, null) }
        }
        ActionLine(Icons.Default.PlayArrow, "Terapkan $count script", Mint, applyScripts)
        if (restoreCount > 0) ActionLine(Icons.Default.Refresh, "Lepas $restoreCount script", Mint, restore)
        HorizontalDivider(color = Line)
        ActionLine(Icons.Default.Delete, "Hapus $count script", Red, deleteScripts)
    }
}

@Composable
private fun Confirm(title: String, detail: String, confirm: String, close: () -> Unit,
                    destructive: Boolean = false, action: () -> Unit) {
    AlertDialog(
        onDismissRequest = close,
        title = { Text(title) },
        text = { Text(detail, Modifier.verticalScroll(rememberScrollState())) },
        dismissButton = { TextButton(close) { Text("Batal") } },
        confirmButton = {
            TextButton({ close(); action() }) {
                Text(confirm, color = if (destructive) Red else Mint)
            }
        }
    )
}

@Composable
private fun SetupSteps(iadb: Boolean) {
    val wireless = android.os.Build.VERSION.SDK_INT >= 30
    val steps = if (wireless) listOf(
        "Sambungkan Wi-Fi. Di Setelan HP, ketuk Nomor bentukan 7 kali untuk membuka Opsi pengembang.",
        "Aktifkan Debugging nirkabel di Opsi pengembang.",
        if (iadb) "Di iAdb, ketuk Pairing. Di Debugging nirkabel, pilih Sambungkan perangkat dengan kode."
        else "Di Shizuku, ketuk Penyandingan dan izinkan notifikasi. Di Debugging nirkabel, pilih Sambungkan perangkat dengan kode.",
        if (iadb) "Ikuti petunjuk iAdb untuk memasukkan kode penyandingan. Kembali ke iAdb lalu aktifkan Start iAdb."
        else "Masukkan kode 6 digit lewat notifikasi Shizuku. Kembali ke Shizuku dan ketuk Mulai."
    ) else listOf(
        "Di Setelan HP, ketuk Nomor bentukan 7 kali. Buka Opsi pengembang dan aktifkan Debugging USB.",
        "Hubungkan HP ke komputer tepercaya dengan ADB. Izinkan debugging saat diminta.",
        "Buka Shizuku, pilih metode komputer, lalu jalankan perintah yang ditampilkan di terminal komputer."
    )
    Section(if (wireless) "Lewat Wi-Fi · Android 11+" else "Lewat komputer · Android 8–10", Icons.Default.PlayArrow) {
        (steps + "Kembali ke Scripis, ketuk Minta izin lalu pilih Izinkan. Tidak perlu memulai ulang HP.")
            .forEachIndexed { index, step ->
                Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(26.dp).background(Color.White.copy(alpha = .10f), CircleShape), contentAlignment = Alignment.Center) {
                        Text((index + 1).toString(), style = MaterialTheme.typography.labelLarge)
                    }
                    Text(step, style = MaterialTheme.typography.bodyMedium, color = Ink)
                }
            }
    }
}

@Composable
private fun Notices(state: PackageActivity.ScreenState, hidden: Boolean, tag: String?,
                    grant: () -> Unit, hide: () -> Unit, update: () -> Unit, dismissUpdate: () -> Unit) {
    val allowed = state.allowed()
    val accessVisible = state.showAccess(hidden)
    val stacked = accessVisible && tag != null
    var expanded by rememberSaveable(tag, stacked) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().animateContentSize()) {
        if (accessVisible) key(allowed) {
            Notice(
                when {
                    allowed -> "Akses ${state.backend()} aktif"
                    !state.installed() -> "${state.backend()} belum terpasang"
                    !state.running() -> "${state.backend()} belum berjalan"
                    else -> "Izin ${state.backend()} diperlukan"
                },
                when {
                    allowed -> "Script bisa diterapkan · Geser untuk menutup"
                    !state.installed() -> "Ketuk untuk mengunduh dari Google Play"
                    !state.running() -> "Ketuk untuk menjalankan ${state.backend()}"
                    else -> "Ketuk untuk mengizinkan Scripis"
                },
                if (allowed) Icons.Default.Check else Icons.Default.Lock,
                if (allowed) Color(0xff193c29) else Color(0xff502328),
                if (allowed) Color(0xff327d4b) else Color(0xffa3363c),
                if (allowed || state.busy()) null else grant,
                if (allowed) hide else null
            )
        }
        if (stacked) {
            Box(Modifier.fillMaxWidth().padding(horizontal = 10.dp).height(6.dp)
                .background(Color(0xff545458), RoundedCornerShape(bottomStart = 18.dp, bottomEnd = 18.dp)))
            TextButton({ expanded = !expanded }, Modifier.align(Alignment.End),
                colors = ButtonDefaults.textButtonColors(containerColor = Panel, contentColor = Ink)) {
                Icon(if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown, null)
                Text(if (expanded) "Tutup" else "+1  Pembaruan", style = MaterialTheme.typography.labelMedium)
            }
        }
        if (tag != null && (!stacked || expanded)) key(tag) {
            Notice("Scripis $tag tersedia", "Ketuk untuk melihat pembaruan", Icons.Default.Refresh,
                Color(0xff353642), Color(0xff55566a), update, dismissUpdate)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Notice(title: String, detail: String, icon: ImageVector, background: Color,
                   accent: Color, action: (() -> Unit)?, dismiss: (() -> Unit)?) {
    val card = @Composable {
        val tap = if (action != null) Modifier.clickable(onClick = action) else Modifier
        Row(Modifier.fillMaxWidth().clip(CardShape).background(background)
            .border(1.dp, Color.White.copy(alpha = .18f), CardShape).then(tap)
            .semantics { liveRegion = LiveRegionMode.Polite }
            .padding(start = 14.dp, end = 6.dp, top = 14.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(42.dp).background(accent, CircleShape), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = Color.White)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, color = Color.White, style = MaterialTheme.typography.titleSmall)
                Text(detail, color = Color.White.copy(alpha = .82f), style = MaterialTheme.typography.bodySmall)
            }
            if (dismiss != null) IconButton(dismiss) { Icon(Icons.Default.Close, "Tutup $title") }
            else Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.padding(end = 6.dp))
        }
    }
    if (dismiss == null) card() else {
        val swipe = rememberSwipeToDismissBoxState()
        LaunchedEffect(swipe.currentValue) {
            if (swipe.currentValue != SwipeToDismissBoxValue.Settled) dismiss()
        }
        SwipeToDismissBox(state = swipe, backgroundContent = {}) { card() }
    }
}

internal enum class SwipeAction { Apply, Detach }

internal fun swipeAction(distance: Float, threshold: Float, detachCount: Int): SwipeAction? = when {
    threshold <= 0f -> null
    distance >= threshold -> SwipeAction.Apply
    distance <= -threshold && detachCount > 0 -> SwipeAction.Detach
    else -> null
}

@Composable
private fun SwipeScript(
    modifier: Modifier, enabled: Boolean, applyCount: Int, detachCount: Int,
    run: (SwipeAction) -> Unit, content: @Composable (Modifier) -> Unit
) {
    val perform by rememberUpdatedState(run)
    var drag by remember { mutableFloatStateOf(0f) }
    var threshold by remember { mutableFloatStateOf(0f) }
    val offset by animateFloatAsState(drag,
        animationSpec = if (drag == 0f) tween(175) else snap(), label = "Geser script")
    val gestures = if (!enabled) Modifier else Modifier.pointerInput(applyCount, detachCount) {
        try {
            detectHorizontalDragGestures(
                onDragStart = { threshold = (size.width * .30f).coerceIn(76.dp.toPx(), 112.dp.toPx()) },
                onDragEnd = {
                    val action = swipeAction(drag, threshold, detachCount)
                    drag = 0f
                    if (action != null) perform(action)
                },
                onDragCancel = { drag = 0f }
            ) { change, delta ->
                change.consume()
                val limit = threshold * 1.35f
                drag = (drag + delta).coerceIn(if (detachCount > 0) -limit else 0f, limit)
            }
        } finally {
            drag = 0f
        }
    }
    Box(modifier.fillMaxWidth().clip(CardShape).then(gestures)) {
        if (offset != 0f) {
            val apply = offset > 0f
            val ready = swipeAction(offset, threshold, detachCount) != null
            val count = if (apply) applyCount else detachCount
            val label = if (apply) "Terapkan" else "Lepas"
            val color = if (apply) Color(0xff12643d) else Color(0xff98262e)
            Box(Modifier.matchParentSize().background(if (ready) color else color.copy(alpha = .72f)),
                contentAlignment = if (apply) AbsoluteAlignment.CenterLeft else AbsoluteAlignment.CenterRight) {
                Column(Modifier.width(86.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(if (ready) Icons.Default.Check else if (apply) Icons.Default.PlayArrow else Icons.Default.Refresh,
                        null, Modifier.size(21.dp), tint = Color.White)
                    Text(if (applyCount > 1) "$label $count" else label, color = Color.White,
                        style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
            }
        }
        content(Modifier.absoluteOffset { IntOffset(offset.roundToInt(), 0) })
    }
}

internal fun scriptGroups(cards: List<PackageActivity.PackageCard>, sort: Int = 2, grouped: Boolean = false):
    Map<Pair<Boolean, String>, List<PackageActivity.PackageCard>> {
    val ordered = when (sort) {
        1 -> cards.reversed()
        2 -> cards.sortedByDescending { it.added() }
        3 -> cards.sortedByDescending { it.bytes() }
        else -> cards
    }
    val (active, pending) = ordered.partition { it.active() }
    return (pending + active).groupBy { it.active() to if (grouped) it.title().take(1).uppercase() else "" }
}
