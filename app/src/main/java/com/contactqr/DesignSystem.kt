package com.contactqr

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.Normalizer
import java.util.Locale

// ---------------------------------------------------------------- Χρώματα, σχήματα, τυπογραφία

/** Η παλέτα της εφαρμογής. Ίδιες τιμές με τα CSS variables της σελίδας της κάρτας (docs/). */
object Palette {
    val Haze = Color(0xFF0E1720)      // φόντο
    val Paper = Color(0xFF16222E)     // επιφάνειες (κάρτες ενοτήτων)
    val Raised = Color(0xFF1D2B39)    // ανυψωμένες επιφάνειες, πεδία
    val Line = Color(0xFF243342)      // λεπτά περιγράμματα
    val Outline = Color(0xFF3A4C5E)
    val Ink = Color(0xFFEAF1F6)       // κύριο κείμενο
    val Mute = Color(0xFF93A4B3)      // δευτερεύον κείμενο
    val Blue = Color(0xFF5B8CFF)      // κύριο χρώμα
    val OnBlue = Color(0xFF0B1220)
    val BlueSoft = Color(0xFF1E3366)  // φόντο για επιλεγμένα στοιχεία
    val Green = Color(0xFF3DD68C)     // «έτοιμο»
    val Amber = Color(0xFFF5B54A)     // προειδοποίηση
    val Red = Color(0xFFFF6B5E)       // σφάλμα / κλειστή κοινοποίηση
    val CardTop = Color(0xFF2B4FA0)   // διαβάθμιση της business card
    val CardBottom = Color(0xFF0F1B33)
}

private val AppColors = darkColorScheme(
    primary = Palette.Blue,
    onPrimary = Palette.OnBlue,
    primaryContainer = Palette.BlueSoft,
    onPrimaryContainer = Palette.Ink,
    background = Palette.Haze,
    onBackground = Palette.Ink,
    surface = Palette.Haze,
    onSurface = Palette.Ink,
    surfaceVariant = Palette.Raised,
    onSurfaceVariant = Palette.Mute,
    surfaceContainerLowest = Palette.Haze,
    surfaceContainerLow = Palette.Paper,
    surfaceContainer = Palette.Paper,
    surfaceContainerHigh = Palette.Raised,
    surfaceContainerHighest = Palette.Raised,
    outline = Palette.Outline,
    outlineVariant = Palette.Line,
    secondaryContainer = Palette.BlueSoft,
    onSecondaryContainer = Palette.Ink,
    error = Palette.Red,
    onError = Palette.OnBlue,
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/** Πιο έντονοι τίτλοι, λίγο πιο σφιχτοί· το σώμα κειμένου μένει όπως στο Material 3. */
private val AppTypography = Typography().let { base ->
    base.copy(
        headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp),
        headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp),
        titleLarge = base.titleLarge.copy(fontWeight = FontWeight.Bold),
        titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        labelLarge = base.labelLarge.copy(fontWeight = FontWeight.SemiBold),
        labelMedium = base.labelMedium.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp),
    )
}

@Composable
fun ContactQrTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = AppColors, shapes = AppShapes, typography = AppTypography, content = content)
}

// ---------------------------------------------------------------- Δομικά στοιχεία

/**
 * Ενότητα σε «χαρτί» με λεπτό περίγραμμα. Ο τίτλος (προαιρετικός) γράφεται με
 * κεφαλαία μικρού μεγέθους, όπως οι ετικέτες της σελίδας web.
 */
@Composable
fun SectionCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    icon: LineIcon? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = MaterialTheme.shapes.large
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Palette.Paper)
            .border(1.dp, Palette.Line, shape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (title != null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (icon != null) LineIconView(icon, size = 16.dp, color = Palette.Blue)
                Text(
                    greekUpper(title),
                    style = MaterialTheme.typography.labelMedium,
                    color = Palette.Mute,
                )
            }
        }
        content()
    }
}

/**
 * Κεφαλαία χωρίς τόνους, όπως γράφονται στα ελληνικά («ΠΡΙΝ ΞΕΚΙΝΗΣΕΙΣ», όχι «ΞΕΚΙΝΉΣΕΙΣ»).
 * Σε NFD ο τόνος γίνεται ξεχωριστός χαρακτήρας U+0301 και αφαιρείται· τα διαλυτικά
 * (U+0308) μένουν, γιατί στα κεφαλαία διατηρούνται (π.χ. «ΠΡΩΪΝΟ»).
 */
fun greekUpper(text: String): String {
    val upper = text.uppercase(Locale.forLanguageTag("el"))
    val stripped = Normalizer.normalize(upper, Normalizer.Form.NFD).replace("\u0301", "")
    return Normalizer.normalize(stripped, Normalizer.Form.NFC)
}

