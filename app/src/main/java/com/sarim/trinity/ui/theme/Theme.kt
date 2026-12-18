package com.sarim.trinity.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.drawable.ColorDrawable
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.core.view.WindowCompat
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Light, dark, or whatever the phone is doing. */
enum class Brightness { System, Light, Dark }

/** Remembers light/dark across launches. */
object ThemePrefs {
    private const val FILE = "trinity.theme"
    private const val KEY_BRIGHTNESS = "brightness"

    var brightness by mutableStateOf(Brightness.System)
        private set

    fun load(context: Context) {
        val prefs = prefs(context)
        brightness = runCatching { Brightness.valueOf(prefs.getString(KEY_BRIGHTNESS, null).orEmpty()) }
            .getOrDefault(Brightness.System)
    }

    fun setBrightness(context: Context, next: Brightness) {
        brightness = next
        prefs(context).edit().putString(KEY_BRIGHTNESS, next.name).apply()
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
}

/**
 * The paper palette is deliberately achromatic: no purple, neon, deep blue, red,
 * green or orange, and no gradients. Hierarchy comes from weight, scale and
 * hairline rules only.
 *
 * Every value here is observable state rather than a constant, so the whole app
 * (which reads `Palette.Ink`, `Palette.Paper`, …) restyles itself when the theme
 * changes without a second set of screens. [apply] is the single writer.
 */
object Palette {
    private val BonePaper = Color(0xFFF1EDE4)
    private val PaperPaper = Color(0xFFFAF8F2)
    private val InkPaper = Color(0xFF17160F)
    private val MutedPaper = Color(0xFF6D6A5C)
    private val FaintPaper = Color(0xFF9C9788)
    private val LinePaper = Color(0xFFC6BEA8) // visible row border: adjacent rows must not blur
    private val LineSoftPaper = Color(0xFFDCD6C8) // section rules
    private val WashPaper = Color(0xFFE7E2D5)

    // The two accents the paper look now allows: a pale green and plain blues
    // (no indigo or purple). They sit behind ink as tints, never as a full fill.
    private val GreenPaper = Color(0xFF2E7A61)
    private val GreenWashPaper = Color(0x242E7A61)
    private val BluePaper = Color(0xFF2B5D8C)
    private val BlueWashPaper = Color(0x242B5D8C)

    /** True in the Material You look: rounded shapes, tonal surfaces, no rules. */
    var isMaterial by mutableStateOf(false)
        private set

    /** The Expressive variant: rounder shapes, more colour, see-through bars. */
    var isExpressive by mutableStateOf(false)
        private set

    var isDark by mutableStateOf(false)
        private set

    /** Bars and sheets in the Material looks: a shade translucent. */
    var Glass by mutableStateOf(PaperPaper)
        private set

    /** Accent pair: pale green and blue in paper, scheme roles in Material. */
    var Green by mutableStateOf(GreenPaper)
        private set
    var Blue by mutableStateOf(BluePaper)
        private set
    var GreenWash by mutableStateOf(GreenWashPaper)
        private set
    var BlueWash by mutableStateOf(BlueWashPaper)
        private set
    var Red by mutableStateOf(Color(0xFFDC433B))
        private set
    var RedWash by mutableStateOf(Color(0xFFFBE9E6))
        private set
    var Amber by mutableStateOf(Color(0xFFC5872F))
        private set
    var AmberWash by mutableStateOf(Color(0xFFF8EEDB))
        private set

    /** Rotating container tints, so nothing in Expressive is one flat colour. */
    var Accents by mutableStateOf(listOf(GreenWashPaper, BlueWashPaper))
        private set

    var Bone by mutableStateOf(BonePaper)
        private set
    var Paper by mutableStateOf(PaperPaper)
        private set
    var Ink by mutableStateOf(InkPaper)
        private set
    var Muted by mutableStateOf(MutedPaper)
        private set
    var Faint by mutableStateOf(FaintPaper)
        private set
    var Line by mutableStateOf(LinePaper)
        private set
    var LineSoft by mutableStateOf(LineSoftPaper)
        private set
    var Wash by mutableStateOf(WashPaper)
        private set

