package com.musictrainer.dccompanion.dataroot

import android.content.ContentResolver
import android.content.Intent
import android.database.Cursor
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Log

private const val EXTERNAL_STORAGE_AUTHORITY = "com.android.externalstorage.documents"
private const val TAG = "DCCompanion"

/**
 * [IDataRootAccess] with the Storage Access Framework. Only READ access is ever requested. URIs are never built by
 * hand: [DocumentsContract] does it. A folder's identity is the provider authority plus the decoded tree document id,
 * never a raw URI text. All calls are inter-process I/O: never on the main thread.
 *
 * Android exception messages can contain paths or URIs, so they are never logged: only a fixed text and the exception
 * class name. [internalStorageLabel] only serves to build the displayed location.
 */
class SafDataRootAccess(
    private val contentResolver: ContentResolver,
    private val internalStorageLabel: String,
) : IDataRootAccess {

    override fun takeReadPermission(directoryUri: String): Boolean = try {
        contentResolver.takePersistableUriPermission(Uri.parse(directoryUri), Intent.FLAG_GRANT_READ_URI_PERMISSION)
        true
    } catch (e: SecurityException) {
        Log.w(TAG, "DataRoot - read permission refused (${e.javaClass.simpleName})")
        false
    }

    override fun releaseReadPermission(directoryUri: String) {
        try {
            contentResolver.releasePersistableUriPermission(Uri.parse(directoryUri), Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (e: SecurityException) {
            // Already gone (revoked): nothing to release.
            Log.w(TAG, "DataRoot - read permission not released (${e.javaClass.simpleName})")
        }
    }

    /** Compares identities, so an equivalent URI text is recognised. */
    override fun hasReadPermission(directoryUri: String): Boolean {
        val uri = Uri.parse(directoryUri)
        return contentResolver.persistedUriPermissions.any { it.isReadPermission && isSameTree(it.uri, uri) }
    }

    /**
     * Reading the name of the root document also proves that the folder still exists: a moved or removed folder keeps a
     * "valid" permission that leads nowhere. The MIME type is read in the same query: something that is not a folder is
     * not an accessible root. Only the folder itself is read: nothing is listed.
     */
    override fun readRootDisplayName(directoryUri: String): String? = try {
        val tree = Uri.parse(directoryUri)
        val rootDocument = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        val projection = arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME, DocumentsContract.Document.COLUMN_MIME_TYPE)
        contentResolver.query(rootDocument, projection, null, null, null)?.use(::readFolderName)
    } catch (e: SecurityException) {
        Log.w(TAG, "DataRoot - not readable (permission, ${e.javaClass.simpleName})")
        null
    } catch (e: IllegalArgumentException) {
        Log.w(TAG, "DataRoot - not readable (${e.javaClass.simpleName})")
        null
    } catch (e: UnsupportedOperationException) {
        Log.w(TAG, "DataRoot - not readable (provider, ${e.javaClass.simpleName})")
        null
    }

    private fun readFolderName(row: Cursor): String? {
        val nameIndex = row.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
        val mimeIndex = row.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
        if (nameIndex < 0 || mimeIndex < 0 || !row.moveToFirst()) return null
        if (row.getString(mimeIndex) != DocumentsContract.Document.MIME_TYPE_DIR) return null
        return row.getString(nameIndex)
    }

    /** Readable form of the tree document id of the device storage provider; null for any other provider. */
    override fun readDisplayLocation(directoryUri: String): String? {
        val uri = Uri.parse(directoryUri)
        if (uri.authority != EXTERNAL_STORAGE_AUTHORITY || !DocumentsContract.isTreeUri(uri)) return null
        return formatExternalStorageLocation(DocumentsContract.getTreeDocumentId(uri), internalStorageLabel)
    }

    override fun isSameDirectory(firstUri: String, secondUri: String): Boolean =
        isSameTree(Uri.parse(firstUri), Uri.parse(secondUri))

    private fun isSameTree(first: Uri, second: Uri): Boolean =
        DocumentsContract.isTreeUri(first) && DocumentsContract.isTreeUri(second) &&
            first.authority == second.authority &&
            DocumentsContract.getTreeDocumentId(first) == DocumentsContract.getTreeDocumentId(second)
}
