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
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Layered character flipbook rig.
 * A transparent atlas contains independent body/hair/face/arm layers.
 * Each animation clip has per-layer atlas frames and interpolated transform keyframes.
 */
public final class LayeredCharacterRig {
    private static final String TAG = "LayeredCharacterRig";
    private static final String MANIFEST = "famm_rig.json";
    private static final String USER_ATLAS = "famm_layers_atlas.webp";
    private static final String USER_RIG_DIRECTORY = "famm_rig";
    private static final String USER_RIG_VERSION_MARKER = ".rig_version";

    public static final class LayerFrame {
        public final String id;
        public final int z;
        public final float u0, vTop, u1, vBottom;
        public final float x, y, w, h;
        public final float pivotX, pivotY;
        public final float offsetX, offsetY;
        public final float scaleX, scaleY;
        public final float rotation, alpha;

        private LayerFrame(LayerDef def, LayerState state, int atlasWidth, int atlasHeight) {
            id = def.id;
            z = def.z;
            float sx = clamp(state.srcX, 0, atlasWidth - 1);
            float sy = clamp(state.srcY, 0, atlasHeight - 1);
            float sw = clamp(state.srcW, 1, atlasWidth - (int)sx);
            float sh = clamp(state.srcH, 1, atlasHeight - (int)sy);
            u0 = (sx + .5f) / atlasWidth;
            vTop = (sy + .5f) / atlasHeight;
            u1 = (sx + sw - .5f) / atlasWidth;
            vBottom = (sy + sh - .5f) / atlasHeight;
            x = state.x; y = state.y; w = state.w; h = state.h;
            pivotX = state.pivotX; pivotY = state.pivotY;
            offsetX = state.offsetX; offsetY = state.offsetY;
            scaleX = state.scaleX; scaleY = state.scaleY;
            rotation = state.rotation; alpha = state.alpha;
        }
    }

    private static final class LayerDef {
        final String id;
        final int z;
        final LayerState base;
        LayerDef(String id, int z, LayerState base) {
            this.id = id; this.z = z; this.base = base;
        }
    }

    private static final class LayerState {
        float srcX, srcY, srcW, srcH;
        float x, y, w, h;
        float pivotX, pivotY;
        float offsetX, offsetY;
        float scaleX, scaleY;
        float rotation, alpha;

        LayerState copy() {
            LayerState s = new LayerState();
            s.srcX=srcX; s.srcY=srcY; s.srcW=srcW; s.srcH=srcH;
            s.x=x; s.y=y; s.w=w; s.h=h;
            s.pivotX=pivotX; s.pivotY=pivotY;
            s.offsetX=offsetX; s.offsetY=offsetY;
            s.scaleX=scaleX; s.scaleY=scaleY;
            s.rotation=rotation; s.alpha=alpha;
            return s;
        }
    }

    private static final class KeyFrame {
        final int atMs;
        final Map<String, LayerState> states;
        KeyFrame(int atMs, Map<String, LayerState> states) {
            this.atMs = atMs; this.states = states;
        }
    }

    private static final class Animation {
        final List<KeyFrame> frames;
        final int durationMs;
        final boolean loop;
        Animation(List<KeyFrame> frames, int durationMs, boolean loop) {
            this.frames = frames;
            this.durationMs = Math.max(1, durationMs);
            this.loop = loop;
        }
    }

    private final Bitmap bitmap;
    private final int atlasWidth;
    private final int atlasHeight;
    private final float canvasAspect;
    private final List<LayerDef> layers = new ArrayList<>();
    private final Map<CharacterAnimator.Clip, Animation> animations = new HashMap<>();
    private final Map<String, Map<String, LayerState>> expressions = new HashMap<>();

    private int textureId;
    private CharacterAnimator.Clip activeClip;
    private Animation activeAnimation;
    private int elapsedMs;
    private List<LayerFrame> currentFrames = Collections.emptyList();

    private LayeredCharacterRig(Bitmap bitmap, float canvasAspect) {
        this.bitmap = bitmap;
        this.atlasWidth = bitmap.getWidth();
        this.atlasHeight = bitmap.getHeight();
        this.canvasAspect = canvasAspect > .05f ? canvasAspect
                : (float)atlasWidth / Math.max(1, atlasHeight);
    }

