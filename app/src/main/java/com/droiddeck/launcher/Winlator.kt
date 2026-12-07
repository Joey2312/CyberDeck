package com.droiddeck.launcher

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import com.droiddeck.launcher.frontend.AddedGames
import java.io.File

/**
 * Plays an added game in Winlator Cmod instead of CyberDeck's Linux runtime. Cmod's game screen is exported for
 * frontends: it takes a .desktop shortcut (shortcut_path) in the format its own "Export to frontend" writes.
 */
object Winlator {
    const val PACKAGE = "com.winlator.cmod"
    private const val DISPLAY = "$PACKAGE.XServerDisplayActivity"
    private const val RELEASES = "https://github.com/coffincolors/winlator/releases"
    private const val HOME = "/data/user/0/$PACKAGE/files/imagefs/home/xuser"

    /** Cmod's default D: drive is the phone's Download folder; null when [exe] is outside it. */
    internal fun windowsPath(exe: File, download: File): String? {
        val root = download.invariantSeparatorsPath.trimEnd('/') + "/"
        return exe.invariantSeparatorsPath.takeIf { it.startsWith(root) }?.let { "D:\\" + it.removePrefix(root).replace('/', '\\') }
    }

    /** The shortcut Cmod writes for its own games (ShortcutsFragment), pointed at the first container. */
    internal fun desktopEntry(name: String, windowsPath: String, containerId: Int = 1): String {
        val dir = windowsPath.substringAfter('\\').substringBeforeLast('\\', "")
        return "[Desktop Entry]\n" +
            "Name=${name.replace('\n', ' ')}\n" +
            "Exec=env WINEPREFIX=\"$HOME/.wine/dosdevices/z:$HOME/.wine\" wine ${windowsPath.replace("\\", "\\\\\\\\")}\n" +
            "Type=Application\n" +
            "StartupNotify=true\n" +
            "Path=$HOME/.wine/dosdevices/d:" + (if (dir.isEmpty()) "" else "/" + dir.replace('\\', '/')) + "\n" +
            "Icon=\n" +
            "StartupWMClass=${windowsPath.substringAfterLast('\\')}\n\n" +
            "[Extra Data]\n" +
            "container_id:$containerId\n"
    }

    fun play(context: Context, folder: File, name: String) {
        val app = context.applicationContext
        val main = Handler(Looper.getMainLooper())
        fun say(text: String) = main.post { Toast.makeText(app, text, Toast.LENGTH_LONG).show() }
        if (runCatching { app.packageManager.getPackageInfo(PACKAGE, 0) }.isFailure) {
            say(app.getString(R.string.winlator_missing))
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(RELEASES))) }
            return
        }
        Thread({
            val download = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val path = AddedGames.single(app, folder.path)?.exe?.let { windowsPath(it, download) }
            if (path == null) {
                say(app.getString(R.string.winlator_outside_download, download.path))
                return@Thread
            }
            runCatching {
                val shortcut = File(File(download, "Winlator/Frontend").apply { mkdirs() },
                    "CyberDeck - ${name.replace(Regex("[\\\\/:*?\"<>|\\s]+"), " ").trim()}.desktop")
                shortcut.writeText(desktopEntry(name, path))
                main.post {
                    runCatching { context.startActivity(Intent().setClassName(PACKAGE, DISPLAY).putExtra("shortcut_path", shortcut.path)) }
                        .onFailure { say(app.getString(R.string.winlator_failed, it.message.orEmpty())) }
                }
            }.onFailure { say(app.getString(R.string.winlator_failed, it.message.orEmpty())) }
        }, "winlator-launch").start()
    }
}
