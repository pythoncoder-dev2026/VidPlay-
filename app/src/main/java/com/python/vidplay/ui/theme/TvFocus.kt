package com.python.vidplay.ui.theme

import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/**
 * Adds a crisp D-pad / TV remote focus outline around interactive rows and controls.
 */
@Composable
fun Modifier.tvFocusHighlight(
    shape: Shape = RectangleShape,
    focusColor: Color = MaterialTheme.colorScheme.primary
): Modifier {
    var focused by remember { mutableStateOf(false) }
    return this
        .onFocusChanged { focused = it.isFocused || it.hasFocus }
        .border(
            width = if (focused) 2.dp else 0.dp,
            color = if (focused) focusColor else Color.Transparent,
            shape = shape
        )
        .focusable()
}
