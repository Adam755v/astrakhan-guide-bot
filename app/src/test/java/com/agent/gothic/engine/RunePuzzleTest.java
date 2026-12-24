package com.agent.gothic.engine;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public final class RunePuzzleTest {
    @Test
    public void correctSequenceAdvancesThroughAllThreeSteps() {
        int progress = 0;
        progress = RunePuzzle.advance(progress, 2);
        assertEquals(1, progress);
        progress = RunePuzzle.advance(progress, 0);
        assertEquals(2, progress);
        progress = RunePuzzle.advance(progress, 1);
        assertEquals(3, progress);
        assertTrue(RunePuzzle.isComplete(progress));
    }

    @Test
    public void wrongRuneReturnsResetSignal() {
        assertEquals(-1, RunePuzzle.advance(0, 0));
        assertEquals(-1, RunePuzzle.advance(1, 1));
        assertEquals(-1, RunePuzzle.advance(2, 2));
    }

    @Test
    public void partialProgressCanBeRestoredAndContinued() {
        int savedProgress = RunePuzzle.clampProgress(2);
        assertEquals(2, savedProgress);
        int continued = RunePuzzle.advance(savedProgress, 1);
        assertEquals(3, continued);
        assertTrue(RunePuzzle.isComplete(continued));
    }

    @Test
    public void invalidSavedProgressIsClamped() {
        assertEquals(0, RunePuzzle.clampProgress(-10));
        assertEquals(2, RunePuzzle.clampProgress(99));
    }

    @Test
    public void completedSequenceCannotAdvanceAgain() {
        assertFalse(RunePuzzle.isComplete(2));
        assertTrue(RunePuzzle.isComplete(3));
        assertEquals(-1, RunePuzzle.advance(3, 0));
    }
}
