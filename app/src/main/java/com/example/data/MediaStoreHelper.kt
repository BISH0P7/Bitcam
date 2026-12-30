package com.example.data

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import android.util.Size
import androidx.exifinterface.media.ExifInterface
import com.example.model.CapturedMediaItem
import com.example.model.ColorFilterPreset
import java.io.ByteArrayInputStream
import java.io.File
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object MediaStoreHelper {

    private const val RELATIVE_FOLDER = "DCIM/BitCam"
    private const val MIN_FREE_BYTES = 50L * 1024L * 1024L

    private val BAYER_4X4 = arrayOf(
        intArrayOf(0, 8, 2, 10),
        intArrayOf(12, 4, 14, 6),
        intArrayOf(3, 11, 1, 9),
        intArrayOf(15, 7, 13, 5)
    )

    fun hasSufficientStorage(context: Context): Boolean {
        return try {
            val dir = context.getExternalFilesDir(null) ?: context.filesDir
            val stat = StatFs(dir.absolutePath)
            stat.availableBytes > MIN_FREE_BYTES
        } catch (_: Exception) {
            true
        }
    }

    fun formatFreeStorageMb(context: Context): Long {
        return try {
            val dir = context.getExternalFilesDir(null) ?: context.filesDir
            val stat = StatFs(dir.absolutePath)
            stat.availableBytes / (1024L * 1024L)
        } catch (_: Exception) {
            -1L
        }
    }

    fun newPhotoFileName(prefix: String = "BITCAM", ext: String = "jpg"): String {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())
        return "${prefix}_$stamp.$ext"
    }

    fun createImageUri(
        context: Context,
        displayName: String,
        mimeType: String = "image/jpeg"
    ): Uri? {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Images.Media.MIME_TYPE, mimeType)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, RELATIVE_FOLDER)
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        return try {
            context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        } catch (_: Exception) {
            null
        }
    }

    fun finalizePendingUri(context: Context, uri: Uri) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.IS_PENDING, 0)
            }
            try {
                context.contentResolver.update(uri, values, null, null)
            } catch (_: Exception) {
            }
        }
    }

    fun saveProcessedBitmap(
        context: Context,
        bitmap: Bitmap,
        prefix: String = "BITCAM",
        usePng: Boolean = false,
        quality: Int = 92
    ): Uri? {
        val ext = if (usePng) "png" else "jpg"
        val mime = if (usePng) "image/png" else "image/jpeg"
        val name = newPhotoFileName(prefix, ext)
        val uri = createImageUri(context, name, mime) ?: return null
        return try {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                val format = if (usePng) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
                bitmap.compress(format, quality, out)
            }
            finalizePendingUri(context, uri)
            uri
        } catch (_: Exception) {
            try {
                context.contentResolver.delete(uri, null, null)
            } catch (_: Exception) {
            }
            null
        }
    }

    fun saveDocumentPdf(context: Context, bitmap: Bitmap): Uri? {
        val name = newPhotoFileName("DOC", "pdf")
        val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Files.FileColumns.DISPLAY_NAME, name)
                put(MediaStore.Files.FileColumns.MIME_TYPE, "application/pdf")
                put(MediaStore.Files.FileColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOCUMENTS}/BitCam")
                put(MediaStore.Files.FileColumns.IS_PENDING, 1)
            }
            context.contentResolver.insert(MediaStore.Files.getContentUri("external"), values)
        } else {
            val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS), "BitCam")
            dir.mkdirs()
            Uri.fromFile(File(dir, name))
        } ?: return null

        val pdf = PdfDocument()
        return try {
            val pageInfo = PdfDocument.PageInfo.Builder(bitmap.width, bitmap.height, 1).create()
            val page = pdf.startPage(pageInfo)
            page.canvas.drawBitmap(bitmap, 0f, 0f, null)
            pdf.finishPage(page)
            val os: OutputStream? = context.contentResolver.openOutputStream(uri)
            os?.use { pdf.writeTo(it) }
            finalizePendingUri(context, uri)
            uri
        } catch (_: Exception) {
            null
        } finally {
            pdf.close()
        }
    }

    fun createVideoContentValues(displayName: String): ContentValues {
        return ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Video.Media.RELATIVE_PATH, RELATIVE_FOLDER)
            }
        }
    }

    fun queryRecentMedia(context: Context, limit: Int = 24): List<CapturedMediaItem> {
        val items = mutableListOf<CapturedMediaItem>()
        val projectionImg = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.MIME_TYPE,
            MediaStore.Images.Media.DATE_ADDED,
            MediaStore.Images.Media.SIZE
        )
        val selection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?"
        } else null
        val selectionArgs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            arrayOf("%BitCam%")
        } else null

        try {
            context.contentResolver.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                projectionImg,
                selection,
                selectionArgs,
                "${MediaStore.Images.Media.DATE_ADDED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.MIME_TYPE)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE)
                var count = 0
                while (cursor.moveToNext() && count < limit) {
                    val id = cursor.getLong(idCol)
                    val uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id)
                    items.add(
                        CapturedMediaItem(
                            uriString = uri.toString(),
                            displayName = cursor.getString(nameCol) ?: "Photo",
                            mimeType = cursor.getString(mimeCol) ?: "image/jpeg",
                            dateAddedSec = cursor.getLong(dateCol),
                            sizeBytes = cursor.getLong(sizeCol),
                            isVideo = false
                        )
                    )
                    count++
                }
            }
        } catch (_: Exception) {
        }

        val projectionVid = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.MIME_TYPE,
            MediaStore.Video.Media.DATE_ADDED,
            MediaStore.Video.Media.SIZE
        )
        try {
            context.contentResolver.query(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                projectionVid,
                selection,
                selectionArgs,
                "${MediaStore.Video.Media.DATE_ADDED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.MIME_TYPE)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                var count = 0
                while (cursor.moveToNext() && count < limit) {
                    val id = cursor.getLong(idCol)
                    val uri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id)
                    items.add(
                        CapturedMediaItem(
                            uriString = uri.toString(),
                            displayName = cursor.getString(nameCol) ?: "Video",
                            mimeType = cursor.getString(mimeCol) ?: "video/mp4",
                            dateAddedSec = cursor.getLong(dateCol),
                            sizeBytes = cursor.getLong(sizeCol),
                            isVideo = true
                        )
                    )
                    count++
                }
            }
        } catch (_: Exception) {
        }

        return items.sortedByDescending { it.dateAddedSec }.take(limit)
    }

    /**
     * Loads a tiny memory-safe thumbnail suitable for the shutter preview circle.
     */
    fun loadSmallThumbnail(context: Context, uri: Uri, targetPx: Int = 144): Bitmap? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                context.contentResolver.loadThumbnail(uri, Size(targetPx, targetPx), null)
            } else {
                loadSampledBitmap(context, uri, targetPx)
            }
        } catch (_: Exception) {
            loadSampledBitmap(context, uri, targetPx)
        }
    }

    fun loadSampledBitmap(context: Context, uri: Uri, maxDim: Int = 1280): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            var sample = 1
            val longest = max(bounds.outWidth, bounds.outHeight)
            while (longest / sample > maxDim * 2) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            }
        } catch (_: Exception) {
            null
        }
    }

    fun decodeJpegWithOrientation(jpegBytes: ByteArray, mirrorHorizontal: Boolean, maxDim: Int = 2048): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(jpegBytes, 0, jpegBytes.size, bounds)
        var sample = 1
        val longest = max(bounds.outWidth, bounds.outHeight)
        while (longest / sample > maxDim * 2) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = BitmapFactory.decodeByteArray(jpegBytes, 0, jpegBytes.size, opts) ?: return null

        val orientation = try {
            ExifInterface(ByteArrayInputStream(jpegBytes))
                .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        } catch (_: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
        }
        if (mirrorHorizontal) {
            matrix.postScale(-1f, 1f)
        }
        if (matrix.isIdentity) return decoded
        val transformed = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
        if (transformed !== decoded) decoded.recycle()
        return transformed
    }

    /**
     * Converts a bitmap into crisp retro pixel art with 4x4 Bayer ordered dithering
     * matching the aesthetic of the BitCam logo. Fast and low-RAM.
     */
    fun applyPixelRetroFilter(source: Bitmap, targetWidth: Int = 160): Bitmap {
        val aspect = source.height.toFloat() / source.width.coerceAtLeast(1)
        val w = targetWidth.coerceIn(64, 240)
        val h = (w * aspect).roundToInt().coerceIn(64, 320)
        val small = Bitmap.createScaledBitmap(source, w, h, true)
        val pixels = IntArray(w * h)
        small.getPixels(pixels, 0, w, 0, 0, w, h)

        val palette = intArrayOf(0xFF000000.toInt(), 0xFF555555.toInt(), 0xFFAAAAAA.toInt(), 0xFFFFFFFF.toInt())
        for (y in 0 until h) {
            val row = y * w
            val bayerRow = BAYER_4X4[y and 3]
            for (x in 0 until w) {
                val c = pixels[row + x]
                val r = (c shr 16) and 0xFF
                val g = (c shr 8) and 0xFF
                val b = c and 0xFF
                val lum = (0.299f * r + 0.587f * g + 0.114f * b) / 255f
                val threshold = (bayerRow[x and 3] / 16f - 0.5f) * 0.28f
                val adjusted = (lum + threshold).coerceIn(0f, 1f)
                val idx = (adjusted * 3f).roundToInt().coerceIn(0, 3)
                pixels[row + x] = palette[idx]
            }
        }
        small.setPixels(pixels, 0, w, 0, 0, w, h)

        val outW = (w * 6).coerceAtMost(1440)
        val outH = (h * 6).coerceAtMost(1920)
        val scaled = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(scaled)
        val paint = Paint().apply { isFilterBitmap = false }
        canvas.drawBitmap(small, null, android.graphics.Rect(0, 0, outW, outH), paint)
        small.recycle()
        return scaled
    }

    fun applyDocumentFilter(source: Bitmap): Bitmap {
        val out = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val cm = ColorMatrix().apply { setSaturation(0f) }
        val contrast = 1.6f
        val translate = (-0.5f * contrast + 0.5f) * 255f + 18f
        val boost = ColorMatrix(
            floatArrayOf(
                contrast, 0f, 0f, 0f, translate,
                0f, contrast, 0f, 0f, translate,
                0f, 0f, contrast, 0f, translate,
                0f, 0f, 0f, 1f, 0f
            )
        )
        cm.postConcat(boost)
        val paint = Paint().apply { colorFilter = ColorMatrixColorFilter(cm) }
        canvas.drawBitmap(source, 0f, 0f, paint)
        return out
    }

    fun applyFoodOrPortraitLook(
        source: Bitmap,
        focusXNorm: Float,
        focusYNorm: Float,
        warmth: Float,
        isPortrait: Boolean,
        blurStrength: Float
    ): Bitmap {
        val out = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        if (warmth > 0.01f && !isPortrait) {
            val rBoost = 1f + warmth * 0.14f
            val bCut = 1f - warmth * 0.14f
            val cm = ColorMatrix(
                floatArrayOf(
                    rBoost, 0f, 0f, 0f, warmth * 8f,
                    0f, 1f + warmth * 0.04f, 0f, 0f, 0f,
                    0f, 0f, bCut, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            paint.colorFilter = ColorMatrixColorFilter(cm)
        }
        canvas.drawBitmap(source, 0f, 0f, paint)

        // Lightweight radial soft blur approximation (downscale + radial mask) — zero GPU lag on low-end phones
        val strength = blurStrength.coerceIn(0.15f, 1f)
        val factor = (4 + (strength * 10)).roundToInt().coerceAtLeast(4)
        val tiny = Bitmap.createScaledBitmap(
            out,
            (out.width / factor).coerceAtLeast(16),
            (out.height / factor).coerceAtLeast(16),
            true
        )
        val blurred = Bitmap.createScaledBitmap(tiny, out.width, out.height, true)
        tiny.recycle()

        val layer = Bitmap.createBitmap(out.width, out.height, Bitmap.Config.ARGB_8888)
        val layerCanvas = Canvas(layer)
        layerCanvas.drawBitmap(blurred, 0f, 0f, null)
        blurred.recycle()

        val cx = out.width * focusXNorm
        val cy = out.height * focusYNorm
        val radius = min(out.width, out.height) * if (isPortrait) 0.42f else 0.34f
        val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
            shader = RadialGradient(
                cx, cy, radius * 1.45f,
                intArrayOf(Color.BLACK, Color.BLACK, Color.TRANSPARENT),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        layerCanvas.drawRect(0f, 0f, out.width.toFloat(), out.height.toFloat(), maskPaint)
        canvas.drawBitmap(layer, 0f, 0f, null)
        layer.recycle()
        return out
    }

    fun applyColorFilterAndWatermark(
        source: Bitmap,
        preset: ColorFilterPreset,
        watermarkText: String?
    ): Bitmap {
        if (preset == ColorFilterPreset.PIXEL_MONO) {
            val retro = applyPixelRetroFilter(source, 160)
            return if (watermarkText.isNullOrBlank()) retro else stampWatermark(retro, watermarkText)
        }
        val out = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        colorMatrixForPreset(preset)?.let { paint.colorFilter = ColorMatrixColorFilter(it) }
        canvas.drawBitmap(source, 0f, 0f, paint)
        return if (watermarkText.isNullOrBlank()) out else stampWatermark(out, watermarkText)
    }

    fun colorMatrixForPreset(preset: ColorFilterPreset): ColorMatrix? {
        return when (preset) {
            ColorFilterPreset.NONE -> null
            ColorFilterPreset.WARM -> ColorMatrix(
                floatArrayOf(
                    1.10f, 0f, 0f, 0f, 8f,
                    0f, 1.03f, 0f, 0f, 2f,
                    0f, 0f, 0.88f, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            ColorFilterPreset.COOL -> ColorMatrix(
                floatArrayOf(
                    0.90f, 0f, 0f, 0f, 0f,
                    0f, 1.00f, 0f, 0f, 2f,
                    0f, 0f, 1.14f, 0f, 10f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            ColorFilterPreset.BW -> ColorMatrix().apply { setSaturation(0f) }
            ColorFilterPreset.HIGH_CONTRAST -> ColorMatrix(
                floatArrayOf(
                    1.28f, 0f, 0f, 0f, -24f,
                    0f, 1.28f, 0f, 0f, -24f,
                    0f, 0f, 1.28f, 0f, -24f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            ColorFilterPreset.VINTAGE -> ColorMatrix(
                floatArrayOf(
                    0.95f, 0.12f, 0.04f, 0f, 12f,
                    0.06f, 0.90f, 0.06f, 0f, 6f,
                    0.04f, 0.08f, 0.78f, 0f, 8f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            ColorFilterPreset.PIXEL_MONO -> ColorMatrix().apply { setSaturation(0f) }
        }
    }

    fun blendDoubleExposure(base: Bitmap, overlay: Bitmap, alpha: Float = 0.5f): Bitmap {
        val out = Bitmap.createBitmap(base.width, base.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawBitmap(base, 0f, 0f, null)
        val scaled = if (overlay.width != base.width || overlay.height != base.height) {
            Bitmap.createScaledBitmap(overlay, base.width, base.height, true)
        } else overlay
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.alpha = (alpha.coerceIn(0.1f, 0.9f) * 255).roundToInt()
        }
        canvas.drawBitmap(scaled, 0f, 0f, paint)
        if (scaled !== overlay) scaled.recycle()
        return out
    }

    /**
     * Multi-frame RGB averaging for genuine low-light noise reduction.
     */
    fun averageNightFrames(frames: List<Bitmap>): Bitmap? {
        if (frames.isEmpty()) return null
        if (frames.size == 1) return frames.first()
        val w = frames.first().width
        val h = frames.first().height
        val count = frames.size
        val sumR = IntArray(w * h)
        val sumG = IntArray(w * h)
        val sumB = IntArray(w * h)
        val rowBuf = IntArray(w * h)
        for (bmp in frames) {
            val f = if (bmp.width == w && bmp.height == h) bmp else Bitmap.createScaledBitmap(bmp, w, h, true)
            f.getPixels(rowBuf, 0, w, 0, 0, w, h)
            for (i in rowBuf.indices) {
                val c = rowBuf[i]
                sumR[i] += (c shr 16) and 0xFF
                sumG[i] += (c shr 8) and 0xFF
                sumB[i] += c and 0xFF
            }
            if (f !== bmp) f.recycle()
        }
        for (i in rowBuf.indices) {
            // Slight shadow lift for night visibility without blowing highlights
            val r = ((sumR[i] / count) * 1.12f).roundToInt().coerceIn(0, 255)
            val g = ((sumG[i] / count) * 1.12f).roundToInt().coerceIn(0, 255)
            val b = ((sumB[i] / count) * 1.12f).roundToInt().coerceIn(0, 255)
            rowBuf[i] = Color.rgb(r, g, b)
        }
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(rowBuf, 0, w, 0, 0, w, h)
        return out
    }

    private fun stampWatermark(bitmap: Bitmap, text: String): Bitmap {
        val canvas = Canvas(bitmap)
        val pad = bitmap.width * 0.03f
        val textSize = (bitmap.width * 0.026f).coerceIn(20f, 54f)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            this.textSize = textSize
            setShadowLayer(4f, 0f, 2f, Color.BLACK)
        }
        canvas.drawText(text, pad, bitmap.height - pad, paint)
        return bitmap
    }

    fun deleteMedia(context: Context, uri: Uri): Boolean {
        return try {
            context.contentResolver.delete(uri, null, null) > 0
        } catch (_: Exception) {
            false
        }
    }
}
