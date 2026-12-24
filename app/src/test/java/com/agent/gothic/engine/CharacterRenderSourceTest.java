package com.agent.gothic.engine;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public final class CharacterRenderSourceTest {
    @Test
    public void rigClipWinsOverReadyGif() {
        assertEquals(CharacterRenderSource.LAYERED_RIG,
                CharacterRenderSource.choose(true, true, true, true, true));
    }

    @Test
    public void gifFillsClipMissingFromRig() {
        assertEquals(CharacterRenderSource.GIF,
                CharacterRenderSource.choose(true, false, true, true, true));
    }

    @Test
    public void rigFallsBackToItsIdleLayersWhenGifIsMissing() {
        assertEquals(CharacterRenderSource.LAYERED_RIG,
                CharacterRenderSource.choose(true, false, false, true, true));
    }

    @Test
    public void flipbookIsUsedWhenRigAndGifAreUnavailable() {
        assertEquals(CharacterRenderSource.FLIPBOOK,
                CharacterRenderSource.choose(false, false, false, true, true));
    }

    @Test
    public void portraitIsLastFallback() {
        assertEquals(CharacterRenderSource.PORTRAIT,
                CharacterRenderSource.choose(false, false, false, false, true));
    }

    @Test
    public void noneWhenNoSourceIsReady() {
        assertEquals(CharacterRenderSource.NONE,
                CharacterRenderSource.choose(false, false, false, false, false));
    }
}
