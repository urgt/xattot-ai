package uz.gapir.app.ui.kit

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.annotation.StringRes
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import uz.gapir.app.ui.AppIcons
import uz.gapir.app.ui.theme.Gapir

private val BarHeight = 44.dp
private val Corner = 20.dp

/** "‹ Back" in the navigation bar. */
@Composable
fun BackAction(label: String, onClick: () -> Unit) {
    Row(
        Modifier.pressable(onClick = onClick).padding(end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(AppIcons.ChevronLeft, null, Modifier.size(24.dp), tint = Gapir.colors.tint)
        Text(label, style = Gapir.type.body, color = Gapir.colors.tint, maxLines = 1)
    }
}

/**
 * A screen with an iOS navigation bar and a large title that scrolls away; once it has, the
 * bar shows the title small and centred over a translucent background.
 */
@Composable
fun LargeTitleScreen(
    title: String,
    modifier: Modifier = Modifier,
    leading: @Composable RowScope.() -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    state: LazyListState = rememberLazyListState(),
    bottomPadding: Dp = 0.dp,
    overlay: @Composable BoxScope.() -> Unit = {},
    content: LazyListScope.() -> Unit,
) {
    val colors = Gapir.colors
    val collapsed by remember(state) {
        derivedStateOf { state.firstVisibleItemIndex > 0 || state.firstVisibleItemScrollOffset > 40 }
    }
    val barAlpha by animateFloatAsState(if (collapsed) 1f else 0f, label = "bar")
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + BarHeight
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + bottomPadding

    Box(modifier.fillMaxSize().background(colors.background)) {
        LazyColumn(Modifier.fillMaxSize(), state = state, contentPadding = PaddingValues(top = top, bottom = bottom + 24.dp)) {
            item(key = "large-title") {
                Text(
                    title,
                    style = Gapir.type.largeTitle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 2.dp, bottom = 8.dp),
                )
            }
            content()
        }
        NavigationBar(barAlpha, leading, actions) {
            Text(
                title,
                style = Gapir.type.headline,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.graphicsLayer { alpha = barAlpha },
            )
        }
        overlay()
    }
}

@Composable
fun NavigationBar(
    backgroundAlpha: Float,
    leading: @Composable RowScope.() -> Unit,
    actions: @Composable RowScope.() -> Unit,
    title: @Composable () -> Unit,
) {
    val colors = Gapir.colors
    val separator = colors.separator
    val hairline = with(LocalDensity.current) { 0.5.dp.toPx() }
    Box(
        Modifier
            .fillMaxWidth()
            .background(colors.bar.copy(alpha = colors.bar.alpha * backgroundAlpha))
            .drawBehind {
                drawLine(separator.copy(alpha = separator.alpha * backgroundAlpha), Offset(0f, size.height), Offset(size.width, size.height), hairline)
            }
            .statusBarsPadding()
            .height(BarHeight),
    ) {
        Row(Modifier.align(Alignment.CenterStart).padding(start = 8.dp), verticalAlignment = Alignment.CenterVertically, content = leading)
        Box(Modifier.align(Alignment.Center).padding(horizontal = 96.dp)) { title() }
        Row(Modifier.align(Alignment.CenterEnd).padding(end = 6.dp), verticalAlignment = Alignment.CenterVertically, content = actions)
    }
}

fun LazyListScope.sectionHeader(text: String, key: Any = "header-$text") {
    item(key = key) { SectionHeaderText(text) }
}

@Composable
private fun SectionHeaderText(text: String) {
    Text(
        text,
        style = Gapir.type.footnote,
        color = Gapir.colors.secondaryLabel,
        modifier = Modifier.padding(start = 36.dp, end = 36.dp, top = 22.dp, bottom = 7.dp),
    )
}

fun LazyListScope.sectionHeader(@StringRes text: Int) {
    item(key = "header-$text") { SectionHeaderText(stringResource(text)) }
}

fun LazyListScope.sectionFooter(@StringRes text: Int) {
    item(key = "footer-$text") { SectionFooterText(stringResource(text)) }
}

