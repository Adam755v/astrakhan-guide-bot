package com.agent.gothic.engine;

/** Pure progress model for the altar sequence: Moon, Star, Key. */
public final class RunePuzzle {
    public static final int STEP_COUNT = 3;
    private static final int[] SEQUENCE = {2, 0, 1};

    private RunePuzzle() { }

    /** @return next progress (1..3), or -1 when the selected rune is incorrect. */
    public static int advance(int progress, int selectedRune) {
        if (progress < 0 || progress >= STEP_COUNT) return -1;
        return selectedRune == SEQUENCE[progress] ? progress + 1 : -1;
    }

    public static int clampProgress(int progress) {
        return Math.max(0, Math.min(STEP_COUNT - 1, progress));
    }

    public static boolean isComplete(int progress) {
        return progress >= STEP_COUNT;
    }
}
