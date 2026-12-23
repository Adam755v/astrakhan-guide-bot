package com.agent.gothic.engine;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Movie;
import android.opengl.GLES20;
import android.opengl.GLUtils;
import java.io.InputStream;

/**
 * Plays pre-rendered GIF character clips directly as one GL texture.
 * Place files in app/src/main/assets/animations/<CLIP>.gif.
 * All methods are called from the GL render thread.
 */
public final class AnimatedGifTexture {
    private final Context context;
    private Movie movie;
    private Bitmap frameBitmap;
    private Canvas frameCanvas;
    private int textureId;
    private int width;
    private int height;
    private long startedAt;
    private String currentAsset;
    private boolean textureAllocated;

    public AnimatedGifTexture(Context context) {
        this.context = context.getApplicationContext();
    }

    public void play(String clipName) {
        String requested = "animations/" + clipName + ".gif";
        if (requested.equals(currentAsset)) return;
        Movie next = null;
        try (InputStream input = context.getAssets().open(requested)) {
            next = Movie.decodeStream(input);
        } catch (Exception ignored) {
            // Missing clips are valid: renderer keeps the existing still/sprite fallback.
        }
        currentAsset = requested;
        movie = next;
        releaseBitmap();
        if (movie == null || movie.width() <= 0 || movie.height() <= 0) return;
        width = movie.width();
        height = movie.height();
        frameBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        frameCanvas = new Canvas(frameBitmap);
        if (textureId == 0) {
            int[] ids = new int[1];
            GLES20.glGenTextures(1, ids, 0);
            textureId = ids[0];
        }
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE);
        textureAllocated = false;
        startedAt = android.os.SystemClock.uptimeMillis();
        update();
    }

    public void update() {
        if (movie == null || frameBitmap == null) return;
        int duration = movie.duration();
        int time = duration > 0
                ? (int)((android.os.SystemClock.uptimeMillis() - startedAt) % duration) : 0;
        movie.setTime(time);
        frameBitmap.eraseColor(android.graphics.Color.TRANSPARENT);
        movie.draw(frameCanvas, 0f, 0f);
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId);
        if (!textureAllocated) {
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, frameBitmap, 0);
            textureAllocated = true;
        } else {
            GLUtils.texSubImage2D(GLES20.GL_TEXTURE_2D, 0, 0, 0, frameBitmap);
        }
    }

    public boolean isReady() { return movie != null && frameBitmap != null; }
    public int getTextureId() { return textureId; }
    public float getAspect() { return height <= 0 ? 1f : (float)width / (float)height; }

    private void releaseBitmap() {
        if (frameBitmap != null && !frameBitmap.isRecycled()) frameBitmap.recycle();
        frameBitmap = null;
        frameCanvas = null;
    }
}