/** Μικρή ετικέτα κατάστασης: χρωματιστή τελεία + κείμενο. */
@Composable
fun StatusPill(text: String, color: Color, modifier: Modifier = Modifier) {
    Row(
        modifier
            .clip(CircleShape)
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Text(text, style = MaterialTheme.typography.labelLarge, color = color)
    }
}

/** Κυκλικό εικονίδιο-«κουκκίδα» για αριθμημένα βήματα. */
@Composable
fun StepBadge(number: Int) {
    Box(
        Modifier.size(28.dp).clip(CircleShape).background(Palette.BlueSoft),
        contentAlignment = Alignment.Center,
    ) {
        Text("$number", style = MaterialTheme.typography.labelLarge, color = Palette.Blue)
    }
}

// ---------------------------------------------------------------- Μονόγραμμα (avatar)

/** Ίδια χρώματα και ίδιος αλγόριθμος με τη σελίδα web, ώστε ο ίδιος άνθρωπος να έχει το ίδιο χρώμα. */
private val Tones = listOf(
    Color(0xFF1F5EFF), Color(0xFF0E8A7B), Color(0xFFB4540A),
    Color(0xFF7A3FD1), Color(0xFFC2255C), Color(0xFF2F6F3E),
)

/** Αντίστοιχο του toneFor() στο index.html: h = (h * 31 + codePoint) mod 2^32. */
fun toneFor(name: String): Color {
    var h = 0L
    name.codePoints().forEach { cp -> h = (h * 31 + cp) and 0xFFFFFFFFL }
    return Tones[(h % Tones.size).toInt()]
}

/** Πρώτο γράμμα ονόματος + επωνύμου (σωστά και για χαρακτήρες εκτός BMP). */
fun initials(first: String, last: String): String {
    fun firstChar(s: String): String {
        val t = s.trim()
        return if (t.isEmpty()) "" else String(Character.toChars(t.codePointAt(0)))
    }
    return (firstChar(first) + firstChar(last)).uppercase(Locale.forLanguageTag("el")).ifEmpty { "•" }
}

@Composable
fun Avatar(first: String, last: String, size: Dp, modifier: Modifier = Modifier) {
    val tone = toneFor("$first $last".trim().ifEmpty { "x" })
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(tone, tone.copy(alpha = 0.55f)))),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            initials(first, last),
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = (size.value * 0.38f).sp,
        )
    }
}

// ---------------------------------------------------------------- Σήμα QR

/**
 * Το σήμα της εφαρμογής: τρία τετράγωνα εντοπισμού και λίγα κομμάτια δεδομένων,
 * όπως σε έναν κώδικα QR. Ίδιο σχέδιο με το εικονίδιο στο συρτάρι εφαρμογών.
 */
@Composable
fun QrMark(markSize: Dp, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(markSize)) {
        // Η μονάδα είναι το 1/24 του μεγέθους: όλα τα σχήματα βγαίνουν σε πλέγμα 24x24.
        val k = size.minDimension / 24f
        fun square(x: Float, y: Float, w: Float) =
            drawRect(color, topLeft = Offset(x * k, y * k), size = Size(w * k, w * k))
        fun finder(x: Float, y: Float) {
            // Εξωτερικό τετράγωνο 7x7, λευκό κενό πάχους 1 και κεντρικό τετράγωνο 3x3.
            square(x, y, 7f)
            drawRect(Color.Transparent, topLeft = Offset((x + 1) * k, (y + 1) * k), size = Size(5f * k, 5f * k))
            square(x + 2, y + 2, 3f)
        }
        finder(1f, 1f)
        finder(15f, 1f)
        finder(1f, 15f)
        square(15f, 15f, 2f)
        square(19f, 15f, 2f)
        square(15f, 19f, 2f)
        square(19f, 19f, 2f)
        square(11f, 11f, 2f)
    }
}

/** Το λογότυπο: σήμα QR σε στρογγυλεμένο τετράγωνο με διαβάθμιση. */
@Composable
fun AppLogo(size: Dp) {
    Box(
        Modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.3f))
            .background(Brush.linearGradient(listOf(Palette.CardTop, Palette.CardBottom))),
        contentAlignment = Alignment.Center,
    ) {
        QrMark(markSize = size * 0.7f, color = Color.White)
    }
}

// ---------------------------------------------------------------- Εικονίδια γραμμής

enum class LineIcon { Qr, Card, Help, Phone, Mail, Globe, Pin, Note, Building, Plus, Close, Check }

/**
 * Εικονίδια γραμμής (outline) σε πλέγμα 24x24, ζωγραφισμένα με Canvas, ώστε να μη
 * χρειάζεται βιβλιοθήκη εικονιδίων. Παίρνουν το χρώμα του περιεχομένου από προεπιλογή.
 */
