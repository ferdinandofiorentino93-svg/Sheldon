package it.ferdi.sheldon.data

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import androidx.exifinterface.media.ExifInterface
import it.ferdi.sheldon.domain.ExifHints
import it.ferdi.sheldon.domain.ImageClassifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class MoveSummary(
    val moved: Int,
    val failed: Int
)

class MediaRepository {
    suspend fun loadImages(context: Context): List<MediaItem> = withContext(Dispatchers.IO) {
        val resolver = context.applicationContext.contentResolver
        val collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.MIME_TYPE,
            MediaStore.Images.Media.SIZE,
            MediaStore.Images.Media.DATE_ADDED,
            MediaStore.Images.Media.DATE_MODIFIED,
            MediaStore.Images.Media.DATE_TAKEN,
            MediaStore.Images.Media.WIDTH,
            MediaStore.Images.Media.HEIGHT,
            MediaStore.MediaColumns.RELATIVE_PATH,
            MediaStore.MediaColumns.OWNER_PACKAGE_NAME
        )

        val result = mutableListOf<MediaItem>()
        resolver.query(
            collection,
            projection,
            MediaStore.Images.Media.SIZE + " > 0",
            null,
            MediaStore.Images.Media.DATE_ADDED + " DESC"
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            val nameColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
            val mimeColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.MIME_TYPE)
            val sizeColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE)
            val addedColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
            val modifiedColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_MODIFIED)
            val takenColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_TAKEN)
            val widthColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.WIDTH)
            val heightColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.HEIGHT)
            val pathColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.RELATIVE_PATH)
            val ownerColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.OWNER_PACKAGE_NAME)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idColumn)
                val displayName = cursor.getString(nameColumn).orEmpty()
                val relativePath = cursor.getString(pathColumn).orEmpty()
                val owner = cursor.getString(ownerColumn)
                val uri = ContentUris.withAppendedId(collection, id)

                val exifRelevantHints = listOf(
                    "dcim", "camera", "download", "lightroom", "snapseed",
                    "photoshop", "picsart", "canva", "procreate", "ibis",
                    "medibang", "krita", "sketchbook", "clip studio",
                    "midjourney", "stable diffusion", "firefly", "meme",
                    "camscanner", "adobe scan", "adobescan", "adobe.scan", "microsoft lens", "microsoft.lens",
                    "officelens", "office.lens", "genius scan", "vflat", "notebloc",
                    "scanner", "document", "documents", "fattura", "invoice"
                )
                val shouldReadExif = exifRelevantHints.any { hint ->
                    relativePath.contains(hint, ignoreCase = true) ||
                        owner.orEmpty().contains(hint, ignoreCase = true)
                }
                val exif = if (shouldReadExif) readExif(resolver.openInputStream(uri)) else ExifHints()
                val classification = ImageClassifier.classify(
                    fileName = displayName,
                    relativePath = relativePath,
                    ownerPackage = owner,
                    exif = exif
                )

                result += MediaItem(
                    id = id,
                    uri = uri,
                    displayName = displayName,
                    mimeType = cursor.getString(mimeColumn) ?: "image/*",
                    sizeBytes = cursor.getLong(sizeColumn),
                    dateAddedSeconds = cursor.getLong(addedColumn),
                    dateModifiedSeconds = cursor.getLong(modifiedColumn),
                    width = cursor.getInt(widthColumn),
                    height = cursor.getInt(heightColumn),
                    relativePath = relativePath,
                    ownerPackage = owner,
                    category = classification.category,
                    confidence = classification.confidence,
                    classificationReason = classification.reason
                )
            }
        }
        result
    }

    suspend fun moveImages(
        context: Context,
        images: List<MediaItem>,
        albumName: String
    ): MoveSummary = withContext(Dispatchers.IO) {
        val safeName = sanitizeFolderName(albumName)
        if (safeName.isBlank()) return@withContext MoveSummary(0, images.size)

        val resolver = context.applicationContext.contentResolver
        val destination = "Pictures/Sheldon/" + safeName + "/"
        var moved = 0
        var failed = 0

        images.forEach { image ->
            try {
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.RELATIVE_PATH, destination)
                }
                val rows = resolver.update(image.uri, values, null, null)
                if (rows > 0) moved++ else failed++
            } catch (_: SecurityException) {
                failed++
            } catch (_: IllegalArgumentException) {
                failed++
            }
        }
        MoveSummary(moved, failed)
    }

    private fun readExif(input: java.io.InputStream?): ExifHints {
        if (input == null) return ExifHints()
        return try {
            input.use { stream ->
                val exif = ExifInterface(stream)
                ExifHints(
                    make = exif.getAttribute(ExifInterface.TAG_MAKE),
                    model = exif.getAttribute(ExifInterface.TAG_MODEL),
                    dateTimeOriginal = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL),
                    exposureTime = exif.getAttribute(ExifInterface.TAG_EXPOSURE_TIME),
                    fNumber = exif.getAttribute(ExifInterface.TAG_F_NUMBER),
                    lensModel = exif.getAttribute(ExifInterface.TAG_LENS_MODEL),
                    software = exif.getAttribute(ExifInterface.TAG_SOFTWARE)
                )
            }
        } catch (_: Exception) {
            ExifHints()
        }
    }

    private fun sanitizeFolderName(value: String): String {
        return value.trim()
            .replace(Regex("""[/\\:*?"<>|]"""), "")
            .replace(Regex("""\s+"""), " ")
            .take(48)
    }
}
