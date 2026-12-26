package com.example.linkpad

import com.example.linkpad.update.GitHubUpdateChecker
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckerTest {

    @Test
    fun comparesSemanticVersionsNumerically() {
        assertTrue(GitHubUpdateChecker.isNewerVersion("v1.2.2", "1.2.1"))
        assertTrue(GitHubUpdateChecker.isNewerVersion("v1.10.0", "v1.2.9"))
        assertTrue(GitHubUpdateChecker.isNewerVersion("2.0.0", "1.99.99"))
        assertTrue(GitHubUpdateChecker.isNewerVersion("v1.2.1.1", "1.2.1"))

        assertFalse(GitHubUpdateChecker.isNewerVersion("v1.2.1", "1.2.1"))
        assertFalse(GitHubUpdateChecker.isNewerVersion("1.2.1", "v1.2.1"))
        assertFalse(GitHubUpdateChecker.isNewerVersion("v1.2.0", "1.2.1"))
        assertFalse(GitHubUpdateChecker.isNewerVersion("v0.9.9", "1.0.0"))
    }
}
