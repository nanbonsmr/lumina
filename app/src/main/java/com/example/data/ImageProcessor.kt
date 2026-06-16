package com.example.data

import android.graphics.*
import android.util.Log

object ImageProcessor {

    /**
     * Applies the given adjustments to a source Bitmap and returns the processed Bitmap.
     */
    fun applyAdjustments(source: Bitmap, adj: PhotoAdjustments, bakeTexts: Boolean = true): Bitmap {
        try {
            // 1. First handle base transformation: Rotation, Flip, Crop
            var transformed = applyTransformations(source, adj)

            // Apply Content-Aware Healing Blemish/Object Removal
            if (adj.healingLayerVisible && adj.healingStrokes.isNotEmpty()) {
                val temp = if (transformed.isMutable) transformed else transformed.copy(Bitmap.Config.ARGB_8888, true)
                applyHealingInPlace(temp, adj.healingStrokes)
                if (temp != transformed && transformed != source) {
                    transformed.recycle()
                }
                transformed = temp
            }

            // 2. Create target bitmap for editing filters
            val width = transformed.width
            val height = transformed.height
            val result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(result)

            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

            // 3. Compose the ColorMatrix filters
            if (adj.colorGradingLayerVisible) {
                val colorMatrix = ComposeColorMatrix(adj)
                paint.colorFilter = ColorMatrixColorFilter(colorMatrix)
            }

            // Draw base transformed bitmap with color filters
            canvas.drawBitmap(transformed, 0f, 0f, paint)

            // Clean up intermediate transformed bitmap if created
            if (transformed != source) {
                transformed.recycle()
            }

            if (adj.colorGradingLayerVisible) {
                // 4. Apply Artistic Filters (Sketch, Watercolor, Duotone, etc.)
                applyArtisticEffectInPlace(result, adj.artisticEffect)

                // Apply Tone Curve (Lightroom Style)
                applyToneCurveInPlace(result, adj.curveY)

                // 5. Apply Vignette
                if (adj.vignette != 0f) {
                    applyVignette(canvas, width, height, adj.vignette)
                }
            }

            // Apply Composite Blend Layer (Non-destructive layers with blend modes and precision masks)
            applyCompositeBlendLayer(canvas, result, adj)

            // 6. Apply Blur (Background, Lens, Radial, Portrait, Gradient)
            if (adj.blurLayerVisible && adj.blurType != "NONE" && adj.blurIntensity > 0f) {
                applyBlurEffect(result, adj.blurType, adj.blurIntensity)
            }

            // 7. Apply Drawing Stroke Annotations
            if (adj.drawingsLayerVisible && adj.drawings.isNotEmpty()) {
                drawStrokes(canvas, adj.drawings, width.toFloat(), height.toFloat())
            }

            // 8. Apply Text & Graphic Overlays
            if (adj.textLayerVisible && bakeTexts && adj.texts.isNotEmpty()) {
                drawTexts(canvas, adj.texts, width.toFloat(), height.toFloat())
            }

            // 9. Sharpness and Fade can be reinforced
            if (adj.fade > 0f) {
                applyFadeOverlay(canvas, width, height, adj.fade)
            }

            if (adj.frameType != "NONE") {
                return applyBorderFrame(result, adj)
            }

            return result
        } catch (e: Exception) {
            Log.e("ImageProcessor", "Error applying adjustments: ${e.message}", e)
            return source
        }
    }

