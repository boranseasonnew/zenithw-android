package space.zenithw.app

import android.content.ContentProvider
import android.content.ContentResolver
import android.content.ContentValues
import android.content.res.AssetFileDescriptor
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.io.path.createTempDirectory

@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 29)
class MediaStorePublicationTest {
    @Test fun dottedOutputsAreRenamedWithoutOverwritingExistingFiles() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val directory = createTempDirectory(context.cacheDir.toPath(), "visible-output-").toFile()
        try {
            val existing = File(directory, "ZenithW .hidden.mp4").apply { writeText("existing") }
            val source = File(directory, ".hidden.mp4").apply { writeText("video") }
            val cover = File(directory, ".hidden.jpg").apply { writeText("cover") }
            val fragment = File(directory, ".hidden.mp4.part").apply { writeText("partial") }
            val outputs = DownloadPolicy.normalizeOutputs(directory)

            assertEquals(3, outputs.size)
            assertTrue(outputs.none { it.name.startsWith('.') })
            val media = outputs.single { it.readText() == "video" }
            val artwork = outputs.single { it.readText() == "cover" }
            assertEquals(media.nameWithoutExtension, artwork.nameWithoutExtension)
            assertEquals("existing", existing.readText())
            assertEquals("partial", fragment.readText())
            assertFalse(source.exists())
            assertFalse(cover.exists())
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test fun savingResumesWithTheSameExcludedInputsAndSupportsLegacyJobs() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val directory = createTempDirectory(context.cacheDir.toPath(), "output-plan-").toFile()
        try {
            val stream = File(directory, "video.f137.mp4").apply { writeText("stream") }
            val output = File(directory, "video.mp4").apply { writeText("final") }
            val plan = File(directory, DownloadPolicy.OUTPUT_EXCLUSIONS)
            val staged = File(directory, DownloadPolicy.STAGED_OUTPUT_EXCLUSIONS)

            assertTrue(readOutputExclusions(directory).isEmpty())
            assertEquals(setOf(stream.canonicalFile, output.canonicalFile), DownloadPolicy.normalizeOutputs(directory).toSet())
            writeOutputExclusions(directory, setOf(stream.name))
            staged.writeText("interrupted replacement")
            assertEquals(setOf(stream.name), readOutputExclusions(directory))
            assertEquals(listOf(output.canonicalFile), DownloadPolicy.normalizeOutputs(directory, excludedNames = readOutputExclusions(directory)))
            assertEquals("stream", stream.readText())
            assertEquals("final", output.readText())

            writeOutputExclusions(directory, emptySet())
            assertFalse(staged.exists())
            assertTrue(readOutputExclusions(directory).isEmpty())
            plan.writeText("invalid selection")
            assertTrue(runCatching { readOutputExclusions(directory) }.exceptionOrNull() is DownloadFailureException)
            assertEquals("stream", stream.readText())
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test fun zeroRowUpdateLeavesThePrivateSourceAndDeletesThePendingEntry() = runBlocking {
        withProvider(rowsUpdated = 0) { source, provider, expected ->
            val error = runCatching { publish(source, provider) }.exceptionOrNull()
            assertTrue(error is DownloadFailureException)
            assertEquals(RecoveryKind.OUTPUT_DESTINATION, RecoveryPolicy.failure(error!!).kind)
            assertEquals(listOf("insert", "write", "read", "update", "delete"), provider.events)
            assertFalse(provider.target.exists())
            assertArrayEquals(expected, source.readBytes())
        }
    }

    @Test fun truncatedOutputIsRejectedBeforeClearingPendingState() = runBlocking {
        withProvider(truncateOnRead = true) { source, provider, expected ->
            val error = runCatching { publish(source, provider) }.exceptionOrNull()
            assertTrue(error is DownloadFailureException)
            assertEquals(RecoveryKind.OUTPUT_DESTINATION, RecoveryPolicy.failure(error!!).kind)
            assertEquals(listOf("insert", "write", "read", "delete"), provider.events)
            assertFalse(provider.target.exists())
            assertArrayEquals(expected, source.readBytes())
        }
    }

    @Test fun publishedUriIsReopenedBeforeTheWorkerCanDeleteItsSource() = runBlocking {
        withProvider { source, provider, expected ->
            assertEquals(provider.uri, publish(source, provider))
            assertEquals(listOf("insert", "write", "read", "update", "read"), provider.events)
            assertArrayEquals(expected, provider.target.readBytes())
            assertArrayEquals(expected, source.readBytes())
        }
    }

    @Test fun unknownProviderLengthDoesNotMeanEmptyOutput() = runBlocking {
        withProvider(unknownLength = true) { source, provider, expected ->
            assertEquals(provider.uri, publish(source, provider))
            assertEquals(listOf("insert", "write", "read", "update", "read"), provider.events)
            assertArrayEquals(expected, provider.target.readBytes())
            assertArrayEquals(expected, source.readBytes())
        }
    }

    private suspend fun publish(source: File, provider: FakeProvider): Uri = publishToMediaStore(
        ContentResolver.wrap(provider),
        provider.collection,
        ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 1) },
        source
    ) {}

