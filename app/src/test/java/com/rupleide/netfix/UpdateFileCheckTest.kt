package com.rupleide.netfix

import com.rupleide.netfix.core.update.ApkFacts
import com.rupleide.netfix.core.update.UpdateFileCheck
import com.rupleide.netfix.core.update.UpdateFileProblem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UpdateFileCheckTest {
    private val zip = byteArrayOf('P'.code.toByte(), 'K'.code.toByte(), 3, 4, 0, 0)
    private val installed = ApkFacts("com.rupleide.netfix", 10, setOf("release"))
    private val update = ApkFacts("com.rupleide.netfix", 12, setOf("release"))

    private fun problem(
        head: ByteArray = zip,
        size: Long = 1000,
        expectedSize: Long = 1000,
        archive: ApkFacts? = update,
        current: ApkFacts? = installed
    ): UpdateFileProblem? = UpdateFileCheck.problem(head, size, expectedSize, archive, current)

    @Test
    fun goodUpdatePasses() {
        assertNull(problem())
        assertNull(problem(expectedSize = -1))
        assertNull(problem(archive = update.copy(versionCode = 10)))
    }

    @Test
    fun brokenFilesAreNamed() {
        assertEquals(UpdateFileProblem.WebPage, problem(head = "\n <!DOCTYPE html>".toByteArray()))
        assertEquals(UpdateFileProblem.NotApk, problem(head = ByteArray(0)))
        assertEquals(UpdateFileProblem.NotApk, problem(head = "oops".toByteArray()))
        assertEquals(UpdateFileProblem.Incomplete, problem(size = 400))
        assertEquals(UpdateFileProblem.NotApk, problem(archive = null))
    }

    @Test
    fun fileThatCannotReplaceTheAppIsNamed() {
        assertEquals(UpdateFileProblem.OtherApp, problem(archive = update.copy(packageName = "org.example")))
        assertEquals(UpdateFileProblem.OtherSignature, problem(current = installed.copy(signers = setOf("beta"))))
        assertEquals(UpdateFileProblem.OlderVersion, problem(archive = update.copy(versionCode = 9)))
    }

    @Test
    fun otherAppsAreNotComparedWithNetFix() {
        assertNull(problem(archive = ApkFacts("org.smarttube", 1, setOf("other")), current = null))
    }

    @Test
    fun rotatedKeyIsAcceptedOnlyWithTheOldOneInHistory() {
        val rotated = update.copy(signers = setOf("new"), signerHistory = setOf("release", "new"))
        assertNull(problem(archive = rotated))
        assertEquals(UpdateFileProblem.OtherSignature, problem(archive = rotated.copy(signerHistory = setOf("new"))))
    }

    @Test
    fun unreadableSignaturesDoNotBlockTheUpdate() {
        assertNull(problem(archive = update.copy(signers = emptySet())))
        assertNull(problem(current = installed.copy(signers = emptySet())))
    }
}
