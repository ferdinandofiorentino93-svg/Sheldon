package it.ferdi.sheldon.domain

import it.ferdi.sheldon.data.ImageCategory
import it.ferdi.sheldon.data.MediaClassification

data class ExifHints(
    val make: String? = null,
    val model: String? = null,
    val dateTimeOriginal: String? = null,
    val exposureTime: String? = null,
    val fNumber: String? = null,
    val lensModel: String? = null,
    val software: String? = null
) {
    val containsCameraEvidence: Boolean
        get() = !make.isNullOrBlank() ||
            !model.isNullOrBlank() ||
            !dateTimeOriginal.isNullOrBlank() ||
            !exposureTime.isNullOrBlank() ||
            !fNumber.isNullOrBlank() ||
            !lensModel.isNullOrBlank()
}

object ImageClassifier {
    private val screenshotHints = listOf(
        "screenshot", "screen_shot", "screen-shot", "screenshots",
        "schermata", "istantanea schermo", "capture_"
    )
    private val socialHints = listOf(
        "whatsapp", "telegram", "messenger", "instagram", "facebook",
        "snapchat", "signal", "discord", "wechat", "tiktok", "viber"
    )
    private val downloadHints = listOf(
        "/download/", "/downloads/", "download/", "download_"
    )
    private val editedHints = listOf(
        "lightroom", "snapseed", "vsco", "adobe", "photoshop",
        "picsart", "facetune", "edited", "edit_", "ritoccata"
    )
    private val digitalHints = listOf(
        "canva", "ibispaint", "ibis paint", "medibang", "procreate",
        "illustrator", "krita", "sketchbook", "midjourney",
        "stable diffusion", "dall-e", "dalle", "ai-generated",
        "ai_generated", "generated", "generata", "grafica", "digital-art"
    )
    private val cameraPackages = listOf(
        "camera", "googlecamera", "google.camera", "sec.android.app.camera"
    )

    fun classify(
        fileName: String,
        relativePath: String,
        ownerPackage: String?,
        exif: ExifHints
    ): MediaClassification {
        val name = fileName.lowercase()
        val path = relativePath.lowercase().replace('\\', '/')
        val owner = ownerPackage.orEmpty().lowercase()
        val combined = path + " " + name + " " + owner
        val software = exif.software.orEmpty().lowercase()

        if (screenshotHints.any { combined.contains(it) }) {
            return MediaClassification(
                ImageCategory.SCREENSHOT,
                98,
                "Nome del file o cartella riconducibile a uno screenshot."
            )
        }

        if (socialHints.any { combined.contains(it) }) {
            return MediaClassification(
                ImageCategory.SOCIAL,
                96,
                "Percorso o applicazione associati a social e messaggistica."
            )
        }

        if (downloadHints.any { combined.contains(it) } ||
            path.startsWith("download/") ||
            path == "download/"
        ) {
            return MediaClassification(
                ImageCategory.DOWNLOAD,
                94,
                "Immagine presente in una cartella di download."
            )
        }

        if (editedHints.any { combined.contains(it) } ||
            editedHints.any { software.contains(it) }
        ) {
            return MediaClassification(
                ImageCategory.EDITED,
                91,
                "Cartella, applicazione o metadati associati a un software di fotoritocco."
            )
        }

        if (exif.containsCameraEvidence) {
            return MediaClassification(
                ImageCategory.CAMERA,
                96,
                "Metadati EXIF compatibili con uno scatto fotografico."
            )
        }

        if (path.startsWith("dcim/") || path.contains("/camera/") ||
            cameraPackages.any { owner.contains(it) }
        ) {
            return MediaClassification(
                ImageCategory.CAMERA,
                88,
                "Cartella o applicazione tipicamente usata dalla fotocamera."
            )
        }

        if (digitalHints.any { combined.contains(it) } ||
            digitalHints.any { software.contains(it) }
        ) {
            return MediaClassification(
                ImageCategory.DIGITAL,
                91,
                "Cartella, nome o software riconducibile a illustrazione, grafica o creazione digitale."
            )
        }

        if (software.isNotBlank()) {
            return MediaClassification(
                ImageCategory.EDITED,
                68,
                "È presente un software nei metadati, ma non è possibile stabilire con certezza la provenienza."
            )
        }

        return MediaClassification(
            ImageCategory.OTHER,
            25,
            "Non ci sono indizi sufficienti: controlla l'immagine e correggi la categoria."
        )
    }
}
