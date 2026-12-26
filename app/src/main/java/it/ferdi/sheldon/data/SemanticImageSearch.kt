package it.ferdi.sheldon.data

import android.content.ContentResolver
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.graphics.Bitmap
import android.os.CancellationSignal
import android.os.StatFs
import android.util.Size
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.retrieval.universalembedder.UniversalEmbedder
import com.google.mediapipe.tasks.retrieval.universalembedder.UniversalEmbedderOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import kotlin.coroutines.coroutineContext

data class SemanticSearchHit(
    val mediaId: Long,
    val score: Float
)

data class SemanticSearchProgress(
    val phase: String,
    val progress: Float?,
    val completed: Int = 0,
    val total: Int = 0,
    val message: String
)

/**
 * Offline semantic search for a device gallery.
 * The model converts images and multilingual queries into a shared 768-dimensional vector.
 * Vectors are kept in a private SQLite database; original photos never leave the device.
 */
class SemanticImageSearchEngine {

    private var embedder: UniversalEmbedder? = null
    private var activeDelegate: Delegate? = null

    suspend fun search(
        context: Context,
        images: List<MediaItem>,
        query: String,
        onProgress: suspend (SemanticSearchProgress) -> Unit
    ): List<SemanticSearchHit> = withContext(Dispatchers.IO) {
        require(query.isNotBlank()) { "Scrivi cosa vuoi cercare." }
        require(images.isNotEmpty()) { "Non ci sono immagini accessibili da analizzare." }

        val appContext = context.applicationContext
        val modelFile = ensureModel(appContext) { received, total ->
            val fraction = if (total > 0L) received.toFloat() / total else null
            onProgress(
                SemanticSearchProgress(
                    phase = "download",
                    progress = fraction?.coerceIn(0f, 1f),
                    completed = received.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
                    total = total.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
                    message = if (fraction == null) {
                        "Scaricamento del modello IA…"
                    } else {
                        "Scaricamento modello IA: " + (fraction * 100).toInt() + "%"
                    }
                )
            )
        }

        onProgress(
            SemanticSearchProgress(
                phase = "model",
                progress = null,
                message = "Caricamento del modello IA locale…"
            )
        )
        ensureEmbedder(appContext, modelFile)

        val store = SemanticVectorStore(appContext)
        try {
            val currentIds = images.asSequence().map { it.id }.toSet()
            store.removeMissing(currentIds)

            var failed = 0
            val total = images.size
            val resolver = appContext.contentResolver

            images.forEachIndexed { index, image ->
                coroutineContext.ensureActive()
                val signature = imageSignature(image)
                if (store.signatureFor(image.id) != signature) {
                    val embedding = runCatching {
                        embedImage(resolver, image.uri)
                    }.getOrNull()

                    if (embedding != null) {
                        store.upsert(image.id, signature, embedding)
                    } else {
                        failed++
                    }
                }

                val completed = index + 1
                if (completed == total || completed % 8 == 0) {
                    onProgress(
                        SemanticSearchProgress(
                            phase = "index",
                            progress = completed.toFloat() / total.coerceAtLeast(1),
                            completed = completed,
                            total = total,
                            message = "Analisi visiva: " + completed + " di " + total +
                                " · indice pronto: " + store.count()
                        )
                    )
                }
            }

            onProgress(
                SemanticSearchProgress(
                    phase = "query",
                    progress = null,
                    completed = total,
                    total = total,
                    message = "Sto cercando: " + query
                )
            )

            val queryText = "task: search result | query: " + query
            val queryVector = embedText(queryText)
            val hits = store.nearest(queryVector)

            val status = if (failed > 0) {
                "Ricerca completata. Immagini non analizzabili: " + failed + "."
            } else {
                "Ricerca completata su " + total + " immagini."
            }
            onProgress(
                SemanticSearchProgress(
                    phase = "complete",
                    progress = 1f,
                    completed = total,
                    total = total,
                    message = status
                )
            )
            hits
        } finally {
            store.close()
        }
    }

    fun isModelDownloaded(context: Context): Boolean {
        val file = modelFile(context.applicationContext)
        return file.isFile && file.length() >= MINIMUM_MODEL_BYTES
    }

    fun close() {
        runCatching { embedder?.close() }
        embedder = null
        activeDelegate = null
    }

