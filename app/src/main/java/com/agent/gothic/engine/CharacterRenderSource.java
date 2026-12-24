package com.agent.gothic.engine;

/**
 * Selects one coherent character texture source and its matching drawing path.
 * This prevents UV coordinates from a GIF or flipbook atlas being applied to a layered atlas.
 */
public enum CharacterRenderSource {
    LAYERED_RIG,
    GIF,
    FLIPBOOK,
    PORTRAIT,
    NONE;

    public static CharacterRenderSource choose(boolean rigReady,
                                               boolean rigHasActiveClip,
                                               boolean gifReady,
                                               boolean flipbookReady,
                                               boolean portraitReady) {
        if (rigReady && rigHasActiveClip) return LAYERED_RIG;
        if (gifReady) return GIF;
        if (rigReady) return LAYERED_RIG;
        if (flipbookReady) return FLIPBOOK;
        if (portraitReady) return PORTRAIT;
        return NONE;
    }
}
