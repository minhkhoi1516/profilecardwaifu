package dev.minkoi.app.miuix

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import top.yukonga.miuix.kmp.basic.Switch

/**
 * Pure Miuix toggle switch wrapper enforcing a web pointer hand cursor when enabled.
 */
@Composable
fun MinkoiMiuixSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier.then(
            if (enabled) Modifier.pointerHoverIcon(PointerIcon.Hand) else Modifier,
        ),
        enabled = enabled,
    )
}
