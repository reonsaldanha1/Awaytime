package com.example.awaytime.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class PauseLaunchManagerTest {

    @Before
    fun setUp() {
        PauseLaunchManager.clearDismissed()
        PauseLaunchManager.onLauncherObserved()
    }

    @Test
    fun `pause duration is 10 seconds`() {
        assertEquals(10, PauseLaunchManager.PAUSE_DURATION_SECONDS)
    }

    @Test
    fun `grantPass allows target app and revokes when switching to another app`() {
        val pkg = "com.example.instagram"
        PauseLaunchManager.grantPass(pkg)

        assertTrue(PauseLaunchManager.checkAndUpdatePass(pkg))
        // Switching to another app after entering target app revokes pass
        assertFalse(PauseLaunchManager.checkAndUpdatePass("com.example.other"))
        assertFalse(PauseLaunchManager.checkAndUpdatePass(pkg))
    }

    @Test
    fun `onLauncherObserved revokes pass after target app was entered`() {
        val pkg = "com.example.youtube"
        PauseLaunchManager.grantPass(pkg)

        assertTrue(PauseLaunchManager.checkAndUpdatePass(pkg))
        PauseLaunchManager.onLauncherObserved()

        assertFalse(PauseLaunchManager.checkAndUpdatePass(pkg))
    }

    @Test
    fun `markDismissed sets cooldown for dismissed package and clears pass`() {
        val pkg = "com.example.tiktok"
        PauseLaunchManager.grantPass(pkg)
        PauseLaunchManager.markDismissed(pkg)

        assertFalse(PauseLaunchManager.checkAndUpdatePass(pkg))
        assertTrue(PauseLaunchManager.isRecentlyDismissed(pkg))
        assertFalse(PauseLaunchManager.isRecentlyDismissed("com.example.other"))
    }
}
