package com.tercad.zwyka

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.window.ComposeViewport
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import org.w3c.dom.Worker
import app.cash.sqldelight.driver.worker.WebWorkerDriver
import com.tercad.zwyka.infrastructures.Database
import com.tercad.zwyka.core.notifications.InProcessReminderScheduler
import com.tercad.zwyka.core.notifications.Reminder
import com.tercad.zwyka.core.notifications.ReminderScheduler
import kotlinx.browser.window
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.await
import org.khronos.webgl.ArrayBuffer
import org.khronos.webgl.Int8Array
import org.khronos.webgl.get
import org.w3c.fetch.Response

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    val driver = WebWorkerDriver(createSqlJsWorker())
    val database = Database(driver)
    val reminderScheduler = WebReminderScheduler()

    ComposeViewport {
        val fontFamilyResolver = LocalFontFamilyResolver.current
        val fonts = remember(fontFamilyResolver) { WebFonts(fontFamilyResolver) }
        var fontsLoaded by remember { mutableStateOf(false) }
        LaunchedEffect(fonts) {
            fonts.preloadCommon()
            fontsLoaded = true
        }
        if (fontsLoaded) {
            App(
                database = database,
                initializeDatabase = { initializeDatabase(driver) },
                reminderScheduler = reminderScheduler,
                fileTransfer = WebFileTransfer(),
                prepareLanguage = fonts::preloadLanguage,
            )
        }
    }
}

/*
 * The browser canvas has no system fonts: the bundled font misses Arabic (ar, fa), Devanagari (hi),
 * Georgian (ka), CJK (ja, ko, zh) and some other symbols (ʻ, ⌘, ≤, ▣, ...).
 * Preloaded fonts are the fallback of every text.
 * Full CJK fonts weigh megabytes: they are loaded from a CDN once their language is chosen,
 * until then only the language names (of the language selector) are shown.
 */
private class WebFonts(private val resolver: FontFamily.Resolver) {
    private val loaded = mutableSetOf<String>()

    suspend fun preloadCommon() = preload(
        BUNDLED_FONTS + "NotoSansArabic-Regular.ttf",
        BUNDLED_FONTS + "NotoSansDevanagari-Regular.ttf",
        BUNDLED_FONTS + "NotoSansGeorgian-Regular.ttf",
        BUNDLED_FONTS + "NotoSansJP-Names.otf",
        BUNDLED_FONTS + "NotoSansKR-Names.otf",
        BUNDLED_FONTS + "NotoSansSC-Names.otf",
        BUNDLED_FONTS + "NotoSansTC-Names.otf",
        BUNDLED_FONTS + "NotoSans-Extra.ttf",
        BUNDLED_FONTS + "NotoSansSymbols2-Extra.ttf",
        BUNDLED_FONTS + "NotoSansMath-Extra.ttf",
    )

    suspend fun preloadLanguage(tag: String?) {
        val region = cjkRegion(tag ?: browserLanguage()) ?: return
        preload("$CJK_FONTS/$region/NotoSans$region-Regular.otf")
    }

    private suspend fun preload(vararg urls: String) {
        // Without a font the text is still shown, only its missing symbols are not.
        val fonts = coroutineScope {
            urls.filter { it !in loaded }.map { url ->
                async { runCatching { Font(url, fetchBytes(url)) }.getOrNull()?.also { loaded += url } }
            }.awaitAll().filterNotNull()
        }
        // A family preloads only its first font of a style: each font is a family of its own
        fonts.forEach { font -> runCatching { resolver.preload(FontFamily(font)) } }
    }

    private fun cjkRegion(tag: String): String? {
        val language = tag.lowercase()
        return when {
            language.startsWith("ja") -> "JP"
            language.startsWith("ko") -> "KR"
            language.startsWith("zh") && TRADITIONAL_CHINESE.any { it in language } -> "TC"
            language.startsWith("zh") -> "SC"
            else -> null
        }
    }

    private companion object {
        const val BUNDLED_FONTS = "fonts/"
        // Pinned release of github.com/notofonts/noto-cjk, served with CORS by jsDelivr
        const val CJK_FONTS = "https://cdn.jsdelivr.net/gh/notofonts/noto-cjk@Sans2.004/Sans/SubsetOTF"
        val TRADITIONAL_CHINESE = listOf("-tw", "-hk", "-mo", "-hant")
    }
}

// The browser's own language: navigator.language is overridden by the chosen one
private fun browserLanguage(): String = js("Intl.DateTimeFormat().resolvedOptions().locale")

private suspend fun fetchBytes(url: String): ByteArray {
    val response = window.fetch(url).await<Response>()
    if (!response.ok) error("Unable to load $url: ${response.status}")
    val bytes = Int8Array(response.arrayBuffer().await<ArrayBuffer>())
    return ByteArray(bytes.length) { bytes[it] }
}

/*
 * Browser notifications, shown while the application is open in a tab.
 */
private class WebReminderScheduler : ReminderScheduler {
    private val scheduler = InProcessReminderScheduler(MainScope()) { reminder ->
        showNotification(reminder.title, reminder.text, "zwyka-reminder-${reminder.id}")
    }

    override fun schedule(reminders: List<Reminder>) = scheduler.schedule(reminders)

    override fun requestPermission() = requestNotificationPermission()
}

private fun requestNotificationPermission(): Unit = js(
    """{
        if (typeof Notification !== "undefined" && Notification.permission === "default") {
            Notification.requestPermission();
        }
    }""",
)

// Mobile browsers allow notifications only through the service worker.
// `renotify` alerts again even when a previous notification with the same tag is still listed.
private fun showNotification(title: String, body: String, tag: String): Unit = js(
    """{
        if (typeof Notification === "undefined" || Notification.permission !== "granted") return;
        const options = { body: body, icon: "favicon.ico", tag: tag, renotify: true };
        const fallback = () => new Notification(title, options);
        if ("serviceWorker" in navigator) {
            navigator.serviceWorker.getRegistration()
                .then((registration) => registration ? registration.showNotification(title, options) : fallback())
                .catch(fallback);
        } else {
            fallback();
        }
    }""",
)

private fun createSqlJsWorker(): Worker =
    js("""new Worker(new URL("@cashapp/zwyka-sqljs-worker/sqljs.worker.js", import.meta.url))""")

private suspend fun initializeDatabase(driver: SqlDriver) {
    val currentVersion = driver.executeQuery(
        identifier = null,
        sql = "PRAGMA user_version",
        mapper = { cursor ->
            val hasRow = cursor.next().value
            QueryResult.Value(if (hasRow) cursor.getLong(0) ?: 0L else 0L)
        },
        parameters = 0,
    ).await()

    // One transaction so a failed migration cannot leave a half-migrated schema in IndexedDB.
    Database(driver).transaction {
        when {
            currentVersion == 0L -> Database.Schema.create(driver).await()
            currentVersion < Database.Schema.version ->
                Database.Schema.migrate(driver, currentVersion, Database.Schema.version).await()
            currentVersion > Database.Schema.version ->
                error("Database schema $currentVersion is newer than this app supports.")
        }

        if (currentVersion < Database.Schema.version) {
            driver.execute(
                identifier = null,
                sql = "PRAGMA user_version = ${Database.Schema.version}",
                parameters = 0,
            ).await()
        }
    }
}
