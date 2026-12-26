package com.example.linkpad

import com.example.linkpad.data.local.VaultFileStore
import com.example.linkpad.data.model.AttachmentMeta
import com.example.linkpad.data.model.ChecklistItem
import com.example.linkpad.data.model.EntryJsonCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChecklistAndVaultPathTest {

    @Test
    fun checklistSerializationRoundTripsCleanly() {
        val items = listOf(
            ChecklistItem(id = "a", text = "Buy milk", isChecked = true),
            ChecklistItem(id = "b", text = "Review PR", isChecked = false)
        )
        val encoded = EntryJsonCodec.encodeChecklist(items)
        val decoded = EntryJsonCodec.decodeChecklist(encoded)
        assertEquals(items, decoded)
    }

    @Test
    fun emptyAndMalformedJsonHandledGracefully() {
        assertNull(EntryJsonCodec.encodeChecklist(emptyList()))
        assertTrue(EntryJsonCodec.decodeChecklist(null).isEmpty())
        assertTrue(EntryJsonCodec.decodeChecklist("not-valid-json").isEmpty())
        assertNull(EntryJsonCodec.encodeAttachments(emptyList()))
        assertTrue(EntryJsonCodec.decodeAttachments("{broken").isEmpty())
    }

    @Test
    fun attachmentSerializationRoundTripsCleanly() {
        val attachments = listOf(
            AttachmentMeta(
                path = "/data/user/0/com.example.linkpad/files/app_files/att_1.pdf",
                displayName = "invoice.pdf",
                mimeType = "application/pdf"
            )
        )
        val encoded = EntryJsonCodec.encodeAttachments(attachments)
        assertEquals(attachments, EntryJsonCodec.decodeAttachments(encoded))
    }

    @Test
    fun vaultPathMigrationMovesBetweenAppFilesAndVaultFiles() {
        val appDir = "/data/user/0/com.example.linkpad/files/app_files"
        val vaultDir = "/data/user/0/com.example.linkpad/files/vault_files"

        val movedToVault = VaultFileStore.resolveTargetPath(
            currentPath = "$appDir/att_123.pdf",
            toHidden = true,
            appFilesDirPath = appDir,
            vaultFilesDirPath = vaultDir
        )
        assertEquals("$vaultDir/att_123.pdf", movedToVault)

        val movedBackToMain = VaultFileStore.resolveTargetPath(
            currentPath = movedToVault,
            toHidden = false,
            appFilesDirPath = appDir,
            vaultFilesDirPath = vaultDir
        )
        assertEquals("$appDir/att_123.pdf", movedBackToMain)
    }
}
