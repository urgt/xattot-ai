package uz.gapir.app.ui.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import uz.gapir.app.ui.theme.Gapir

enum class ButtonRole { Default, Cancel, Destructive }

class AlertButton(val text: String, val role: ButtonRole = ButtonRole.Default, val onClick: () -> Unit)

/** The iOS alert: title, message and full-width buttons divided by hairlines. */
@Composable
fun Alert(title: String, message: String? = null, buttons: List<AlertButton>, onDismiss: () -> Unit) {
    val colors = Gapir.colors
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.width(280.dp).clip(RoundedCornerShape(22.dp)).background(if (colors.dark) colors.elevated else colors.grouped),
        ) {
            Column(Modifier.padding(horizontal = 18.dp, vertical = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(title, style = Gapir.type.headline, textAlign = TextAlign.Center)
                if (message != null) {
                    Text(message, style = Gapir.type.footnote, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
                }
            }
            val row = buttons.size == 2
            HorizontalDivider(thickness = 0.5.dp, color = colors.separator)
            if (row) {
                Row(Modifier.height(46.dp)) {
                    AlertAction(buttons[0], Modifier.weight(1f))
                    Box(Modifier.width(0.5.dp).height(46.dp).background(colors.separator))
                    AlertAction(buttons[1], Modifier.weight(1f))
                }
            } else {
                buttons.forEachIndexed { i, button ->
                    if (i > 0) HorizontalDivider(thickness = 0.5.dp, color = colors.separator)
                    AlertAction(button, Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun AlertAction(button: AlertButton, modifier: Modifier) {
    Box(modifier.height(46.dp).highlightable(onClick = button.onClick), contentAlignment = Alignment.Center) {
        Text(
            button.text,
            style = Gapir.type.body,
            fontWeight = if (button.role == ButtonRole.Cancel) FontWeight.SemiBold else FontWeight.Normal,
            color = if (button.role == ButtonRole.Destructive) Gapir.colors.red else Gapir.colors.tint,
        )
    }
}

/** A page sheet with a grabber; [title] is centred with an optional done button. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Sheet(
    onDismiss: () -> Unit,
    title: String? = null,
    done: String? = null,
    state: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = Gapir.colors
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = state,
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
        containerColor = colors.background,
        scrimColor = Color.Black.copy(alpha = 0.3f),
        dragHandle = {
            Box(Modifier.padding(top = 6.dp).size(36.dp, 5.dp).clip(CircleShape).background(colors.tertiaryLabel))
        },
    ) {
        if (title != null) {
            Box(Modifier.fillMaxWidth().heightIn(min = 44.dp).padding(horizontal = 8.dp)) {
                Text(title, style = Gapir.type.headline, modifier = Modifier.align(Alignment.Center))
                if (done != null) {
                    Box(Modifier.align(Alignment.CenterEnd)) { TextAction(done, onDismiss, bold = true) }
                }
            }
        }
        content()
    }
}

class MenuItem(val text: String, val icon: ImageVector? = null, val destructive: Boolean = false, val onClick: () -> Unit)

/** The iOS context menu: a rounded card of rows with icons on the right. */
@Composable
fun Menu(expanded: Boolean, onDismiss: () -> Unit, items: List<MenuItem>) {
    val colors = Gapir.colors
    DropdownMenu(
        expanded,
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(16.dp),
        containerColor = if (colors.dark) colors.elevated else colors.grouped,
        shadowElevation = 12.dp,
        offset = DpOffset((-8).dp, 0.dp),
        modifier = Modifier.width(250.dp),
    ) {
        items.forEachIndexed { i, item ->
            if (i > 0) HorizontalDivider(thickness = 0.5.dp, color = colors.separator)
            val color = if (item.destructive) colors.red else colors.label
            Row(
                Modifier
                    .fillMaxWidth()
                    .highlightable {
                        onDismiss()
                        item.onClick()
                    }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(item.text, style = Gapir.type.body, color = color, modifier = Modifier.weight(1f))
                if (item.icon != null) Icon(item.icon, null, Modifier.size(20.dp), tint = color)
            }
        }
    }
}