    fun apply(scheme: ColorScheme, dark: Boolean) {
        // The v3 design is a single explicit palette derived from the scheme. The
        // older Material switch remains for the few shared components that read it,
        // but the labels keep their tracked mono form now that hairlines are visible.
        val material = false
        val expressive = true
        if (isMaterial != material) isMaterial = material
        if (isExpressive != expressive) isExpressive = expressive
        if (isDark != dark) isDark = dark
        val bone = scheme.background
        if (Bone != bone) Bone = bone
        val paper = scheme.surface
        if (Paper != paper) Paper = paper
        val ink = scheme.onSurface
        if (Ink != ink) Ink = ink
        val muted = scheme.onSurfaceVariant
        if (Muted != muted) Muted = muted
        val faint = scheme.outline
        if (Faint != faint) Faint = faint
        val line = scheme.outlineVariant
        if (Line != line) Line = line
        val lineSoft = scheme.outlineVariant.copy(alpha = 0.62f)
        if (LineSoft != lineSoft) LineSoft = lineSoft
        val wash = scheme.surfaceVariant
        if (Wash != wash) Wash = wash
        val glass = scheme.surface.copy(alpha = 0.94f)
        if (Glass != glass) Glass = glass
        if (Green != scheme.primary) Green = scheme.primary
        if (Blue != scheme.tertiary) Blue = scheme.tertiary
        val greenWash = scheme.primaryContainer
        if (GreenWash != greenWash) GreenWash = greenWash
        val blueWash = scheme.tertiaryContainer
        if (BlueWash != blueWash) BlueWash = blueWash
        if (Red != scheme.error) Red = scheme.error
        if (RedWash != scheme.errorContainer) RedWash = scheme.errorContainer
        val amber = if (dark) Color(0xFFE6B55C) else Color(0xFFC5872F)
        val amberWash = if (dark) Color(0xFF3A2E1A) else Color(0xFFF8EEDB)
        if (Amber != amber) Amber = amber
        if (AmberWash != amberWash) AmberWash = amberWash
        val accents = listOf(
            scheme.primaryContainer,
            scheme.secondaryContainer,
            scheme.tertiaryContainer,
            scheme.errorContainer,
        )
        if (Accents != accents) Accents = accents
    }
}

private val PaperColors = lightColorScheme(
    primary = Palette.Ink,
    onPrimary = Palette.Paper,
    primaryContainer = Palette.Wash,
    onPrimaryContainer = Palette.Ink,
    secondary = Palette.Muted,
    onSecondary = Palette.Paper,
    background = Palette.Bone,
    onBackground = Palette.Ink,
    surface = Palette.Paper,
    onSurface = Palette.Ink,
    surfaceVariant = Palette.Wash,
    onSurfaceVariant = Palette.Muted,
    tertiary = Palette.Blue,
    onTertiary = Palette.Paper,
    tertiaryContainer = Palette.BlueWash,
    onTertiaryContainer = Palette.Ink,
    outline = Palette.Line,
    outlineVariant = Palette.Line,
    error = Palette.Ink,
    onError = Palette.Paper,
)

/**
 * What a phone without wallpaper colours gets: the same shape language and tonal
 * steps as Material You, in neutral slate, so it still stays clear of purple.
 */
private fun neutralScheme(dark: Boolean): ColorScheme = if (dark) {
    darkColorScheme(
        primary = Color(0xFFB9C7D6),
        onPrimary = Color(0xFF23313C),
        primaryContainer = Color(0xFF3A4854),
        onPrimaryContainer = Color(0xFFD5E3F1),
        secondary = Color(0xFFC2C7CE),
        onSecondary = Color(0xFF2B3138),
        secondaryContainer = Color(0xFF41474E),
        onSecondaryContainer = Color(0xFFDEE3EA),
        tertiary = Color(0xFFC6C6CF),
        onTertiary = Color(0xFF2F3038),
        tertiaryContainer = Color(0xFF45464F),
        onTertiaryContainer = Color(0xFFE2E1EB),
        background = Color(0xFF111315),
        onBackground = Color(0xFFE2E2E5),
        surface = Color(0xFF111315),
        onSurface = Color(0xFFE2E2E5),
        surfaceVariant = Color(0xFF44474B),
        onSurfaceVariant = Color(0xFFC4C6CA),
        outline = Color(0xFF8E9094),
        outlineVariant = Color(0xFF44474B),
    )
} else {
    lightColorScheme(
        primary = Color(0xFF44525E),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFD3E2EF),
        onPrimaryContainer = Color(0xFF16232D),
        secondary = Color(0xFF55606A),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFDCE3EB),
        onSecondaryContainer = Color(0xFF171C21),
        tertiary = Color(0xFF555F66),
        onTertiary = Color.White,
        tertiaryContainer = Color(0xFFDDE3E9),
        onTertiaryContainer = Color(0xFF181C20),
        background = Color(0xFFF7F8F9),
        onBackground = Color(0xFF191C1E),
        surface = Color(0xFFFCFCFD),
        onSurface = Color(0xFF191C1E),
        surfaceVariant = Color(0xFFE1E4E8),
        onSurfaceVariant = Color(0xFF45484C),
        outline = Color(0xFF75787C),
        outlineVariant = Color(0xFFC5C7CB),
    )
}

