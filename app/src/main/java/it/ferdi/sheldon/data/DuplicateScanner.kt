package it.ferdi.sheldon.data

import android.content.Context
import android.graphics.Bitmap
import android.os.CancellationSignal
import android.util.Size
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import kotlin.math.abs
import kotlin.math.max

enum class DuplicateKind(val label: String, val explanation: String) {
    EXACT(
        "Copie identiche",
        "I file hanno lo stesso contenuto, anche se possono avere nomi o cartelle differenti."
    ),
    SIMILAR(
        "Immagini molto simili",
        "Sono immagini visivamente vicine. Controllale: potrebbero essere scatti simili, varianti o immagini diverse."
    )
}

data class DuplicateGroup(
    val id: String,
    val kind: DuplicateKind,
    val images: List<MediaItem>
)

/**
 * Analisi locale: SHA-256 per le copie realmente identiche e dHash per suggerire
 * immagini visivamente simili. Non modifica né elimina mai i file.
 */
class DuplicateScanner {
    suspend fun scan(context: Context, items: List<MediaItem>): List<DuplicateGroup> =
        withContext(Dispatchers.IO) {
            val resolver = context.applicationContext.contentResolver
            val groups = mutableListOf<DuplicateGroup>()
            val exactIds = mutableSetOf<Long>()

            // Il confronto byte-per-byte viene limitato ai file della stessa dimensione.
            items.asSequence()
                .filter { it.sizeBytes > 0L }
                .groupBy { it.sizeBytes }
                .values
                .filter { it.size > 1 }
                .forEach { sameSize ->
                    val byDigest = sameSize.mapNotNull { item ->
                        digest(context, item)?.let { hash -> hash to item }
                    }.groupBy({ it.first }, { it.second })

                    byDigest.values.filter { it.size > 1 }.forEach { matches ->
                        exactIds.addAll(matches.map { it.id })
                        groups += DuplicateGroup(
                            id = "exact_" + matches.map { it.id }.sorted().joinToString("_"),
                            kind = DuplicateKind.EXACT,
                            images = matches.sortedByDescending { it.width.toLong() * it.height }
                        )
                    }
                }

            data class Fingerprint(
                val item: MediaItem,
                val hash: Long,
                val aspect: Double,
                val area: Long
            )

            val fingerprints = items.asSequence()
                .filter { it.id !in exactIds && it.width >= 128 && it.height >= 128 }
                .mapNotNull { item ->
                    val hash = perceptualHash(resolver, item) ?: return@mapNotNull null
                    // Immagini quasi uniformi generano hash poco informativi e vengono ignorate.
                    val detailBits = java.lang.Long.bitCount(hash)
                    if (detailBits < 6 || detailBits > 58) return@mapNotNull null
                    Fingerprint(
                        item = item,
                        hash = hash,
                        aspect = item.width.toDouble() / item.height.toDouble(),
                        area = item.width.toLong() * item.height.toLong()
                    )
                }
                .toList()

            val parent = IntArray(fingerprints.size) { it }

            fun root(index: Int): Int {
                var current = index
                while (parent[current] != current) {
                    parent[current] = parent[parent[current]]
                    current = parent[current]
                }
                return current
            }

            fun join(first: Int, second: Int) {
                val a = root(first)
                val b = root(second)
                if (a != b) parent[b] = a
            }

            for (i in fingerprints.indices) {
                val a = fingerprints[i]
                for (j in i + 1 until fingerprints.size) {
                    val b = fingerprints[j]
                    if (abs(a.aspect - b.aspect) > 0.04) continue
                    val areaRatio = a.area.toDouble() / max(1L, b.area).toDouble()
                    if (areaRatio !in 0.70..1.43) continue
                    if (java.lang.Long.bitCount(a.hash xor b.hash) <= 5) {
                        join(i, j)
                    }
                }
            }

            fingerprints.indices
                .groupBy { root(it) }
                .values
                .filter { it.size > 1 }
                .forEach { indexes ->
                    val matches = indexes.map { fingerprints[it].item }
                    groups += DuplicateGroup(
                        id = "similar_" + matches.map { it.id }.sorted().joinToString("_"),
                        kind = DuplicateKind.SIMILAR,
                        images = matches.sortedByDescending { it.width.toLong() * it.height }
                    )
                }

            groups.sortedWith(
                compareBy<DuplicateGroup> { it.kind.ordinal }
                    .thenByDescending { it.images.sumOf { image -> image.sizeBytes } }
            )
        }

    private fun digest(context: Context, item: MediaItem): String? {
        return try {
            val digest = MessageDigest.getInstance("SHA-256")
            context.applicationContext.contentResolver.openInputStream(item.uri)?.use { input ->
                val buffer = ByteArray(32 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    digest.update(buffer, 0, read)
                }
            } ?: return null
            digest.digest().joinToString("") { byte -> "%02x".format(byte) }
        } catch (_: Exception) {
            null
        }
    }

    private fun perceptualHash(
        resolver: android.content.ContentResolver,
        item: MediaItem
    ): Long? {
        var source: Bitmap? = null
        var bitmap: Bitmap? = null
        return try {
            val original = resolver.loadThumbnail(item.uri, Size(9, 8), CancellationSignal())
            source = original
            // loadThumbnail conserva le proporzioni: normalizziamo a 9x8 prima di leggere i pixel.
            val normalized = Bitmap.createScaledBitmap(original, 9, 8, true)
            bitmap = normalized
            var result = 0L
            for (y in 0 until 8) {
                for (x in 0 until 8) {
                    val left = luminance(normalized.getPixel(x, y))
                    val right = luminance(normalized.getPixel(x + 1, y))
                    result = (result shl 1) or (if (left > right) 1L else 0L)
                }
            }
            result
        } catch (_: Exception) {
            null
        } finally {
            if (bitmap !== source) bitmap?.recycle()
            source?.recycle()
        }
    }

    private fun luminance(color: Int): Int {
        val red = (color shr 16) and 0xff
        val green = (color shr 8) and 0xff
        val blue = color and 0xff
        return (red * 299 + green * 587 + blue * 114) / 1000
    }
}
