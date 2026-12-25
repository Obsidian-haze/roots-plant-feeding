package com.obsidianhaze.roots

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

internal object RootsGlass {
    val Milk = Color(0xFFF8F6F8)
    val Pearl = Color(0xFFE8E6EC)
    val Graphite = Color(0xFF29262C)
    val Lavender = Color(0xFFA88BFF)
    val Violet = Color(0xFF885CF6)
    val Mint = Color(0xFF7FFFD4)
    val Stroke = Color.White
}

@Composable
internal fun GlassBackdrop(dark: Boolean, modifier: Modifier = Modifier) {
    Box(modifier) {
        Image(
            painter = painterResource(R.drawable.roots_foliage_blur),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    if (dark) {
                        listOf(
                            Color(0xFF242127).copy(alpha = 0.42f),
                            Color(0xFF3A333B).copy(alpha = 0.18f),
                            Color(0xFF221F27).copy(alpha = 0.48f)
                        )
                    } else {
                        listOf(
                            Color(0xFFE7DDE3).copy(alpha = 0.48f),
                            Color(0xFFF0E8ED).copy(alpha = 0.42f),
                            Color(0xFFE1D7DF).copy(alpha = 0.50f)
                        )
                    }
                )
            )
        )
        GlassGlow(
            Modifier.align(Alignment.TopEnd).offset(x = 60.dp, y = (-40).dp).size(240.dp),
            RootsGlass.Lavender
        )
        GlassGlow(
            Modifier.align(Alignment.BottomStart).offset(x = (-70).dp, y = 60.dp).size(250.dp),
            RootsGlass.Mint
        )
    }
}

internal fun rootsGlassColorScheme(dark: Boolean) = if (dark) {
    darkColorScheme(
        primary = RootsGlass.Lavender,
        onPrimary = Color.White,
        primaryContainer = Color(0xFF71589A),
        onPrimaryContainer = RootsGlass.Milk,
        secondary = RootsGlass.Mint,
        onSecondary = RootsGlass.Graphite,
        secondaryContainer = Color(0xFF55505D),
        onSecondaryContainer = RootsGlass.Milk,
        tertiary = Color(0xFFC5B6D9),
        background = Color(0xFF3D3940),
        surface = Color(0xFF514A52),
        surfaceVariant = Color(0xFF635B64),
        onSurface = RootsGlass.Milk,
        onSurfaceVariant = Color(0xFFE5DFE7),
        onBackground = RootsGlass.Milk,
        outline = RootsGlass.Pearl.copy(alpha = 0.42f),
        outlineVariant = RootsGlass.Pearl.copy(alpha = 0.22f)
    )
} else {
    lightColorScheme(
        primary = Color(0xFF8054D8),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFBBA0F5),
        onPrimaryContainer = Color(0xFF2C1E43),
        secondary = Color(0xFF54BFC1),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFB8E3E5),
        onSecondaryContainer = Color(0xFF173D42),
        tertiary = Color(0xFF746477),
        background = Color(0xFF716970),
        surface = Color(0xFFE9E1E4),
        surfaceVariant = Color(0xFFD7CED4),
        onSurface = Color(0xFF27232A),
        onSurfaceVariant = Color(0xFF514A54),
        onBackground = RootsGlass.Milk,
        outline = Color.White.copy(alpha = 0.55f),
        outlineVariant = Color.White.copy(alpha = 0.35f)
    )
}

@Composable
internal fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(26.dp),
    emphasized: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val dark = MaterialTheme.colorScheme.onSurface.luminance() > 0.5f
    val base = if (dark) Color(0xFFEEEAF2) else Color.White
    val fillAlpha = if (dark) 0.13f else 0.34f
    val rimAlpha = if (dark) 0.32f else 0.64f
    val glow = if (emphasized) RootsGlass.Lavender else RootsGlass.Mint
    Box(
        modifier
            .shadow(
                elevation = if (emphasized) 22.dp else 14.dp,
                shape = shape,
                clip = false,
                ambientColor = glow.copy(alpha = 0.20f),
                spotColor = Color(0xFF17121D).copy(alpha = 0.16f)
            )
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        base.copy(alpha = fillAlpha + 0.10f),
                        base.copy(alpha = fillAlpha * 0.72f),
                        base.copy(alpha = fillAlpha + 0.04f)
                    )
                )
            )
            .background(
                Brush.radialGradient(
                    colors = listOf(glow.copy(alpha = if (emphasized) 0.20f else 0.07f), Color.Transparent),
                    radius = 460f
                )
            )
            .border(
                BorderStroke(
                    1.dp,
                    Brush.linearGradient(
                        listOf(
                            RootsGlass.Stroke.copy(alpha = rimAlpha),
                            RootsGlass.Stroke.copy(alpha = rimAlpha * 0.48f),
                            glow.copy(alpha = if (emphasized) 0.62f else 0.26f)
                        )
                    )
                ),
                shape
            ),
        content = content
    )
}