private fun Context.findActivity(): Activity? = generateSequence(this) {
    (it as? ContextWrapper)?.baseContext
}.filterIsInstance<Activity>().firstOrNull()

/**
 * Expressive's own palette: green, blue and teal instead of whatever the wallpaper
 * happens to be. Wallpaper colours can land on purple or indigo, and those stay out
 * of this app; here the "more colour" comes from three roles rather than the phone.
 */
private fun expressiveScheme(dark: Boolean): ColorScheme = if (dark) {
    darkColorScheme(
        primary = Color(0xFF2FD49A),
        onPrimary = Color(0xFF063726),
        primaryContainer = Color(0xFF103C2C),
        onPrimaryContainer = Color(0xFFA8F2D7),
        secondary = Color(0xFFB4C7BC),
        onSecondary = Color(0xFF1F3027),
        secondaryContainer = Color(0xFF2B3D33),
        onSecondaryContainer = Color(0xFFD0E5D8),
        tertiary = Color(0xFFA9CBE8),
        onTertiary = Color(0xFF0F2C42),
        tertiaryContainer = Color(0xFF243B4F),
        onTertiaryContainer = Color(0xFFD3E6F6),
        background = Color(0xFF111311),
        onBackground = Color(0xFFF0F1EB),
        surface = Color(0xFF171A17),
        onSurface = Color(0xFFF0F1EB),
        surfaceVariant = Color(0xFF242822),
        onSurfaceVariant = Color(0xFFB5BBB2),
        outline = Color(0xFF7C847B),
        outlineVariant = Color(0xFF30362F),
        error = Color(0xFFFF7A70),
        onError = Color(0xFF3D0704),
        errorContainer = Color(0xFF4E1D19),
        onErrorContainer = Color(0xFFFFDAD5),
        surfaceDim = Color(0xFF0E100F),
        surfaceBright = Color(0xFF343833),
        surfaceContainerLowest = Color(0xFF0B0D0C),
        surfaceContainerLow = Color(0xFF151815),
        surfaceContainer = Color(0xFF1A1E1A),
        surfaceContainerHigh = Color(0xFF222621),
        surfaceContainerHighest = Color(0xFF2B302A),
        inverseSurface = Color(0xFFF0F1EA),
        inverseOnSurface = Color(0xFF2E322D),
        inversePrimary = Color(0xFF0A6B49),
    )
} else {
    lightColorScheme(
        primary = Color(0xFF12B57E),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFE3F4EC),
        onPrimaryContainer = Color(0xFF0C3B29),
        secondary = Color(0xFF5E6F65),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFE6ECE7),
        onSecondaryContainer = Color(0xFF1E2B24),
        tertiary = Color(0xFF4E6F8C),
        onTertiary = Color.White,
        tertiaryContainer = Color(0xFFE4EDF5),
        onTertiaryContainer = Color(0xFF1B2C3A),
        background = Color(0xFFF8F7F2),
        onBackground = Color(0xFF17191B),
        surface = Color(0xFFFAF9F5),
        onSurface = Color(0xFF17191B),
        surfaceVariant = Color(0xFFF0EEE6),
        onSurfaceVariant = Color(0xFF686D66),
        outline = Color(0xFF9A9E96),
        outlineVariant = Color(0xFFE6E3D9),
        error = Color(0xFFDC433B),
        onError = Color.White,
        errorContainer = Color(0xFFFBE9E6),
        onErrorContainer = Color(0xFF4A1310),
        surfaceDim = Color(0xFFDEDCD4),
        surfaceBright = Color(0xFFFDFCF8),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFF7F6F0),
        surfaceContainer = Color(0xFFF4F2EB),
        surfaceContainerHigh = Color(0xFFEFEDE5),
        surfaceContainerHighest = Color(0xFFE9E6DD),
        inverseSurface = Color(0xFF2F312E),
        inverseOnSurface = Color(0xFFF2F2EC),
        inversePrimary = Color(0xFF62DCAD),
    )
}

