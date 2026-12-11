package com.droiddeck.launcher

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import com.droiddeck.launcher.frontend.AddedGames
import com.droiddeck.launcher.session.WinComponents
import java.io.DataInputStream
import java.io.File
import java.io.RandomAccessFile

/**
 * Plays an added game in Winlator Cmod instead of CyberDeck's Linux runtime. Cmod's game screen is exported for
 * frontends: it takes a .desktop shortcut (shortcut_path) in the format its own "Export to frontend" writes.
 */
object Winlator {
    const val PACKAGE = "com.winlator.cmod"
    private const val DISPLAY = "$PACKAGE.XServerDisplayActivity"
    private const val RELEASES = "https://github.com/coffincolors/winlator/releases"
    private const val HOME = "/data/user/0/$PACKAGE/files/imagefs/home/xuser"
    private const val CONTAINER = 1
    private val MESA_DLLS = listOf("opengl32.dll", "libgallium_wgl.dll")
    internal const val MESA_ENV = "WINEDLLOVERRIDES=opengl32=n,b"

    /** Cmod's default D: drive is the phone's Download folder; null when [exe] is outside it. */
    internal fun windowsPath(exe: File, download: File): String? {
        val root = download.invariantSeparatorsPath.trimEnd('/') + "/"
        return exe.invariantSeparatorsPath.takeIf { it.startsWith(root) }?.let { "D:\\" + it.removePrefix(root).replace('/', '\\') }
    }

    /** Cmod reads container_id= (as its frontend export writes it) and splits envVars on spaces. */
    internal fun desktopEntry(name: String, windowsPath: String, containerId: Int = CONTAINER, env: String? = null): String {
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
            "container_id=$containerId\n" +
            (env?.let { "envVars=$it\n" } ?: "")
    }

    /** 0x8664 x64, 0x14c x86, 0xaa64 ARM64; null when [exe] is not a Windows program. */
    internal fun peMachine(exe: File): Int? = runCatching {
        RandomAccessFile(exe, "r").use { f ->
            fun u16(at: Long): Int { f.seek(at); return f.read() or (f.read() shl 8) }
            if (u16(0) != 0x5A4D) return null
            val pe = u16(0x3C).toLong() or (u16(0x3E).toLong() shl 16)
            if (u16(pe) != 0x4550 || u16(pe + 2) != 0) return null
            u16(pe + 4)
        }
    }.getOrNull()

    internal fun same(a: File, b: File): Boolean {
        if (!a.isFile || !b.isFile || a.length() != b.length()) return false
        a.inputStream().use { x ->
            DataInputStream(b.inputStream()).use { y ->
                val p = ByteArray(1 shl 16)
                val q = ByteArray(1 shl 16)
                while (true) {
                    val n = x.read(p)
                    if (n < 0) return true
                    y.readFully(q, 0, n)
                    for (i in 0 until n) if (p[i] != q[i]) return false
                }
            }
        }
    }

    /**
     * Copies [sources] into [dir], or with [sources] null deletes the copies there that match one of [mine].
     * True when Mesa is in place; null when the game ships its own copy, which is never touched.
     */
    internal fun placeMesa(dir: File, sources: List<File>?, mine: List<File>): Boolean? {
        val targets = MESA_DLLS.map { File(dir, it) }
        if (sources == null) {
            targets.filter { t -> mine.any { same(t, it) } }.forEach { it.delete() }
            return false
        }
        val pending = targets.zip(sources).filterNot { (t, s) -> same(t, s) }
        if (pending.any { (t, _) -> t.exists() && mine.none { same(t, it) } }) return null
        pending.forEach { (t, s) -> s.copyTo(t, overwrite = true) }
        return true
    }

    // ponytail: copies left behind by a since-uninstalled component can't be recognised and stay.
    private fun mine(context: Context): List<File> = WinComponents.storeDir(context, WinComponents.MESA).let { store ->
        listOf("system32", "syswow64").flatMap { arch -> MESA_DLLS.map { File(store, "$arch/$it") } }.filter { it.isFile }
    }

    private fun mesa(context: Context, exe: File, key: String): Boolean? {
        val arch = when (peMachine(exe)) { 0x8664 -> "system32"; 0x14c -> "syswow64"; else -> null }
        val on = arch != null && WinComponents.MESA in WinComponents.picks(context, key) &&
            WinComponents.installed(context, WinComponents.MESA) != null
        val store = WinComponents.storeDir(context, WinComponents.MESA)
        return placeMesa(exe.parentFile ?: return false, if (on) MESA_DLLS.map { File(store, "$arch/$it") } else null, mine(context))
    }

    /** A game-folder copy loads natively even without the override, so turning the component off must remove it. */
    fun dropMesa(context: Context, folder: File) {
        AddedGames.single(context, folder.path)?.exe?.parentFile?.let { placeMesa(it, null, mine(context)) }
    }

    fun play(context: Context, folder: File, name: String, key: String) {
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
            val exe = AddedGames.single(app, folder.path)?.exe
            val path = exe?.let { windowsPath(it, download) }
            if (exe == null || path == null) {
                say(app.getString(R.string.winlator_outside_download, download.path))
                return@Thread
            }
            runCatching {
                val mesa = mesa(app, exe, key)
                if (mesa == null) say(app.getString(R.string.winlator_mesa_own))
                val shortcut = File(File(download, "Winlator/Frontend").apply { mkdirs() },
                    "CyberDeck - ${name.replace(Regex("[\\\\/:*?\"<>|\\s]+"), " ").trim()}.desktop")
                shortcut.writeText(desktopEntry(name, path, env = if (mesa == true) MESA_ENV else null))
                main.post {
                    runCatching {
                        context.startActivity(Intent().setClassName(PACKAGE, DISPLAY)
                            .putExtra("shortcut_path", shortcut.path).putExtra("container_id", CONTAINER))
                    }.onFailure { say(app.getString(R.string.winlator_failed, it.message.orEmpty())) }
                }
            }.onFailure { say(app.getString(R.string.winlator_failed, it.message.orEmpty())) }
        }, "winlator-launch").start()
    }
}
