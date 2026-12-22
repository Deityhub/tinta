package com.example.data

/**
 * Immutable bounded undo/redo stack for WallpaperEditParams.
 * Discrete edits call [push] immediately; continuous slider/pinch gestures
 * call [beginGesture] on start and [commitGesture] on release so drags undo cleanly in one step.
 */
data class EditorHistoryState(
    val undoStack: List<WallpaperEditParams> = emptyList(),
    val redoStack: List<WallpaperEditParams> = emptyList(),
    val gestureOrigin: WallpaperEditParams? = null,
) {
    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()

    fun push(previous: WallpaperEditParams, next: WallpaperEditParams, maxDepth: Int = MAX_HISTORY_DEPTH): EditorHistoryState {
        if (previous == next) return this
        val updatedUndo = (undoStack + previous).takeLast(maxDepth)
        return EditorHistoryState(
            undoStack = updatedUndo,
            redoStack = emptyList(),
            gestureOrigin = null,
        )
    }

    fun beginGesture(current: WallpaperEditParams): EditorHistoryState =
        if (gestureOrigin != null) this else copy(gestureOrigin = current)

    fun commitGesture(latest: WallpaperEditParams, maxDepth: Int = MAX_HISTORY_DEPTH): EditorHistoryState {
        val origin = gestureOrigin ?: return this
        return if (origin == latest) {
            copy(gestureOrigin = null)
        } else {
            push(previous = origin, next = latest, maxDepth = maxDepth)
        }
    }

    fun undo(current: WallpaperEditParams): Pair<WallpaperEditParams, EditorHistoryState> {
        if (undoStack.isEmpty()) return current to this
        val previous = undoStack.last()
        return previous to EditorHistoryState(
            undoStack = undoStack.dropLast(1),
            redoStack = (redoStack + current).takeLast(MAX_HISTORY_DEPTH),
            gestureOrigin = null,
        )
    }

    fun redo(current: WallpaperEditParams): Pair<WallpaperEditParams, EditorHistoryState> {
        if (redoStack.isEmpty()) return current to this
        val next = redoStack.last()
        return next to EditorHistoryState(
            undoStack = (undoStack + current).takeLast(MAX_HISTORY_DEPTH),
            redoStack = redoStack.dropLast(1),
            gestureOrigin = null,
        )
    }

    companion object {
        const val MAX_HISTORY_DEPTH = 30
    }
}