    private suspend fun ensureModel(
        context: Context,
        onProgress: suspend (Long, Long) -> Unit
    ): File {
        val destination = modelFile(context)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        if (destination.isFile && destination.length() >= MINIMUM_MODEL_BYTES) {
            val recordedLength = prefs.getLong(PREF_VERIFIED_LENGTH, -1L)
            val recordedModified = prefs.getLong(PREF_VERIFIED_MODIFIED, -1L)
            if (recordedLength == destination.length() && recordedModified == destination.lastModified()) {
                return destination
            }
            onProgress(destination.length(), destination.length())
            val existingHash = sha256(destination)
            require(existingHash.equals(MODEL_SHA256, ignoreCase = true)) {
                "Il modello salvato è danneggiato. Scaricalo di nuovo."
            }
            prefs.edit()
                .putLong(PREF_VERIFIED_LENGTH, destination.length())
                .putLong(PREF_VERIFIED_MODIFIED, destination.lastModified())
                .apply()
            return destination
        }

        val storage = StatFs(context.filesDir.absolutePath)
        require(storage.availableBytes >= REQUIRED_FREE_BYTES) {
            "Servono almeno 600 MB liberi per scaricare il modello IA."
        }

        destination.parentFile?.mkdirs()
        val partial = File(destination.parentFile, destination.name + ".part")
        val connection = (URL(MODEL_URL).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20_000
            readTimeout = 60_000
            instanceFollowRedirects = true
            requestMethod = "GET"
        }

        try {
            connection.connect()
            val responseCode = connection.responseCode
            require(responseCode in 200..299) {
                "Download del modello non riuscito (HTTP " + responseCode + ")."
            }
            val total = connection.contentLengthLong
            var received = 0L
            var lastReported = 0L

            BufferedInputStream(connection.inputStream).use { input ->
                FileOutputStream(partial).use { output ->
                    val buffer = ByteArray(1024 * 1024)
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        received += read
                        if (received - lastReported >= 4L * 1024L * 1024L || (total > 0L && received == total)) {
                            onProgress(received, total)
                            lastReported = received
                        }
                    }
                    output.fd.sync()
                }
            }

            require(partial.length() >= MINIMUM_MODEL_BYTES) {
                "Il file del modello scaricato è incompleto."
            }
            val actualHash = sha256(partial)
            require(actualHash.equals(MODEL_SHA256, ignoreCase = true)) {
                "Verifica del modello non superata: checksum non corrispondente."
            }

            if (destination.exists()) destination.delete()
            check(partial.renameTo(destination)) {
                "Non riesco a salvare il modello nella memoria privata dell'app."
            }

            prefs.edit()
                .putLong(PREF_VERIFIED_LENGTH, destination.length())
                .putLong(PREF_VERIFIED_MODIFIED, destination.lastModified())
                .apply()

            onProgress(destination.length(), destination.length())
            return destination
        } catch (error: Exception) {
            partial.delete()
            throw error
        } finally {
            connection.disconnect()
        }
    }

    private fun ensureEmbedder(context: Context, modelFile: File) {
        if (embedder != null) return

        var lastError: Throwable? = null
        for (delegate in listOf(Delegate.GPU, Delegate.CPU)) {
            try {
                val baseOptions = BaseOptions.builder()
                    .setModelAssetPath(modelFile.absolutePath)
                    .setDelegate(delegate)
                    .build()
                val options = UniversalEmbedderOptions.builder()
                    .setBaseOptions(baseOptions)
                    .setTextDelegate(delegate)
                    .setVisionDelegate(delegate)
                    .setL2Normalize(true)
                    .setCacheDir(context.cacheDir.absolutePath)
                    .build()

                embedder = UniversalEmbedder.createFromOptions(context, options)
                activeDelegate = delegate
                return
            } catch (error: Throwable) {
                lastError = error
                runCatching { embedder?.close() }
                embedder = null
            }
        }

        throw IllegalStateException(
            "Il modello non è riuscito ad avviarsi né con GPU né con CPU: " +
                (lastError?.message ?: "errore sconosciuto"),
            lastError
        )
    }

    private fun embedText(text: String): FloatArray {
        val active = embedder ?: error("Modello IA non inizializzato.")
        val embedding = active.embedText(text).embeddings().firstOrNull()
            ?: error("Il modello non ha prodotto un vettore per la ricerca.")
        return embedding.floatEmbedding().copyOf()
    }

    private fun embedImage(resolver: ContentResolver, uri: android.net.Uri): FloatArray {
        var bitmap: Bitmap? = null
        var copiedBitmap: Bitmap? = null
        return try {
            bitmap = resolver.loadThumbnail(uri, Size(768, 768), CancellationSignal())
            val source = bitmap
            val argb = if (source.config == Bitmap.Config.ARGB_8888) {
                source
            } else {
                source.copy(Bitmap.Config.ARGB_8888, false).also { copiedBitmap = it }
            }
            val mpImage = BitmapImageBuilder(argb).build()
            val active = embedder ?: error("Modello IA non inizializzato.")
            val embedding = active.embedImage(mpImage).embeddings().firstOrNull()
                ?: error("Il modello non ha prodotto un vettore per un'immagine.")
            embedding.floatEmbedding().copyOf()
        } finally {
            copiedBitmap?.recycle()
            bitmap?.recycle()
        }
    }

    private fun imageSignature(item: MediaItem): String =
        MODEL_ID + "|" + item.sizeBytes + "|" + item.dateAddedSeconds + "|" + item.dateModifiedSeconds + "|" +
            item.width + "|" + item.height + "|" + item.displayName + "|" + item.relativePath

    private fun modelFile(context: Context): File =
        File(File(context.filesDir, "models"), MODEL_FILE_NAME)

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    companion object {
        const val MODEL_ID = "embeddinggemma2-text-vision-440m-v1"
        const val MODEL_FILE_NAME = "embeddinggemma-2-text-vision-440m.litertlm"
        const val MODEL_URL =
            "https://huggingface.co/litert-community/embeddinggemma-2-text-vision-440m-litert-lm/resolve/main/embeddinggemma-2-text-vision-440m.litertlm"
        const val MODEL_SHA256 = "92dcbea108899e5d6e30d919b0744f90d9967e80c67a4ab5503ac16d54f62eb0"

        private const val MINIMUM_MODEL_BYTES = 350L * 1024L * 1024L
        private const val REQUIRED_FREE_BYTES = 600L * 1024L * 1024L
        private const val PREFS_NAME = "sheldon_semantic_model"
        private const val PREF_VERIFIED_LENGTH = "verified_length"
        private const val PREF_VERIFIED_MODIFIED = "verified_modified"
    }
}

