package com.example.ime

/**
 * Bounded undo/redo history for text immediately surrounding the active editor cursor.
 * The IME captures only non-selected, bounded context to avoid destructive full-document edits.
 */
data class EditorSnapshot(val beforeCursor: String, val afterCursor: String)

class TextEditHistory(private val maxEntries: Int = 50) {
    private data class Edit(val before: EditorSnapshot, val after: EditorSnapshot)
    private val undoStack = ArrayDeque<Edit>()
    private val redoStack = ArrayDeque<Edit>()

    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()
    val undoCount: Int get() = undoStack.size

    fun record(before: EditorSnapshot, after: EditorSnapshot) {
        if (before == after) return
        undoStack.addLast(Edit(before, after))
        while (undoStack.size > maxEntries.coerceAtLeast(1)) undoStack.removeFirst()
        redoStack.clear()
    }

    fun undo(current: EditorSnapshot): EditorSnapshot? {
        val edit = undoStack.lastOrNull() ?: return null
        if (edit.after != current) return null
        undoStack.removeLast()
        redoStack.addLast(edit)
        return edit.before
    }

    fun redo(current: EditorSnapshot): EditorSnapshot? {
        val edit = redoStack.lastOrNull() ?: return null
        if (edit.before != current) return null
        redoStack.removeLast()
        undoStack.addLast(edit)
        return edit.after
    }

    fun clear() {
        undoStack.clear()
        redoStack.clear()
    }
}
