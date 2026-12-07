package com.droiddeck.launcher

import android.app.Activity
import android.app.AlertDialog
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import com.droiddeck.launcher.update.SelfInstaller
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** CyberDeck's own update channel (GitHub releases of [REPO]) and crash reports (prefilled GitHub issues). */
object CyberDeckGithub {
    const val REPO = "Joey2312/CyberDeck"
    /** Bump with every release; the release tag is "v$VERSION" and carries CyberDeck.apk. */
    const val VERSION = "1.0.2"
    const val CRASH_FILE = "cyberdeck-last-crash.txt"
    private const val APK = "CyberDeck.apk"
    private const val PREFS = "cyberdeck_github"

    fun onStart(activity: Activity) {
        offerCrashReport(activity)
        Thread({
            val tag = runCatching { latestTag() }.getOrNull() ?: return@Thread
            if (newer(tag.removePrefix("v"), VERSION)) activity.runOnUiThread { offerUpdate(activity, tag) }
        }, "cyberdeck-update-check").start()
    }

    private fun latestTag(): String {
        val c = URL("https://api.github.com/repos/$REPO/releases/latest").openConnection() as HttpURLConnection
        c.setRequestProperty("Accept", "application/vnd.github+json")
        c.connectTimeout = 10_000
        c.readTimeout = 10_000
        return c.inputStream.use { JSONObject(it.bufferedReader().readText()).getString("tag_name") }
    }

    /** True when dotted version [a] is above [b] ("1.0.10" > "1.0.9"). */
    internal fun newer(a: String, b: String): Boolean {
        val x = a.split('.').map { it.toIntOrNull() ?: 0 }
        val y = b.split('.').map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(x.size, y.size)) {
            val d = x.getOrElse(i) { 0 } - y.getOrElse(i) { 0 }
            if (d != 0) return d > 0
        }
        return false
    }

    private fun offerUpdate(activity: Activity, tag: String) {
        if (activity.isFinishing || activity.isDestroyed) return
        AlertDialog.Builder(activity)
            .setTitle("CyberDeck $tag is available")
            .setMessage("You have v$VERSION. Download and install the update now?")
            .setPositiveButton("Update") { _, _ -> download(activity.applicationContext, tag) }
            .setNegativeButton("Later", null)
            .show()
    }

    private fun download(app: Context, tag: String) {
        val main = Handler(Looper.getMainLooper())
        fun toast(text: String) = main.post { Toast.makeText(app, text, Toast.LENGTH_LONG).show() }
        toast("Downloading CyberDeck $tag…")
        Thread({
            runCatching {
                val apk = File(app.cacheDir, APK)
                URL("https://github.com/$REPO/releases/download/$tag/$APK").openStream().use { i -> apk.outputStream().use { i.copyTo(it) } }
                val action = "${app.packageName}.CYBERDECK_UPDATE"
                val filter = IntentFilter(action)
                val receiver = object : BroadcastReceiver() {
                    override fun onReceive(ctx: Context, intent: Intent) {
                        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
                            PackageInstaller.STATUS_PENDING_USER_ACTION -> @Suppress("DEPRECATION")
                                (intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT))?.let { ctx.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                            PackageInstaller.STATUS_SUCCESS -> runCatching { ctx.unregisterReceiver(this) }
                            else -> {
                                runCatching { ctx.unregisterReceiver(this) }
                                toast("Update failed: ${intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: "unknown error"}")
                            }
                        }
                    }
                }
                if (Build.VERSION.SDK_INT >= 33) app.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
                else app.registerReceiver(receiver, filter)
                SelfInstaller.install(app, apk, action = action)
            }.onFailure { toast("Update failed: ${it.message}") }
        }, "cyberdeck-update-download").start()
    }

    private fun offerCrashReport(activity: Activity) {
        val crash = File(activity.filesDir, CRASH_FILE).takeIf { it.isFile } ?: return
        val prefs = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getLong("offered_crash", 0L) >= crash.lastModified()) return
        prefs.edit().putLong("offered_crash", crash.lastModified()).apply()
        val log = runCatching { crash.readText() }.getOrDefault("")
        AlertDialog.Builder(activity)
            .setTitle("CyberDeck crashed last time")
            .setMessage("Report it on GitHub? A new issue opens with the crash log and your device model filled in; you can read it before posting.")
            .setPositiveButton("Report") { _, _ ->
                runCatching { activity.startActivity(Intent(Intent.ACTION_VIEW, issueUri(log))) }
            }
            .setNegativeButton("No", null)
            .show()
    }

    /** A new-issue link with the crash prefilled; the log is cut so the URL stays within what browsers accept. */
    internal fun issueUri(log: String): Uri {
        val headline = log.lineSequence().map { it.trim() }.firstOrNull { it.startsWith("Caused by") || it.contains("Exception") || it.contains("Error") }
            ?: log.lineSequence().firstOrNull { it.isNotBlank() }.orEmpty()
        val body = "CyberDeck v$VERSION on ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE}\n\n```\n${log.take(5000)}\n```"
        return Uri.parse("https://github.com/$REPO/issues/new").buildUpon()
            .appendQueryParameter("title", "Crash: ${headline.take(120)}")
            .appendQueryParameter("body", body)
            .build()
    }
}
