package com.ak.launcher.feature.home.shared

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import com.ak.launcher.core.database.entity.HomeTileEntity
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

sealed interface HomeDropTarget {
    data class Tile(val tileId: String) : HomeDropTarget
    data object Dock : HomeDropTarget
}

@Stable
class HomeDragController {
    var draggingTile by mutableStateOf<HomeTileEntity?>(null)
        private set
    var pointerRootOffset by mutableStateOf(Offset.Zero)
        private set
    var hoveredTarget by mutableStateOf<HomeDropTarget?>(null)
        private set

    private val dropBounds = mutableStateMapOf<HomeDropTarget, Rect>()

    fun registerBounds(target: HomeDropTarget, bounds: Rect) {
        dropBounds[target] = bounds
    }

    fun unregisterBounds(target: HomeDropTarget) {
        dropBounds.remove(target)
    }

    fun startDrag(tile: HomeTileEntity, rootOffset: Offset) {
        draggingTile = tile
        pointerRootOffset = rootOffset
        updateHoveredTarget(rootOffset)
    }

    fun updateDrag(rootOffset: Offset) {
        pointerRootOffset = rootOffset
        updateHoveredTarget(rootOffset)
    }

    fun finishDrag(onDrop: (source: HomeTileEntity, target: HomeDropTarget?) -> Unit) {
        val source = draggingTile
        val target = hoveredTarget
        draggingTile = null
        hoveredTarget = null
        if (source != null) {
            onDrop(source, target)
        }
    }

    fun cancelDrag() {
        draggingTile = null
        hoveredTarget = null
    }

    private fun updateHoveredTarget(rootPos: Offset) {
        val draggingId = draggingTile?.id
        val tileHit = dropBounds.entries.firstOrNull { (target, rect) ->
            target is HomeDropTarget.Tile && target.tileId != draggingId && rect.contains(rootPos)
        }?.key
        val dockHit = dropBounds.entries.firstOrNull { (target, rect) ->
            target is HomeDropTarget.Dock && rect.contains(rootPos)
        }?.key
        hoveredTarget = tileHit ?: dockHit
    }
}

/**
 * Unified gesture modifier supporting:
 * - Immediate press feedback via [interactionSource]
 * - Clean single tap without requiring Enter/double-tap interference -> [onTap]
 * - Scroll / swipe past touch slop before long-press -> yields cleanly to parent LazyColumn / Pager
 * - Long press without drag -> [onLongPressMenu]
 * - Long press followed by movement -> drag-and-drop via [dragController]
 */
fun Modifier.homeTileGestures(
    tile: HomeTileEntity,
    dragController: HomeDragController,
    interactionSource: MutableInteractionSource,
    onTap: (HomeTileEntity) -> Unit,
    onLongPressMenu: (HomeTileEntity) -> Unit,
    onDrop: (source: HomeTileEntity, target: HomeDropTarget?) -> Unit,
): Modifier = composed {
    val currentTile by rememberUpdatedState(tile)
    val currentOnTap by rememberUpdatedState(onTap)
    val currentOnLongPress by rememberUpdatedState(onLongPressMenu)
    val currentOnDrop by rememberUpdatedState(onDrop)
    val scope = rememberCoroutineScope()
    var itemTopLeftInRoot by remember { mutableStateOf(Offset.Zero) }

    this
        .onGloballyPositioned { coords ->
            val bounds = coords.boundsInRoot()
            itemTopLeftInRoot = bounds.topLeft
            dragController.registerBounds(HomeDropTarget.Tile(currentTile.id), bounds)
        }
        .pointerInput(tile.id, interactionSource) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val press = PressInteraction.Press(down.position)
                scope.launch { interactionSource.emit(press) }

                val slop = viewConfiguration.touchSlop
                var releasedUp = false
                var cancelled = false

                val waitResult = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Main)
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change == null || change.isConsumed) {
                            cancelled = true
                            break
                        }
                        if (change.changedToUpIgnoreConsumed()) {
                            change.consume()
                            releasedUp = true
                            break
                        }
                        if ((change.position - down.position).getDistance() > slop) {
                            cancelled = true
                            break
                        }
                    }
                }

                if (releasedUp) {
                    scope.launch { interactionSource.emit(PressInteraction.Release(press)) }
                    currentOnTap(currentTile)
                    return@awaitEachGesture
                }

                if (cancelled || waitResult != null) {
                    scope.launch { interactionSource.emit(PressInteraction.Cancel(press)) }
                    return@awaitEachGesture
                }

                // Long press threshold reached without lift or scroll movement
                scope.launch { interactionSource.emit(PressInteraction.Cancel(press)) }
                var isDragging = false
                val startLocal = down.position

                try {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Main)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed || change.changedToUpIgnoreConsumed()) {
                            change.consume()
                            if (isDragging) {
                                dragController.finishDrag(currentOnDrop)
                            } else {
                                currentOnLongPress(currentTile)
                            }
                            isDragging = false
                            break
                        }

                        val dist = (change.position - startLocal).getDistance()
                        if (!isDragging && dist > slop) {
                            isDragging = true
                            dragController.startDrag(currentTile, itemTopLeftInRoot + change.position)
                        }
                        if (isDragging) {
                            change.consume()
                            dragController.updateDrag(itemTopLeftInRoot + change.position)
                        }
                    }
                } finally {
                    if (isDragging && dragController.draggingTile?.id == currentTile.id) {
                        dragController.cancelDrag()
                    }
                }
            }
        }
}
