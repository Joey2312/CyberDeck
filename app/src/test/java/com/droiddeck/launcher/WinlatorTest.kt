package com.droiddeck.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class WinlatorTest {
    private val download = File("/storage/emulated/0/Download")
    private val bs = "\\"

    @Test fun mapsTheDownloadFolderToDriveD() {
        assertEquals("D:${bs}Games${bs}Hades${bs}Hades.exe", Winlator.windowsPath(File("/storage/emulated/0/Download/Games/Hades/Hades.exe"), download))
        assertEquals("D:${bs}x.exe", Winlator.windowsPath(File("/storage/emulated/0/Download/x.exe"), download))
        assertNull(Winlator.windowsPath(File("/storage/emulated/0/steam/Hades/Hades.exe"), download))
        assertNull(Winlator.windowsPath(File("/storage/emulated/0/Downloads2/x.exe"), download))
    }

    @Test fun writesCmodsShortcutFormat() {
        val home = "/data/user/0/com.winlator.cmod/files/imagefs/home/xuser"
        val four = bs.repeat(4)
        val text = Winlator.desktopEntry("Hades", "D:${bs}Games${bs}Hades${bs}Hades.exe")
        assertTrue(text, text.contains("Exec=env WINEPREFIX=\"$home/.wine/dosdevices/z:$home/.wine\" wine D:${four}Games${four}Hades${four}Hades.exe\n"))
        assertTrue(text, text.contains("Path=$home/.wine/dosdevices/d:/Games/Hades\n"))
        assertTrue(text, text.contains("StartupWMClass=Hades.exe\n"))
        assertTrue(text, text.endsWith("[Extra Data]\ncontainer_id:1\n"))
        assertTrue(Winlator.desktopEntry("x", "D:${bs}x.exe").contains("Path=$home/.wine/dosdevices/d:\n"))
    }
}
