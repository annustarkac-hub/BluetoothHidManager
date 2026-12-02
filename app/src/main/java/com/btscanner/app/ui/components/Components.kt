package com.btscanner.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.btscanner.app.bluetooth.HidConnectionState
import com.btscanner.app.ui.theme.BtTheme
import com.btscanner.app.ui.theme.Spacing

// -------------------------------------------------------------------------------------
// Modifiers
// -------------------------------------------------------------------------------------

/** 1dp hairline outline — the main separation device instead of elevation shadows. */
@Composable
fun Modifier.hairline(shape: Shape, color: Color = BtTheme.colors.hairline): Modifier =
    border(1.dp, color, shape)

/** Translucent "frosted" surface for overlays on top of the camera feed. */
@Composable
fun Modifier.glass(shape: Shape, strong: Boolean = false): Modifier =
    clip(shape)
        .background(if (strong) BtTheme.colors.glassStrong else BtTheme.colors.glass)
        .border(1.dp, BtTheme.colors.glassHairline, shape)

/** Springy press feedback (M3 Expressive). */
@Composable
fun Modifier.pressScale(interaction: MutableInteractionSource, pressedScale: Float = 0.96f): Modifier {
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) pressedScale else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "pressScale"
    )
    return graphicsLayer { scaleX = scale; scaleY = scale }
}

// -------------------------------------------------------------------------------------
// Status
// -------------------------------------------------------------------------------------

enum class StatusTone { Connected, Pending, Danger, Idle }

fun HidConnectionState.tone(): StatusTone = when (this) {
    is HidConnectionState.Connected -> StatusTone.Connected
    is HidConnectionState.Connecting,
    is HidConnectionState.Disconnecting,
    HidConnectionState.Registering,
    HidConnectionState.Ready -> StatusTone.Pending
    is HidConnectionState.Unsupported,
    HidConnectionState.MissingPermission,
    HidConnectionState.BluetoothOff -> StatusTone.Danger
    HidConnectionState.Idle -> StatusTone.Idle
}

@Composable
fun StatusTone.color(): Color = when (this) {
    StatusTone.Connected -> BtTheme.colors.connected
    StatusTone.Pending -> BtTheme.colors.pending
    StatusTone.Danger -> BtTheme.colors.danger
    StatusTone.Idle -> BtTheme.colors.idle
}

/** Status dot; when [pulsing] a soft halo breathes around it. */
@Composable
fun StatusDot(color: Color, pulsing: Boolean, modifier: Modifier = Modifier, size: Dp = 10.dp) {
    val animated by animateColorAsState(color, tween(400), label = "dotColor")
    val transition = rememberInfiniteTransition(label = "halo")
    val halo by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1600)),
        label = "haloProgress"
    )
    Box(
        modifier
            .size(size)
            .drawBehind {
                if (pulsing) {
                    val r = this.size.minDimension / 2
                    drawCircle(animated.copy(alpha = 0.45f * (1f - halo)), radius = r * (1f + 1.4f * halo))
                }
                drawCircle(animated)
            }
    )
}

// -------------------------------------------------------------------------------------
// Layout building blocks
// -------------------------------------------------------------------------------------

/** Large, left-aligned screen title that sits under the status bar (edge-to-edge). */
@Composable
fun ScreenHeader(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    /** Pass 0.dp when the parent (e.g. a LazyColumn) already applies the screen gutter. */
    horizontalPadding: Dp = Spacing.gutter,
    actions: @Composable RowScope.() -> Unit = {}
) {
    Row(
        modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = horizontalPadding, end = horizontalPadding, top = Spacing.xl, bottom = Spacing.md),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface)
            if (subtitle != null) {
                Spacer(Modifier.height(Spacing.xxs))
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        actions()
    }
}

/** Small all-caps label above a group of cards. */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(start = Spacing.xs, bottom = Spacing.sm)
    )
}

/** Flat card: container-low fill + hairline outline, large corner radius. */
@Composable
fun SectionCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    borderColor: Color = BtTheme.colors.hairline,
    contentPadding: PaddingValues = PaddingValues(Spacing.lg),
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = MaterialTheme.shapes.large
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(containerColor)
            .border(1.dp, borderColor, shape)
            .padding(contentPadding),
        content = content
    )
}