@Composable
fun LineIconView(kind: LineIcon, size: Dp = 24.dp, color: Color = LocalContentColor.current) {
    Canvas(Modifier.size(size)) {
        val k = this.size.minDimension / 24f
        val stroke = Stroke(width = 1.9f * k, cap = StrokeCap.Round, join = StrokeJoin.Round)
        // Βοηθητικά: συντεταγμένες στο πλέγμα 24x24, κλιμακωμένες με k.
        fun path(block: Path.() -> Unit) = drawPath(Path().apply(block), color, style = stroke)
        fun Path.m(x: Float, y: Float) = moveTo(x * k, y * k)
        fun Path.l(x: Float, y: Float) = lineTo(x * k, y * k)
        fun Path.c(x1: Float, y1: Float, x2: Float, y2: Float, x: Float, y: Float) =
            cubicTo(x1 * k, y1 * k, x2 * k, y2 * k, x * k, y * k)
        fun roundRect(x: Float, y: Float, w: Float, h: Float, r: Float) = drawRoundRect(
            color, topLeft = Offset(x * k, y * k), size = Size(w * k, h * k),
            cornerRadius = CornerRadius(r * k), style = stroke,
        )

        when (kind) {
            LineIcon.Qr -> {
                // Τρία τετράγωνα εντοπισμού σε περίγραμμα και ένα κομμάτι δεδομένων.
                roundRect(3f, 3f, 7f, 7f, 1f)
                roundRect(14f, 3f, 7f, 7f, 1f)
                roundRect(3f, 14f, 7f, 7f, 1f)
                path { m(14f, 14f); l(17f, 14f) }
                path { m(14f, 17f); l(14f, 21f) }
                path { m(17f, 17f); l(21f, 21f) }
            }
            LineIcon.Help -> {
                drawCircle(color, radius = 9f * k, center = Offset(12f * k, 12f * k), style = stroke)
                path { m(12f, 11f); l(12f, 16f) }
                drawCircle(color, radius = 1.1f * k, center = Offset(12f * k, 7.8f * k))
            }
            LineIcon.Card -> {
                roundRect(3f, 5f, 18f, 14f, 3f)
                drawCircle(color, radius = 2.2f * k, center = Offset(9f * k, 10.5f * k), style = stroke)
                path { m(5.5f, 16.5f); quadraticBezierTo(9f * k, 13f * k, 12.5f * k, 16.5f * k) }
                path { m(15f, 10f); l(18f, 10f) }
                path { m(15f, 14f); l(18f, 14f) }
            }
            LineIcon.Phone -> {
                roundRect(7f, 2.5f, 10f, 19f, 2.5f)
                path { m(11f, 18.5f); l(13f, 18.5f) }
            }
            LineIcon.Mail -> {
                roundRect(3f, 5f, 18f, 14f, 2.5f)
                path { m(3.8f, 7f); l(12f, 13f); l(20.2f, 7f) }
            }
            LineIcon.Globe -> {
                drawCircle(color, radius = 9f * k, center = Offset(12f * k, 12f * k), style = stroke)
                path { m(3f, 12f); l(21f, 12f) }
                drawOval(color, topLeft = Offset(8f * k, 3f * k), size = Size(8f * k, 18f * k), style = stroke)
            }
            LineIcon.Pin -> {
                path {
                    m(12f, 21f)
                    c(7f, 16f, 5f, 12.5f, 5f, 9.5f)
                    c(5f, 5.6f, 8.1f, 2.5f, 12f, 2.5f)
                    c(15.9f, 2.5f, 19f, 5.6f, 19f, 9.5f)
                    c(19f, 12.5f, 17f, 16f, 12f, 21f)
                    close()
                }
                drawCircle(color, radius = 2.5f * k, center = Offset(12f * k, 9.5f * k), style = stroke)
            }
            LineIcon.Note -> {
                roundRect(5f, 3f, 14f, 18f, 2f)
                path { m(9f, 8.5f); l(15f, 8.5f) }
                path { m(9f, 12.5f); l(15f, 12.5f) }
                path { m(9f, 16.5f); l(12.5f, 16.5f) }
            }
            LineIcon.Building -> {
                roundRect(4f, 3f, 16f, 18f, 2f)
                path { m(8f, 7.5f); l(10f, 7.5f) }
                path { m(14f, 7.5f); l(16f, 7.5f) }
                path { m(8f, 11.5f); l(10f, 11.5f) }
                path { m(14f, 11.5f); l(16f, 11.5f) }
                path { m(10f, 21f); l(10f, 16f); l(14f, 16f); l(14f, 21f) }
            }
            LineIcon.Plus -> {
                path { m(12f, 5f); l(12f, 19f) }
                path { m(5f, 12f); l(19f, 12f) }
            }
            LineIcon.Close -> {
                path { m(6.5f, 6.5f); l(17.5f, 17.5f) }
                path { m(17.5f, 6.5f); l(6.5f, 17.5f) }
            }
            LineIcon.Check -> {
                path { m(5f, 12.5f); l(10f, 17.5f); l(19f, 7f) }
            }
        }
    }
}
