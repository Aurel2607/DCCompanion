package com.musictrainer.dccompanion.dataroot

import java.net.URI
import java.net.URISyntaxException

/**
 * Syntax check of a stored folder reference: a tree URI "content://authority/tree/documentId". Says nothing about the
 * access: a valid URI of a folder that is gone stays a valid reference.
 *
 * java.net.URI is used instead of android.net.Uri so that the rule is testable on the JVM; a tree URI built by the
 * system only contains characters accepted by both.
 */
fun isValidDirectoryUri(directoryUriText: String): Boolean {
    val parsed = try {
        URI(directoryUriText)
    } catch (e: URISyntaxException) {
        return false
    }
    val authority = parsed.rawAuthority
    val path = parsed.rawPath
    if (parsed.scheme != "content" || authority.isNullOrEmpty() || path == null) return false
    // Path "/tree/<documentId>": the document id is encoded, without '/'.
    val segments = path.split('/')
    return segments.size == 3 && segments[0].isEmpty() && segments[1] == "tree" && segments[2].isNotEmpty()
}

/**
 * Display form of an external storage tree document id, e.g. "primary:Documents/DCCompanion" ->
 * "Stockage interne › Documents › DCCompanion". Another volume keeps its id ("1A2B-3C4D › Documents"). Null when the id
 * does not have the "volume:path" form. For display only: document ids are opaque and never compared this way.
 */
fun formatExternalStorageLocation(treeDocumentId: String, internalStorageLabel: String): String? {
    val separator = treeDocumentId.indexOf(':')
    if (separator <= 0) return null
    val volume = treeDocumentId.substring(0, separator)
    val parts = mutableListOf(if (volume == "primary") internalStorageLabel else volume)
    treeDocumentId.substring(separator + 1).split('/').filterTo(parts) { it.isNotEmpty() }
    return parts.joinToString(" › ")
}