    private suspend fun withProvider(
        rowsUpdated: Int = 1,
        truncateOnRead: Boolean = false,
        unknownLength: Boolean = false,
        verify: suspend (File, FakeProvider, ByteArray) -> Unit
    ) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val directory = createTempDirectory(context.cacheDir.toPath(), "publication-").toFile()
        try {
            val expected = byteArrayOf(3, 7, 11, 13)
            val source = File(directory, "source.mp4").apply { writeBytes(expected) }
            val provider = FakeProvider(File(directory, "target.mp4"), rowsUpdated, truncateOnRead, unknownLength)
            verify(source, provider, expected)
        } finally {
            directory.deleteRecursively()
        }
    }

    private class FakeProvider(
        val target: File,
        private val rowsUpdated: Int,
        private val truncateOnRead: Boolean,
        private val unknownLength: Boolean
    ) : ContentProvider() {
        val collection: Uri = Uri.parse("content://space.zenithw.app.media-fixture/downloads")
        val uri: Uri = Uri.withAppendedPath(collection, "1")
        val events = mutableListOf<String>()

        override fun onCreate() = true
        override fun getType(uri: Uri) = "video/mp4"
        override fun query(uri: Uri, projection: Array<out String>?, selection: String?,
                           selectionArgs: Array<out String>?, sortOrder: String?): Cursor? = null

        override fun insert(uri: Uri, values: ContentValues?): Uri {
            assertEquals(collection, uri)
            assertEquals(1, values?.getAsInteger(MediaStore.MediaColumns.IS_PENDING)?.toInt())
            events.add("insert")
            return this.uri
        }

        override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int {
            assertEquals(this.uri, uri)
            assertEquals(0, values?.getAsInteger(MediaStore.MediaColumns.IS_PENDING)?.toInt())
            events.add("update")
            return rowsUpdated
        }

        override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int {
            assertEquals(this.uri, uri)
            events.add("delete")
            target.delete()
            return 1
        }

        override fun openAssetFile(uri: Uri, mode: String): AssetFileDescriptor {
            assertEquals(this.uri, uri)
            if (mode == "w") {
                events.add("write")
                val file = ParcelFileDescriptor.open(target, ParcelFileDescriptor.MODE_WRITE_ONLY or
                    ParcelFileDescriptor.MODE_CREATE or ParcelFileDescriptor.MODE_TRUNCATE)
                return AssetFileDescriptor(file, 0, AssetFileDescriptor.UNKNOWN_LENGTH)
            }
            assertEquals("r", mode)
            events.add("read")
            if (truncateOnRead) target.writeBytes(byteArrayOf(0))
            val file = if (unknownLength) {
                val pipe = ParcelFileDescriptor.createPipe()
                ParcelFileDescriptor.AutoCloseOutputStream(pipe[1]).use { it.write(target.readBytes()) }
                pipe[0]
            } else ParcelFileDescriptor.open(target, ParcelFileDescriptor.MODE_READ_ONLY)
            return AssetFileDescriptor(file, 0, AssetFileDescriptor.UNKNOWN_LENGTH)
        }

        override fun openTypedAssetFile(uri: Uri, mimeTypeFilter: String, opts: Bundle?): AssetFileDescriptor =
            openAssetFile(uri, "r")
    }
}