private val PaperType = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Bold,
        fontSize = 34.sp,
        letterSpacing = (-1.4).sp,
        lineHeight = 38.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontSize = 13.sp,
        lineHeight = 19.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontSize = 12.sp,
        lineHeight = 17.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 9.sp,
        letterSpacing = 1.4.sp,
    ),
)

/** Material's own type scale: a light, large title and no tracked-out mono anywhere. */
private val MaterialType = Typography().let { base ->
    base.copy(
        displaySmall = TextStyle(
            fontFamily = FontFamily.Default,
            fontWeight = FontWeight.Normal,
            fontSize = 28.sp,
            letterSpacing = 0.sp,
            lineHeight = 36.sp,
        ),
        titleLarge = TextStyle(
            fontFamily = FontFamily.Default,
            fontWeight = FontWeight.Medium,
            fontSize = 20.sp,
            letterSpacing = 0.sp,
        ),
        titleMedium = TextStyle(
            fontFamily = FontFamily.Default,
            fontWeight = FontWeight.Medium,
            fontSize = 16.sp,
            letterSpacing = 0.1.sp,
        ),
        bodyLarge = TextStyle(
            fontFamily = FontFamily.Default,
            fontSize = 15.sp,
            lineHeight = 21.sp,
        ),
        bodyMedium = TextStyle(
            fontFamily = FontFamily.Default,
            fontSize = 14.sp,
            lineHeight = 20.sp,
        ),
        bodySmall = TextStyle(
            fontFamily = FontFamily.Default,
            fontSize = 12.sp,
            lineHeight = 17.sp,
        ),
    )
}

@Composable
fun TrinityTheme(
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    // Paper is ink on paper and has no dark form; the Material looks follow the
    // user's choice, falling back to the system.
    val systemDark = isSystemInDarkTheme()
    val dark = when (ThemePrefs.brightness) {
        Brightness.Light -> false
        Brightness.Dark -> true
        Brightness.System -> systemDark
    }
    val scheme = remember(dark) { expressiveScheme(dark) }
    Palette.apply(scheme, dark)
    val view = LocalView.current
    // The window behind the status bar has to match the page, or a cream band shows
    // above a dark screen. The icons follow the same light/dark choice.
    val window = context.findActivity()?.window
    LaunchedEffect(Palette.Bone, dark) {
        window?.setBackgroundDrawable(ColorDrawable(Palette.Bone.toArgb()))
        window?.statusBarColor = Palette.Bone.toArgb()
        window?.navigationBarColor = Palette.Bone.toArgb()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window?.isNavigationBarContrastEnforced = false
        }
        WindowCompat.getInsetsController(window ?: return@LaunchedEffect, view).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }
    MaterialTheme(
        colorScheme = scheme,
        typography = PaperType,
        content = content,
    )
}
