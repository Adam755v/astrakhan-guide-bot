package com.agent.gothic.engine;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.opengl.GLES20;
import android.opengl.GLUtils;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;

/**
 * Optional frame-based character animation atlas.
 *
 * The atlas is a single transparent PNG/WebP texture. A small JSON manifest
 * maps CharacterAnimator clips to rectangles and per-frame durations.
 * If the manifest or atlas is absent, the renderer keeps using its portrait fallback.
 */
public final class CharacterSpriteAtlas {
    private static final String TAG = "CharacterSpriteAtlas";
    private static final String MANIFEST = "character_animations.json";

    public static final class Frame {
        public final float u0;
        public final float vTop;
        public final float u1;
        public final float vBottom;
        public final int width;
        public final int height;
        public final int durationMs;

        private Frame(int x, int y, int width, int height,
                      int atlasWidth, int atlasHeight, int durationMs) {
            // Half-texel inset reduces bleeding from adjacent frames with linear filtering.
            this.u0 = (x + 0.5f) / atlasWidth;
            this.vTop = (y + 0.5f) / atlasHeight;
            this.u1 = (x + width - 0.5f) / atlasWidth;
            this.vBottom = (y + height - 0.5f) / atlasHeight;
            this.width = width;
            this.height = height;
            this.durationMs = Math.max(16, durationMs);
        }
    }

    private static final class Animation {
        final Frame[] frames;
        final boolean loop;

        Animation(List<Frame> frames, boolean loop) {
            this.frames = frames.toArray(new Frame[0]);
            this.loop = loop;
        }
    }

    private final Bitmap bitmap;
    private final EnumMap<CharacterAnimator.Clip, Animation> animations =
            new EnumMap<>(CharacterAnimator.Clip.class);

    private int textureId;
    private CharacterAnimator.Clip activeClip;
    private Animation activeAnimation;
    private int frameIndex;
    private int elapsedMs;

    private CharacterSpriteAtlas(Bitmap bitmap) {
        this.bitmap = bitmap;
    }

    /** Returns null when no valid atlas is installed. */
    public static CharacterSpriteAtlas load(Context context) {
        Bitmap atlasBitmap = null;
        try {
            String manifestText;
            try (InputStream manifest = context.getAssets().open(MANIFEST)) {
                ByteArrayOutputStream output = new ByteArrayOutputStream();
                byte[] buffer = new byte[4096];
                int count;
                while ((count = manifest.read(buffer)) != -1) {
                    output.write(buffer, 0, count);
                }
                manifestText = output.toString("UTF-8");
            }

            JSONObject root = new JSONObject(manifestText);
            String atlasName = root.optString("atlas", "").trim();
            if (atlasName.isEmpty()) return null;

            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inScaled = false;
            try (InputStream atlasStream = context.getAssets().open(atlasName)) {
                atlasBitmap = BitmapFactory.decodeStream(atlasStream, null, options);
            }
            if (atlasBitmap == null) return null;

            JSONObject animationsJson = root.optJSONObject("animations");
            if (animationsJson == null) {
                atlasBitmap.recycle();
                return null;
            }

            CharacterSpriteAtlas result = new CharacterSpriteAtlas(atlasBitmap);
            int atlasWidth = atlasBitmap.getWidth();
            int atlasHeight = atlasBitmap.getHeight();

            java.util.Iterator<String> names = animationsJson.keys();
            while (names.hasNext()) {
                String name = names.next();
                CharacterAnimator.Clip clip;
                try {
                    clip = CharacterAnimator.Clip.valueOf(name.trim().toUpperCase(Locale.ROOT));
                } catch (IllegalArgumentException ignored) {
                    continue;
                }

                JSONObject animationJson = animationsJson.optJSONObject(name);
                if (animationJson == null) continue;
                JSONArray framesJson = animationJson.optJSONArray("frames");
                if (framesJson == null || framesJson.length() == 0) continue;

                List<Frame> frames = new ArrayList<>();
                int defaultDuration = Math.max(16, animationJson.optInt("frameDurationMs", 100));
                for (int i = 0; i < framesJson.length(); i++) {
                    JSONObject frameJson = framesJson.optJSONObject(i);
                    if (frameJson == null) continue;

                    int x = frameJson.optInt("x", -1);
                    int y = frameJson.optInt("y", -1);
                    int width = frameJson.optInt("w", frameJson.optInt("width", -1));
                    int height = frameJson.optInt("h", frameJson.optInt("height", -1));
                    if (x < 0 || y < 0 || width <= 0 || height <= 0
                            || x + width > atlasWidth || y + height > atlasHeight) {
                        continue;
                    }

                    int duration = frameJson.optInt("durationMs", defaultDuration);
                    frames.add(new Frame(x, y, width, height,
                            atlasWidth, atlasHeight, duration));
                }

                if (!frames.isEmpty()) {
                    result.animations.put(clip,
                            new Animation(frames, animationJson.optBoolean("loop", true)));
                }
            }

            if (result.animations.isEmpty()) {
                atlasBitmap.recycle();
                return null;
            }
            return result;
        } catch (Exception error) {
            if (atlasBitmap != null && !atlasBitmap.isRecycled()) atlasBitmap.recycle();
            Log.i(TAG, "No usable character atlas; portrait fallback remains active.");
            return null;
        }
    }

    /** Must be called on the OpenGL render thread. */
    public boolean uploadTexture() {
        if (bitmap == null || bitmap.isRecycled()) return false;
        int[] textures = new int[1];
        GLES20.glGenTextures(1, textures, 0);
        textureId = textures[0];
        if (textureId == 0) return false;

        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER,
                GLES20.GL_LINEAR);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER,
                GLES20.GL_LINEAR);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S,
                GLES20.GL_CLAMP_TO_EDGE);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T,
                GLES20.GL_CLAMP_TO_EDGE);
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0);
        bitmap.recycle();
        return true;
    }

    /**
     * Advances the active clip and returns its current atlas frame.
     * Missing clips gracefully fall back to IDLE when it exists.
     */
    public Frame advance(CharacterAnimator.Clip clip, float deltaSeconds) {
        if (clip == null) clip = CharacterAnimator.Clip.IDLE;
        Animation selected = animations.get(clip);
        if (selected == null) selected = animations.get(CharacterAnimator.Clip.IDLE);
        if (selected == null) return null;

        if (activeAnimation != selected || activeClip != clip) {
            activeClip = clip;
            activeAnimation = selected;
            frameIndex = 0;
            elapsedMs = 0;
        }

        int deltaMs = Math.round(Math.max(0f, Math.min(deltaSeconds, 0.05f)) * 1000f);
        elapsedMs += deltaMs;
        int guard = 0;
        while (elapsedMs >= activeAnimation.frames[frameIndex].durationMs
                && guard++ <= activeAnimation.frames.length) {
            elapsedMs -= activeAnimation.frames[frameIndex].durationMs;
            if (frameIndex + 1 < activeAnimation.frames.length) {
                frameIndex++;
            } else if (activeAnimation.loop) {
                frameIndex = 0;
            } else {
                frameIndex = activeAnimation.frames.length - 1;
                elapsedMs = 0;
                break;
            }
        }
        return activeAnimation.frames[frameIndex];
    }

    public int getTextureId() {
        return textureId;
    }
}
