package com.ak.launcher.feature.home.shared

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import com.ak.launcher.core.database.entity.HomeTileEntity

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
 * - Clean tap without movement -> [onTap]
 * - Scroll / swipe before long-press -> yielded to parent scroll/pager/swipe containers
 * - Long press without drag -> [onLongPressMenu]
 * - Long press followed by movement -> drag-and-drop via [dragController]
 */
fun Modifier.homeTileGestures(
    tile: HomeTileEntity,
    dragController: HomeDragController,
    onTap: (HomeTileEntity) -> Unit,
    onLongPressMenu: (HomeTileEntity) -> Unit,
    onDrop: (source: HomeTileEntity, target: HomeDropTarget?) -> Unit,
): Modifier {
    var itemTopLeftInRoot = Offset.Zero
    return this
        .onGloballyPositioned { coords ->
            val bounds = coords.boundsInRoot()
            itemTopLeftInRoot = bounds.topLeft
            dragController.registerBounds(HomeDropTarget.Tile(tile.id), bounds)
        }
        .pointerInput(tile.id) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val longPress = awaitLongPressOrCancellation(down.id)
                if (longPress == null) {
                    val lastChange = currentEvent.changes.firstOrNull { it.id == down.id }
                    val moved = lastChange != null &&
                        (lastChange.position - down.position).getDistance() > viewConfiguration.touchSlop
                    if (lastChange != null && !lastChange.isConsumed && lastChange.changedToUp() && !moved) {
                        onTap(tile)
                    }
                    return@awaitEachGesture
                }

                var isDragging = false
                val startLocal = longPress.position
                val slop = viewConfiguration.touchSlop

                try {
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            change.consume()
                            if (isDragging) {
                                dragController.finishDrag(onDrop)
                            } else {
                                onLongPressMenu(tile)
                            }
                            isDragging = false
                            break
                        }

                        val dist = (change.position - startLocal).getDistance()
                        if (!isDragging && dist > slop) {
                            isDragging = true
                            dragController.startDrag(tile, itemTopLeftInRoot + change.position)
                        }
                        if (isDragging) {
                            change.consume()
                            dragController.updateDrag(itemTopLeftInRoot + change.position)
                        }
                    }
                } finally {
                    if (isDragging && dragController.draggingTile?.id == tile.id) {
                        dragController.cancelDrag()
                    }
                }
            }
        }
}