@Composable
internal fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(26.dp),
    emphasized: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    GlassSurface(modifier, shape, emphasized) {
        Column(Modifier.fillMaxWidth(), content = content)
    }
}

@Composable
internal fun GlassImageCard(
    image: Int,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(30.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    Box(modifier) {
        Image(
            painter = painterResource(image),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize().clip(shape)
        )
        Box(
            Modifier.matchParentSize().clip(shape).background(
                Brush.verticalGradient(
                    listOf(Color.Black.copy(alpha = 0.12f), Color(0xFF211B29).copy(alpha = 0.38f))
                )
            )
        )
        GlassSurface(
            modifier = Modifier.matchParentSize().then(
                if (onClick == null) Modifier else Modifier.clickable(onClick = onClick)
            ),
            shape = shape,
            emphasized = true,
            content = content
        )
    }
}

@Composable
internal fun GlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    primary: Boolean = true,
    minHeight: Dp = 46.dp,
    shape: Shape = RoundedCornerShape(24.dp),
    content: @Composable RowScope.() -> Unit
) {
    val brush = if (primary) {
        Brush.horizontalGradient(listOf(RootsGlass.Lavender, RootsGlass.Violet, RootsGlass.Mint.copy(alpha = 0.92f)))
    } else {
        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.28f), Color.White.copy(alpha = 0.12f)))
    }
    Row(
        modifier
            .defaultMinSize(minHeight = minHeight)
            .alpha(if (enabled) 1f else 0.55f)
            .shadow(if (primary) 14.dp else 6.dp, shape, ambientColor = RootsGlass.Violet.copy(alpha = 0.30f))
            .clip(shape)
            .background(brush)
            .border(1.dp, Color.White.copy(alpha = if (primary) 0.60f else 0.38f), shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        CompositionLocalProvider(
            androidx.compose.material3.LocalContentColor provides
                if (primary) Color.White else MaterialTheme.colorScheme.onSurface,
            content = { content() }
        )
    }
}

@Composable
internal fun GlassOutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(24.dp),
    content: @Composable RowScope.() -> Unit
) {
    GlassButton(onClick, modifier, enabled, primary = false, shape = shape, content = content)
}

@Composable
internal fun GlassTextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit
) {
    Row(
        modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        content = content
    )
}

@Composable
internal fun GlassInput(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: (@Composable () -> Unit)? = null,
    singleLine: Boolean = false,
    minLines: Int = 1,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default
) {
    GlassSurface(
        modifier = modifier.defaultMinSize(minHeight = if (singleLine) 54.dp else 74.dp),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 10.dp)) {
            if (label != null) {
                Box(Modifier.padding(bottom = 3.dp)) {
                    CompositionLocalProvider(
                        androidx.compose.material3.LocalContentColor provides MaterialTheme.colorScheme.onSurfaceVariant
                    ) {
                        androidx.compose.material3.ProvideTextStyle(
                            MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium, fontFamily = FontFamily.SansSerif),
                            content = label
                        )
                    }
                }
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.fillMaxWidth(),
                textStyle = TextStyle(
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 15.sp,
                    fontFamily = FontFamily.SansSerif
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                singleLine = singleLine,
                minLines = minLines,
                keyboardOptions = keyboardOptions
            )
        }
    }
}

