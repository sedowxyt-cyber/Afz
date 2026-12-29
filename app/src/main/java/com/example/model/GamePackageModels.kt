package com.example.model

const val MAX_PACKAGE_SIZE_BYTES: Long = 2L * 1024L * 1024L * 1024L // 2 GB

enum class PackageErrorKind {
    NOT_ZIP,
    INVALID_SIZE,
    STALE_URI,
    IMPORT_FAILED
}

data class ZipEntrySummary(
    val path: String,
    val uncompressedSize: Long,
    val compressedSize: Long,
    val isDirectory: Boolean
)

data class ArchiveInspection(
    val totalEntries: Int = 0,
    val totalUncompressedBytes: Long = 0L,
    val topLevelFolders: List<String> = emptyList(),
    val entries: List<ZipEntrySummary> = emptyList(),
    val isTruncated: Boolean = false,
    val scanSucceeded: Boolean = false,
    val usedCentralDirectory: Boolean = false,
    val errorMessage: String? = null
)

data class ImportedPackage(
    val uriString: String,
    val displayName: String,
    val sizeBytes: Long,
    val importedAtMillis: Long,
    val isPersistedPermission: Boolean,
    val inspection: ArchiveInspection? = null,
    val isInspecting: Boolean = false
) {
    val sizeMb: Double get() = sizeBytes / 1_048_576.0
    val usageFraction: Float
        get() = (sizeBytes.toDouble() / MAX_PACKAGE_SIZE_BYTES.toDouble())
            .toFloat()
            .coerceIn(0f, 1f)
}

sealed interface PackageStatus {
    data object Empty : PackageStatus
    data object Validating : PackageStatus
    data class Imported(val pkg: ImportedPackage) : PackageStatus
    data class Error(
        val kind: PackageErrorKind,
        val message: String,
        val previousPackage: ImportedPackage? = null
    ) : PackageStatus
}

data class LauncherUiState(
    val status: PackageStatus = PackageStatus.Empty,
    val runtimeNotice: String? = null,
    val showArchiveSheet: Boolean = false,
    val showRuntimeSheet: Boolean = false,
    val archiveSearchQuery: String = ""
) {
    val activePackage: ImportedPackage?
        get() = when (val current = status) {
            is PackageStatus.Imported -> current.pkg
            is PackageStatus.Error -> current.previousPackage
            else -> null
        }

    val canStartGame: Boolean
        get() = activePackage != null && status !is PackageStatus.Validating
}
