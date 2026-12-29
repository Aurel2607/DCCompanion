package com.musictrainer.dccompanion.dataroot

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Log

private const val TAG = "DCCompanion"

/**
 * [IRootFileReader] with the Storage Access Framework, read access only. Each level of the path costs one listing of
 * ONE folder (its direct children), then the child is chosen by [resolveChild]: no tree walk, no discovery. URIs are
 * never built by hand: [DocumentsContract] does it. The content is read through a bounded stream, so a huge or endless
 * file is refused without being loaded.
 *
 * Android exception messages can contain paths or URIs: only fixed texts and the exception class name are logged.
 */
class SafRootFileReader(private val contentResolver: ContentResolver) : IRootFileReader {

    override fun read(directoryUri: String, relativePath: List<String>, maxBytes: Int): RootFileResult = try {
        require(relativePath.isNotEmpty()) { "Empty path" }
        val tree = Uri.parse(directoryUri)
        var documentId = DocumentsContract.getTreeDocumentId(tree)
        var failure: RootFileResult? = null
        for ((level, name) in relativePath.withIndex()) {
            val children = listChildren(tree, documentId)
            if (children == null) {
                failure = RootFileResult.Unreadable
            } else {
                when (val picked = resolveChild(children, name, expectDirectory = level < relativePath.lastIndex)) {
                    is ChildResolution.Found -> documentId = picked.entry.documentId
                    ChildResolution.NotFound -> failure = RootFileResult.NotFound
                    ChildResolution.Ambiguous -> failure = RootFileResult.Ambiguous(name)
                }
            }
            if (failure != null) break
        }
        failure ?: readBounded(DocumentsContract.buildDocumentUriUsingTree(tree, documentId), maxBytes)
    } catch (e: Exception) {
        Log.w(TAG, "RootFile - not readable (${e.javaClass.simpleName})")
        RootFileResult.Unreadable
    }

    /** The direct children of a folder; null when the provider gives no answer. */
    private fun listChildren(tree: Uri, parentDocumentId: String): List<ChildEntry>? {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(tree, parentDocumentId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
        )
        return contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            val result = ArrayList<ChildEntry>(cursor.count)
            while (cursor.moveToNext()) {
                val id = cursor.getString(0)
                val name = cursor.getString(1)
                if (id != null && name != null) {
                    result += ChildEntry(id, name, cursor.getString(2) == DocumentsContract.Document.MIME_TYPE_DIR)
                }
            }
            result
        }
    }

    private fun readBounded(document: Uri, maxBytes: Int): RootFileResult {
        val stream = contentResolver.openInputStream(document) ?: return RootFileResult.Unreadable
        stream.use {
            val out = java.io.ByteArrayOutputStream()
            val buffer = ByteArray(8 * 1024)
            while (true) {
                val n = it.read(buffer)
                if (n < 0) break
                if (out.size() + n > maxBytes) return RootFileResult.TooLarge
                out.write(buffer, 0, n)
            }
            return RootFileResult.Found(out.toByteArray())
        }
    }
}
