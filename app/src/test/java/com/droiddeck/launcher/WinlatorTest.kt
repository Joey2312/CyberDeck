package com.droiddeck.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class WinlatorTest {
    @get:Rule val tmp = TemporaryFolder()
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
        assertTrue(text, text.endsWith("[Extra Data]\ncontainer_id=1\n"))
        assertTrue(Winlator.desktopEntry("x", "D:${bs}x.exe").contains("Path=$home/.wine/dosdevices/d:\n"))
    }

    @Test fun mesaGoesToCmodsShortcutEnvVarsWithoutSpaces() {
        val text = Winlator.desktopEntry("x", "D:${bs}x.exe", env = Winlator.MESA_ENV)
        assertTrue(text, text.endsWith("[Extra Data]\ncontainer_id=1\nenvVars=WINEDLLOVERRIDES=opengl32=n,b\n"))
        assertFalse(Winlator.MESA_ENV.contains(' '))
    }

    private fun pe(name: String, machine: Int): File = tmp.newFile(name).apply {
        val b = ByteArray(0x80)
        b[0] = 'M'.code.toByte(); b[1] = 'Z'.code.toByte(); b[0x3C] = 0x40
        b[0x40] = 'P'.code.toByte(); b[0x41] = 'E'.code.toByte()
        b[0x44] = (machine and 0xFF).toByte(); b[0x45] = (machine shr 8).toByte()
        writeBytes(b)
    }

    @Test fun readsTheExeMachine() {
        assertEquals(0x8664, Winlator.peMachine(pe("a.exe", 0x8664)))
        assertEquals(0x14c, Winlator.peMachine(pe("b.exe", 0x14c)))
        assertNull(Winlator.peMachine(tmp.newFile("c.exe").apply { writeText("#!/bin/sh\n") }))
        assertNull(Winlator.peMachine(File(tmp.root, "missing.exe")))
    }

    @Test fun placesMesaBesideTheGameAndTakesOnlyItsOwnCopiesBack() {
        val store = tmp.newFolder("store")
        val gl = File(store, "opengl32.dll").apply { writeText("mesa gl") }
        val gallium = File(store, "libgallium_wgl.dll").apply { writeText("mesa gallium") }
        val mine = listOf(gl, gallium)
        val game = tmp.newFolder("game")

        assertEquals(true, Winlator.placeMesa(game, mine, mine))
        assertEquals("mesa gl", File(game, "opengl32.dll").readText())
        assertEquals("mesa gallium", File(game, "libgallium_wgl.dll").readText())
        assertEquals(true, Winlator.placeMesa(game, mine, mine))

        assertEquals(false, Winlator.placeMesa(game, null, mine))
        assertFalse(File(game, "opengl32.dll").exists())
        assertFalse(File(game, "libgallium_wgl.dll").exists())

        val own = File(game, "opengl32.dll").apply { writeText("the game's own") }
        assertNull(Winlator.placeMesa(game, mine, mine))
        assertEquals("the game's own", own.readText())
        assertFalse(File(game, "libgallium_wgl.dll").exists())
        assertEquals(false, Winlator.placeMesa(game, null, mine))
        assertEquals("the game's own", own.readText())
    }

    @Test fun comparesWholeFiles() {
        val a = tmp.newFile("a").apply { writeBytes(ByteArray(200_000) { 1 }) }
        val b = tmp.newFile("b").apply { writeBytes(ByteArray(200_000) { 1 }) }
        val c = tmp.newFile("c").apply { writeBytes(ByteArray(200_000) { 1 }.also { it[150_000] = 2 }) }
        assertTrue(Winlator.same(a, b))
        assertFalse(Winlator.same(a, c))
        assertFalse(Winlator.same(a, File(tmp.root, "none")))
    }
}