private data class StoredSemanticVector(
    val mediaId: Long,
    val signature: String,
    val vector: FloatArray
)

/** Private SQLite store: embeddings and MediaStore IDs only, never photos. */
private class SemanticVectorStore(context: Context) :
    SQLiteOpenHelper(context, "sheldon_semantic_index.db", null, DATABASE_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE semantic_vectors (
                media_id INTEGER PRIMARY KEY,
                signature TEXT NOT NULL,
                embedding BLOB NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS semantic_vectors")
        onCreate(db)
    }

    fun signatureFor(mediaId: Long): String? =
        readableDatabase.rawQuery(
            "SELECT signature FROM semantic_vectors WHERE media_id = ?",
            arrayOf(mediaId.toString())
        ).use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }

    fun upsert(mediaId: Long, signature: String, vector: FloatArray) {
        val bytes = ByteBuffer.allocate(vector.size * Float.SIZE_BYTES)
            .order(ByteOrder.LITTLE_ENDIAN)
        vector.forEach { bytes.putFloat(it) }
        writableDatabase.execSQL(
            """
            INSERT OR REPLACE INTO semantic_vectors(media_id, signature, embedding)
            VALUES (?, ?, ?)
            """.trimIndent(),
            arrayOf(mediaId, signature, bytes.array())
        )
    }

    fun count(): Int =
        readableDatabase.rawQuery("SELECT COUNT(*) FROM semantic_vectors", null).use { cursor ->
            if (cursor.moveToFirst()) cursor.getInt(0) else 0
        }

    fun removeMissing(validIds: Set<Long>) {
        val stale = mutableListOf<Long>()
        readableDatabase.rawQuery("SELECT media_id FROM semantic_vectors", null).use { cursor ->
            while (cursor.moveToNext()) {
                val id = cursor.getLong(0)
                if (id !in validIds) stale += id
            }
        }
        if (stale.isNotEmpty()) {
            writableDatabase.beginTransaction()
            try {
                stale.forEach { id ->
                    writableDatabase.delete("semantic_vectors", "media_id = ?", arrayOf(id.toString()))
                }
                writableDatabase.setTransactionSuccessful()
            } finally {
                writableDatabase.endTransaction()
            }
        }
    }

    fun nearest(query: FloatArray): List<SemanticSearchHit> {
        val hits = ArrayList<SemanticSearchHit>()
        readableDatabase.rawQuery(
            "SELECT media_id, embedding FROM semantic_vectors",
            null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val mediaId = cursor.getLong(0)
                val blob = cursor.getBlob(1)
                if (blob.size != query.size * Float.SIZE_BYTES) continue
                val buffer = ByteBuffer.wrap(blob)
                    .order(ByteOrder.LITTLE_ENDIAN)
                    .asFloatBuffer()

                var score = 0f
                for (i in query.indices) score += query[i] * buffer.get(i)
                hits += SemanticSearchHit(mediaId, score)
            }
        }
        return hits.sortedByDescending { it.score }
    }

    companion object {
        private const val DATABASE_VERSION = 1
    }
}
