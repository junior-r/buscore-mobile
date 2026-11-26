package dev.juniorz.buscore.core.designsystem

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class Tone { Neutral, Accent, Success, Warn, Danger, Info }

@Composable
private fun Tone.colors(): Pair<Color, Color> {
    val s = BusCore.status
    val c = MaterialTheme.colorScheme
    return when (this) {
        Tone.Neutral -> c.surfaceVariant to c.onSurfaceVariant
        Tone.Accent -> c.primaryContainer to c.onPrimaryContainer
        Tone.Success -> s.successSoft to s.success
        Tone.Warn -> s.warnSoft to s.warn
        Tone.Danger -> s.dangerSoft to s.danger
        Tone.Info -> s.infoSoft to s.info
    }
}

/** Press feedback for tappable surfaces: sinks to 98 % with a quick spring (motion tokens). */
@Composable
fun Modifier.pressScale(interaction: MutableInteractionSource): Modifier {
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.98f else 1f, spring(stiffness = 800f), label = "press")
    return this.scale(scale)
}

/** Outlined surface card. With `onClick` the whole card is tappable and presses in. */
@Composable
fun BcCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    highlighted: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val border =
        BorderStroke(
            if (highlighted) 1.5.dp else 1.dp,
            if (highlighted) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant,
        )
    val base = if (onClick != null) modifier.pressScale(interaction) else modifier
    Surface(
        modifier = base,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = border,
    ) {
        Column(
            modifier =
                (
                    if (onClick !=
                        null
                    ) {
                        Modifier.clickable(interaction, indication = androidx.compose.material3.ripple(), onClick = onClick)
                    } else {
                        Modifier
                    }
                ).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content,
        )
    }
}

/** Small status pill; `pulse` animates the dot for work in progress. */
@Composable
fun StatusPill(
    text: String,
    tone: Tone = Tone.Neutral,
    pulse: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val (bg, fg) = tone.colors()
    val alpha =
        if (pulse) {
            val t = rememberInfiniteTransition(label = "pill")
            t.animateFloat(1f, 0.3f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "dot").value
        } else {
            1f
        }
    Row(
        modifier.clip(CircleShape).background(bg).padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            Modifier
                .size(6.dp)
                .alpha(alpha)
                .clip(CircleShape)
                .background(fg),
        )
        Text(text, style = MaterialTheme.typography.labelMedium, color = fg, maxLines = 1)
    }
}

/** Rounded square holding an icon in a tone (lists, quick actions, empty states). */
@Composable
fun IconBadge(
    icon: ImageVector,
    tone: Tone = Tone.Accent,
    size: Dp = 44.dp,
) {
    val (bg, fg) = tone.colors()
    Box(Modifier.size(size).clip(MaterialTheme.shapes.small).background(bg), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(size * 0.48f))
    }
}

/** Screen title with an optional eyebrow and trailing actions. */
@Composable
fun ScreenHeader(
    title: String,
    modifier: Modifier = Modifier,
    eyebrow: String? = null,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 20.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            eyebrow?.let { Text(it.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary) }
            Text(title, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
            subtitle?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        actions()
    }
}

@Composable
fun SectionHeader(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 8.dp),
    )
}

/** Inline message with an icon; `Warn` is for normal waiting, `Danger` for real failures. */
@Composable
fun Notice(
    text: String,
    modifier: Modifier = Modifier,
    tone: Tone = Tone.Info,
    action: (@Composable () -> Unit)? = null,
) {
    val (bg, fg) = tone.colors()
    val icon =
        when (tone) {
            Tone.Success -> BcIcons.CheckCircle
            Tone.Warn -> BcIcons.Warning
            Tone.Danger -> BcIcons.Error
            else -> BcIcons.Info
        }
    Row(
        modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .background(bg)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(18.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
        action?.invoke()
    }
}

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    body: String? = null,
    action: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier.size(64.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(28.dp))
        }
        Spacer(Modifier.size(4.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        body?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        action?.invoke()
    }
}

/** BusCore mark: a chip with bus traces on the teal → fresh gradient (same as the web logo). */
@Composable
fun BrandMark(
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
) {
    val from = MaterialTheme.colorScheme.primary
    val to = BusCore.status.fresh
    val ink = MaterialTheme.colorScheme.onPrimary
    Canvas(modifier.size(size)) {
        val u = this.size.width / 32f
        drawRoundRect(Brush.linearGradient(listOf(from, to)), cornerRadius = CornerRadius(9 * u))
        val stroke = Stroke(width = 2 * u, cap = StrokeCap.Round)
        drawRoundRect(
            ink,
            topLeft = Offset(10 * u, 10 * u),
            size = Size(12 * u, 12 * u),
            cornerRadius = CornerRadius(2.5f * u),
            style = stroke,
        )
        listOf(
            Offset(4f, 13f) to Offset(10f, 13f),
            Offset(4f, 19f) to Offset(10f, 19f),
            Offset(22f, 13f) to Offset(28f, 13f),
            Offset(22f, 19f) to Offset(28f, 19f),
            Offset(13f, 4f) to Offset(13f, 10f),
            Offset(19f, 22f) to Offset(19f, 28f),
        ).forEach { (a, b) -> drawLine(ink, a * u, b * u, strokeWidth = 2 * u, cap = StrokeCap.Round) }
        drawCircle(ink, radius = 1.8f * u, center = Offset(16 * u, 16 * u))
    }
}

/** Thin rounded progress bar on the teal → fresh gradient. */
@Composable
fun GradientProgress(
    progress: Float,
    modifier: Modifier = Modifier,
) {
    val p by animateFloatAsState(progress.coerceIn(0f, 1f), tween(300), label = "progress")
    val from = MaterialTheme.colorScheme.primary
    val to = BusCore.status.fresh
    Box(
        modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
    ) {
        Box(
            Modifier
                .fillMaxWidth(p)
                .height(8.dp)
                .clip(CircleShape)
                .background(Brush.horizontalGradient(listOf(from, to))),
        )
    }
}

/** Pull down to refresh, the gesture people expect on phones. Wraps Material 3's PullToRefreshBox. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BcRefreshBox(
    refreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    PullToRefreshBox(isRefreshing = refreshing, onRefresh = onRefresh, modifier = modifier) { content() }
}

/** Two-line list row inside a card: leading badge, title/subtitle, trailing slot, chevron. */
@Composable
fun BcListRow(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    tone: Tone = Tone.Accent,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    BcCard(modifier.fillMaxWidth(), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            icon?.let { IconBadge(it, tone) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 2)
                subtitle?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                    )
                }
                trailing?.invoke()
            }
            Icon(
                BcIcons.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
