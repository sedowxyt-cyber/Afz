package com.example.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import com.example.model.ArchiveInspection
import com.example.model.ImportedPackage
import com.example.model.MAX_PACKAGE_SIZE_BYTES
import com.example.model.PackageErrorKind
import com.example.model.ZipEntrySummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel
import java.nio.charset.StandardCharsets
import java.util.zip.ZipInputStream
import kotlin.math.min

sealed interface ImportOutcome {
    data class Success(val pkg: ImportedPackage) : ImportOutcome
    data class Failure(val kind: PackageErrorKind, val message: String) : ImportOutcome
}

class GamePackageRepository(context: Context) {

    private val appContext = context.applicationContext
    private val contentResolver = appContext.contentResolver
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    suspend fun loadSavedPackage(): ImportOutcome? = withContext(Dispatchers.IO) {
        val uriString = prefs.getString(KEY_GAME_DATA_URI, null) ?: return@withContext null
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return@withContext null

        val cachedName = prefs.getString(KEY_GAME_DATA_NAME, DEFAULT_NAME) ?: DEFAULT_NAME
        val cachedSize = prefs.getLong(KEY_GAME_DATA_SIZE, -1L)
        val cachedTimestamp = prefs.getLong(KEY_GAME_DATA_IMPORTED_AT, System.currentTimeMillis())

        val queryMeta = queryDocumentMetadata(uri)
        if (queryMeta == null) {
            return@withContext ImportOutcome.Failure(
                kind = PackageErrorKind.STALE_URI,
                message = "Saved package is no longer accessible. Please import again."
            )
        }

        val name = queryMeta.displayName.ifBlank { cachedName }
        val size = if (queryMeta.sizeBytes >= 0L) queryMeta.sizeBytes else cachedSize
        if (!name.endsWith(".zip", ignoreCase = true)) {
            return@withContext ImportOutcome.Failure(
                kind = PackageErrorKind.NOT_ZIP,
                message = "Please select a ZIP file."
            )
        }
        if (size < 0L || size > MAX_PACKAGE_SIZE_BYTES) {
            return@withContext ImportOutcome.Failure(
                kind = PackageErrorKind.INVALID_SIZE,
                message = "File size unavailable or above 2 GB."
            )
        }

        val isPersisted = hasPersistedReadPermission(uri) || prefs.getBoolean(KEY_GAME_DATA_PERSISTED, false)
        ImportOutcome.Success(
            ImportedPackage(
                uriString = uriString,
                displayName = name,
                sizeBytes = size,
                importedAtMillis = cachedTimestamp,
                isPersistedPermission = isPersisted,
                isInspecting = true
            )
        )
    }

    suspend fun importPackage(uri: Uri): ImportOutcome = withContext(Dispatchers.IO) {
        try {
            val meta = queryDocumentMetadata(uri)
                ?: return@withContext ImportOutcome.Failure(
                    kind = PackageErrorKind.INVALID_SIZE,
                    message = "File size unavailable or above 2 GB."
                )

            val name = meta.displayName.ifBlank { DEFAULT_NAME }
            val size = meta.sizeBytes

            if (!name.endsWith(".zip", ignoreCase = true)) {
                return@withContext ImportOutcome.Failure(
                    kind = PackageErrorKind.NOT_ZIP,
                    message = "Please select a ZIP file."
                )
            }

            if (size < 0L || size > MAX_PACKAGE_SIZE_BYTES) {
                return@withContext ImportOutcome.Failure(
                    kind = PackageErrorKind.INVALID_SIZE,
                    message = "File size unavailable or above 2 GB."
                )
            }

            val persisted = try {
                contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
                true
            } catch (_: SecurityException) {
                // Some providers grant temporary read access without persistable permission flags.
                hasPersistedReadPermission(uri)
            }

            val timestamp = System.currentTimeMillis()
            prefs.edit()
                .putString(KEY_GAME_DATA_URI, uri.toString())
                .putString(KEY_GAME_DATA_NAME, name)
                .putLong(KEY_GAME_DATA_SIZE, size)
                .putLong(KEY_GAME_DATA_IMPORTED_AT, timestamp)
                .putBoolean(KEY_GAME_DATA_PERSISTED, persisted)
                .apply()

            ImportOutcome.Success(
                ImportedPackage(
                    uriString = uri.toString(),
                    displayName = name,
                    sizeBytes = size,
                    importedAtMillis = timestamp,
                    isPersistedPermission = persisted,
                    isInspecting = true
                )
            )
        } catch (e: Exception) {
            ImportOutcome.Failure(
                kind = PackageErrorKind.IMPORT_FAILED,
                message = "Import failed: ${e.message ?: "Unknown error"}"
            )
        }
    }

