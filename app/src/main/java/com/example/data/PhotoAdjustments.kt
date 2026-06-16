package com.example.data

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class PhotoAdjustments(
    // Basic Correction
    val brightness: Float = 0f,      // -1f to 1f
    val contrast: Float = 0f,        // -1f to 1f
    val exposure: Float = 0f,        // -1f to 1f
    val saturation: Float = 0f,      // -1f to 1f
    val vibrance: Float = 0f,        // -1f to 1f
    val highlights: Float = 0f,      // -1f to 1f
    val shadows: Float = 0f,         // -1f to 1f
    val whites: Float = 0f,          // -1f to 1f
    val blacks: Float = 0f,          // -1f to 1f
    val temperature: Float = 0f,     // -1f to 1f (yellow-blue)
    val tint: Float = 0f,            // -1f to 1f (magenta-green)
    val clarity: Float = 0f,         // -1f to 1f
    val texture: Float = 0f,         // -1f to 1f
    val sharpness: Float = 0f,       // 0f to 1f
    val fade: Float = 0f,            // 0f to 1f
    val grain: Float = 0f,           // 0f to 1f
    val vignette: Float = 0f,        // -1f to 1f

    // Tone Curves (points or linear segments)
    val curveY: List<Float> = listOf(0f, 0.25f, 0.5f, 0.75f, 1f), // control points for curve

    // HSL Colors: Hue, Saturation, Lightness
    // Indices: 0:Red, 1:Orange, 2:Yellow, 3:Green, 4:Aqua, 5:Blue, 6:Purple, 7:Magenta
    val hslH: List<Float> = List(8) { 0f }, // -1f to 1f
    val hslS: List<Float> = List(8) { 0f }, // -1f to 1f
    val hslL: List<Float> = List(8) { 0f }, // -1f to 1f

    // RGB Color Mixer
    val mixerRed: Float = 1f,        // 0f to 2f
    val mixerGreen: Float = 1f,      // 0f to 2f
    val mixerBlue: Float = 1f,       // 0f to 2f

    // Color Balance (Shadows, Midtones, Highlights RGB tints)
    val balShadowsR: Float = 0f,
    val balShadowsG: Float = 0f,
    val balShadowsB: Float = 0f,
    val balMidtonesR: Float = 0f,
    val balMidtonesG: Float = 0f,
    val balMidtonesB: Float = 0f,
    val balHighlightsR: Float = 0f,
    val balHighlightsG: Float = 0f,
    val balHighlightsB: Float = 0f,

    // Blur Tools
    val blurType: String = "NONE",   // "NONE", "LENS", "RADIAL", "MOTION", "PORTRAIT", "GRADIENT"
    val blurIntensity: Float = 0f,    // 0f to 1f

    // Retouch Tools
    val skinSmoothing: Float = 0f,   // 0f to 1f
    val teethWhitening: Float = 0f,  // 0f to 1f
    val eyeEnhancement: Float = 0f,  // 0f to 1f

    // Crop & Transform
    val cropLeft: Float = 0f,        // normalized 0-1
    val cropTop: Float = 0f,
    val cropRight: Float = 1f,
    val cropBottom: Float = 1f,
    val rotation: Int = 0,           // 0, 90, 180, 270
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val straightenAngle: Float = 0f, // -45 to 45 deg

    // Draw Tool
    val drawings: List<DrawingStroke> = emptyList(),

    // Text Overlays
    val texts: List<TextOverlay> = emptyList(),

    // Healing / Retouch Touch Strokes
    val healingStrokes: List<HealingStroke> = emptyList(),

    // Artistic effect
    val artisticEffect: String = "NONE", // "NONE", "SKETCH", "OIL_PAINTING", "WATERCOLOR", "DUOTONE", "COLOR_SPLASH"

    // Layer Visibilities (Non-destructive Toggles)
    val textLayerVisible: Boolean = true,
    val drawingsLayerVisible: Boolean = true,
    val blurLayerVisible: Boolean = true,
    val healingLayerVisible: Boolean = true,
    val colorGradingLayerVisible: Boolean = true,
    val blendLayerVisible: Boolean = true,

    // Layer Compositing & Blend Modes
    val blendMode: String = "NORMAL", // "NONE", "NORMAL", "MULTIPLY", "SCREEN", "DARKEN", "LIGHTEN"
    val blendColor: Int = 0x5500E5FF, // ARGB tint color
    val blendOpacity: Float = 0f, // 0f to 1f

    // Precision Blend Masking
    val maskType: String = "NONE", // "NONE", "LINEAR_GRADIENT", "RADIAL_VIGNETTE", "LUMA_MASK"
    val maskFeather: Float = 0.5f,
    val maskInvert: Boolean = false,

    // Aesthetic Leica-Style Camera Borders & Art Frames
    val frameType: String = "NONE", // "NONE", "LEICA_WHITE", "FILM_BLACK", "POLAROID", "MUSEUM_GOLD"
    val frameTitle: String = "LUMINA CINE LUX",
    val frameSubtitle: String = "50mm f/1.4 • ISO 200"
)

@JsonClass(generateAdapter = true)
data class HealingStroke(
    val pointsX: List<Float>,
    val pointsY: List<Float>,
    val size: Float
)

@JsonClass(generateAdapter = true)
data class DrawingStroke(
    val pointsX: List<Float>,
    val pointsY: List<Float>,
    val color: Int, // ARGB int
    val size: Float,
    val isEraser: Boolean = false
)

@JsonClass(generateAdapter = true)
data class TextOverlay(
    val id: String,
    val text: String,
    val posX: Float, // normalized 0-1
    val posY: Float, // normalized 0-1
    val color: Int,
    val fontSize: Float = 24f,
    val shadowColor: Int = 0,
    val shadowRadius: Float = 0f,
    val outlineColor: Int = 0,
    val outlineWidth: Float = 0f
)
