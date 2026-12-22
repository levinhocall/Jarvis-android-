package com.jarvis.assistant.vision

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

internal object SharedImageReader {
    private const val LIMIT = 12 * 1024 * 1024

    suspend fun read(resolver: ContentResolver, uri: Uri, hindi: Boolean): String = withContext(Dispatchers.IO) {
        require(uri.scheme == ContentResolver.SCHEME_CONTENT)
        val bytes = resolver.openInputStream(uri)?.use { input ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(16384)
            while (true) {
                currentCoroutineContext().ensureActive()
                val count = input.read(buffer)
                if (count < 0) break
                require(count > 0 && output.size() + count <= LIMIT)
                output.write(buffer, 0, count)
            }
            output.toByteArray()
        } ?: throw IllegalArgumentException("Image unavailable")
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
        require(options.outMimeType in setOf("image/jpeg", "image/png", "image/webp"))
        options.inSampleSize = requireNotNull(OcrPreview.sample(options.outWidth, options.outHeight))
        options.inJustDecodeBounds = false
        currentCoroutineContext().ensureActive()
        val bitmap = requireNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options))
        val orientation = runCatching {
            bytes.inputStream().use { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1) }
        }.getOrDefault(1)
        val adjusted = orient(bitmap, orientation)
        currentCoroutineContext().ensureActive()
        recognize(adjusted, hindi)
    }

    private fun orient(image: Bitmap, orientation: Int): Bitmap {
        if (orientation !in 2..8) return image
        val matrix = Matrix().apply {
            when (orientation) {
                2 -> setScale(-1f, 1f)
                3 -> setRotate(180f)
                4 -> setScale(1f, -1f)
                5 -> { setRotate(90f); postScale(-1f, 1f) }
                6 -> setRotate(90f)
                7 -> { setRotate(-90f); postScale(-1f, 1f) }
                8 -> setRotate(-90f)
            }
        }
        return Bitmap.createBitmap(image, 0, 0, image.width, image.height, matrix, true)
    }

    suspend fun recognize(image: Bitmap, hindi: Boolean): String = suspendCancellableCoroutine { continuation ->
        val recognizer = if (hindi) TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build())
            else TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {
            recognizer.process(InputImage.fromBitmap(image, 0)).addOnCompleteListener { task ->
                try {
                    if (continuation.isActive) {
                        if (task.isSuccessful) continuation.resume(OcrPreview.format(task.result.text))
                        else continuation.resumeWithException(IllegalStateException("Recognition unavailable"))
                    }
                } finally {
                    recognizer.close()
                }
            }
        } catch (e: Exception) {
            recognizer.close()
            continuation.resumeWithException(e)
        }
    }
}