    fun clearSavedPackage() {
        val uriString = prefs.getString(KEY_GAME_DATA_URI, null)
        if (uriString != null) {
            runCatching {
                contentResolver.releasePersistableUriPermission(
                    Uri.parse(uriString),
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
        }
        prefs.edit()
            .remove(KEY_GAME_DATA_URI)
            .remove(KEY_GAME_DATA_NAME)
            .remove(KEY_GAME_DATA_SIZE)
            .remove(KEY_GAME_DATA_IMPORTED_AT)
            .remove(KEY_GAME_DATA_PERSISTED)
            .apply()
    }

    /**
     * Performs strictly read-only metadata inspection of the ZIP archive.
     * Never extracts files or executes any embedded code or native libraries.
     */
    suspend fun inspectArchiveMetadata(uriString: String): ArchiveInspection = withContext(Dispatchers.IO) {
        val uri = runCatching { Uri.parse(uriString) }.getOrNull()
            ?: return@withContext ArchiveInspection(errorMessage = "Invalid document URI.")

        // Fast O(central directory) scan works cleanly even on 2 GB archives without reading payloads.
        val centralDirResult = runCatching { inspectViaCentralDirectory(uri) }.getOrNull()
        if (centralDirResult != null && centralDirResult.scanSucceeded) {
            return@withContext centralDirResult
        }

        // Fallback bounded stream scan for non-seekable document providers.
        runCatching { inspectViaBoundedStream(uri) }.getOrElse { ex ->
            ArchiveInspection(
                scanSucceeded = false,
                errorMessage = ex.message ?: "Unable to read archive metadata."
            )
        }
    }

    private fun inspectViaCentralDirectory(uri: Uri): ArchiveInspection? {
        val pfd = contentResolver.openFileDescriptor(uri, "r") ?: return null
        return pfd.use { descriptor ->
            val fis = java.io.FileInputStream(descriptor.fileDescriptor)
            fis.use { stream ->
                val channel = stream.channel
                val fileSize = runCatching { channel.size() }.getOrElse { return null }
                if (fileSize < 22L) return null

                // Search backward in the last 65,557 bytes for EOCD signature (0x06054b50)
                val searchSize = min(fileSize, MAX_EOCD_SEARCH_BYTES).toInt()
                val tailBuffer = ByteBuffer.allocate(searchSize).order(ByteOrder.LITTLE_ENDIAN)
                readFullyAt(channel, fileSize - searchSize, tailBuffer)
                tailBuffer.flip()

                var eocdOffsetInTail = -1
                for (i in searchSize - 22 downTo 0) {
                    if (tailBuffer.getInt(i) == EOCD_SIGNATURE) {
                        eocdOffsetInTail = i
                        break
                    }
                }
                if (eocdOffsetInTail < 0) return null

                val totalEntriesRaw = tailBuffer.getShort(eocdOffsetInTail + 10).toInt() and 0xFFFF
                val cdSizeRaw = tailBuffer.getInt(eocdOffsetInTail + 12).toLong() and 0xFFFFFFFFL
                val cdOffsetRaw = tailBuffer.getInt(eocdOffsetInTail + 16).toLong() and 0xFFFFFFFFL

                if (cdOffsetRaw == 0xFFFFFFFFL || cdSizeRaw == 0xFFFFFFFFL || totalEntriesRaw == 0xFFFF) {
                    // ZIP64 archive — fall back to bounded stream header scan
                    return null
                }
                if (cdOffsetRaw < 0L || cdOffsetRaw + cdSizeRaw > fileSize || cdSizeRaw > MAX_CD_READ_BYTES) {
                    return null
                }

                val cdBuffer = ByteBuffer.allocate(cdSizeRaw.toInt()).order(ByteOrder.LITTLE_ENDIAN)
                readFullyAt(channel, cdOffsetRaw, cdBuffer)
                cdBuffer.flip()

                val entries = ArrayList<ZipEntrySummary>(min(totalEntriesRaw, MAX_PREVIEW_ENTRIES))
                val topFolders = LinkedHashSet<String>()
                var totalEntries = 0
                var totalUncompressed = 0L
                var pos = 0

                while (pos + 46 <= cdBuffer.limit()) {
                    if (cdBuffer.getInt(pos) != CD_FILE_HEADER_SIGNATURE) break

                    val compressedSize = cdBuffer.getInt(pos + 20).toLong() and 0xFFFFFFFFL
                    val uncompressedSize = cdBuffer.getInt(pos + 24).toLong() and 0xFFFFFFFFL
                    val nameLen = cdBuffer.getShort(pos + 28).toInt() and 0xFFFF
                    val extraLen = cdBuffer.getShort(pos + 30).toInt() and 0xFFFF
                    val commentLen = cdBuffer.getShort(pos + 32).toInt() and 0xFFFF

                    val nextPos = pos + 46 + nameLen + extraLen + commentLen
                    if (nextPos > cdBuffer.limit()) break

                    val nameBytes = ByteArray(nameLen)
                    cdBuffer.position(pos + 46)
                    cdBuffer.get(nameBytes, 0, nameLen)
                    val path = String(nameBytes, StandardCharsets.UTF_8)
                    val isDir = path.endsWith("/")

                    totalEntries++
                    if (!isDir) {
                        totalUncompressed += uncompressedSize
                    }

                    val firstSegment = path.substringBefore('/').trim()
                    if (firstSegment.isNotEmpty() && topFolders.size < MAX_TOP_FOLDERS) {
                        topFolders.add(firstSegment)
                    }

                    if (entries.size < MAX_PREVIEW_ENTRIES) {
                        entries.add(
                            ZipEntrySummary(
                                path = path,
                                uncompressedSize = uncompressedSize,
                                compressedSize = compressedSize,
                                isDirectory = isDir
                            )
                        )
                    }
                    pos = nextPos
                }

                ArchiveInspection(
                    totalEntries = totalEntries,
                    totalUncompressedBytes = totalUncompressed,
                    topLevelFolders = topFolders.toList(),
                    entries = entries,
                    isTruncated = totalEntries > MAX_PREVIEW_ENTRIES,
                    scanSucceeded = true,
                    usedCentralDirectory = true
                )
            }
        }
    }

    private fun inspectViaBoundedStream(uri: Uri): ArchiveInspection {
        val rawStream: InputStream = contentResolver.openInputStream(uri)
            ?: return ArchiveInspection(scanSucceeded = false, errorMessage = "Stream unavailable.")

        val counting = CountingInputStream(BufferedInputStream(rawStream, 32 * 1024), MAX_STREAM_SCAN_BYTES)
        val entries = ArrayList<ZipEntrySummary>()
        val topFolders = LinkedHashSet<String>()
        var totalEntries = 0
        var totalUncompressed = 0L
        var truncated = false

        ZipInputStream(counting).use { zis ->
            while (true) {
                val entry = runCatching { zis.nextEntry }.getOrNull() ?: break
                val path = entry.name ?: ""
                val isDir = entry.isDirectory || path.endsWith("/")
                val size = if (entry.size > 0L) entry.size else 0L
                val compSize = if (entry.compressedSize > 0L) entry.compressedSize else 0L

                totalEntries++
                if (!isDir) totalUncompressed += size

                val firstSegment = path.substringBefore('/').trim()
                if (firstSegment.isNotEmpty() && topFolders.size < MAX_TOP_FOLDERS) {
                    topFolders.add(firstSegment)
                }

                if (entries.size < MAX_PREVIEW_ENTRIES) {
                    entries.add(
                        ZipEntrySummary(
                            path = path,
                            uncompressedSize = size,
                            compressedSize = compSize,
                            isDirectory = isDir
                        )
                    )
                } else {
                    truncated = true
                    break
                }

                if (counting.limitReached) {
                    truncated = true
                    break
                }
            }
        }

        return ArchiveInspection(
            totalEntries = totalEntries,
            totalUncompressedBytes = totalUncompressed,
            topLevelFolders = topFolders.toList(),
            entries = entries,
            isTruncated = truncated,
            scanSucceeded = true,
            usedCentralDirectory = false
        )
    }

    private fun readFullyAt(channel: FileChannel, offset: Long, buffer: ByteBuffer) {
        var position = offset
        while (buffer.hasRemaining()) {
            val read = channel.read(buffer, position)
            if (read <= 0) break
            position += read
        }
    }

    private fun queryDocumentMetadata(uri: Uri): DocumentMeta? {
        return try {
            contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null
            )?.use { cursor ->
                if (!cursor.moveToFirst()) return@use null
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                val name = if (nameIndex >= 0 && !cursor.isNull(nameIndex)) {
                    cursor.getString(nameIndex) ?: DEFAULT_NAME
                } else {
                    DEFAULT_NAME
                }
                val size = if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) {
                    cursor.getLong(sizeIndex)
                } else {
                    -1L
                }
                DocumentMeta(name, size)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun hasPersistedReadPermission(uri: Uri): Boolean {
        return contentResolver.persistedUriPermissions.any {
            it.uri == uri && it.isReadPermission
        }
    }

    private data class DocumentMeta(
        val displayName: String,
        val sizeBytes: Long
    )

    private class CountingInputStream(
        private val delegate: InputStream,
        private val maxBytes: Long
    ) : InputStream() {
        private var bytesRead = 0L
        val limitReached: Boolean get() = bytesRead >= maxBytes

        override fun read(): Int {
            if (bytesRead >= maxBytes) return -1
            val value = delegate.read()
            if (value >= 0) bytesRead++
            return value
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            if (bytesRead >= maxBytes) return -1
            val allowed = min(len.toLong(), maxBytes - bytesRead).toInt()
            val count = delegate.read(b, off, allowed)
            if (count > 0) bytesRead += count
            return count
        }

        override fun close() = delegate.close()
    }

    companion object {
        private const val PREFS_NAME = "sosops"
        private const val KEY_GAME_DATA_URI = "game_data_uri"
        private const val KEY_GAME_DATA_NAME = "game_data_name"
        private const val KEY_GAME_DATA_SIZE = "game_data_size"
        private const val KEY_GAME_DATA_IMPORTED_AT = "game_data_imported_at"
        private const val KEY_GAME_DATA_PERSISTED = "game_data_persisted"
        private const val DEFAULT_NAME = "Game data"

        private const val EOCD_SIGNATURE = 0x06054b50
        private const val CD_FILE_HEADER_SIGNATURE = 0x02014b50
        private const val MAX_EOCD_SEARCH_BYTES = 65_557L
        private const val MAX_CD_READ_BYTES = 8L * 1024L * 1024L
        private const val MAX_STREAM_SCAN_BYTES = 12L * 1024L * 1024L
        private const val MAX_PREVIEW_ENTRIES = 200
        private const val MAX_TOP_FOLDERS = 6
    }
}
