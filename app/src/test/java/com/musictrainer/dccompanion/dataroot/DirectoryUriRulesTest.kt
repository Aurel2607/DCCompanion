package com.musictrainer.dccompanion.dataroot

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** A fictitious tree URI, in the form the system builds ("content://authority/tree/<encoded document id>"). */
fun treeUri(name: String) = "content://com.example.documents/tree/primary%3A$name"

class DirectoryUriRulesTest {
    @Test
    fun aSystemTreeUriIsValid() {
        assertTrue(isValidDirectoryUri(treeUri("Documents%2FDCCompanion")))
        assertTrue(isValidDirectoryUri("content://com.android.externalstorage.documents/tree/1A2B-3C4D%3ADocuments"))
    }

    @Test
    fun anythingElseIsRejected() {
        assertFalse(isValidDirectoryUri(""))
        assertFalse(isValidDirectoryUri("file:///sdcard/DCCompanion"))
        assertFalse(isValidDirectoryUri("https://example.com/tree/x"))
        assertFalse(isValidDirectoryUri("content:///tree/x")) // no authority
        assertFalse(isValidDirectoryUri("content://com.example.documents/document/primary%3AA")) // a document, not a tree
        assertFalse(isValidDirectoryUri("content://com.example.documents/tree/")) // empty document id
        assertFalse(isValidDirectoryUri("content://com.example.documents/tree/a/b")) // extra segment
        assertFalse(isValidDirectoryUri("content://com.example.documents/tree/a b")) // not a URI
    }

    @Test
    fun internalStorageIsNamedAndFoldersAreSeparated() {
        assertEquals(
            "Stockage interne › Documents › DCCompanion",
            formatExternalStorageLocation("primary:Documents/DCCompanion", "Stockage interne")
        )
        assertEquals("Stockage interne", formatExternalStorageLocation("primary:", "Stockage interne"))
    }

    @Test
    fun anotherVolumeKeepsItsId() {
        assertEquals("1A2B-3C4D › Documents", formatExternalStorageLocation("1A2B-3C4D:Documents/", "Stockage interne"))
    }

    @Test
    fun anUnexpectedIdHasNoDisplayForm() {
        assertNull(formatExternalStorageLocation("nocolon", "Stockage interne"))
        assertNull(formatExternalStorageLocation(":x", "Stockage interne"))
    }
}
