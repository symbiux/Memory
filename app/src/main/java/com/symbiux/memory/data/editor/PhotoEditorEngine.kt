package com.symbiux.memory.data.editor

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

// Pure on-device photo editing engine: ColorMatrix adjustments, Auto presets, Filters,
// Crop/Rotate, Text overlay rendering, and offline iterative-diffusion Eraser inpainting.
object PhotoEditorEngine {

    // Decodes a working bitmap bounded to maxEdge pixels so editing stays fast and OOM-safe.
    fun decodeWorkingBitmap(context: Context, uri: Uri, maxEdge: Int = 1600): Bitmap? {
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null

            var sample = 1
            while (max(bounds.outWidth, bounds.outHeight) / sample > maxEdge * 2) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            } ?: return@runCatching null

            val largest = max(decoded.width, decoded.height)
            if (largest > maxEdge) {
                val scale = maxEdge.toFloat() / largest.toFloat()
                val scaled = Bitmap.createScaledBitmap(
                    decoded,
                    (decoded.width * scale).roundToInt().coerceAtLeast(1),
                    (decoded.height * scale).roundToInt().coerceAtLeast(1),
                    true
                )
                if (scaled !== decoded) decoded.recycle()
                scaled
            } else {
                decoded
            }
        }.getOrNull()
    }

    // Builds the combined Android ColorMatrix for Auto preset + Adjust sliders + Filter.
    fun buildColorMatrix(state: PhotoEditState): ColorMatrix {
        val autoFactor = (state.autoStrength / 100f).coerceIn(0f, 1f)
        val auto = state.autoPreset
        val filter = state.filter

        val brightness = state.brightness +
            ((auto?.brightness ?: 0f) * autoFactor) +
            filter.brightness
        val contrast = state.contrast +
            ((auto?.contrast ?: 0f) * autoFactor) +
            filter.contrast
        val saturation = state.saturation +
            ((auto?.saturation ?: 0f) * autoFactor) +
            filter.saturation
        val warmth = state.warmth +
            ((auto?.warmth ?: 0f) * autoFactor) +
            filter.warmth

        return composeColorMatrix(brightness, contrast, saturation, warmth)
    }

    fun composeColorMatrix(
        brightness: Float,
        contrast: Float,
        saturation: Float,
        warmth: Float
    ): ColorMatrix {
        val result = ColorMatrix()

        // Saturation (0 = monochrome, 1 = normal, >1 = vivid)
        val satScale = (1f + saturation / 100f).coerceIn(0f, 2.2f)
        val satMatrix = ColorMatrix().apply { setSaturation(satScale) }
        result.postConcat(satMatrix)

        // Contrast & Brightness
        val cScale = (1f + contrast / 100f).coerceIn(0.35f, 2.0f)
        val cOffset = (-0.5f * cScale + 0.5f) * 255f + (brightness * 1.4f)
        val bcMatrix = ColorMatrix(
            floatArrayOf(
                cScale, 0f, 0f, 0f, cOffset,
                0f, cScale, 0f, 0f, cOffset,
                0f, 0f, cScale, 0f, cOffset,
                0f, 0f, 0f, 1f, 0f
            )
        )
        result.postConcat(bcMatrix)

        // Warmth (shifts red up / blue down smoothly)
        val w = (warmth / 100f) * 26f
        val warmMatrix = ColorMatrix(
            floatArrayOf(
                1f, 0f, 0f, 0f, w,
                0f, 1f, 0f, 0f, w * 0.15f,
                0f, 0f, 1f, 0f, -w,
                0f, 0f, 0f, 1f, 0f
            )
        )
        result.postConcat(warmMatrix)

        return result
    }

    // Computes crop rectangle inside source (width x height) for the selected aspect & zoom.
    fun computeCropRect(
        srcWidth: Int,
        srcHeight: Int,
        aspect: CropAspect,
        zoom: Float
    ): Rect {
        val clampedZoom = zoom.coerceIn(0.4f, 1f)
        val targetRatio = aspect.ratio
        val srcRatio = srcWidth.toFloat() / srcHeight.toFloat()

        var cropW = srcWidth.toFloat()
        var cropH = srcHeight.toFloat()
        if (targetRatio != null) {
            if (srcRatio > targetRatio) {
                cropW = srcHeight * targetRatio
            } else {
                cropH = srcWidth / targetRatio
            }
        }
        cropW *= clampedZoom
        cropH *= clampedZoom

        val left = ((srcWidth - cropW) / 2f).roundToInt().coerceIn(0, srcWidth - 1)
        val top = ((srcHeight - cropH) / 2f).roundToInt().coerceIn(0, srcHeight - 1)
        val right = (left + cropW.roundToInt()).coerceIn(left + 1, srcWidth)
        val bottom = (top + cropH.roundToInt()).coerceIn(top + 1, srcHeight)
        return Rect(left, top, right, bottom)
    }

    // Renders the final edited photo into a new Bitmap (never mutates the source bitmap).
    fun renderEditedBitmap(source: Bitmap, state: PhotoEditState): Bitmap {
        // 1. Apply rotation first if non-zero.
        val normalizedRot = ((state.rotationDegrees % 360) + 360) % 360
        val rotated = if (normalizedRot != 0) {
            val mat = Matrix().apply { postRotate(normalizedRot.toFloat()) }
            Bitmap.createBitmap(source, 0, 0, source.width, source.height, mat, true)
        } else {
            source
        }

        // 2. Apply crop region.
        val crop = computeCropRect(rotated.width, rotated.height, state.cropAspect, state.cropZoom)
        val out = Bitmap.createBitmap(crop.width(), crop.height(), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)

        // 3. Draw with combined ColorMatrix.
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(buildColorMatrix(state))
        }
        canvas.drawBitmap(
            rotated,
            crop,
            Rect(0, 0, out.width, out.height),
            paint
        )

        if (rotated !== source) rotated.recycle()

        // 4. Draw text overlays cleanly on top.
        for (overlay in state.textOverlays) {
            if (overlay.text.isBlank()) continue
            drawTextOverlay(canvas, out.width.toFloat(), out.height.toFloat(), overlay)
        }
        return out
    }

    private fun drawTextOverlay(
        canvas: Canvas,
        width: Float,
        height: Float,
        overlay: TextOverlay
    ) {
        val baseSize = (min(width, height) * 0.068f) * overlay.scale.coerceIn(0.45f, 2.2f)
        val typeface = when (overlay.style) {
            TextFontStyle.CLEAN -> Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            TextFontStyle.CLASSIC -> Typeface.create(Typeface.SERIF, Typeface.NORMAL)
            TextFontStyle.HAND -> Typeface.create(Typeface.SERIF, Typeface.BOLD_ITALIC)
            TextFontStyle.POSTER -> Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = overlay.colorArgb.toInt()
            textSize = baseSize
            this.typeface = typeface
            textAlign = Paint.Align.CENTER
            if (!overlay.hasBox) {
                setShadowLayer(baseSize * 0.14f, 0f, baseSize * 0.05f, Color.argb(150, 0, 0, 0))
            }
        }
        val cx = overlay.normX.coerceIn(0.05f, 0.95f) * width
        val cy = overlay.normY.coerceIn(0.05f, 0.95f) * height
        val textWidth = textPaint.measureText(overlay.text)
        val fm = textPaint.fontMetrics
        val baselineY = cy - (fm.ascent + fm.descent) / 2f

        if (overlay.hasBox) {
            val padH = baseSize * 0.42f
            val padV = baseSize * 0.24f
            val boxRect = RectF(
                cx - textWidth / 2f - padH,
                baselineY + fm.ascent - padV,
                cx + textWidth / 2f + padH,
                baselineY + fm.descent + padV
            )
            val isLightText = Color.luminance(overlay.colorArgb.toInt()) > 0.5f
            val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isLightText) Color.argb(190, 16, 24, 32) else Color.argb(215, 255, 255, 255)
            }
            canvas.drawRoundRect(boxRect, baseSize * 0.35f, baseSize * 0.35f, boxPaint)
        }
        canvas.drawText(overlay.text, cx, baselineY, textPaint)
    }

    // On-device Eraser: fills painted strokes by iterative neighbor diffusion from clean boundary pixels.
    // Zero cloud calls, deterministic, and keeps every pixel outside the mask untouched.
    fun applyEraserStrokes(source: Bitmap, strokes: List<EraserStroke>): Bitmap {
        if (strokes.isEmpty()) return source.copy(Bitmap.Config.ARGB_8888, true)
        val w = source.width
        val h = source.height
        val mask = BooleanArray(w * h)
        val minDim = min(w, h).toFloat()

        for (stroke in strokes) {
            val radius = (stroke.brushFraction * minDim).coerceAtLeast(3f)
            val pts = stroke.points
            if (pts.isEmpty()) continue
            if (pts.size == 1) {
                stampCircle(mask, w, h, pts.first().x * w, pts.first().y * h, radius)
            } else {
                for (i in 0 until pts.lastIndex) {
                    val a = pts[i]
                    val b = pts[i + 1]
                    val dist = hypot((b.x - a.x) * w, (b.y - a.y) * h)
                    val steps = max(1, (dist / max(2f, radius * 0.35f)).roundToInt())
                    for (s in 0..steps) {
                        val t = s.toFloat() / steps.toFloat()
                        val px = (a.x + (b.x - a.x) * t) * w
                        val py = (a.y + (b.y - a.y) * t) * h
                        stampCircle(mask, w, h, px, py, radius)
                    }
                }
            }
        }

        val pixels = IntArray(w * h)
        source.getPixels(pixels, 0, w, 0, 0, w, h)
        val filled = inpaintMaskIterative(pixels, mask, w, h)
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also {
            it.setPixels(filled, 0, w, 0, 0, w, h)
        }
    }

    // Pure JVM-testable iterative boundary diffusion inpainting.
    fun inpaintMaskIterative(
        sourcePixels: IntArray,
        mask: BooleanArray,
        width: Int,
        height: Int,
        maxPasses: Int = 80
    ): IntArray {
        val pixels = sourcePixels.copyOf()
        val remaining = mask.copyOf()
        val nextPixels = pixels.copyOf()
        val nextRemaining = remaining.copyOf()

        for (pass in 0 until maxPasses) {
            var filledThisPass = 0
            for (y in 0 until height) {
                val rowOff = y * width
                for (x in 0 until width) {
                    val idx = rowOff + x
                    if (!remaining[idx]) continue

                    var rSum = 0
                    var gSum = 0
                    var bSum = 0
                    var count = 0
                    for (dy in -1..1) {
                        val ny = y + dy
                        if (ny < 0 || ny >= height) continue
                        val nRow = ny * width
                        for (dx in -1..1) {
                            if (dx == 0 && dy == 0) continue
                            val nx = x + dx
                            if (nx < 0 || nx >= width) continue
                            val nIdx = nRow + nx
                            if (!remaining[nIdx]) {
                                val p = pixels[nIdx]
                                rSum += (p shr 16) and 0xFF
                                gSum += (p shr 8) and 0xFF
                                bSum += p and 0xFF
                                count++
                            }
                        }
                    }
                    if (count > 0) {
                        val r = (rSum / count).coerceIn(0, 255)
                        val g = (gSum / count).coerceIn(0, 255)
                        val b = (bSum / count).coerceIn(0, 255)
                        nextPixels[idx] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                        nextRemaining[idx] = false
                        filledThisPass++
                    }
                }
            }
            if (filledThisPass == 0) break
            System.arraycopy(nextPixels, 0, pixels, 0, pixels.size)
            System.arraycopy(nextRemaining, 0, remaining, 0, remaining.size)
        }

        // Smooth inner healed region slightly so edges blend softly without harsh banding.
        for (smoothPass in 0 until 2) {
            System.arraycopy(pixels, 0, nextPixels, 0, pixels.size)
            for (y in 1 until height - 1) {
                val rowOff = y * width
                for (x in 1 until width - 1) {
                    val idx = rowOff + x
                    if (!mask[idx]) continue
                    var rSum = 0
                    var gSum = 0
                    var bSum = 0
                    var count = 0
                    for (dy in -1..1) {
                        for (dx in -1..1) {
                            val p = pixels[(y + dy) * width + (x + dx)]
                            rSum += (p shr 16) and 0xFF
                            gSum += (p shr 8) and 0xFF
                            bSum += p and 0xFF
                            count++
                        }
                    }
                    nextPixels[idx] = (0xFF shl 24) or ((rSum / count) shl 16) or ((gSum / count) shl 8) or (bSum / count)
                }
            }
            System.arraycopy(nextPixels, 0, pixels, 0, pixels.size)
        }
        return pixels
    }

    // Builds a single circular stroke around a tapped object location (used in "Tap object" mode).
    fun buildTapObjectStroke(normX: Float, normY: Float, source: Bitmap): EraserStroke {
        val w = source.width
        val h = source.height
        val cx = (normX * w).roundToInt().coerceIn(0, w - 1)
        val cy = (normY * h).roundToInt().coerceIn(0, h - 1)
        val seedColor = source.getPixel(cx, cy)
        val seedR = Color.red(seedColor)
        val seedG = Color.green(seedColor)
        val seedB = Color.blue(seedColor)

        // Estimate local radius of similarly colored pixels up to 14% of min dimension.
        val maxR = (min(w, h) * 0.12f).roundToInt().coerceAtLeast(10)
        var sumRadius = 0
        var hits = 0
        val dirs = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
        for ((dx, dy) in dirs) {
            var r = 1
            while (r <= maxR) {
                val nx = (cx + dx * r).coerceIn(0, w - 1)
                val ny = (cy + dy * r).coerceIn(0, h - 1)
                val p = source.getPixel(nx, ny)
                val diff = abs(Color.red(p) - seedR) + abs(Color.green(p) - seedG) + abs(Color.blue(p) - seedB)
                if (diff > 95) break
                r++
            }
            sumRadius += r
            hits++
        }
        val avgFraction = ((sumRadius.toFloat() / hits.coerceAtLeast(1)) / min(w, h).toFloat())
            .coerceIn(0.045f, 0.13f)
        return EraserStroke(
            points = listOf(androidx.compose.ui.geometry.Offset(normX, normY)),
            brushFraction = avgFraction
        )
    }

    private fun stampCircle(mask: BooleanArray, width: Int, height: Int, cx: Float, cy: Float, radius: Float) {
        val rInt = radius.roundToInt()
        val rSq = radius * radius
        val minY = (cy.roundToInt() - rInt).coerceAtLeast(0)
        val maxY = (cy.roundToInt() + rInt).coerceAtMost(height - 1)
        val minX = (cx.roundToInt() - rInt).coerceAtLeast(0)
        val maxX = (cx.roundToInt() + rInt).coerceAtMost(width - 1)
        for (y in minY..maxY) {
            val dy = y - cy
            val rowOff = y * width
            for (x in minX..maxX) {
                val dx = x - cx
                if (dx * dx + dy * dy <= rSq) {
                    mask[rowOff + x] = true
                }
            }
        }
    }
}
