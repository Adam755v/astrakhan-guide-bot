package com.agent.gothic.engine;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Movie;
import android.opengl.GLES20;
import android.opengl.GLUtils;
import java.io.InputStream;
import java.io.File;
import java.io.FileInputStream;

/**
 * Plays pre-rendered GIF character clips directly as one GL texture.
 * Place files in app/src/main/assets/animations/<CLIP>.gif.
 * All methods are called from the GL render thread.
 */
public final class AnimatedGifTexture {
    private static final int MAX_TEXTURE_SIDE = 768;
    private static final long MAX_BITMAP_PIXELS = 768L * 768L;
    private static final long FRAME_UPLOAD_INTERVAL_MS = 33L;

    private final Context context;
    private Movie movie;
    private Bitmap frameBitmap;
    private Canvas frameCanvas;
    private int textureId;
    private int width;
    private int height;
    private float drawScale = 1f;
    private long startedAt;
    private long lastUploadAttemptAt;
    private String currentAsset;
    private String currentClipName;
    private long currentFileTimestamp;
    private long lastSourceCheckAt;
    private boolean textureAllocated;

    public AnimatedGifTexture(Context context) {
        this.context = context.getApplicationContext();
    }

    public void play(String clipName) {
        String requested = "animations/" + clipName + ".gif";
        File customFile = getCustomClipFile(clipName);
        long customModified = customFile.isFile() ? customFile.lastModified() : 0L;
        if (requested.equals(currentAsset) && customModified == currentFileTimestamp) return;

        Movie next = null;
        if (customFile.isFile()) {
            try (InputStream input = new FileInputStream(customFile)) {
                next = Movie.decodeStream(input);
            } catch (OutOfMemoryError error) {
                // Keep the bundled portrait/atlas fallback available on low-memory devices.
            } catch (Exception ignored) {
                // A failed user import must not prevent use of a bundled animation.
            }
        }
        if (next == null) {
            try (InputStream input = context.getAssets().open(requested)) {
                next = Movie.decodeStream(input);
            } catch (OutOfMemoryError error) {
                // Keep the installed portrait/atlas fallback available on low-memory devices.
            } catch (Exception ignored) {
                // Missing or malformed clips are valid: renderer keeps the still/sprite fallback.
            }
        }

        releaseBitmap();
        movie = next;
        currentAsset = requested;
        currentClipName = clipName;
        currentFileTimestamp = customModified;
        lastSourceCheckAt = android.os.SystemClock.uptimeMillis();
        textureAllocated = false;
        lastUploadAttemptAt = 0L;
        if (movie == null || movie.width() <= 0 || movie.height() <= 0) return;

        int sourceWidth = movie.width();
        int sourceHeight = movie.height();
        float sideScale = Math.min(1f, MAX_TEXTURE_SIDE /
                (float)Math.max(sourceWidth, sourceHeight));
        float pixelScale = (float)Math.sqrt(MAX_BITMAP_PIXELS /
                (double)((long)sourceWidth * (long)sourceHeight));
        drawScale = Math.min(sideScale, pixelScale);
        width = Math.max(1, Math.round(sourceWidth * drawScale));
        height = Math.max(1, Math.round(sourceHeight * drawScale));

        try {
            frameBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
            frameCanvas = new Canvas(frameBitmap);
            frameCanvas.scale(drawScale, drawScale);
        } catch (OutOfMemoryError error) {
            releaseBitmap();
            movie = null;
            return;
        }

        if (textureId == 0) {
            int[] ids = new int[1];
            GLES20.glGenTextures(1, ids, 0);
            textureId = ids[0];
        }
        if (textureId == 0) {
            releaseBitmap();
            movie = null;
            return;
        }

        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE);
        startedAt = android.os.SystemClock.uptimeMillis();
        update();
    }

    public void update() {
        long now = android.os.SystemClock.uptimeMillis();
        if (currentClipName != null && now - lastSourceCheckAt >= 500L) {
            lastSourceCheckAt = now;
            File customFile = getCustomClipFile(currentClipName);
            long modified = customFile.isFile() ? customFile.lastModified() : 0L;
            if (modified != currentFileTimestamp) {
                play(currentClipName);
                return;
            }
        }
        if (movie == null || frameBitmap == null || textureId == 0) return;

        if (lastUploadAttemptAt != 0L
                && now - lastUploadAttemptAt < FRAME_UPLOAD_INTERVAL_MS) {
            return;
        }
        lastUploadAttemptAt = now;

        int duration = movie.duration();
        int time = duration > 0
                ? (int)((now - startedAt) % duration) : 0;

        try {
            movie.setTime(time);
            frameBitmap.eraseColor(android.graphics.Color.TRANSPARENT);
            movie.draw(frameCanvas, 0f, 0f);
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId);

            boolean hadAllocatedTexture = textureAllocated;
            if (!textureAllocated) {
                GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, frameBitmap, 0);
            } else {
                GLUtils.texSubImage2D(GLES20.GL_TEXTURE_2D, 0, 0, 0, frameBitmap);
            }

            int glError = GLES20.glGetError();
            if (glError == GLES20.GL_NO_ERROR) {
                textureAllocated = true;
            } else {
                textureAllocated = hadAllocatedTexture;
                if (glError == GLES20.GL_OUT_OF_MEMORY) {
                    textureAllocated = false;
                    releaseBitmap();
                    movie = null;
                }
            }
        } catch (OutOfMemoryError | RuntimeException error) {
            textureAllocated = false;
            releaseBitmap();
            movie = null;
        }
    }

    public boolean isReady() {
        return movie != null && frameBitmap != null && textureAllocated;
    }

    public int getTextureId() { return textureId; }

    public float getAspect() {
        return height <= 0 ? 1f : (float)width / (float)height;
    }

    private File getCustomClipFile(String clipName) {
        return new File(new File(context.getFilesDir(), "animations"), clipName + ".gif");
    }

    private void releaseBitmap() {
        if (frameBitmap != null && !frameBitmap.isRecycled()) frameBitmap.recycle();
        frameBitmap = null;
        frameCanvas = null;
        width = 0;
        height = 0;
        drawScale = 1f;
    }
}