fun LazyListScope.sectionFooter(text: String, key: Any = "footer-$text") {
    item(key = key) { SectionFooterText(text) }
}

@Composable
private fun SectionFooterText(text: String) {
    Text(
        text,
        style = Gapir.type.footnote,
        color = Gapir.colors.secondaryLabel,
        modifier = Modifier.padding(start = 36.dp, end = 36.dp, top = 7.dp),
    )
}

/** An inset grouped list section: rows on a rounded card, divided by hairlines. */
fun <T> LazyListScope.group(
    items: List<T>,
    key: (T) -> Any,
    separatorInset: Dp = 16.dp,
    row: @Composable LazyItemScope.(T) -> Unit,
) {
    itemsIndexed(items, key = { _, item -> key(item) }) { index, item ->
        GroupRow(index == 0, index == items.lastIndex, separatorInset, Modifier.animateItem()) { row(item) }
    }
}

/** One card with rows, outside of a lazy list. */
@Composable
fun Group(modifier: Modifier = Modifier, rows: List<@Composable () -> Unit>, separatorInset: Dp = 16.dp) {
    Column(modifier) {
        rows.forEachIndexed { index, row -> GroupRow(index == 0, index == rows.lastIndex, separatorInset, Modifier) { row() } }
    }
}

@Composable
private fun GroupRow(first: Boolean, last: Boolean, separatorInset: Dp, modifier: Modifier, content: @Composable () -> Unit) {
    val colors = Gapir.colors
    val shape = RoundedCornerShape(
        topStart = if (first) Corner else 0.dp,
        topEnd = if (first) Corner else 0.dp,
        bottomStart = if (last) Corner else 0.dp,
        bottomEnd = if (last) Corner else 0.dp,
    )
    val separator = colors.separator
    val inset = with(LocalDensity.current) { separatorInset.toPx() }
    val hairline = with(LocalDensity.current) { 0.5.dp.toPx() }
    Box(
        modifier
            .padding(horizontal = 16.dp)
            .clip(shape)
            .background(colors.grouped)
            .drawWithSeparator(!first, separator, inset, hairline),
    ) { content() }
}

private fun Modifier.drawWithSeparator(enabled: Boolean, color: Color, inset: Float, hairline: Float) =
    if (!enabled) {
        this
    } else {
        drawBehind { drawLine(color, Offset(inset, hairline / 2), Offset(size.width, hairline / 2), hairline) }
    }

/** A row of a grouped list. */
@Composable
fun Cell(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    titleColor: Color = Gapir.colors.label,
    titleLines: Int = 1,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.highlightable(onClick = onClick) else Modifier)
            .heightIn(min = 48.dp)
            .padding(start = 16.dp, end = 14.dp, top = 9.dp, bottom = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        leading?.invoke()
        Column(Modifier.weight(1f)) {
            Text(title, style = Gapir.type.body, color = titleColor, maxLines = titleLines, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) {
                Text(subtitle, style = Gapir.type.subheadline, color = Gapir.colors.secondaryLabel, modifier = Modifier.padding(top = 1.dp))
            }
        }
        trailing?.invoke(this)
    }
}

@Composable
fun Chevron() {
    Icon(AppIcons.ChevronRight, null, Modifier.size(15.dp), tint = Gapir.colors.tertiaryLabel)
}

@Composable
fun Checkmark(visible: Boolean) {
    Box(Modifier.size(20.dp)) {
        if (visible) Icon(AppIcons.Check, null, Modifier.size(20.dp), tint = Gapir.colors.tint)
    }
}

@Composable
fun ValueText(text: String) {
    Text(text, style = Gapir.type.body, color = Gapir.colors.secondaryLabel, maxLines = 1)
}

/** A centred empty state. */
@Composable
fun EmptyState(icon: ImageVector, title: String, text: String, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = 40.dp, vertical = 64.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, null, Modifier.size(52.dp), tint = Gapir.colors.tertiaryLabel)
        Spacer(Modifier.height(14.dp))
        Text(title, style = Gapir.type.title3, textAlign = TextAlign.Center)
        Text(
            text,
            style = Gapir.type.subheadline,
            color = Gapir.colors.secondaryLabel,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}
