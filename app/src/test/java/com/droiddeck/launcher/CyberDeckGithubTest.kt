package com.droiddeck.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CyberDeckGithubTest {
    @Test fun comparesVersionsNumerically() {
        assertTrue(CyberDeckGithub.newer("1.0.10", "1.0.9"))
        assertTrue(CyberDeckGithub.newer("1.1", "1.0.9"))
        assertFalse(CyberDeckGithub.newer("1.0.0", "1.0.0"))
        assertFalse(CyberDeckGithub.newer("0.9.9", "1.0.0"))
    }

    @Test fun crashIssueLinkCarriesTheExceptionAndLog() {
        val uri = CyberDeckGithub.issueUri("Crash on thread \"main\":\n\njava.lang.IllegalStateException: boom\n\tat x.y(Z.kt:1)")
        assertEquals("/Joey2312/CyberDeck/issues/new", uri.path)
        assertEquals("Crash: java.lang.IllegalStateException: boom", uri.getQueryParameter("title"))
        assertTrue(uri.getQueryParameter("body")!!.contains("at x.y(Z.kt:1)"))
    }
}
