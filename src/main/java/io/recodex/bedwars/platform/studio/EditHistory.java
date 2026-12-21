package io.recodex.bedwars.platform.studio;

import java.util.*;

/**
 * Bounded Undo/Redo stack for Arena Studio 2.0 blueprint editing sessions.
 * Immutable snapshots guarantee zero accidental aliasing across history entries.
 */
public final class EditHistory<T> {
    private final int maxEntries;
    private final Deque<T> undoStack = new ArrayDeque<>();
    private final Deque<T> redoStack = new ArrayDeque<>();
    private T current;

    public EditHistory(T initial, int maxEntries) {
        if (maxEntries < 1 || maxEntries > 200) {
            throw new IllegalArgumentException("maxEntries debe estar entre 1 y 200");
        }
        this.current = Objects.requireNonNull(initial, "initial");
        this.maxEntries = maxEntries;
    }

    public T current() { return current; }
    public boolean canUndo() { return !undoStack.isEmpty(); }
    public boolean canRedo() { return !redoStack.isEmpty(); }
    public int undoSize() { return undoStack.size(); }
    public int redoSize() { return redoStack.size(); }

    public void push(T next) {
        Objects.requireNonNull(next, "next");
        undoStack.push(current);
        while (undoStack.size() > maxEntries) {
            undoStack.removeLast();
        }
        current = next;
        redoStack.clear();
    }

    public T undo() {
        if (undoStack.isEmpty()) return current;
        redoStack.push(current);
        current = undoStack.pop();
        return current;
    }

    public T redo() {
        if (redoStack.isEmpty()) return current;
        undoStack.push(current);
        current = redoStack.pop();
        return current;
    }
}
