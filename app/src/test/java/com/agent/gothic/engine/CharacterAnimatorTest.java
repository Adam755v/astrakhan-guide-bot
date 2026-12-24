package com.agent.gothic.engine;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public final class CharacterAnimatorTest {
    @Test
    public void importedOneShotDurationOverridesBuiltinDuration() {
        CharacterAnimator animator = new CharacterAnimator();
        animator.play(CharacterAnimator.Clip.GREET);

        for (int i = 0; i < 40; i++) {
            animator.update(0.05f, 2500);
        }
        assertEquals(CharacterAnimator.Clip.GREET, animator.getClip());

        for (int i = 0; i < 11; i++) {
            animator.update(0.05f, 2500);
        }
        assertEquals(CharacterAnimator.Clip.IDLE, animator.getClip());
    }

    @Test
    public void builtInOneShotDurationStillWorksWithoutRigOverride() {
        CharacterAnimator animator = new CharacterAnimator();
        animator.play(CharacterAnimator.Clip.GREET);

        for (int i = 0; i < 10; i++) {
            animator.update(0.05f);
        }
        assertEquals(CharacterAnimator.Clip.GREET, animator.getClip());

        for (int i = 0; i < 25; i++) {
            animator.update(0.05f);
        }
        assertEquals(CharacterAnimator.Clip.IDLE, animator.getClip());
    }

    @Test
    public void tooShortImportedDurationIsClamped() {
        CharacterAnimator animator = new CharacterAnimator();
        animator.play(CharacterAnimator.Clip.CELEBRATE);

        animator.update(0.05f, 1);
        assertEquals(CharacterAnimator.Clip.CELEBRATE, animator.getClip());

        for (int i = 0; i < 3; i++) {
            animator.update(0.05f, 1);
        }
        assertEquals(CharacterAnimator.Clip.IDLE, animator.getClip());
    }

    @Test
    public void loopingClipDoesNotStopAtImportedDuration() {
        CharacterAnimator animator = new CharacterAnimator();
        animator.play(CharacterAnimator.Clip.TALK);

        for (int i = 0; i < 100; i++) {
            animator.update(0.05f, 3000);
        }
        assertEquals(CharacterAnimator.Clip.TALK, animator.getClip());
    }

    @Test
    public void replayStartsTheGestureTimerFromZero() {
        CharacterAnimator animator = new CharacterAnimator();
        animator.play(CharacterAnimator.Clip.GREET);
        for (int i = 0; i < 20; i++) {
            animator.update(0.05f, 2500);
        }

        animator.play(CharacterAnimator.Clip.GREET);
        for (int i = 0; i < 20; i++) {
            animator.update(0.05f, 2500);
        }
        assertEquals(CharacterAnimator.Clip.GREET, animator.getClip());
    }
}
