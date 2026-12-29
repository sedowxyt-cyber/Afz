package com.example.ui.components

import java.util.Locale

fun formatBytesHuman(bytes: Long): String {
    if (bytes < 0L) return "—"
    return when {
        bytes >= 1_073_741_824L -> String.format(Locale.US, "%.2f GB", bytes / 1_073_741_824.0)
        bytes >= 1_048_576L -> String.format(Locale.US, "%.2f MB", bytes / 1_048_576.0)
        bytes >= 1_024L -> String.format(Locale.US, "%.1f KB", bytes / 1_024.0)
        else -> "$bytes B"
    }
}

fun formatMb(bytes: Long): String {
    return String.format(Locale.US, "%.2f MB", bytes / 1_048_576.0)
}
