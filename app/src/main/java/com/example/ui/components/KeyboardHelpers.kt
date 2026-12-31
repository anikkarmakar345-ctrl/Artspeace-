package com.example.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.onFocusEvent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Automatically scrolls the enclosing scrollable container so the focused text input
 * (plus a small bottom breathing margin) lifts clearly above the soft keyboard.
 */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.bringIntoViewOnFocus(
    extraBottomPadding: Dp = 28.dp
): Modifier = composed {
    val requester = remember { BringIntoViewRequester() }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    var componentSize by remember { mutableStateOf(IntSize.Zero) }
    val extraBottomPx = with(density) { extraBottomPadding.toPx() }

    this
        .onSizeChanged { componentSize = it }
        .bringIntoViewRequester(requester)
        .onFocusEvent { focusState ->
            if (focusState.isFocused) {
                scope.launch {
                    // Allow the IME animation & window resize to settle before scrolling.
                    delay(200)
                    val targetRect = if (componentSize.width > 0 && componentSize.height > 0) {
                        Rect(
                            left = 0f,
                            top = 0f,
                            right = componentSize.width.toFloat(),
                            bottom = componentSize.height.toFloat() + extraBottomPx
                        )
                    } else {
                        null
                    }
                    requester.bringIntoView(targetRect)
                }
            }
        }
}
