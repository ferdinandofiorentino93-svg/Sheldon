package it.ferdi.sheldon.data

import android.net.Uri

enum class ImageCategory(
    val label: String,
    val destinationFolder: String
) {
    CAMERA("Foto", "Foto"),
    SCREENSHOT("Screenshot", "Screenshot"),
    DOWNLOAD("Scaricate", "Scaricate"),
    DIGITAL("Digitali e IA", "Digitali"),
    DRAWING("Disegni", "Disegni"),
    MEME("Meme", "Meme"),
    SCAN("Scansioni", "Scansioni"),
    DOCUMENT("Documenti", "Documenti"),
    EDITED("Modificate", "Modificate"),
    SOCIAL("Social e chat", "Social"),
    OTHER("Da verificare", "Da-verificare")
}

data class MediaClassification(
    val category: ImageCategory,
    val confidence: Int,
    val reason: String
)

data class MediaItem(
    val id: Long,
    val uri: Uri,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val dateAddedSeconds: Long,
    val dateModifiedSeconds: Long,
    val width: Int,
    val height: Int,
    val relativePath: String,
    val ownerPackage: String?,
    val category: ImageCategory,
    val confidence: Int,
    val classificationReason: String
)