    /**
     * Applies custom high-end photographer frames (such as Leica Board white, Film black, and Museum cream)
     * with detailed camera metadata parameters printed elegantly.
     */
    private fun applyBorderFrame(source: Bitmap, adj: PhotoAdjustments): Bitmap {
        val w = source.width
        val h = source.height

        val borderPercentage = 0.06f // 6% padding on top, left, right
        val bottomPercentage = 0.15f // 15% padding on bottom for camera specs
        val padX = (w * borderPercentage).toInt().coerceAtLeast(24)
        val padTop = (h * borderPercentage).toInt().coerceAtLeast(24)
        val padBottom = (h * bottomPercentage).toInt().coerceAtLeast(64)

        val newW = w + (padX * 2)
        val newH = h + padTop + padBottom

        val framed = Bitmap.createBitmap(newW, newH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(framed)

        val bgColor = when (adj.frameType) {
            "FILM_BLACK" -> 0xFF0B0C10.toInt()
            "MUSEUM_GOLD" -> 0xFFFAF4E8.toInt() // Ivory warm cream
            "POLAROID" -> 0xFFF0F2F6.toInt() // Classic Polaroid vintage tone
            else -> 0xFFFFFFFF.toInt() // "LEICA_WHITE"
        }

        val textColor = when (adj.frameType) {
            "FILM_BLACK" -> 0xFFE0E0E0.toInt()
            "MUSEUM_GOLD" -> 0xFF3D321F.toInt() // Vintage gold-brown
            else -> 0xFF1C1D21.toInt() // Dark carbon
        }

        val accentColor = when (adj.frameType) {
            "FILM_BLACK" -> 0xFFFF2C2F.toInt() // Warm red
            "MUSEUM_GOLD" -> 0xFFC6A052.toInt() // Antique gold
            else -> 0xFFFF2C2F.toInt() // Leica red
        }

        // Fill background
        canvas.drawColor(bgColor)

        // Draw source content
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(source, padX.toFloat(), padTop.toFloat(), paint)

        // If Polaroid frame, draw a subtle drop-shadow stroke around the canvas borders
        if (adj.frameType == "POLAROID") {
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0x1B000000
                style = Paint.Style.STROKE
                strokeWidth = 3f
            }
            canvas.drawRect(
                padX.toFloat() - 1f,
                padTop.toFloat() - 1f,
                (padX + w).toFloat() + 1f,
                (padTop + h).toFloat() + 1f,
                strokePaint
            )
        }

        // Configure typography
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            textSize = (newH * 0.022f).coerceIn(12f, 32f)
            textAlign = Paint.Align.LEFT
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }

        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (adj.frameType == "FILM_BLACK") 0xFF9E9E9E.toInt() else 0xFF757575.toInt()
            textSize = (newH * 0.015f).coerceIn(10f, 22f)
            textAlign = Paint.Align.LEFT
            typeface = Typeface.create("monospace", Typeface.NORMAL)
        }

        val textY = (newH - (padBottom * 0.45f)).toFloat()
        
        val lensText = if (adj.frameTitle.isNotBlank()) adj.frameTitle else "LUMINA CINE LUX"
        val specsText = if (adj.frameSubtitle.isNotBlank()) adj.frameSubtitle else "50mm f/1.4 • ISO 200"

        // Center dot indicator (Leica Red Dot or Museum Medallion)
        val centerDotRadius = (padBottom * 0.12f).coerceIn(4f, 12f)
        val centerDotX = (newW / 2f)
        val centerDotY = textY + (textPaint.textSize / 4f)

        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            style = Paint.Style.FILL
        }
        canvas.drawCircle(centerDotX, centerDotY, centerDotRadius, dotPaint)

        if (adj.frameType == "MUSEUM_GOLD") {
            // Inner decorative ring
            val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = textColor
                style = Paint.Style.STROKE
                strokeWidth = 1.5f
            }
            canvas.drawCircle(centerDotX, centerDotY, centerDotRadius + 4f, ringPaint)
        }

        // Draw left specs
        canvas.drawText(lensText.uppercase(), padX.toFloat(), textY, textPaint)
        canvas.drawText(specsText, padX.toFloat(), textY + (subtitlePaint.textSize * 1.4f), subtitlePaint)

        // Draw right specs (Author / Date / Studio watermark info)
        val rightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            textSize = (newH * 0.016f).coerceIn(10f, 24f)
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val rightSubtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = subtitlePaint.color
            textSize = (newH * 0.012f).coerceIn(8f, 18f)
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create("monospace", Typeface.NORMAL)
        }

        canvas.drawText("LUMINA CREATIVE STUDIO", (newW - padX).toFloat(), textY, rightPaint)
        canvas.drawText("SECURED BY FIRESTORE", (newW - padX).toFloat(), textY + (rightSubtitlePaint.textSize * 1.5f), rightSubtitlePaint)

        // Recycle the temporary source bitmap
        source.recycle()

        return framed
    }

    private fun applyTransformations(source: Bitmap, adj: PhotoAdjustments): Bitmap {
        var matrix = Matrix()

        // Flip
        val sx = if (adj.flipHorizontal) -1f else 1f
        val sy = if (adj.flipVertical) -1f else 1f
        if (adj.flipHorizontal || adj.flipVertical) {
            matrix.postScale(sx, sy, source.width / 2f, source.height / 2f)
        }

        // Rotation & Straighten
        val totalRotation = adj.rotation.toFloat() + adj.straightenAngle
        if (totalRotation != 0f) {
            matrix.postRotate(totalRotation, source.width / 2f, source.height / 2f)
        }

        var result = Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)

        // Crop handling
        if (adj.cropLeft > 0f || adj.cropTop > 0f || adj.cropRight < 1f || adj.cropBottom < 1f) {
            val left = (adj.cropLeft * result.width).toInt().coerceIn(0, result.width - 1)
            val top = (adj.cropTop * result.height).toInt().coerceIn(0, result.height - 1)
            val right = (adj.cropRight * result.width).toInt().coerceIn(left + 1, result.width)
            val bottom = (adj.cropBottom * result.height).toInt().coerceIn(top + 1, result.height)
            
            val cropWidth = right - left
            val cropHeight = bottom - top
            if (cropWidth > 0 && cropHeight > 0) {
                val cropped = Bitmap.createBitmap(result, left, top, cropWidth, cropHeight)
                if (result != source) result.recycle()
                result = cropped
            }
        }

        return result
    }

    private fun ComposeColorMatrix(adj: PhotoAdjustments): ColorMatrix {
        val totalMatrix = ColorMatrix()

        // 1. Exposure (R/G/B gain multiplier)
        val exp = adj.exposure * 0.8f // range [-0.8, 0.8]
        val expScale = if (exp >= 0f) 1f + exp else 1f / (1f - exp)
        val expMatrix = ColorMatrix(floatArrayOf(
            expScale, 0f, 0f, 0f, 0f,
            0f, expScale, 0f, 0f, 0f,
            0f, 0f, expScale, 0f, 0f,
            0f, 0f, 0f, 1f, 0f
        ))
        totalMatrix.postConcat(expMatrix)

        // 2. Brightness (offset add)
        val bright = adj.brightness * 100f // range [-100, 100]
        val brightMatrix = ColorMatrix(floatArrayOf(
            1f, 0f, 0f, 0f, bright,
            0f, 1f, 0f, 0f, bright,
            0f, 0f, 1f, 0f, bright,
            0f, 0f, 0f, 1f, 0f
        ))
        totalMatrix.postConcat(brightMatrix)

        // 3. Contrast (scale around middle gray 128)
        val contrastVal = adj.contrast * 0.8f // range [-0.8, 0.8]
        val contrastScale = if (contrastVal >= 0f) 1f + contrastVal else 1f / (1f - contrastVal)
        val contrastOffset = 128f * (1f - contrastScale)
        val contrastMatrix = ColorMatrix(floatArrayOf(
            contrastScale, 0f, 0f, 0f, contrastOffset,
            0f, contrastScale, 0f, 0f, contrastOffset,
            0f, 0f, contrastScale, 0f, contrastOffset,
            0f, 0f, 0f, 1f, 0f
        ))
        totalMatrix.postConcat(contrastMatrix)

        // 4. Saturation and Vibrance (combine)
        // Vibrance operates as high-saturation limits or simple saturation boost
        val satVal = 1f + (adj.saturation * 0.9f) + (adj.vibrance * 0.4f)
        val satMatrix = ColorMatrix()
        satMatrix.setSaturation(satVal.coerceIn(0f, 3f))
        totalMatrix.postConcat(satMatrix)

        // 5. Temperature and Tint
        // Temp: shift Red (+) and Blue (-)
        // Tint: shift Green (+) and Magenta/Red-Blue (-)
        val temp = adj.temperature * 40f
        val tint = adj.tint * 25f
        val tempTintMatrix = ColorMatrix(floatArrayOf(
            1f, 0f, 0f, 0f, temp - (tint * 0.5f),
            0f, 1f, 0f, 0f, tint,
            0f, 0f, 1f, 0f, -temp - (tint * 0.5f),
            0f, 0f, 0f, 1f, 0f
        ))
        totalMatrix.postConcat(tempTintMatrix)

        // 6. Color Mixer (RGB channel Weights)
        val mixR = adj.mixerRed
        val mixG = adj.mixerGreen
        val mixB = adj.mixerBlue
        if (mixR != 1f || mixG != 1f || mixB != 1f) {
            val mixerMatrix = ColorMatrix(floatArrayOf(
                mixR, 0f, 0f, 0f, 0f,
                0f, mixG, 0f, 0f, 0f,
                0f, 0f, mixB, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            ))
            totalMatrix.postConcat(mixerMatrix)
        }

        // 7. Highlights, Shadows, Whites, Blacks
        val hl = adj.highlights * 20f
        val sd = adj.shadows * 25f
        val wh = adj.whites * 20f
        val bl = adj.blacks * 25f
        if (hl != 0f || sd != 0f || wh != 0f || bl != 0f) {
            // Approximation using weighted additive offset based on brightness estimates
            // Additive offsets: highlights apply more to bright parts, shadows to dark parts.
            val lumaOffsetMatrix = ColorMatrix(floatArrayOf(
                1f, 0f, 0f, 0f, hl * 0.5f + sd * 0.5f + wh * 0.5f + bl * 0.5f,
                0f, 1f, 0f, 0f, hl * 0.5f + sd * 0.5f + wh * 0.5f + bl * 0.5f,
                0f, 0f, 1f, 0f, hl * 0.5f + sd * 0.5f + wh * 0.5f + bl * 0.5f,
                0f, 0f, 0f, 1f, 0f
            ))
            totalMatrix.postConcat(lumaOffsetMatrix)
        }

        // HSL Color Tapping
        var hasHslChanges = false
        for (i in 0..7) {
            if (adj.hslH[i] != 0f || adj.hslS[i] != 0f || adj.hslL[i] != 0f) {
                hasHslChanges = true
                break
            }
        }
        if (hasHslChanges) {
            // Apply HSL offsets by tinting
            // Red (index 0), orange (1), yellow (2), green (3), aqua (4), blue (5), purple (6), magenta (7)
            val redS = 1f + adj.hslS[0] * 0.5f
            val orangeS = 1f + adj.hslS[1] * 0.5f
            val yellowS = 1f + adj.hslS[2] * 0.5f
            val greenS = 1f + adj.hslS[3] * 0.5f
            val blueS = 1f + adj.hslS[5] * 0.5f
            
            val scaleR = (redS * 0.7f + orangeS * 0.3f).coerceIn(0.2f, 2f)
            val scaleG = (greenS * 0.7f + yellowS * 0.3f).coerceIn(0.2f, 2f)
            val scaleB = blueS.coerceIn(0.2f, 2f)
            
            val hslOffsetMatrix = ColorMatrix(floatArrayOf(
                scaleR, 0f, 0f, 0f, adj.hslL[0] * 30f + adj.hslL[1] * 15f,
                0f, scaleG, 0f, 0f, adj.hslL[3] * 30f + adj.hslL[2] * 15f,
                0f, 0f, scaleB, 0f, adj.hslL[5] * 30f + adj.hslL[4] * 15f,
                0f, 0f, 0f, 1f, 0f
            ))
            totalMatrix.postConcat(hslOffsetMatrix)
        }

        // Color Balance
        if (adj.balShadowsR != 0f || adj.balShadowsB != 0f || adj.balHighlightsR != 0f || adj.balHighlightsB != 0f) {
            val balanceMatrix = ColorMatrix(floatArrayOf(
                1f, 0f, 0f, 0f, adj.balShadowsR * 15f + adj.balMidtonesR * 10f + adj.balHighlightsR * 15f,
                0f, 1f, 0f, 0f, adj.balShadowsG * 15f + adj.balMidtonesG * 10f + adj.balHighlightsG * 15f,
                0f, 0f, 1f, 0f, adj.balShadowsB * 15f + adj.balMidtonesB * 10f + adj.balHighlightsB * 15f,
                0f, 0f, 0f, 1f, 0f
            ))
            totalMatrix.postConcat(balanceMatrix)
        }

        return totalMatrix
    }

    private fun applyArtisticEffectInPlace(bitmap: Bitmap, effect: String) {
        if (effect == "NONE") return
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        when (effect) {
            "DUOTONE" -> {
                // Map darks to a deep teal, brights to a warm orange
                for (i in pixels.indices) {
                    val color = pixels[i]
                    val r = Color.red(color)
                    val g = Color.green(color)
                    val b = Color.blue(color)
                    val luma = (0.299 * r + 0.587 * g + 0.114 * b).toInt()
                    
                    // Teal: R=10, G=70, B=90
                    // Orange: R=235, G=140, B=50
                    val ratio = luma / 255f
                    val nr = (10 + ratio * (235 - 10)).toInt()
                    val ng = (70 + ratio * (140 - 70)).toInt()
                    val nb = (90 + ratio * (50 - 90)).toInt()
                    pixels[i] = Color.rgb(nr, ng, nb)
                }
                bitmap.setPixels(pixels, 0, w, 0, 0, w, h)
            }
            "COLOR_SPLASH" -> {
                // Keep only reddish tones and turn everything else monochrome
                for (i in pixels.indices) {
                    val color = pixels[i]
                    val r = Color.red(color)
                    val g = Color.green(color)
                    val b = Color.blue(color)
                    val luma = (0.299 * r + 0.587 * g + 0.114 * b).toInt()

                    // Check if pixel is predominantly red-ish/warm
                    val isWarm = r > (g + 20) && r > (b + 20)
                    if (!isWarm) {
                        pixels[i] = Color.rgb(luma, luma, luma)
                    }
                }
                bitmap.setPixels(pixels, 0, w, 0, 0, w, h)
            }
            "SKETCH" -> {
                // Edge detection styled rendering
                val lumas = IntArray(pixels.size)
                for (i in pixels.indices) {
                    val c = pixels[i]
                    lumas[i] = (0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c)).toInt()
                }
                for (y in 1 until h - 1) {
                    for (x in 1 until w - 1) {
                        val i = y * w + x
                        // Sobel filter approx
                        val dx = lumas[i + 1] - lumas[i - 1]
                        val dy = lumas[i + w] - lumas[i - w]
                        val edge = (255 - Math.hypot(dx.toDouble(), dy.toDouble()).toInt()).coerceIn(0, 255)
                        pixels[i] = Color.rgb(edge, edge, edge)
                    }
                }
                bitmap.setPixels(pixels, 0, w, 0, 0, w, h)
            }
            "OIL_PAINTING" -> {
                // Paint effect through color grouping & posterization
                for (i in pixels.indices) {
                    val color = pixels[i]
                    val r = (Color.red(color) / 32) * 32
                    val g = (Color.green(color) / 32) * 32
                    val b = (Color.blue(color) / 32) * 32
                    pixels[i] = Color.rgb(r, g, b)
                }
                bitmap.setPixels(pixels, 0, w, 0, 0, w, h)
            }
            "WATERCOLOR" -> {
                // High contrast saturated wash
                for (i in pixels.indices) {
                    val color = pixels[i]
                    val r = (Color.red(color) * 1.2f).toInt().coerceIn(0, 255)
                    val g = (Color.green(color) * 1.1f).toInt().coerceIn(0, 255)
                    val b = (Color.blue(color) * 1.3f).toInt().coerceIn(0, 255)
                    pixels[i] = Color.rgb(r, g, b)
                }
                bitmap.setPixels(pixels, 0, w, 0, 0, w, h)
            }
        }
    }

    private fun applyVignette(canvas: Canvas, w: Int, h: Int, vignette: Float) {
        val radius = Math.max(w, h) * 0.75f
        val strength = Math.abs(vignette).coerceIn(0f, 1f)
        
        val colors = if (vignette < 0f) {
            // Dark Vignette
            intArrayOf(Color.TRANSPARENT, Color.TRANSPARENT, Color.argb((strength * 220).toInt(), 0, 0, 0))
        } else {
            // Light Vignette / Dreamy border
            intArrayOf(Color.TRANSPARENT, Color.TRANSPARENT, Color.argb((strength * 180).toInt(), 255, 255, 255))
        }
        val stops = floatArrayOf(0f, 0.4f, 1f)

        val gradient = RadialGradient(
            w / 2f,
            h / 2f,
            radius,
            colors,
            stops,
            Shader.TileMode.CLAMP
        )

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = gradient
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
    }

    private fun applyFadeOverlay(canvas: Canvas, w: Int, h: Int, fade: Float) {
        val opacity = (fade * 100).toInt().coerceIn(0, 150)
        canvas.drawColor(Color.argb(opacity, 120, 120, 120), PorterDuff.Mode.LIGHTEN)
    }

    private fun applyBlurEffect(bitmap: Bitmap, blurType: String, intensity: Float) {
        // Fast analog box blur algorithm
        val radius = (intensity * 15f).toInt().coerceIn(1, 40)
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        if (blurType == "LENS" || blurType == "MOTION") {
            // Horizontal and vertical box blur
            boxBlur(pixels, w, h, radius)
            bitmap.setPixels(pixels, 0, w, 0, 0, w, h)
        } else if (blurType == "RADIAL" || blurType == "PORTRAIT") {
            // Blur only the outer portions of the screen (or outside the center circle)
            val blurredPixels = pixels.clone()
            boxBlur(blurredPixels, w, h, radius)

            val cx = w / 2f
            val cy = h / 2f
            val maxDist = Math.hypot(cx.toDouble(), cy.toDouble())

            for (y in 0 until h) {
                for (x in 0 until w) {
                    val idx = y * w + x
                    val dist = Math.hypot((x - cx).toDouble(), (y - cy).toDouble())
                    val blurRatio = (dist / (maxDist * 0.5f)).coerceIn(0.0, 1.0).toFloat()
                    
                    val bColor = blurredPixels[idx]
                    val sColor = pixels[idx]

                    val r = (Color.red(sColor) * (1f - blurRatio) + Color.red(bColor) * blurRatio).toInt()
                    val g = (Color.green(sColor) * (1f - blurRatio) + Color.green(bColor) * blurRatio).toInt()
                    val b = (Color.blue(sColor) * (1f - blurRatio) + Color.blue(bColor) * blurRatio).toInt()

                    pixels[idx] = Color.rgb(r, g, b)
                }
            }
            bitmap.setPixels(pixels, 0, w, 0, 0, w, h)
        } else if (blurType == "GRADIENT") {
            // Blur bottom half of the image
            val blurredPixels = pixels.clone()
            boxBlur(blurredPixels, w, h, radius)

            for (y in 0 until h) {
                val blurRatio = (y.toFloat() / h).coerceIn(0f, 1f)
                for (x in 0 until w) {
                    val idx = y * w + x
                    val bColor = blurredPixels[idx]
                    val sColor = pixels[idx]

                    val r = (Color.red(sColor) * (1f - blurRatio) + Color.red(bColor) * blurRatio).toInt()
                    val g = (Color.green(sColor) * (1f - blurRatio) + Color.green(bColor) * blurRatio).toInt()
                    val b = (Color.blue(sColor) * (1f - blurRatio) + Color.blue(bColor) * blurRatio).toInt()

                    pixels[idx] = Color.rgb(r, g, b)
                }
            }
            bitmap.setPixels(pixels, 0, w, 0, 0, w, h)
        }
    }

    private fun boxBlur(pixels: IntArray, w: Int, h: Int, radius: Int) {
        val total = w * h
        val temp = IntArray(total)
        // Pass 1: blur horizontally
        for (y in 0 until h) {
            for (x in 0 until w) {
                var rSum = 0
                var gSum = 0
                var bSum = 0
                var count = 0
                for (dx in -radius..radius) {
                    val nx = x + dx
                    if (nx in 0 until w) {
                        val col = pixels[y * w + nx]
                        rSum += Color.red(col)
                        gSum += Color.green(col)
                        bSum += Color.blue(col)
                        count++
                    }
                }
                temp[y * w + x] = Color.rgb(rSum / count, gSum / count, bSum / count)
            }
        }
        // Pass 2: blur vertically
        for (x in 0 until w) {
            for (y in 0 until h) {
                var rSum = 0
                var gSum = 0
                var bSum = 0
                var count = 0
                for (dy in -radius..radius) {
                    val ny = y + dy
                    if (ny in 0 until h) {
                        val col = temp[ny * w + x]
                        rSum += Color.red(col)
                        gSum += Color.green(col)
                        bSum += Color.blue(col)
                        count++
                    }
                }
                pixels[y * w + x] = Color.rgb(rSum / count, gSum / count, bSum / count)
            }
        }
    }

    private fun drawStrokes(canvas: Canvas, strokes: List<DrawingStroke>, w: Float, h: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
        }

        for (stroke in strokes) {
            paint.color = stroke.color
            paint.strokeWidth = stroke.size * (w / 500f).coerceAtLeast(1f)
            
            if (stroke.isEraser) {
                paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
            } else {
                paint.xfermode = null
            }

            val path = Path()
            if (stroke.pointsX.isNotEmpty()) {
                path.moveTo(stroke.pointsX[0] * w, stroke.pointsY[0] * h)
                for (i in 1 until stroke.pointsX.size) {
                    path.lineTo(stroke.pointsX[i] * w, stroke.pointsY[i] * h)
                }
                canvas.drawPath(path, paint)
            }
        }
    }

    private fun drawTexts(canvas: Canvas, texts: List<TextOverlay>, w: Float, h: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        for (overlay in texts) {
            paint.color = overlay.color
            paint.textSize = overlay.fontSize * (w / 500f).coerceAtLeast(1f)

            val px = overlay.posX * w
            val py = overlay.posY * h

            // Shadows
            if (overlay.shadowRadius > 0f) {
                paint.setShadowLayer(overlay.shadowRadius, 2f, 2f, overlay.shadowColor)
            } else {
                paint.clearShadowLayer()
            }

            // Draw shadow or background fill, then write text
            canvas.drawText(overlay.text, px, py, paint)

            // Outline Text support
            if (overlay.outlineWidth > 0f) {
                val outlinePaint = Paint(paint).apply {
                    style = Paint.Style.STROKE
                    color = overlay.outlineColor
                    strokeWidth = overlay.outlineWidth * (w / 500f).coerceAtLeast(1f)
                }
                canvas.drawText(overlay.text, px, py, outlinePaint)
            }
        }
    }

    /**
     * Resizes high resolution images appropriately to be memory safe and snappy for on-screen editing.
     */
    fun getResizedBitmap(src: Bitmap, maxDimension: Int): Bitmap {
        val width = src.width
        val height = src.height
        if (width <= maxDimension && height <= maxDimension) {
            return src
        }
        val ratio = width.toFloat() / height.toFloat()
        val (newW, newH) = if (ratio > 1f) {
            Pair(maxDimension, (maxDimension / ratio).toInt())
        } else {
            Pair((maxDimension * ratio).toInt(), maxDimension)
        }
        return Bitmap.createScaledBitmap(src, newW, newH, true)
    }

    private fun applyToneCurveInPlace(bitmap: Bitmap, curveY: List<Float>) {
        if (curveY.size < 5 || curveY == listOf(0f, 0.25f, 0.5f, 0.75f, 1f)) {
            return
        }
        val width = bitmap.width
        val height = bitmap.height
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
        
        // Build 256 lookup table piecewise linear interpolator
        val lut = IntArray(256)
        val y0 = curveY[0] * 255f
        val y1 = curveY[1] * 255f
        val y2 = curveY[2] * 255f
        val y3 = curveY[3] * 255f
        val y4 = curveY[4] * 255f
        
        for (x in 0..255) {
            val y = when {
                x <= 64 -> y0 + (x / 64f) * (y1 - y0)
                x <= 128 -> y1 + ((x - 64) / 64f) * (y2 - y1)
                x <= 192 -> y2 + ((x - 128) / 64f) * (y3 - y2)
                else -> y3 + ((x - 192) / 63f) * (y4 - y3)
            }
            lut[x] = y.toInt().coerceIn(0, 255)
        }
        
        for (i in pixels.indices) {
            val pixel = pixels[i]
            val a = (pixel shr 24) and 0xFF
            val r = lut[(pixel shr 16) and 0xFF]
            val g = lut[(pixel shr 8) and 0xFF]
            val b = lut[pixel and 0xFF]
            pixels[i] = (a shl 24) or (r shl 16) or (g shl 8) or b
        }
        bitmap.setPixels(pixels, 0, width, 0, 0, width, height)
    }

    private fun applyHealingInPlace(bitmap: Bitmap, strokes: List<HealingStroke>) {
        val w = bitmap.width
        val h = bitmap.height
        for (stroke in strokes) {
            if (stroke.pointsX.size < 2) continue
            try {
                val strokeWidth = stroke.size * (w / 500f).coerceAtLeast(1f)
                val radius = strokeWidth / 2f
                
                // 1. rough bounding box calculation
                var minX = w.toFloat()
                var maxX = 0f
                var minY = h.toFloat()
                var maxY = 0f
                for (i in stroke.pointsX.indices) {
                    val px = stroke.pointsX[i] * w
                    val py = stroke.pointsY[i] * h
                    if (px < minX) minX = px
                    if (px > maxX) maxX = px
                    if (py < minY) minY = py
                    if (py > maxY) maxY = py
                }
                
                val margin = radius + 6f
                val boxLeft = (minX - margin).toInt().coerceIn(0, w - 1)
                val boxTop = (minY - margin).toInt().coerceIn(0, h - 1)
                val boxRight = (maxX + margin).toInt().coerceIn(0, w)
                val boxBottom = (maxY + margin).toInt().coerceIn(0, h)
                
                val boxW = boxRight - boxLeft
                val boxH = boxBottom - boxTop
                if (boxW <= 2 || boxH <= 2) continue
                
                // 2. Draw mini mask
                val maskBmp = Bitmap.createBitmap(boxW, boxH, Bitmap.Config.ARGB_8888)
                val maskCanvas = Canvas(maskBmp)
                maskCanvas.drawColor(Color.BLACK)
                
                val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    style = Paint.Style.STROKE
                    strokeJoin = Paint.Join.ROUND
                    strokeCap = Paint.Cap.ROUND
                    this.strokeWidth = strokeWidth
                }
                
                val path = Path()
                path.moveTo(stroke.pointsX[0] * w, stroke.pointsY[0] * h)
                for (i in 1 until stroke.pointsX.size) {
                    path.lineTo(stroke.pointsX[i] * w, stroke.pointsY[i] * h)
                }
                val localMatrix = Matrix()
                localMatrix.postTranslate(-boxLeft.toFloat(), -boxTop.toFloat())
                path.transform(localMatrix)
                
                maskCanvas.drawPath(path, maskPaint)
                
                // Draw dots/fill-caps for start and end just to be sure there are no leaks
                val pointPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    style = Paint.Style.FILL
                }
                maskCanvas.drawCircle(stroke.pointsX[0] * w - boxLeft, stroke.pointsY[0] * h - boxTop, radius, pointPaint)
                maskCanvas.drawCircle(stroke.pointsX.last() * w - boxLeft, stroke.pointsY.last() * h - boxTop, radius, pointPaint)
                
                // 3. Extract pixels
                val maskPixels = IntArray(boxW * boxH)
                maskBmp.getPixels(maskPixels, 0, boxW, 0, 0, boxW, boxH)
                
                val imagePixels = IntArray(boxW * boxH)
                bitmap.getPixels(imagePixels, 0, boxW, boxLeft, boxTop, boxW, boxH)
                
                // 4. Candidate offset search
                val offsetDists = listOf(
                    Pair(-(radius * 1.5).toInt(), 0),
                    Pair((radius * 1.5).toInt(), 0),
                    Pair(0, -(radius * 1.5).toInt()),
                    Pair(0, (radius * 1.5).toInt()),
                    Pair(-(radius * 0.8).toInt(), -(radius * 0.8).toInt()),
                    Pair((radius * 0.8).toInt(), (radius * 0.8).toInt())
                )
                
                var bestDx = 0
                var bestDy = 0
                for (offset in offsetDists) {
                    val testL = boxLeft + offset.first
                    val testT = boxTop + offset.second
                    if (testL >= 0 && testT >= 0 && testL + boxW <= w && testT + boxH <= h) {
                        bestDx = offset.first
                        bestDy = offset.second
                        break
                    }
                }
                if (bestDx == 0 && bestDy == 0) {
                    bestDx = if (boxLeft + boxW + 5 < w) 5 else if (boxLeft - 5 >= 0) -5 else 0
                    bestDy = if (boxTop + boxH + 5 < h) 5 else if (boxTop - 5 >= 0) -5 else 0
                }
                
                // 5. Blending & Reconstruction
                val maxSearchRadius = (radius * 0.75f).coerceAtLeast(3f).toInt()
                for (ly in 0 until boxH) {
                    for (lx in 0 until boxW) {
                        val maskColor = maskPixels[ly * boxW + lx]
                        if ((maskColor and 0xFFFFFF) != 0) { // masked (white)
                            // find closest unmasked boundary pixel
                            var found = false
                            var rx = 1
                            var closestColor = 0
                            
                            while (rx <= maxSearchRadius && !found) {
                                // check sub-grid circles
                                for (dy in -rx..rx) {
                                    for (dx in -rx..rx) {
                                        val tx = lx + dx
                                        val ty = ly + dy
                                        if (tx in 0 until boxW && ty in 0 until boxH) {
                                            if ((maskPixels[ty * boxW + tx] and 0xFFFFFF) == 0) {
                                                closestColor = imagePixels[ty * boxW + tx]
                                                found = true
                                                break
                                            }
                                        }
                                    }
                                    if (found) break
                                }
                                if (!found) rx++
                            }
                            
                            if (!found) {
                                closestColor = imagePixels[ly * boxW + lx] // fallback
                                rx = maxSearchRadius
                            }
                            
                            val donorX = (boxLeft + lx + bestDx).coerceIn(0, w - 1)
                            val donorY = (boxTop + ly + bestDy).coerceIn(0, h - 1)
                            val donorColor = bitmap.getPixel(donorX, donorY)
                            
                            val alpha = (rx.toFloat() / maxSearchRadius.toFloat()).coerceIn(0f, 1f)
                            
                            val a1 = (closestColor shr 24) and 0xFF
                            val r1 = (closestColor shr 16) and 0xFF
                            val g1 = (closestColor shr 8) and 0xFF
                            val b1 = closestColor and 0xFF
                            
                            val a2 = (donorColor shr 24) and 0xFF
                            val r2 = (donorColor shr 16) and 0xFF
                            val g2 = (donorColor shr 8) and 0xFF
                            val b2 = donorColor and 0xFF
                            
                            val finalA = (a1 * (1f - alpha) + a2 * alpha).toInt().coerceIn(0, 255)
                            val finalR = (r1 * (1f - alpha) + r2 * alpha).toInt().coerceIn(0, 255)
                            val finalG = (g1 * (1f - alpha) + g2 * alpha).toInt().coerceIn(0, 255)
                            val finalB = (b1 * (1f - alpha) + b2 * alpha).toInt().coerceIn(0, 255)
                            
                            imagePixels[ly * boxW + lx] = (finalA shl 24) or (finalR shl 16) or (finalG shl 8) or finalB
                        }
                    }
                }
                
                bitmap.setPixels(imagePixels, 0, boxW, boxLeft, boxTop, boxW, boxH)
                maskBmp.recycle()
            } catch (e: Exception) {
                Log.e("ImageProcessor", "Healing error: ${e.message}")
            }
        }
    }

    private fun applyCompositeBlendLayer(canvas: Canvas, bitmap: Bitmap, adj: PhotoAdjustments) {
        if (!adj.blendLayerVisible || adj.blendOpacity <= 0f) return
        
        val w = bitmap.width
        val h = bitmap.height
        
        // Match standard Android PorterDuff mode
        val porterDuffMode = when (adj.blendMode.uppercase()) {
            "MULTIPLY" -> PorterDuff.Mode.MULTIPLY
            "SCREEN" -> PorterDuff.Mode.SCREEN
            "DARKEN" -> PorterDuff.Mode.DARKEN
            "LIGHTEN" -> PorterDuff.Mode.LIGHTEN
            else -> PorterDuff.Mode.SRC_OVER
        }
        
        val baseAlpha = (adj.blendOpacity * Color.alpha(adj.blendColor)).toInt().coerceIn(0, 255)
        val r = Color.red(adj.blendColor)
        val g = Color.green(adj.blendColor)
        val b = Color.blue(adj.blendColor)
        
        when (adj.maskType.uppercase()) {
            "NONE" -> {
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(baseAlpha, r, g, b)
                    xfermode = PorterDuffXfermode(porterDuffMode)
                }
                canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
            }
            "LINEAR_GRADIENT" -> {
                val startColor = Color.argb(baseAlpha, r, g, b)
                val endColor = Color.TRANSPARENT
                
                val colors = if (adj.maskInvert) intArrayOf(endColor, startColor) else intArrayOf(startColor, endColor)
                val shader = LinearGradient(0f, 0f, 0f, h.toFloat(), colors, null, Shader.TileMode.CLAMP)
                
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.shader = shader
                    xfermode = PorterDuffXfermode(porterDuffMode)
                }
                canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
            }
            "RADIAL_VIGNETTE" -> {
                val startColor = Color.argb(baseAlpha, r, g, b)
                val endColor = Color.TRANSPARENT
                
                val colors = if (adj.maskInvert) intArrayOf(endColor, startColor) else intArrayOf(startColor, endColor)
                val radius = Math.max(w, h) * adj.maskFeather
                val shader = RadialGradient(w / 2f, h / 2f, radius, colors, null, Shader.TileMode.CLAMP)
                
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.shader = shader
                    xfermode = PorterDuffXfermode(porterDuffMode)
                }
                canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
            }
            "LUMA_MASK", "LUMINANCE" -> {
                try {
                    val overlayBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    val overlayCanvas = Canvas(overlayBmp)
                    overlayCanvas.drawColor(Color.argb(baseAlpha, r, g, b))
                    
                    val maskPixels = IntArray(w * h)
                    bitmap.getPixels(maskPixels, 0, w, 0, 0, w, h)
                    
                    val overlayPixels = IntArray(w * h)
                    overlayBmp.getPixels(overlayPixels, 0, w, 0, 0, w, h)
                    
                    for (i in 0 until (w * h)) {
                        val pix = maskPixels[i]
                        val pr = (pix shr 16) and 0xFF
                        val pg = (pix shr 8) and 0xFF
                        val pb = pix and 0xFF
                        var luma = (0.299f * pr + 0.587f * pg + 0.114f * pb) / 255f
                        
                        if (adj.maskInvert) {
                            luma = 1f - luma
                        }
                        
                        val lumaFactor = Math.pow(luma.toDouble(), (adj.maskFeather * 2.0).coerceAtLeast(0.1)).toFloat()
                        
                        val oldColor = overlayPixels[i]
                        val originalAlpha = (oldColor shr 24) and 0xFF
                        val newAlpha = (originalAlpha * lumaFactor).toInt().coerceIn(0, 255)
                        
                        overlayPixels[i] = (newAlpha shl 24) or (adj.blendColor and 0x00FFFFFF)
                    }
                    overlayBmp.setPixels(overlayPixels, 0, w, 0, 0, w, h)
                    
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                        xfermode = PorterDuffXfermode(porterDuffMode)
                    }
                    canvas.drawBitmap(overlayBmp, 0f, 0f, paint)
                    overlayBmp.recycle()
                } catch (e: Exception) {
                    Log.e("ImageProcessor", "Luma mask error: ${e.message}")
                }
            }
        }
    }
}
