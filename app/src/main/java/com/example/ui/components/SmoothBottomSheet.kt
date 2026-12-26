package com.example.ui.components

import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp

object TintaSheetDefaults {
    private const val MaxHeightFraction = 0.86f

    @Composable
    fun maxHeight(): Dp {
        val containerHeight = LocalWindowInfo.current.containerSize.height
        return with(LocalDensity.current) { containerHeight.toDp() * MaxHeightFraction }
    }
}

/**
 * Consumes leftover upward scroll and fling deltas after inner scrollable content reaches
 * its boundary so ModalBottomSheet never stretches, bounces, or jitters upward past its
 * Expanded anchor while still letting downward drags dismiss smoothly.
 */
private class SheetUpwardScrollGuard : NestedScrollConnection {
    override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource,
    ): Offset = if (available.y < 0f) Offset(0f, available.y) else Offset.Zero

    override suspend fun onPostFling(
        consumed: Velocity,
        available: Velocity,
    ): Velocity = if (available.y < 0f) Velocity(0f, available.y) else Velocity.Zero
}

/**
 * App-wide stable ModalBottomSheet wrapper that eliminates vertical touch jitter by:
 * 1. Zeroing ModalBottomSheet's default contentWindowInsets and applying navigation-bar
 *    (and optional IME) padding exactly once outside any scrollable child.
 * 2. Disabling platform stretch overscroll inside the sheet (which fights AnchoredDraggable).
 * 3. Guarding against leftover upward nested-scroll/fling bounce.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TintaModalBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    useImePadding: Boolean = false,
    maxHeight: Dp? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scrollGuard = remember { SheetUpwardScrollGuard() }
    val resolvedMaxHeight = maxHeight ?: TintaSheetDefaults.maxHeight()

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
    ) {
        val insetModifier = if (useImePadding) {
            Modifier.windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
        } else {
            Modifier.navigationBarsPadding()
        }

        CompositionLocalProvider(LocalOverscrollFactory provides null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = resolvedMaxHeight)
                    .then(insetModifier)
                    .nestedScroll(scrollGuard),
                content = content,
            )
        }
    }
}