/** Rounded square holding an icon — list leading element. */
@Composable
fun IconTile(
    icon: BtIcon,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    container: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    size: Dp = 40.dp
) {
    Box(
        modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.32f))
            .background(container),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon.vector, contentDescription = null, tint = tint, modifier = Modifier.size(size * 0.55f))
    }
}

// -------------------------------------------------------------------------------------
// Buttons
// -------------------------------------------------------------------------------------

private val ButtonHeight = 56.dp

@Composable
private fun ButtonContent(text: String, icon: BtIcon?) {
    if (icon != null) {
        Icon(icon.vector, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(Spacing.sm))
    }
    Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelLarge)
}

@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: BtIcon? = null, enabled: Boolean = true) {
    val interaction = remember { MutableInteractionSource() }
    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interaction,
        shape = CircleShape,
        contentPadding = PaddingValues(horizontal = Spacing.xxl),
        modifier = modifier.height(ButtonHeight).pressScale(interaction)
    ) { ButtonContent(text, icon) }
}

@Composable
fun TonalButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: BtIcon? = null, enabled: Boolean = true) {
    val interaction = remember { MutableInteractionSource() }
    FilledTonalButton(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interaction,
        shape = CircleShape,
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        contentPadding = PaddingValues(horizontal = Spacing.xxl),
        modifier = modifier.height(ButtonHeight).pressScale(interaction)
    ) { ButtonContent(text, icon) }
}

@Composable
fun GhostButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: BtIcon? = null, enabled: Boolean = true) {
    val interaction = remember { MutableInteractionSource() }
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interaction,
        shape = CircleShape,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        contentPadding = PaddingValues(horizontal = Spacing.lg),
        modifier = modifier.height(40.dp).pressScale(interaction)
    ) {
        if (icon != null) {
            Icon(icon.vector, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(Spacing.xs))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}

/** Circular glass icon button for camera overlays. */
@Composable
fun GlassIconButton(
    icon: BtIcon,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    active: Boolean = false,
    size: Dp = 48.dp
) {
    val interaction = remember { MutableInteractionSource() }
    val tint by animateColorAsState(
        when {
            !enabled -> Color.White.copy(alpha = 0.35f)
            active -> BtTheme.colors.connected
            else -> Color.White
        },
        label = "glassTint"
    )
    Box(
        modifier
            .size(size)
            .pressScale(interaction, 0.9f)
            .glass(CircleShape)
            .clickable(
                interactionSource = interaction,
                indication = androidx.compose.material3.ripple(bounded = true),
                enabled = enabled,
                role = Role.Button,
                onClickLabel = contentDescription,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon.vector, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(22.dp))
    }
}

// -------------------------------------------------------------------------------------
// Segmented toggle with spring-animated indicator
// -------------------------------------------------------------------------------------

@Composable
fun SegmentedToggle(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    glass: Boolean = false,
    height: Dp = 44.dp
) {
    val shape = CircleShape
    val container = if (glass) Modifier.glass(shape) else Modifier
        .clip(shape)
        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
        .border(1.dp, BtTheme.colors.hairline, shape)
    BoxWithConstraints(modifier.height(height).then(container).padding(Spacing.xs)) {
        val segment = maxWidth / options.size
        val offset by animateDpAsState(
            segment * selectedIndex,
            spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMediumLow),
            label = "segmentOffset"
        )
        Box(
            Modifier
                .offset { IntOffset(offset.roundToPx(), 0) } // layout-phase only: no recomposition per frame
                .width(segment)
                .fillMaxHeight()
                .clip(shape)
                .background(MaterialTheme.colorScheme.primary)
        )
        Row(Modifier.fillMaxWidth().fillMaxHeight(), horizontalArrangement = Arrangement.SpaceEvenly) {
            options.forEachIndexed { i, label ->
                val selected = i == selectedIndex
                val color by animateColorAsState(
                    if (selected) MaterialTheme.colorScheme.onPrimary
                    else if (glass) Color.White.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant,
                    label = "segmentText"
                )
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(shape)
                        .clickable(role = Role.Tab) { onSelect(i) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(label, color = color, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                }
            }
        }
    }
}
