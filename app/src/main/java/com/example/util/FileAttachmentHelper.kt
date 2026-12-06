package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import java.io.FileOutputStream
import kotlin.coroutines.resume

object FileAttachmentHelper {
    fun getAuthority(context: Context): String = "${context.packageName}.fileprovider"

    fun getAttachmentsDir(context: Context): File =
        File(context.filesDir, "attachments").apply { mkdirs() }

    fun createCameraCaptureFileAndUri(context: Context): Pair<File, Uri> {
        val dir = File(context.cacheDir, "camera").apply { mkdirs() }
        val file = File(dir, "cam_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(context, getAuthority(context), file)
        return file to uri
    }

    fun copyUriToAttachments(
        context: Context,
        uri: Uri,
        prefix: String,
        fallbackExt: String
    ): Triple<File, String, String>? {
        return try {
            val resolver = context.contentResolver
            val mime = resolver.getType(uri) ?: "application/octet-stream"
            val displayName = queryDisplayName(context, uri) ?: "${prefix}_${System.currentTimeMillis()}.$fallbackExt"
            val safeName = displayName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val dest = File(getAttachmentsDir(context), "${prefix}_${System.currentTimeMillis()}_$safeName")
            resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(dest).use { output ->
                    input.copyTo(output)
                }
            } ?: return null
            Triple(dest, displayName, mime)
        } catch (_: Exception) {
            null
        }
    }

    fun saveBitmapToAttachments(context: Context, bitmap: Bitmap, prefix: String): File {
        val dest = File(getAttachmentsDir(context), "${prefix}_${System.currentTimeMillis()}.png")
        FileOutputStream(dest).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        return dest
    }

    fun rotateImageFile90(file: File): Boolean {
        return try {
            val bmp = BitmapFactory.decodeFile(file.absolutePath) ?: return false
            val matrix = Matrix().apply { postRotate(90f) }
            val rotated = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, matrix, true)
            FileOutputStream(file).use { out ->
                rotated.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
            bmp.recycle()
            if (rotated != bmp) rotated.recycle()
            true
        } catch (_: Exception) {
            false
        }
    }

    fun cropImageFileCenterFraction(file: File, leftFrac: Float, topFrac: Float, rightFrac: Float, bottomFrac: Float): Boolean {
        return try {
            val bmp = BitmapFactory.decodeFile(file.absolutePath) ?: return false
            val x = (bmp.width * leftFrac.coerceIn(0f, 0.9f)).toInt()
            val y = (bmp.height * topFrac.coerceIn(0f, 0.9f)).toInt()
            val w = (bmp.width * (rightFrac - leftFrac).coerceIn(0.1f, 1f)).toInt().coerceAtMost(bmp.width - x)
            val h = (bmp.height * (bottomFrac - topFrac).coerceIn(0.1f, 1f)).toInt().coerceAtMost(bmp.height - y)
            if (w <= 0 || h <= 0) return false
            val cropped = Bitmap.createBitmap(bmp, x, y, w, h)
            FileOutputStream(file).use { out ->
                cropped.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
            bmp.recycle()
            if (cropped != bmp) cropped.recycle()
            true
        } catch (_: Exception) {
            false
        }
    }

    fun openFileExternal(context: Context, file: File, mimeType: String) {
        val uri = FileProvider.getUriForFile(context, getAuthority(context), file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mimeType.ifBlank { "*/*" })
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(Intent.createChooser(intent, "Open attachment").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    fun shareFile(context: Context, file: File, mimeType: String, subject: String) {
        val uri = FileProvider.getUriForFile(context, getAuthority(context), file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType.ifBlank { "*/*" }
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, subject)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching { context.startActivity(Intent.createChooser(intent, "Share").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    fun shareText(context: Context, title: String, text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        runCatching { context.startActivity(Intent.createChooser(intent, "Share note").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    suspend fun extractTextFromImage(context: Context, file: File): String = suspendCancellableCoroutine { cont ->
        try {
            val image = InputImage.fromFilePath(context, Uri.fromFile(file))
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            recognizer.process(image)
                .addOnSuccessListener { result ->
                    if (cont.isActive) cont.resume(result.text.trim())
                }
                .addOnFailureListener {
                    if (cont.isActive) cont.resume("")
                }
        } catch (_: Exception) {
            if (cont.isActive) cont.resume("")
        }
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        } catch (_: Exception) {
            null
        }
    }
}
