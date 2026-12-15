package space.zenithw.app

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document

internal fun resolveOutputDirectory(resolver: ContentResolver, preference: String): Uri? {
    if (preference.isBlank()) return null

    val tree = Uri.parse(preference)
    if (tree.scheme != ContentResolver.SCHEME_CONTENT || !DocumentsContract.isTreeUri(tree)) {
        throw inaccessibleOutputDirectory()
    }
    if (resolver.persistedUriPermissions.none { it.uri == tree && it.isReadPermission && it.isWritePermission }) {
        throw inaccessibleOutputDirectory()
    }

    val document = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
    val projection = arrayOf(Document.COLUMN_MIME_TYPE, Document.COLUMN_FLAGS)
    val canCreateFiles = try {
        resolver.query(document, projection, null, null, null)?.use { cursor ->
            val mimeType = cursor.getColumnIndex(Document.COLUMN_MIME_TYPE)
            val flags = cursor.getColumnIndex(Document.COLUMN_FLAGS)
            mimeType >= 0 && flags >= 0 && cursor.moveToFirst() &&
                cursor.getString(mimeType) == Document.MIME_TYPE_DIR &&
                (cursor.getInt(flags) and Document.FLAG_DIR_SUPPORTS_CREATE) != 0
        }
    } catch (error: SecurityException) {
        throw inaccessibleOutputDirectory(error)
    } catch (error: IllegalArgumentException) {
        throw inaccessibleOutputDirectory(error)
    }
    if (canCreateFiles != true) throw inaccessibleOutputDirectory()
    return tree
}

private fun inaccessibleOutputDirectory(cause: Throwable? = null): DownloadFailureException =
    DownloadFailureException(RecoveryFailure(RecoveryKind.PERMISSION), "Cannot access selected output directory", cause)
