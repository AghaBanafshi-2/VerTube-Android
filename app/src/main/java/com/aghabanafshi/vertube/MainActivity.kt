package com.aghabanafshi.vertube

import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.View
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private lateinit var webView: WebView
    private lateinit var progress: ProgressBar
    private lateinit var errorView: TextView
    private val worker = Executors.newSingleThreadExecutor()
    private val handler = Handler(Looper.getMainLooper())
    private var downloadId = -1L
    private var progressDialog: AlertDialog? = null
    private var progressBar: ProgressBar? = null
    private var progressLabel: TextView? = null

    private val updateFileUrl = "https://raw.githubusercontent.com/AghaBanafshi-2/VerTube-Android/main/latest.txt"
    private val updatePrefs by lazy { getSharedPreferences("app_updates", MODE_PRIVATE) }

    private val downloadReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L) == downloadId) {
                handler.removeCallbacks(progressPoll)
                progressDialog?.dismiss()
                val manager = getSystemService(DOWNLOAD_SERVICE) as DownloadManager
                val downloadedUri = manager.getUriForDownloadedFile(downloadId)
                if (downloadedUri != null) {
                    updatePrefs.edit().putString("downloaded_apk_uri", downloadedUri.toString()).apply()
                    installDownloadedApk(downloadedUri)
                } else {
                    Toast.makeText(this@MainActivity, "دانلود آپدیت ناموفق بود؛ دوباره تلاش کنید.", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private val progressPoll = object : Runnable {
        override fun run() {
            if (downloadId == -1L) return
            val manager = getSystemService(DOWNLOAD_SERVICE) as DownloadManager
            val cursor = manager.query(DownloadManager.Query().setFilterById(downloadId))
            cursor?.use {
                if (it.moveToFirst()) {
                    val status = it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                    val total = it.getLong(it.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
                    val soFar = it.getLong(it.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                    if (total > 0) {
                        val percent = ((soFar * 100) / total).toInt().coerceIn(0, 100)
                        progressBar?.isIndeterminate = false
                        progressBar?.progress = percent
                        progressLabel?.text = "در حال دانلود آپدیت… $percent٪"
                    } else {
                        progressLabel?.text = "در حال دانلود آپدیت…"
                    }
                    if (status == DownloadManager.STATUS_FAILED) {
                        handler.removeCallbacks(this)
                        progressDialog?.dismiss()
                        Toast.makeText(this@MainActivity, "دانلود آپدیت انجام نشد.", Toast.LENGTH_LONG).show()
                        return
                    }
                }
            }
            handler.postDelayed(this, 400)
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        registerDownloadReceiver()

        val root = FrameLayout(this).apply { setBackgroundColor(Color.rgb(20, 17, 34)) }
        webView = WebView(this)
        progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            isIndeterminate = false
            max = 100
            progressTintList = android.content.res.ColorStateList.valueOf(Color.rgb(167, 139, 250))
            progressBackgroundTintList = android.content.res.ColorStateList.valueOf(Color.rgb(55, 48, 75))
        }
        errorView = TextView(this).apply {
            text = "اتصال به ورتیوب برقرار نشد.\nاتصال اینترنت را بررسی کنید و دوباره تلاش کنید."
            setTextColor(Color.WHITE)
            textSize = 16f
            gravity = android.view.Gravity.CENTER
            setPadding(32, 32, 32, 32)
            visibility = View.GONE
            setOnClickListener { loadHome() }
        }

        root.addView(webView, FrameLayout.LayoutParams(-1, -1))
        root.addView(progress, FrameLayout.LayoutParams(-1, 5))
        root.addView(errorView, FrameLayout.LayoutParams(-1, -1))
        setContentView(root)

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            loadsImagesAutomatically = true
            mediaPlaybackRequiresUserGesture = true
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            setSupportMultipleWindows(false)
            javaScriptCanOpenWindowsAutomatically = false
            allowFileAccess = false
            allowContentAccess = true
        }
        WebView.setWebContentsDebuggingEnabled(BuildConfig.DEBUG)
        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                progress.progress = newProgress
                progress.visibility = if (newProgress in 1..99) View.VISIBLE else View.GONE
            }
        }
        webView.webViewClient = object : WebViewClient() {
            override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                errorView.visibility = View.GONE
                progress.visibility = View.VISIBLE
            }
            override fun onPageFinished(view: WebView?, url: String?) { progress.visibility = View.GONE }
            override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
                if (request?.isForMainFrame == true) {
                    progress.visibility = View.GONE
                    errorView.visibility = View.VISIBLE
                }
            }
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val uri = request?.url ?: return false
                return when (uri.scheme?.lowercase()) {
                    "http", "https" -> false
                    "mailto", "tel" -> {
                        runCatching { startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                            .onFailure { Toast.makeText(this@MainActivity, "برنامه‌ای برای این لینک پیدا نشد", Toast.LENGTH_SHORT).show() }
                        true
                    }
                    else -> true
                }
            }
        }

        if (savedInstanceState != null) webView.restoreState(savedInstanceState) else loadHome()
        checkForUpdate()
    }

    @Suppress("DEPRECATION")
    private fun registerDownloadReceiver() {
        val filter = IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE)
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(downloadReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        else registerReceiver(downloadReceiver, filter)
    }

    private fun checkForUpdate() {
        worker.execute {
            try {
                val connection = (URL(updateFileUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 10000
                    readTimeout = 10000
                    requestMethod = "GET"
                }
                val content = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                connection.disconnect()
                val values = content.lineSequence().mapNotNull { line ->
                    val index = line.indexOf('=')
                    if (index <= 0) null else line.substring(0, index).trim() to line.substring(index + 1).trim()
                }.toMap()
                val remoteCode = values["versionCode"]?.toIntOrNull() ?: return@execute
                val remoteName = values["versionName"] ?: "نسخه جدید"
                val apkUrl = values["apkUrl"] ?: return@execute
                if (!apkUrl.startsWith("https://")) return@execute
                val changelog = values["changelog"] ?: "بهبود عملکرد و رفع مشکلات"
                if (remoteCode > BuildConfig.VERSION_CODE) {
                    handler.post { showUpdateDialog(remoteName, apkUrl, changelog) }
                }
            } catch (_: Exception) {
                // Update checks are best-effort; the app remains usable offline.
            }
        }
    }

    private fun showUpdateDialog(version: String, apkUrl: String, changelog: String) {
        if (isFinishing || isDestroyed) return
        AlertDialog.Builder(this)
            .setTitle("آپدیت جدید VerTube")
            .setMessage("نسخه $version آماده است.\n\nتغییرات: $changelog")
            .setNegativeButton("بعداً", null)
            .setPositiveButton("دانلود آپدیت") { _, _ -> startApkDownload(apkUrl, version) }
            .show()
    }

    private fun startApkDownload(apkUrl: String, version: String) {
        try {
            val request = DownloadManager.Request(Uri.parse(apkUrl))
                .setTitle("VerTube $version")
                .setDescription("در حال دریافت آپدیت VerTube")
                .setMimeType("application/vnd.android.package-archive")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalFilesDir(this, Environment.DIRECTORY_DOWNLOADS, "VerTube-update.apk")
            val manager = getSystemService(DOWNLOAD_SERVICE) as DownloadManager
            downloadId = manager.enqueue(request)
            progressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
                max = 100
                isIndeterminate = true
            }
            progressLabel = TextView(this).apply {
                text = "در حال آماده‌سازی دانلود…"
                setTextColor(Color.WHITE)
                setPadding(0, 0, 0, 18)
            }
            val content = android.widget.LinearLayout(this).apply {
                orientation = android.widget.LinearLayout.VERTICAL
                setPadding(36, 24, 36, 8)
                addView(progressLabel)
                addView(progressBar)
            }
            progressDialog = AlertDialog.Builder(this)
                .setTitle("دانلود آپدیت")
                .setView(content)
                .setNegativeButton("بستن", null)
                .create()
            progressDialog?.show()
            handler.post(progressPoll)
        } catch (_: Exception) {
            Toast.makeText(this, "امکان شروع دانلود وجود ندارد.", Toast.LENGTH_LONG).show()
        }
    }

    private fun installDownloadedApk(uri: Uri) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !packageManager.canRequestPackageInstalls()) {
            updatePrefs.edit().putString("pending_install_uri", uri.toString()).apply()
            Toast.makeText(this, "برای نصب آپدیت، اجازه نصب از این منبع را فعال کنید.", Toast.LENGTH_LONG).show()
            startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName")))
            return
        }
        try {
            updatePrefs.edit().remove("pending_install_uri").apply()
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(this, "بازکردن نصب‌کننده اندروید ممکن نشد.", Toast.LENGTH_LONG).show()
        }
    }

    override fun onResume() {
        super.onResume()
        val pending = updatePrefs.getString("pending_install_uri", null) ?: return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || packageManager.canRequestPackageInstalls()) {
            installDownloadedApk(Uri.parse(pending))
        }
    }

    private fun loadHome() {
        errorView.visibility = View.GONE
        webView.loadUrl(BuildConfig.VER_TUBE_URL)
    }

    @Deprecated("Deprecated in Android API; retained for platform back compatibility")
    override fun onBackPressed() {
        if (::webView.isInitialized && webView.canGoBack()) webView.goBack() else super.onBackPressed()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        webView.saveState(outState)
        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        handler.removeCallbacks(progressPoll)
        runCatching { unregisterReceiver(downloadReceiver) }
        worker.shutdownNow()
        if (::webView.isInitialized) {
            webView.stopLoading()
            webView.destroy()
        }
        super.onDestroy()
    }
}
