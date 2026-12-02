package dev.minkoi.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.minkoi.app.coui.CouiButton
import dev.minkoi.app.coui.CouiButtonVariant
import dev.minkoi.app.coui.CouiTheme
import top.yukonga.miuix.kmp.basic.DropdownImpl
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.ListPopupColumn
import top.yukonga.miuix.kmp.basic.PopupPositionProvider
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.overlay.OverlayListPopup

/**
 * Hybrid Control:
 * - Trigger pill uses **COUI Button** (soft capsule + `couiTouchMotion` press/bounce).
 * - Expanding menu uses **real Miuix `OverlayListPopup` + `ListPopupColumn` + `DropdownImpl`**
 *   for natural, anchor-morphing adaptive spring popup animations (matching `video_20261201_213910.mp4`).
 */
@Composable
fun MiuixAdaptiveDropdownChip(
    label: String,
    icon: MinkoiIcon,
    items: List<DropdownItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
) {
    val colors = CouiTheme.colors
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        CouiButton(
            onClick = { expanded = true },
            variant = if (highlighted) CouiButtonVariant.Selected else CouiButtonVariant.Secondary,
            minHeight = 34.dp,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        ) {
            MinkoiVectorIcon(
                icon = icon,
                tint = if (highlighted) colors.primary else colors.labelSecondary,
                size = 14.dp,
            )
            Text(
                text = label,
                color = if (highlighted) colors.primary else colors.labelPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            MinkoiVectorIcon(
                icon = MinkoiIcon.ChevronDown,
                tint = colors.labelTertiary,
                size = 12.dp,
            )
        }

        OverlayListPopup(
            show = expanded,
            alignment = PopupPositionProvider.Align.End,
            onDismissRequest = { expanded = false },
            maxHeight = 320.dp,
        ) {
            ListPopupColumn {
                items.forEachIndexed { idx, item ->
                    DropdownImpl(
                        item = item,
                        optionSize = items.size,
                        isSelected = idx == selectedIndex,
                        index = idx,
                        onSelectedIndexChange = { picked ->
                            onSelect(picked)
                            expanded = false
                        },
                    )
                }
            }
        }
    }
}