@Composable
internal fun GlassChip(label: String, selected: Boolean, onClick: () -> Unit) {
    GlassButton(
        onClick = onClick,
        primary = selected,
        minHeight = 38.dp,
        shape = RoundedCornerShape(18.dp)
    ) {
        Text(
            label,
            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
            fontSize = 13.sp,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
internal fun GlassDialog(
    onDismissRequest: () -> Unit,
    title: @Composable () -> Unit,
    text: @Composable () -> Unit,
    confirmButton: @Composable RowScope.() -> Unit,
    dismissButton: (@Composable RowScope.() -> Unit)? = null
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        GlassSurface(
            modifier = Modifier.fillMaxWidth(0.92f).heightIn(max = 720.dp),
            shape = RoundedCornerShape(30.dp),
            emphasized = true
        ) {
            Column(Modifier.fillMaxWidth().padding(20.dp)) {
                Box(Modifier.padding(bottom = 12.dp)) { title() }
                Box(Modifier.heightIn(max = 560.dp)) { text() }
                Row(
                    Modifier.fillMaxWidth().padding(top = 14.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    dismissButton?.invoke(this)
                    confirmButton()
                }
            }
        }
    }
}

@Composable
internal fun GlassSelectMenu(
    value: String,
    options: List<String>,
    modifier: Modifier = Modifier,
    label: String,
    onSelect: (String) -> Unit
) {
    val expanded = remember { mutableStateOf(false) }
    GlassSurface(modifier, shape = RoundedCornerShape(20.dp)) {
        Column(
            Modifier.fillMaxWidth().clickable { expanded.value = true }.padding(horizontal = 15.dp, vertical = 11.dp)
        ) {
            Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, color = MaterialTheme.colorScheme.onSurface)
        }
    }
    if (expanded.value) {
        Dialog(onDismissRequest = { expanded.value = false }) {
            GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp), emphasized = true) {
                Column(
                    Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState()).padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    options.forEach { option ->
                        GlassButton(
                            onClick = { onSelect(option); expanded.value = false },
                            modifier = Modifier.fillMaxWidth(),
                            primary = option == value,
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            Text(
                                option,
                                color = if (option == value) Color.White else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun GlassIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    GlassSurface(modifier.size(46.dp), CircleShape) {
        Box(
            Modifier.fillMaxSize().clickable(onClick = onClick).padding(10.dp),
            contentAlignment = Alignment.Center
        ) {
            content()
        }
    }
}

@Composable
internal fun GlassToggle(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val track = if (checked) RootsGlass.Violet.copy(alpha = 0.72f) else Color.White.copy(alpha = 0.20f)
    Box(
        Modifier.size(width = 54.dp, height = 32.dp)
            .clip(CircleShape)
            .background(track)
            .border(1.dp, Color.White.copy(alpha = 0.58f), CircleShape)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange),
        contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        Box(
            Modifier.padding(horizontal = 3.dp).size(25.dp)
                .shadow(5.dp, CircleShape, ambientColor = RootsGlass.Lavender.copy(alpha = 0.28f))
                .background(Color(0xFFF8F6FA), CircleShape)
        )
    }
}

@Composable
internal fun GlassProgress(progress: Float, modifier: Modifier = Modifier) {
    val fraction = progress.coerceIn(0f, 1f)
    Box(modifier.heightIn(min = 8.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.25f))) {
        Box(
            Modifier.fillMaxHeight().fillMaxWidth(fraction).background(
                Brush.horizontalGradient(listOf(RootsGlass.Lavender, RootsGlass.Mint)),
                CircleShape
            )
        )
    }
}

@Composable
internal fun GlassGlow(modifier: Modifier = Modifier, color: Color = RootsGlass.Lavender) {
    Box(
        modifier.background(
            Brush.radialGradient(listOf(color.copy(alpha = 0.36f), color.copy(alpha = 0.10f), Color.Transparent)),
            CircleShape
        )
    )
}

internal data class GlassNavItem(val title: String, val symbol: String)

@Composable
internal fun GlassNavigationBar(
    items: List<GlassNavItem>,
    selected: String,
    onSelect: (String) -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassSurface(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(34.dp),
        emphasized = true
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 7.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEachIndexed { index, item ->
                if (index == 2) {
                    GlassButton(onClick = onAdd, shape = CircleShape, modifier = Modifier.padding(horizontal = 3.dp)) {
                        Text("+", color = Color.White, fontSize = 25.sp, lineHeight = 25.sp)
                    }
                }
                val isSelected = item.title == selected
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(22.dp)).clickable { onSelect(item.title) }
                        .padding(horizontal = 2.dp, vertical = 5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Text(
                        item.symbol,
                        fontSize = 19.sp,
                        color = if (isSelected) RootsGlass.Lavender else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        item.title,
                        maxLines = 1,
                        fontSize = 9.sp,
                        color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
