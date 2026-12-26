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
        get() = (!make.isNullOrBlank() || !model.isNullOrBlank()) ||
            (!dateTimeOriginal.isNullOrBlank() &&
                (!exposureTime.isNullOrBlank() || !fNumber.isNullOrBlank() || !lensModel.isNullOrBlank()))
}

object ImageClassifier {
    private data class Evidence(
        val category: ImageCategory,
        val score: Int,
        val reason: String
    )

    private val screenshotNames = listOf(
        "screenshot", "screen_shot", "screen-shot", "screenshots",
        "schermata", "istantanea schermo", "capture_"
    )
    private val screenshotFolders = listOf("screenshots", "screenshot", "screen captures")
    private val socialApps = listOf(
        "whatsapp", "telegram", "messenger", "instagram", "facebook",
        "snapchat", "signal", "discord", "wechat", "tiktok", "viber"
    )
    private val downloadFolders = listOf("download", "downloads")
    private val editApps = listOf(
        "lightroom", "snapseed", "vsco", "photoshop", "picsart",
        "facetune", "pixelmator", "polarr", "adobe photoshop"
    )
    private val digitalApps = listOf(
        "canva", "ibispaint", "ibis paint", "medibang", "procreate",
        "illustrator", "krita", "sketchbook", "midjourney",
        "stable diffusion", "dall-e", "dalle", "firefly",
        "leonardo", "comfyui", "ai-generated", "ai_generated",
        "digital-art", "digital_art"
    )
    private val cameraApps = listOf(
        "camera", "googlecamera", "google.camera", "sec.android.app.camera"
    )

    fun classify(
        fileName: String,
        relativePath: String,
        ownerPackage: String?,
        exif: ExifHints
    ): MediaClassification {
        val name = fileName.lowercase()
        val path = relativePath.lowercase().replace('\\', '/').trim('/')
        val owner = ownerPackage.orEmpty().lowercase()
        val software = exif.software.orEmpty().lowercase()
        val combined = "$path/$name $owner $software"
        val evidence = mutableListOf<Evidence>()

        if (screenshotNames.any(name::contains) ||
            pathSegments(path).any { folder -> screenshotFolders.any { folder.contains(it) } }
        ) {
            evidence += Evidence(ImageCategory.SCREENSHOT, 99, "Nome o cartella identificano chiaramente uno screenshot.")
        }

        val socialOwner = socialApps.any { owner.contains(it) }
        val socialPath = pathSegments(path).any { segment -> socialApps.any { segment.contains(it) } }
        if (socialOwner || socialPath) {
            evidence += Evidence(
                ImageCategory.SOCIAL,
                if (socialOwner) 97 else 93,
                if (socialOwner) "L'app proprietaria è un servizio social o di messaggistica."
                else "La cartella di origine è associata a un'app social o di messaggistica."
            )
        }

        if (pathSegments(path).any { it in downloadFolders }) {
            evidence += Evidence(ImageCategory.DOWNLOAD, 96, "Il percorso contiene una cartella Download dedicata.")
        } else if (name.startsWith("download_") || name.startsWith("download-")) {
            evidence += Evidence(ImageCategory.DOWNLOAD, 76, "Il nome suggerisce un download, ma il percorso non lo conferma.")
        }

        val editOwner = editApps.any { owner.contains(it) }
        val editSoftware = editApps.any { software.contains(it) }
        val editPath = pathSegments(path).any { segment -> editApps.any { segment.contains(it) } }
        if (editOwner || editSoftware || editPath) {
            evidence += Evidence(
                ImageCategory.EDITED,
                if (editSoftware || editOwner) 94 else 86,
                "Applicazione o metadati indicano un software di fotoritocco."
            )
        }

        val digitalOwner = digitalApps.any { owner.contains(it) }
        val digitalSoftware = digitalApps.any { software.contains(it) }
        val digitalPath = pathSegments(path).any { segment -> digitalApps.any { segment.contains(it) } }
        val digitalName = digitalApps.any { name.contains(it) }
        if (digitalOwner || digitalSoftware || digitalPath || digitalName) {
            evidence += Evidence(
                ImageCategory.DIGITAL,
                if (digitalOwner || digitalSoftware) 95 else if (digitalPath) 89 else 82,
                "Nome, cartella, applicazione o metadati indicano una creazione grafica o digitale."
            )
        }

        if (exif.containsCameraEvidence) {
            evidence += Evidence(
                ImageCategory.CAMERA,
                92,
                "I metadati EXIF contengono informazioni coerenti con uno scatto fotografico."
            )
        }

        if (pathSegments(path).any { it == "camera" || it == "dcim" } ||
            cameraApps.any { owner.contains(it) }
        ) {
            evidence += Evidence(
                ImageCategory.CAMERA,
                if (cameraApps.any { owner.contains(it) }) 90 else 84,
                "Cartella o applicazione tipicamente usata dalla fotocamera."
            )
        }

        if (evidence.isEmpty()) {
            return MediaClassification(
                ImageCategory.OTHER,
                25,
                "Nessun indizio affidabile: controlla l'immagine e scegli la categoria corretta."
            )
        }

        val ranked = evidence
            .groupBy { it.category }
            .map { (_, signals) ->
                val strongest = signals.maxBy { it.score }
                strongest.copy(score = (strongest.score + (signals.size - 1) * 3).coerceAtMost(99))
            }
            .sortedByDescending { it.score }

        val best = ranked.first()
        val secondScore = ranked.getOrNull(1)?.score ?: 0
        val gap = best.score - secondScore

        if (gap < 10 && best.score < 95) {
            val alternatives = ranked.take(2).joinToString(" e ") { it.category.label.lowercase() }
            return MediaClassification(
                ImageCategory.OTHER,
                40 + gap.coerceAtLeast(0),
                "Indizi contrastanti tra $alternatives: verifica manualmente la provenienza."
            )
        }

        val confidence = when {
            best.score >= 95 && gap >= 10 -> best.score
            best.score >= 85 && gap >= 15 -> best.score - 3
            else -> (best.score - 12).coerceIn(35, 79)
        }

        return MediaClassification(
            best.category,
            confidence,
            if (ranked.size > 1) {
                best.reason + " Altri indizi sono meno convincenti."
            } else {
                best.reason
            }
        )
    }

    private fun pathSegments(path: String): List<String> =
        path.split('/').filter { it.isNotBlank() }
}