    /** Returns a stable stamp for the user-installed atlas bundle, or zero when absent. */
    public static long installedRigVersion(Context context) {
        File directory = new File(context.getFilesDir(), USER_RIG_DIRECTORY);
        File manifest = new File(directory, MANIFEST);
        File atlas = new File(directory, USER_ATLAS);
        if (!manifest.isFile() || !atlas.isFile()) return 0L;
        File marker = new File(directory, USER_RIG_VERSION_MARKER);
        if (marker.isFile() && marker.length() > 0L && marker.length() <= 64L) {
            try (InputStream input = new FileInputStream(marker)) {
                byte[] bytes = new byte[64];
                int count = input.read(bytes);
                if (count > 0) {
                    long revision = Long.parseLong(new String(bytes, 0, count, "UTF-8").trim());
                    if (revision != 0L) return revision;
                }
            } catch (Exception ignored) {
                // Older or damaged markers fall back to the content file stamp below.
            }
        }
        long value = manifest.lastModified() * 31L + manifest.length() * 17L
                + atlas.lastModified() * 13L + atlas.length();
        return value == 0L ? 1L : value;
    }

    /** User-installed rig overrides APK assets; null means that no valid rig is available. */
    public static LayeredCharacterRig load(Context context) {
        Bitmap atlasBitmap = null;
        try {
            File userDirectory = new File(context.getFilesDir(), USER_RIG_DIRECTORY);
            File userManifest = new File(userDirectory, MANIFEST);
            File userAtlas = new File(userDirectory, USER_ATLAS);
            boolean useUserRig = userManifest.isFile() && userAtlas.isFile();

            JSONObject root;
            try (InputStream manifest = useUserRig
                    ? new FileInputStream(userManifest) : context.getAssets().open(MANIFEST)) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buffer = new byte[4096];
                int n;
                int total = 0;
                while ((n = manifest.read(buffer)) != -1) {
                    total += n;
                    if (total > 1024 * 1024) throw new IllegalArgumentException("Rig manifest is too large");
                    out.write(buffer, 0, n);
                }
                root = new JSONObject(out.toString("UTF-8"));
            }

            String atlasPath = root.optString("atlas", "").trim();
            if (atlasPath.isEmpty() || atlasPath.contains("..") || atlasPath.startsWith("/")
                    || (useUserRig && !USER_ATLAS.equals(atlasPath))) return null;

            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inScaled = false;
            try (InputStream atlasStream = useUserRig
                    ? new FileInputStream(userAtlas) : context.getAssets().open(atlasPath)) {
                atlasBitmap = BitmapFactory.decodeStream(atlasStream, null, options);
            }
            if (atlasBitmap == null) return null;

            float aspect = (float)root.optDouble("canvasAspect",
                    (double)atlasBitmap.getWidth() / Math.max(1, atlasBitmap.getHeight()));
            LayeredCharacterRig rig = new LayeredCharacterRig(atlasBitmap, aspect);
            JSONArray layerJson = root.optJSONArray("layers");
            if (layerJson == null || layerJson.length() == 0) {
                atlasBitmap.recycle();
                return null;
            }

            for (int i = 0; i < layerJson.length(); i++) {
                JSONObject o = layerJson.optJSONObject(i);
                if (o == null) continue;
                String id = o.optString("id", "").trim();
                if (id.isEmpty()) continue;
                LayerState base = new LayerState();
                base.srcX = o.optInt("srcX", 0);
                base.srcY = o.optInt("srcY", 0);
                base.srcW = o.optInt("srcW", atlasBitmap.getWidth());
                base.srcH = o.optInt("srcH", atlasBitmap.getHeight());
                base.x = (float)o.optDouble("x", 0);
                base.y = (float)o.optDouble("y", 0);
                base.w = (float)o.optDouble("w", 1);
                base.h = (float)o.optDouble("h", 1);
                base.pivotX = (float)o.optDouble("pivotX", .5);
                base.pivotY = (float)o.optDouble("pivotY", .5);
                base.offsetX = (float)o.optDouble("offsetX", 0);
                base.offsetY = (float)o.optDouble("offsetY", 0);
                base.scaleX = (float)o.optDouble("scaleX", 1);
                base.scaleY = (float)o.optDouble("scaleY", 1);
                base.rotation = (float)o.optDouble("rotation", 0);
                base.alpha = (float)o.optDouble("alpha", 1);
                if (!validState(base, atlasBitmap.getWidth(), atlasBitmap.getHeight())) continue;
                rig.layers.add(new LayerDef(id, o.optInt("z", i), base));
            }

            if (rig.layers.isEmpty()) {
                atlasBitmap.recycle();
                return null;
            }
            rig.layers.sort(Comparator.comparingInt(layer -> layer.z));
            rig.parseAnimations(root.optJSONObject("animations"));
            rig.parseExpressions(root.optJSONObject("expressions"));
            return rig;
        } catch (OutOfMemoryError | Exception error) {
            if (atlasBitmap != null && !atlasBitmap.isRecycled()) atlasBitmap.recycle();
            Log.i(TAG, "No layered rig installed; portrait/flipbook fallback remains active.");
            return null;
        }
    }

    private void parseAnimations(JSONObject animationsJson) {
        if (animationsJson == null) return;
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
            JSONArray frameJson = animationJson.optJSONArray("frames");
            if (frameJson == null || frameJson.length() == 0) continue;

            List<KeyFrame> frames = new ArrayList<>();
            int defaultStep = Math.max(16, animationJson.optInt("frameDurationMs", 100));
            int lastAt = 0;
            Map<String, LayerState> lastKnownStates = new HashMap<>();
            for (int i = 0; i < frameJson.length(); i++) {
                JSONObject frame = frameJson.optJSONObject(i);
                if (frame == null) continue;
                int at = Math.max(0, frame.optInt("atMs", i * defaultStep));
                JSONObject stateJson = frame.optJSONObject("layers");
                if (stateJson != null) {
                    for (LayerDef layer : layers) {
                        JSONObject override = stateJson.optJSONObject(layer.id);
                        if (override != null) {
                            LayerState previous = lastKnownStates.getOrDefault(layer.id, layer.base);
                            LayerState state = applyOverrides(previous, override);
                            if (validState(state, atlasWidth, atlasHeight)) {
                                lastKnownStates.put(layer.id, state);
                            }
                        }
                    }
                }
                // A layer with no frame at this timestamp keeps its last known pose and atlas frame.
                Map<String, LayerState> states = new HashMap<>();
                for (Map.Entry<String, LayerState> entry : lastKnownStates.entrySet()) {
                    states.put(entry.getKey(), entry.getValue().copy());
                }
                frames.add(new KeyFrame(at, states));
                lastAt = Math.max(lastAt, at);
            }
            if (frames.isEmpty()) continue;
            frames.sort(Comparator.comparingInt(frame -> frame.atMs));
            int duration = Math.max(lastAt + defaultStep,
                    animationJson.optInt("durationMs", lastAt + defaultStep));
            animations.put(clip, new Animation(frames, duration,
                    animationJson.optBoolean("loop", true)));
        }
    }

    /** Expressions can replace source rectangles of face/mouth layers without resetting body motion. */
    private void parseExpressions(JSONObject expressionsJson) {
        if (expressionsJson == null) return;
        java.util.Iterator<String> names = expressionsJson.keys();
        while (names.hasNext()) {
            String key = names.next();
            String name = key.trim().toUpperCase(Locale.ROOT);
            JSONObject expressionJson = expressionsJson.optJSONObject(key);
            if (expressionJson == null) continue;
            Map<String, LayerState> states = new HashMap<>();
            for (LayerDef layer : layers) {
                JSONObject override = expressionJson.optJSONObject(layer.id);
                if (override == null) continue;
                LayerState state = applyOverrides(layer.base, override);
                if (validState(state, atlasWidth, atlasHeight)) states.put(layer.id, state);
            }
            if (!states.isEmpty()) expressions.put(name, states);
        }
    }

    private LayerState applyExpression(String expressionName, String layerId, LayerState input) {
        if (expressionName == null || expressionName.trim().isEmpty()) return input;
        Map<String, LayerState> faceStates =
                expressions.get(expressionName.trim().toUpperCase(Locale.ROOT));
        if (faceStates == null) return input;
        LayerState face = faceStates.get(layerId);
        if (face == null) return input;
        LayerState output = input.copy();
        // Keep transform animation independent; expression only switches atlas cells.
        output.srcX = face.srcX;
        output.srcY = face.srcY;
        output.srcW = face.srcW;
        output.srcH = face.srcH;
        return output;
    }

    private LayerState applyOverrides(LayerState base, JSONObject o) {
        LayerState s = base.copy();
        s.srcX = (float)o.optDouble("srcX", s.srcX);
        s.srcY = (float)o.optDouble("srcY", s.srcY);
        s.srcW = (float)o.optDouble("srcW", s.srcW);
        s.srcH = (float)o.optDouble("srcH", s.srcH);
        s.x = (float)o.optDouble("x", s.x);
        s.y = (float)o.optDouble("y", s.y);
        s.w = (float)o.optDouble("w", s.w);
        s.h = (float)o.optDouble("h", s.h);
        s.pivotX = (float)o.optDouble("pivotX", s.pivotX);
        s.pivotY = (float)o.optDouble("pivotY", s.pivotY);
        s.offsetX = (float)o.optDouble("offsetX", s.offsetX);
        s.offsetY = (float)o.optDouble("offsetY", s.offsetY);
        s.scaleX = (float)o.optDouble("scaleX", s.scaleX);
        s.scaleY = (float)o.optDouble("scaleY", s.scaleY);
        s.rotation = (float)o.optDouble("rotation", s.rotation);
        s.alpha = (float)o.optDouble("alpha", s.alpha);
        return s;
    }

    private static boolean validState(LayerState s, int atlasW, int atlasH) {
        return s.srcX >= 0 && s.srcY >= 0 && s.srcW > 0 && s.srcH > 0
                && s.srcX + s.srcW <= atlasW && s.srcY + s.srcH <= atlasH
                && s.w > 0 && s.h > 0
                && s.x >= -2 && s.x <= 2 && s.y >= -2 && s.y <= 2
                && s.w <= 4 && s.h <= 4
                && s.scaleX > 0 && s.scaleX < 5
                && s.scaleY > 0 && s.scaleY < 5
                && s.alpha >= 0 && s.alpha <= 1;
    }

    /** Must be called on the OpenGL render thread. */
    public boolean uploadTexture() {
        if (bitmap == null || bitmap.isRecycled()) return false;
        int[] textures = new int[1];
        GLES20.glGenTextures(1, textures, 0);
        textureId = textures[0];
        if (textureId == 0) return false;
        try {
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE);
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0);
            if (GLES20.glGetError() != GLES20.GL_NO_ERROR) {
                releaseTexture();
                return false;
            }
            return true;
        } catch (RuntimeException | OutOfMemoryError error) {
            releaseTexture();
            return false;
        } finally {
            if (!bitmap.isRecycled()) bitmap.recycle();
        }
    }

    /** Must be called on the OpenGL render thread while its context is current. */
    public void releaseTexture() {
        if (textureId != 0) {
            GLES20.glDeleteTextures(1, new int[]{textureId}, 0);
            textureId = 0;
        }
    }

    /** Backward-compatible neutral-expression overload. */
    public List<LayerFrame> advance(CharacterAnimator.Clip clip, float deltaSeconds) {
        return advance(clip, "NEUTRAL", deltaSeconds);
    }

    /** Advance body motion and independently apply the selected face expression. */
    public List<LayerFrame> advance(CharacterAnimator.Clip clip, String expressionName, float deltaSeconds) {
        if (clip == null) clip = CharacterAnimator.Clip.IDLE;
        Animation selected = animations.get(clip);
        if (selected == null) selected = animations.get(CharacterAnimator.Clip.IDLE);
        if (selected == null) {
            currentFrames = buildBaseFrames(expressionName);
            return currentFrames;
        }
        if (activeAnimation != selected || activeClip != clip) {
            activeClip = clip;
            activeAnimation = selected;
            elapsedMs = 0;
        }

        elapsedMs += Math.round(Math.max(0f, Math.min(deltaSeconds, .05f)) * 1000f);
        int time = selected.loop ? elapsedMs % selected.durationMs
                : Math.min(elapsedMs, selected.durationMs - 1);

        KeyFrame previous = selected.frames.get(0);
        KeyFrame next = previous;
        for (KeyFrame frame : selected.frames) {
            if (frame.atMs <= time) previous = frame;
            if (frame.atMs > time) {
                next = frame;
                break;
            }
            next = frame;
        }

        int nextAt = next.atMs;
        int previousAt = previous.atMs;
        boolean wrap = selected.loop && next == previous
                && selected.frames.size() > 1 && time >= previous.atMs;
        if (wrap) {
            // Interpolate the final pose back to the first pose across the loop boundary.
            next = selected.frames.get(0);
            nextAt = selected.durationMs;
        }
        if (next != previous && nextAt <= previousAt) nextAt = previousAt + 1;
        float t = next == previous && !wrap ? 0f
                : clamp01((float)(time - previousAt) / Math.max(1, nextAt - previousAt));

        List<LayerFrame> result = new ArrayList<>(layers.size());
        for (LayerDef def : layers) {
            LayerState a = previous.states.getOrDefault(def.id, def.base);
            LayerState b = next.states.getOrDefault(def.id, a);
            LayerState animated = interpolate(a, b, t);
            LayerState expressed = applyExpression(expressionName, def.id, animated);
            result.add(new LayerFrame(def, expressed, atlasWidth, atlasHeight));
        }
        currentFrames = result;
        return currentFrames;
    }

    private List<LayerFrame> buildBaseFrames(String expressionName) {
        List<LayerFrame> result = new ArrayList<>(layers.size());
        for (LayerDef def : layers) {
            LayerState expressed = applyExpression(expressionName, def.id, def.base);
            result.add(new LayerFrame(def, expressed, atlasWidth, atlasHeight));
        }
        return result;
    }

    private LayerState interpolate(LayerState a, LayerState b, float t) {
        LayerState s = a.copy();
        LayerState source = t < .5f ? a : b;
        s.srcX=source.srcX; s.srcY=source.srcY; s.srcW=source.srcW; s.srcH=source.srcH;
        s.x=mix(a.x,b.x,t); s.y=mix(a.y,b.y,t);
        s.w=mix(a.w,b.w,t); s.h=mix(a.h,b.h,t);
        s.pivotX=mix(a.pivotX,b.pivotX,t); s.pivotY=mix(a.pivotY,b.pivotY,t);
        s.offsetX=mix(a.offsetX,b.offsetX,t); s.offsetY=mix(a.offsetY,b.offsetY,t);
        s.scaleX=mix(a.scaleX,b.scaleX,t); s.scaleY=mix(a.scaleY,b.scaleY,t);
        s.rotation=mixAngle(a.rotation,b.rotation,t);
        s.alpha=mix(a.alpha,b.alpha,t);
        return s;
    }

    private static float mix(float a, float b, float t) { return a + (b - a) * t; }
    private static float mixAngle(float a, float b, float t) {
        float delta = ((b - a + 540f) % 360f) - 180f;
        return a + delta * t;
    }
    private static float clamp(float v, float min, float max) { return Math.max(min, Math.min(max, v)); }
    private static float clamp01(float v) { return clamp(v, 0f, 1f); }

    /** True when the imported rig provides frames for this exact clip. */
    public boolean hasAnimation(CharacterAnimator.Clip clip) {
        return clip != null && animations.containsKey(clip);
    }

    /** Return a one-shot clip duration so the state machine can end on the final rig frame. */
    public int getOneShotDurationMs(CharacterAnimator.Clip clip) {
        Animation animation = clip == null ? null : animations.get(clip);
        return animation == null || animation.loop ? 0 : animation.durationMs;
    }

    public int getTextureId() { return textureId; }
    public float getCanvasAspect() { return canvasAspect; }
    public List<LayerFrame> getCurrentFrames() { return currentFrames; }
}
