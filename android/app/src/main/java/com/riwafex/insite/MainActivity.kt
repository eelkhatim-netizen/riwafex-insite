package com.riwafex.insite

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlertDialog
import android.content.ClipData
import android.content.ContentValues
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import android.webkit.GeolocationPermissions
import android.webkit.JavascriptInterface
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import org.json.JSONArray
import java.io.File
import androidx.webkit.WebViewAssetLoader
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

/**
 * Riwafex InSite for Android.
 * The app UI is the InSite web app bundled inside the APK (assets/web), served locally
 * through WebViewAssetLoader - nothing is loaded from the internet and it works offline.
 * This shell adds one thing the browser cannot do: live radio readings for both SIMs,
 * exposed to the page as window.InSiteNative.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var web: WebView
    private lateinit var radio: RadioReader
    private var fileCallback: ValueCallback<Array<Uri>>? = null
    private var usedFallback = false
    private var lastBack = 0L

    private val pickFiles =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
            val cb = fileCallback
            fileCallback = null
            cb?.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(res.resultCode, res.data))
        }

    private val askPerms =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            radio.start()
        }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        radio = RadioReader(this)
        if (BuildConfig.DEBUG) WebView.setWebContentsDebuggingEnabled(true)
        web = WebView(this)
        setContentView(web)

        val assetLoader = WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(this))
            .build()

        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.settings.allowFileAccess = false
        web.settings.setGeolocationEnabled(true)
        web.addJavascriptInterface(Bridge(), "InSiteNative")

        web.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
                assetLoader.shouldInterceptRequest(request.url)

            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                if (request.isForMainFrame && !usedFallback) {
                    usedFallback = true
                    view.loadUrl(FALLBACK_URL)
                }
            }

            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val url = request.url.toString()
                val own = (BuildConfig.WEB_URL.isNotBlank() && url.startsWith(BuildConfig.WEB_URL)) ||
                    request.url.host == "appassets.androidplatform.net"
                if (own) return false
                return try {
                    startActivity(Intent(Intent.ACTION_VIEW, request.url)); true
                } catch (e: Exception) {
                    false
                }
            }
        }

        web.webChromeClient = object : WebChromeClient() {
            // The page asks for GPS coordinates (site location); the app already holds the location permission.
            override fun onGeolocationPermissionsShowPrompt(origin: String, callback: GeolocationPermissions.Callback) {
                callback.invoke(origin, hasLocation(), false)
            }

            override fun onShowFileChooser(
                view: WebView,
                callback: ValueCallback<Array<Uri>>,
                params: WebChromeClient.FileChooserParams
            ): Boolean {
                fileCallback?.onReceiveValue(null)
                fileCallback = callback
                return try {
                    val intent = params.createIntent()
                    if (params.mode == WebChromeClient.FileChooserParams.MODE_OPEN_MULTIPLE) {
                        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                    }
                    pickFiles.launch(intent)
                    true
                } catch (e: Exception) {
                    fileCallback = null
                    false
                }
            }
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                // Let the page close its own dialog / menu / sheet or step back to the project list first
                web.evaluateJavascript("(window.__insiteBack&&window.__insiteBack())?'1':'0'") { r ->
                    if (r?.contains("1") == true) return@evaluateJavascript
                    if (System.currentTimeMillis() - lastBack < 2000) finish()
                    else {
                        lastBack = System.currentTimeMillis()
                        android.widget.Toast.makeText(this@MainActivity, "اضغط رجوع مرة أخرى للخروج", android.widget.Toast.LENGTH_SHORT).show()
                    }
                }
            }
        })

        if (savedInstanceState != null) {
            web.restoreState(savedInstanceState)
        } else {
            web.loadUrl(if (BuildConfig.WEB_URL.isNotBlank()) BuildConfig.WEB_URL else FALLBACK_URL)
        }
        requestPermissionsIfNeeded()
        checkForUpdate()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        web.saveState(outState)
    }

    override fun onResume() {
        super.onResume()
        if (hasLocation()) radio.start()
    }

    override fun onPause() {
        super.onPause()
        radio.stop()
    }

    private fun hasLocation() =
        ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    private fun requestPermissionsIfNeeded() {
        val need = listOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.READ_PHONE_STATE
        ).filter { ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED }
        if (need.isEmpty()) radio.start() else askPerms.launch(need.toTypedArray())
    }

    /** Methods callable from the web page as window.InSiteNative.* */
    inner class Bridge {
        @JavascriptInterface
        fun getCells(): String = radio.snapshot()

        @JavascriptInterface
        fun version(): String = BuildConfig.VERSION_NAME

        /** kind = "app" (app permissions page) or "location" (system location switch). */
        @JavascriptInterface
        fun openSettings(kind: String) {
            runOnUiThread {
                try {
                    if (kind == "location") {
                        startActivity(Intent(android.provider.Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                    } else {
                        startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + packageName)))
                    }
                } catch (_: Exception) {
                }
            }
        }

        /** Share one or more files (report as PDF / Word / page images) through the Android share sheet. */
        @JavascriptInterface
        fun shareFiles(json: String): Boolean = try {
            val arr = JSONArray(json)
            val dir = File(cacheDir, "share").apply { deleteRecursively(); mkdirs() }
            val uris = ArrayList<Uri>()
            val mimes = HashSet<String>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val f = File(dir, o.getString("n").replace(Regex("[\\\\/:*?\"<>|]"), "_"))
                f.writeBytes(Base64.decode(o.getString("b"), Base64.DEFAULT))
                uris.add(FileProvider.getUriForFile(this@MainActivity, "$packageName.files", f))
                mimes.add(o.optString("m", "application/octet-stream"))
            }
            val type = if (mimes.size == 1) mimes.first() else "*/*"
            val send = if (uris.size == 1) {
                Intent(Intent.ACTION_SEND).apply { putExtra(Intent.EXTRA_STREAM, uris[0]) }
            } else {
                Intent(Intent.ACTION_SEND_MULTIPLE).apply { putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris) }
            }
            send.type = type
            send.clipData = ClipData.newRawUri(null, uris[0]).apply { for (k in 1 until uris.size) addItem(ClipData.Item(uris[k])) }
            send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            runOnUiThread { startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)) }
            uris.isNotEmpty()
        } catch (e: Exception) {
            false
        }

        /** GET for the tower database (OpenCelliD). The WebView page cannot call it directly because of CORS. */
        @JavascriptInterface
        fun httpGet(id: String, url: String) {
            thread {
                var code = 0
                var body: String
                try {
                    val u = URL(url)
                    if (u.protocol != "https" || !(u.host == "opencellid.org" || u.host.endsWith(".opencellid.org"))) throw SecurityException("host not allowed")
                    val c = u.openConnection() as HttpURLConnection
                    c.connectTimeout = 15000
                    c.readTimeout = 25000
                    c.setRequestProperty("User-Agent", "RiwafexInSite/" + BuildConfig.VERSION_NAME)
                    code = c.responseCode
                    body = (if (code < 400) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
                } catch (e: Exception) {
                    body = "{\"error\":" + JSONObject.quote(e.javaClass.simpleName + ": " + (e.message ?: "")) + "}"
                }
                val js = "window.__httpCb&&window.__httpCb(" + JSONObject.quote(id) + "," + code + "," + JSONObject.quote(body) + ")"
                runOnUiThread { web.evaluateJavascript(js, null) }
            }
        }

        @JavascriptInterface
        fun requestPermissions() {
            runOnUiThread { requestPermissionsIfNeeded() }
        }

        @JavascriptInterface
        fun saveFile(name: String, base64: String, mime: String): Boolean = try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, name)
                put(MediaStore.Downloads.MIME_TYPE, mime)
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Riwafex InSite")
            }
            val uri = contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("insert failed")
            contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
            // Reports open straight away (view, or share by WhatsApp / e-mail from the viewer)
            if (mime == "application/pdf" || mime == "text/html" || mime.startsWith("application/vnd.openxmlformats")) {
                runOnUiThread {
                    try {
                        val view = Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(uri, mime)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        startActivity(Intent.createChooser(view, name))
                    } catch (_: Exception) {
                    }
                }
            }
            true
        } catch (e: Exception) {
            false
        }
    }

    /** Looks for a newer APK in the repository's GitHub Releases and offers it. */
    private fun checkForUpdate() {
        val repo = BuildConfig.GH_REPO
        if (repo.isBlank()) return
        thread {
            try {
                val conn = URL("https://api.github.com/repos/$repo/releases/latest").openConnection() as HttpURLConnection
                conn.setRequestProperty("Accept", "application/vnd.github+json")
                conn.connectTimeout = 8000
                conn.readTimeout = 8000
                if (conn.responseCode != 200) return@thread
                val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
                val latest = json.optString("tag_name").removePrefix("v").toIntOrNull() ?: return@thread
                if (latest <= BuildConfig.VERSION_CODE) return@thread
                var url = json.optString("html_url")
                val assets = json.optJSONArray("assets")
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val a = assets.getJSONObject(i)
                        if (a.optString("name").endsWith(".apk")) url = a.optString("browser_download_url")
                    }
                }
                runOnUiThread {
                    if (isFinishing) return@runOnUiThread
                    AlertDialog.Builder(this)
                        .setTitle("تحديث متاح")
                        .setMessage("يتوفر إصدار جديد من تطبيق InSite للجوال ($latest). الإصدار الحالي: ${BuildConfig.VERSION_CODE}.")
                        .setPositiveButton("تنزيل التحديث") { _, _ ->
                            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                        }
                        .setNegativeButton("لاحقاً", null)
                        .show()
                }
            } catch (_: Exception) {
            }
        }
    }

    companion object {
        const val FALLBACK_URL = "https://appassets.androidplatform.net/assets/web/index.html"
    }
}
