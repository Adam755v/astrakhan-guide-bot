package com.agent.gothic.engine;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.opengl.GLUtils;
import android.opengl.Matrix;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;

public final class GameRenderer implements GLSurfaceView.Renderer {
    private final Context context;
    private final GameWorld world;
    private final GameInput input;
    private int width = 1, height = 1;
    private int colorProgram, spriteProgram, worldSpriteProgram, portraitTexture;
    private int aPos, aNormal, uMvp, uColor;
    private int sPos, sUv, sSampler, sAlpha;
    private int wsPos, wsUv, wsMvp, wsSampler, wsAlpha;
    private FloatBuffer cubeBuffer, spriteBuffer, worldSpriteBuffer;
    private final float[] projection = new float[16];
    private final float[] view = new float[16];
    private final float[] viewProjection = new float[16];
    private final float[] model = new float[16];
    private final float[] mvp = new float[16];
    private Bitmap portrait;
    private CharacterSpriteAtlas characterAtlas;
    private CharacterSpriteAtlas.Frame currentCharacterFrame;
    private LayeredCharacterRig layeredRig;
    private AnimatedGifTexture animatedGif;
    private CharacterAnimator.Clip gifClip;
    private java.util.List<LayeredCharacterRig.LayerFrame> currentLayerFrames;
    private long layeredRigVersion;
    private long lastRigProbeNs;
    private long lastFrame;

    private static final String VERTEX =
            "attribute vec3 aPosition; attribute vec3 aNormal;" +
            "uniform mat4 uMvp; varying vec3 vNormal;" +
            "void main(){ vNormal=aNormal; gl_Position=uMvp*vec4(aPosition,1.0); }";
    private static final String FRAGMENT =
            "precision mediump float; uniform vec4 uColor; varying vec3 vNormal;" +
            "void main(){ vec3 n=normalize(vNormal); vec3 l=normalize(vec3(-0.45,0.82,0.35));" +
            "float d=max(dot(n,l),0.0); float light=0.34+d*0.72;" +
            "gl_FragColor=vec4(uColor.rgb*light,uColor.a); }";
    private static final String SPRITE_VERTEX =
            "attribute vec2 aPosition; attribute vec2 aUv; varying vec2 vUv;" +
            "void main(){ vUv=aUv; gl_Position=vec4(aPosition,0.0,1.0); }";
    private static final String SPRITE_FRAGMENT =
            "precision mediump float; uniform sampler2D uTexture; uniform float uAlpha; varying vec2 vUv;" +
            "void main(){ vec4 c=texture2D(uTexture,vUv); gl_FragColor=vec4(c.rgb,c.a*uAlpha); }";
    private static final String WORLD_SPRITE_VERTEX =
            "attribute vec3 aPosition; attribute vec2 aUv; uniform mat4 uMvp; varying vec2 vUv;" +
            "void main(){ vUv=aUv; gl_Position=uMvp*vec4(aPosition,1.0); }";
    private static final String WORLD_SPRITE_FRAGMENT =
            "precision mediump float; uniform sampler2D uTexture; uniform float uAlpha; varying vec2 vUv;" +
            "void main(){ vec4 c=texture2D(uTexture,vUv); if(c.a<0.015) discard; gl_FragColor=vec4(c.rgb,c.a*uAlpha); }";

    public GameRenderer(Context context, GameWorld world, GameInput input) {
        this.context = context.getApplicationContext();
        this.world = world;
        this.input = input;
        cubeBuffer = makeCube();
        spriteBuffer = ByteBuffer.allocateDirect(4 * 4 * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
        worldSpriteBuffer = ByteBuffer.allocateDirect(4 * 5 * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
    }

    @Override public void onSurfaceCreated(javax.microedition.khronos.opengles.GL10 gl,
                                           javax.microedition.khronos.egl.EGLConfig config) {
        GLES20.glClearColor(0.035f, 0.012f, 0.055f, 1f);
        GLES20.glEnable(GLES20.GL_DEPTH_TEST);
        GLES20.glDepthFunc(GLES20.GL_LEQUAL);
        colorProgram = buildProgram(VERTEX, FRAGMENT);
        spriteProgram = buildProgram(SPRITE_VERTEX, SPRITE_FRAGMENT);
        worldSpriteProgram = buildProgram(WORLD_SPRITE_VERTEX, WORLD_SPRITE_FRAGMENT);
        wsPos = GLES20.glGetAttribLocation(worldSpriteProgram, "aPosition");
        wsUv = GLES20.glGetAttribLocation(worldSpriteProgram, "aUv");
        wsMvp = GLES20.glGetUniformLocation(worldSpriteProgram, "uMvp");
        wsSampler = GLES20.glGetUniformLocation(worldSpriteProgram, "uTexture");
        wsAlpha = GLES20.glGetUniformLocation(worldSpriteProgram, "uAlpha");
        aPos = GLES20.glGetAttribLocation(colorProgram, "aPosition");
        aNormal = GLES20.glGetAttribLocation(colorProgram, "aNormal");
        uMvp = GLES20.glGetUniformLocation(colorProgram, "uMvp");
        uColor = GLES20.glGetUniformLocation(colorProgram, "uColor");
        sPos = GLES20.glGetAttribLocation(spriteProgram, "aPosition");
        sUv = GLES20.glGetAttribLocation(spriteProgram, "aUv");
        sSampler = GLES20.glGetUniformLocation(spriteProgram, "uTexture");
        sAlpha = GLES20.glGetUniformLocation(spriteProgram, "uAlpha");
        loadPortrait();
        loadCharacterAtlas();
        loadLayeredCharacterRig();
        animatedGif = new AnimatedGifTexture(context);
    }

    @Override public void onSurfaceChanged(javax.microedition.khronos.opengles.GL10 gl, int w, int h) {
        width = Math.max(1, w);
        height = Math.max(1, h);
        GLES20.glViewport(0, 0, width, height);
        Matrix.perspectiveM(projection, 0, 58f, (float)width / (float)height, .08f, 45f);
    }

    @Override public void onDrawFrame(javax.microedition.khronos.opengles.GL10 gl) {
        long now = System.nanoTime();
        float dt = lastFrame == 0 ? .016f : Math.min(.05f, (now - lastFrame) / 1_000_000_000f);
        lastFrame = now;
        world.update(input, dt);
        refreshUserLayeredRig(now);
        CharacterAnimator animator = world.getAnimator();
        CharacterAnimator.Clip requestedClip = animator.getClip();
        int rigDurationMs = layeredRig == null ? 0 : layeredRig.getOneShotDurationMs(requestedClip);
        CharacterAnimator.Pose pose = animator.update(dt, rigDurationMs);
        CharacterAnimator.Clip activeClip = animator.getClip();
        currentCharacterFrame = characterAtlas == null ? null
                : characterAtlas.advance(activeClip, dt);
        currentLayerFrames = layeredRig == null ? null
                : layeredRig.advance(activeClip, animator.getExpression().name(), dt);
        boolean layeredRigOwnsClip = layeredRig != null && layeredRig.hasAnimation(activeClip);
        if (animatedGif != null && !layeredRigOwnsClip) {
            if (activeClip != gifClip) {
                gifClip = activeClip;
                animatedGif.play(activeClip.name());
            }
            animatedGif.update();
        }

        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);
        float yaw = world.getYaw();
        float pitch = world.getPitch();
        float cp = (float)Math.cos(pitch);
        Matrix.setLookAtM(view, 0,
                world.getPlayerX(), 1.62f, world.getPlayerZ(),
                world.getPlayerX() + (float)Math.cos(yaw) * cp,
                1.62f + (float)Math.sin(pitch),
                world.getPlayerZ() + (float)Math.sin(yaw) * cp,
                0f, 1f, 0f);
        Matrix.multiplyMM(viewProjection, 0, projection, 0, view, 0);

        GLES20.glUseProgram(colorProgram);
        GLES20.glEnable(GLES20.GL_DEPTH_TEST);
        drawRoom();
        drawProps();
        drawAmbientMagic((float)(now * 1.0e-9));
        int characterTexture = activeCharacterTexture();
        if (!world.isMenu() && characterTexture != 0) drawWorldFamm(pose);
    }

    private void drawRoom() {
        drawBox(7f, -.18f, 7f, 14.2f, .34f, 14.2f, .105f, .075f, .13f);
        // Dark plum floor inlaid with alternating tiles.
        for (int z = 0; z < 14; z++) {
            for (int x = 0; x < 14; x++) {
                float c = ((x + z) & 1) == 0 ? .17f : .115f;
                drawBox(x + .5f, .012f, z + .5f, .97f, .025f, .97f, c, .075f, c + .035f);
            }
        }
        // Room shell.
        drawBox(7f, 2f, .12f, 14f, 4f, .24f, .12f, .065f, .16f);
        drawBox(.12f, 2f, 7f, .24f, 4f, 14f, .14f, .075f, .18f);
        drawBox(13.88f, 2f, 2.85f, .24f, 4f, 5.7f, .14f, .075f, .18f);
        drawBox(13.88f, 2f, 10.45f, .24f, 4f, 7.1f, .14f, .075f, .18f);
        drawBox(3.2f, 2f, 13.88f, 6.4f, 4f, .24f, .12f, .065f, .16f);
        drawBox(10.8f, 2f, 13.88f, 6.4f, 4f, .24f, .12f, .065f, .16f);
        // Reception counter, carved trim and shelves of old books.
        drawBox(7f, .67f, 4.1f, 5.5f, 1.25f, 1.05f, .19f, .095f, .18f);
        drawBox(7f, 1.34f, 4.1f, 5.75f, .12f, 1.22f, .72f, .32f, .56f);
        drawBox(7f, 1.43f, 3.48f, 5.2f, .07f, .09f, .88f, .48f, .71f);
        for (int row = 0; row < 2; row++) {
            drawBox(7f, 2.05f + row * .68f, 1.3f, 5.4f, .11f, .28f, .31f, .15f, .31f);
            for (int i = 0; i < 13; i++) {
                float x = 4.45f + i * .42f;
                float r = .55f + (i % 3) * .12f;
                float g = .20f + (i % 2) * .10f;
                drawBox(x, 1.79f + row * .68f, 1.32f, .25f, .26f, .12f, r, g, .46f);
                drawBox(x, 1.93f + row * .68f, 1.32f, .18f, .025f, .125f, .88f, .69f, .48f);
            }
        }
        // Pointed-arch neon windows on the far wall.
        for (float x : new float[]{2.1f, 11.9f}) {
            drawBox(x, 1.85f, .28f, 1.78f, 2.75f, .11f, .28f, .12f, .32f);
            drawBox(x, 1.88f, .34f, 1.5f, 2.45f, .055f, .75f, .28f, .68f);
            drawBox(x, 1.86f, .39f, 1.25f, 2.22f, .035f, .25f, .09f, .38f);
            for (float dx : new float[]{-.45f, -.15f, .15f, .45f})
                drawBox(x + dx, 1.86f, .42f, .035f, 2.28f, .035f, .9f, .34f, .78f);
            drawBox(x, 3.12f, .42f, 1.65f, .10f, .14f, .76f, .32f, .66f);
            drawBox(x, 3.35f, .42f, .14f, .45f, .14f, .78f, .36f, .72f);
        }
        // Columns and gothic moulding.
        for (float x : new float[]{.8f, 4.3f, 9.7f, 13.2f}) {
            drawBox(x, 1.85f, 5.5f, .23f, 3.65f, .23f, .28f, .16f, .34f);
            drawBox(x, 3.5f, 5.5f, .42f, .18f, .42f, .65f, .31f, .56f);
            drawBox(x, .18f, 5.5f, .42f, .18f, .42f, .65f, .31f, .56f);
        }
        // A suspended rune chandelier gives the open ceiling a stronger focal point.
        drawBox(7f, 3.73f, 6.65f, .11f, .48f, .11f, .48f, .30f, .52f);
        drawBox(7f, 3.48f, 6.65f, 1.22f, .075f, .075f, .68f, .36f, .62f);
        drawBox(7f, 3.48f, 6.65f, .075f, .075f, 1.22f, .68f, .36f, .62f);
        for (float dx : new float[]{-.48f, .48f}) {
            for (float dz : new float[]{-.48f, .48f}) {
                drawBox(7f + dx, 3.30f, 6.65f + dz, .22f, .22f, .22f, .73f, .35f, .70f);
            }
        }
        drawBox(7f, 3.16f, 6.65f, .30f, .30f, .30f, .90f, .61f, .87f);

        // Tables, stools, lanterns and sideboards.
        drawBox(3.3f, .74f, 7.2f, 1.3f, .14f, 1.05f, .31f, .19f, .31f);
        drawBox(3.3f, .35f, 7.2f, .12f, .75f, .12f, .24f, .15f, .26f);
        drawBox(10.7f, .74f, 8.2f, 1.3f, .14f, 1.05f, .31f, .19f, .31f);
        drawBox(10.7f, .35f, 8.2f, .12f, .75f, .12f, .24f, .15f, .26f);
        for (float x : new float[]{1.1f, 12.7f}) {
            drawBox(x, 1.05f, 6.7f, .3f, .62f, .3f, .31f, .16f, .31f);
            drawBox(x, 1.42f, 6.7f, .09f, .22f, .09f, .95f, .48f, .82f);
        }
        // The secret chamber becomes visible after the mirror is activated.
        if (world.isSecretOpen()) {
            drawBox(16.2f, -.12f, 6.4f, 3.5f, .24f, 6.2f, .12f, .07f, .17f);
            drawBox(16.2f, 2f, 3.32f, 3.5f, 4f, .18f, .17f, .075f, .2f);
            drawBox(18f, 2f, 6.3f, .18f, 4f, 6.1f, .17f, .075f, .2f);
            drawBox(16.2f, 2f, 9.47f, 3.5f, 4f, .18f, .17f, .075f, .2f);
            drawBox(16.2f, .76f, 4.7f, 1.35f, .14f, .65f, .31f, .18f, .32f);
            drawBox(16.2f, 1.5f, 4.45f, .08f, 1.2f, .08f, .68f, .35f, .58f);
        }
    }

    /**
     * Draw the supplied Famm artwork as a world-space billboard behind the counter.
     * The counter is rendered first and writes depth, so its top naturally occludes
     * the lower part of the sprite, making her appear to stand behind the bar.
     */
    private void drawWorldFamm(CharacterAnimator.Pose pose) {
        CharacterRenderSource source = getCharacterRenderSource();
        if (source == CharacterRenderSource.LAYERED_RIG) {
            drawWorldFammLayers(pose);
            return;
        }
        int characterTexture = activeCharacterTexture();
        CharacterSpriteAtlas.Frame frame = source == CharacterRenderSource.FLIPBOOK
                ? currentCharacterFrame : null;
        if (source == CharacterRenderSource.NONE || characterTexture == 0) return;

        float time = (float)(System.nanoTime() * 1.0e-9);
        float bob = (float)Math.sin(time * 2.0f) * .025f + pose.offsetY * .20f;
        float scale = Math.max(.94f, Math.min(1.06f, pose.scale));
        float spriteHeight = 3.72f * scale;
        float aspect;
        if (frame != null) {
            aspect = (float) frame.width / Math.max(1, frame.height);
        } else if (source == CharacterRenderSource.GIF && animatedGif != null && animatedGif.isReady()) {
            aspect = animatedGif.getAspect();
        } else {
            aspect = portrait == null ? .68f
                    : (float) portrait.getWidth() / Math.max(1, portrait.getHeight());
        }
        float spriteWidth = spriteHeight * aspect;
        float u0 = frame == null ? 0f : frame.u0;
        float u1 = frame == null ? 1f : frame.u1;
        float vTop = frame == null ? 0f : frame.vTop;
        float vBottom = frame == null ? 1f : frame.vBottom;
        float centerX = 7.0f + pose.offsetX * 5.0f;
        float bottomY = .18f + bob;
        float topY = bottomY + spriteHeight;
        float z = 2.70f;

        float left = -spriteWidth * .5f;
        float right = spriteWidth * .5f;
        float centerY = (bottomY + topY) * .5f;
        float halfH = spriteHeight * .5f;
        float angle = (float)Math.toRadians(pose.rotation + pose.hairSway * .12f);
        float co = (float)Math.cos(angle);
        float si = (float)Math.sin(angle);
        float[] vertices = {
                centerX + left * co - (-halfH) * si, centerY + left * si + (-halfH) * co, z, u0, vBottom,
                centerX + right * co - (-halfH) * si, centerY + right * si + (-halfH) * co, z, u1, vBottom,
                centerX + left * co - halfH * si, centerY + left * si + halfH * co, z, u0, vTop,
                centerX + right * co - halfH * si, centerY + right * si + halfH * co, z, u1, vTop
        };
        worldSpriteBuffer.clear();
        worldSpriteBuffer.put(vertices).position(0);

        Matrix.setIdentityM(model, 0);
        Matrix.multiplyMM(mvp, 0, viewProjection, 0, model, 0);

        GLES20.glUseProgram(worldSpriteProgram);
        GLES20.glEnable(GLES20.GL_DEPTH_TEST);
        GLES20.glEnable(GLES20.GL_BLEND);
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA);
        GLES20.glDepthMask(false);

        GLES20.glUniformMatrix4fv(wsMvp, 1, false, mvp, 0);
        GLES20.glUniform1i(wsSampler, 0);
        GLES20.glUniform1f(wsAlpha, pose.alpha);
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, characterTexture);

        worldSpriteBuffer.position(0);
        GLES20.glEnableVertexAttribArray(wsPos);
        GLES20.glVertexAttribPointer(wsPos, 3, GLES20.GL_FLOAT, false, 20, worldSpriteBuffer);
        worldSpriteBuffer.position(3);
        GLES20.glEnableVertexAttribArray(wsUv);
        GLES20.glVertexAttribPointer(wsUv, 2, GLES20.GL_FLOAT, false, 20, worldSpriteBuffer);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4);

        GLES20.glDepthMask(true);
        GLES20.glDisable(GLES20.GL_BLEND);
        GLES20.glUseProgram(colorProgram);

        // A small non-consumable arcane charm appears in her raised hand during greetings.
        if (pose.armLift > 4f) {
            float lift = Math.min(.34f, pose.armLift * .009f);
            float handX = 7.72f + pose.armSwing * .0025f;
            float handY = 2.26f + lift + bob;
            drawBox(handX, handY, 2.52f, .15f, .24f, .13f, .78f, .31f, .72f);
            drawBox(handX, handY + .15f, 2.52f, .10f, .08f, .10f, .95f, .64f, .91f);
            drawBox(handX, handY - .15f, 2.52f, .11f, .07f, .11f, .54f, .27f, .68f);
        }
    }

    /** Renders each transparent rig layer in z-order with its own pivot and transforms. */
    private void drawWorldFammLayers(CharacterAnimator.Pose pose) {
        if (layeredRig == null || currentLayerFrames == null || currentLayerFrames.isEmpty()) return;
        float time = (float)(System.nanoTime() * 1.0e-9);
        float bob = (float)Math.sin(time * 2.0f) * .025f + pose.offsetY * .20f;
        float globalScale = Math.max(.94f, Math.min(1.06f, pose.scale));
        float spriteHeight = 3.72f * globalScale;
        float spriteWidth = spriteHeight * layeredRig.getCanvasAspect();
        float centerX = 7.0f + pose.offsetX * 5.0f;
        float centerY = .18f + bob + spriteHeight * .5f;
        float centerZ = 2.70f;
        float globalAngle = (float)Math.toRadians(pose.rotation);
        float globalCos = (float)Math.cos(globalAngle);
        float globalSin = (float)Math.sin(globalAngle);

        GLES20.glUseProgram(worldSpriteProgram);
        GLES20.glEnable(GLES20.GL_DEPTH_TEST);
        GLES20.glEnable(GLES20.GL_BLEND);
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA);
        GLES20.glDepthMask(false);
        GLES20.glUniformMatrix4fv(wsMvp, 1, false, viewProjection, 0);
        GLES20.glUniform1i(wsSampler, 0);
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, layeredRig.getTextureId());

        for (LayeredCharacterRig.LayerFrame layer : currentLayerFrames) {
            float x0 = (layer.x - .5f) * spriteWidth;
            float x1 = (layer.x + layer.w - .5f) * spriteWidth;
            float yTop = (.5f - layer.y) * spriteHeight;
            float yBottom = (.5f - layer.y - layer.h) * spriteHeight;
            float pivotX = (layer.x + layer.w * layer.pivotX - .5f + layer.offsetX) * spriteWidth;
            float pivotY = (.5f - layer.y - layer.h * layer.pivotY + layer.offsetY) * spriteHeight;
            float angle = (float)Math.toRadians(layer.rotation);
            float cos = (float)Math.cos(angle);
            float sin = (float)Math.sin(angle);

            float[][] corners = {
                    {x0,yBottom,layer.u0,layer.vBottom},
                    {x1,yBottom,layer.u1,layer.vBottom},
                    {x0,yTop,layer.u0,layer.vTop},
                    {x1,yTop,layer.u1,layer.vTop}
            };
            float[] data = new float[20];
            for (int i = 0; i < 4; i++) {
                float dx = (corners[i][0] - pivotX) * layer.scaleX;
                float dy = (corners[i][1] - pivotY) * layer.scaleY;
                float px = pivotX + dx * cos - dy * sin;
                float py = pivotY + dx * sin + dy * cos;
                float gx = px * globalCos - py * globalSin;
                float gy = px * globalSin + py * globalCos;
                data[i * 5] = centerX + gx;
                data[i * 5 + 1] = centerY + gy;
                data[i * 5 + 2] = centerZ + layer.z * .0001f;
                data[i * 5 + 3] = corners[i][2];
                data[i * 5 + 4] = corners[i][3];
            }

            worldSpriteBuffer.clear();
            worldSpriteBuffer.put(data).position(0);
            GLES20.glUniform1f(wsAlpha, pose.alpha * layer.alpha);
            worldSpriteBuffer.position(0);
            GLES20.glEnableVertexAttribArray(wsPos);
            GLES20.glVertexAttribPointer(wsPos, 3, GLES20.GL_FLOAT, false, 20, worldSpriteBuffer);
            worldSpriteBuffer.position(3);
            GLES20.glEnableVertexAttribArray(wsUv);
            GLES20.glVertexAttribPointer(wsUv, 2, GLES20.GL_FLOAT, false, 20, worldSpriteBuffer);
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4);
        }

        GLES20.glDepthMask(true);
        GLES20.glDisable(GLES20.GL_BLEND);
        GLES20.glUseProgram(colorProgram);
    }

    private void drawProps() {
        // Three non-consumable memory sigils on low stone plinths.
        float[][] p = {{2.5f, 8.4f}, {11.2f, 9.6f}, {10.8f, 3.0f}};
        float[][] colors = {{1f, .28f, .72f}, {.56f, .40f, 1f}, {.30f, .86f, .82f}};
        float now = (float)(System.nanoTime() * 1.0e-9);
        for (int i = 0; i < 3; i++) {
            if (world.isSigilCollected(i)) continue;
            float x = p[i][0], z = p[i][1];
            float[] c = colors[i];
            float bob = (float)Math.sin(now * 1.8f + i * 1.7f) * .045f;
            drawBox(x, .12f, z, .72f, .12f, .72f, .24f, .12f, .31f);
            drawBox(x, .22f, z, .54f, .055f, .54f, .56f, .29f, .54f);
            drawRotatedBoxY(x, .42f + bob, z, .30f, .30f, .30f,
                    now * 38f + i * 120f, c[0] * .55f, c[1] * .55f, c[2] * .55f);
            drawBox(x, .62f + bob, z, .17f, .17f, .17f, c[0], c[1], c[2]);
            drawBox(x, .77f + bob, z, .085f, .12f, .085f, .92f, .78f, .94f);
            drawBox(x - .29f, .28f, z, .055f, .12f, .055f, c[0] * .8f, c[1] * .8f, c[2] * .8f);
            drawBox(x + .29f, .28f, z, .055f, .12f, .055f, c[0] * .8f, c[1] * .8f, c[2] * .8f);
        }
        // Magic mirror.
        drawBox(12.4f, 1.55f, 2.15f, .22f, 2.65f, 1.45f, .30f, .15f, .35f);
        float mirrorPulse = .5f + .5f * (float)Math.sin(now * (world.isMirrorOpened() ? 3.2f : 1.35f));
        float mirrorPower = world.isMirrorOpened() ? .68f + mirrorPulse * .22f : .34f + mirrorPulse * .08f;
        drawRotatedBoxY(12.25f, 1.55f, 2.10f, .08f, 2.34f, 1.17f,
                (float)Math.sin(now * .7f) * 1.8f,
                mirrorPower, mirrorPower * .66f, Math.min(1f, mirrorPower + .18f));
        if (!world.isSecretOpen()) {
            drawBox(14.15f, 1.8f, 6.8f, .18f, 3.5f, 1.25f, .32f, .14f, .36f);
            drawBox(14.03f, 1.75f, 6.8f, .10f, 3.1f, 1.0f, .16f, .08f, .22f);
        }
        // Collectible lore props in the first room.
        drawBox(3.2f, .88f, 5.7f, .55f, .30f, .48f, .48f, .28f, .48f);
        drawBox(2.4f, .93f, 10.2f, .62f, .14f, .48f, .48f, .24f, .34f);
        if (world.isSecretOpen()) {
            if (!world.isPaintingFound()) {
                drawBox(16.2f, 1.75f, 3.55f, .12f, 1.4f, 1.0f, .72f, .39f, .61f);
                drawBox(16.10f, 1.75f, 3.50f, .06f, 1.18f, .78f, .23f, .12f, .28f);
            }
            if (!world.isMemoryFound()) {
                float memoryBob = (float)Math.sin(now * 2.4f) * .10f;
                float memoryPulse = .72f + .22f * (float)Math.sin(now * 4.1f);
                drawBox(17.1f, .25f, 7f, .42f, .10f, .42f, .30f, .2f, .42f);
                drawRotatedBoxY(17.1f, .57f + memoryBob, 7f, .20f, .42f, .20f,
                        now * 58f, .5f * memoryPulse, .65f * memoryPulse, memoryPulse);
            }
            if (!world.isSpiritFreed()) {
                drawBox(15.7f, .85f, 9f, .24f, .24f, .24f, .33f, .88f, .82f);
            }
            drawBox(17f, .25f, 4.3f, 1.0f, .18f, .82f, .35f, .22f, .42f);
        }
    }

    /** Small looping motes keep the character, sigils and mirror visibly alive without external art. */
    private void drawAmbientMagic(float time) {
        // A slow orbit of tiny motes around Famm's portrait.
        for (int i = 0; i < 7; i++) {
            float phase = time * (0.72f + (i % 3) * .11f) + i * 0.8976f;
            float x = 7.0f + (float)Math.cos(phase) * (.54f + (i % 2) * .12f);
            float y = 1.0f + (i * .29f + time * .24f) % 2.35f;
            float z = 2.48f + (float)Math.sin(phase) * .07f;
            float pulse = .026f + .012f * (float)Math.sin(time * 4f + i);
            drawBox(x, y, z, pulse, pulse * 1.35f, pulse,
                    .62f + .30f * (float)Math.sin(phase),
                    .28f, .78f);
        }

        // Floating particles spiral around the mirror; the effect brightens when unlocked.
        float mirrorIntensity = world.isMirrorOpened() ? 1f : .55f;
        for (int i = 0; i < 4; i++) {
            float phase = time * 1.25f + i * (float)(Math.PI * .5);
            float x = 12.25f + (float)Math.cos(phase) * .48f;
            float y = 1.55f + (float)Math.sin(phase * .82f) * .82f;
            float size = .025f + .012f * (float)Math.sin(time * 3f + i);
            drawBox(x, y, 1.83f, size, size, size,
                    .48f * mirrorIntensity, .28f * mirrorIntensity,
                    .86f * mirrorIntensity);
        }

        // The hidden memory chamber gets its own drifting blue motes after it opens.
        if (world.isSecretOpen()) {
            for (int i = 0; i < 3; i++) {
                float phase = time * .9f + i * 2.0944f;
                float x = 17.1f + (float)Math.cos(phase) * .38f;
                float y = 1.0f + (float)Math.sin(phase * 1.3f) * .48f;
                float z = 7.0f + (float)Math.sin(phase) * .32f;
                drawBox(x, y, z, .035f, .045f, .035f, .34f, .72f, 1f);
            }
        }
    }

    private void drawRotatedBoxY(float x, float y, float z, float sx, float sy, float sz,
                                 float angleDegrees, float r, float g, float b) {
        Matrix.setIdentityM(model, 0);
        Matrix.translateM(model, 0, x, y, z);
        Matrix.rotateM(model, 0, angleDegrees, 0f, 1f, 0f);
        Matrix.scaleM(model, 0, sx, sy, sz);
        Matrix.multiplyMM(mvp, 0, viewProjection, 0, model, 0);
        GLES20.glUniformMatrix4fv(uMvp, 1, false, mvp, 0);
        GLES20.glUniform4f(uColor, r, g, b, 1f);
        cubeBuffer.position(0);
        GLES20.glEnableVertexAttribArray(aPos);
        GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, 24, cubeBuffer);
        cubeBuffer.position(3);
        GLES20.glEnableVertexAttribArray(aNormal);
        GLES20.glVertexAttribPointer(aNormal, 3, GLES20.GL_FLOAT, false, 24, cubeBuffer);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 36);
    }

    private void drawBox(float x, float y, float z, float sx, float sy, float sz,
                         float r, float g, float b) {
        Matrix.setIdentityM(model, 0);
        Matrix.translateM(model, 0, x, y, z);
        Matrix.scaleM(model, 0, sx, sy, sz);
        Matrix.multiplyMM(mvp, 0, viewProjection, 0, model, 0);
        GLES20.glUniformMatrix4fv(uMvp, 1, false, mvp, 0);
        GLES20.glUniform4f(uColor, r, g, b, 1f);
        cubeBuffer.position(0);
        GLES20.glEnableVertexAttribArray(aPos);
        GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, 24, cubeBuffer);
        cubeBuffer.position(3);
        GLES20.glEnableVertexAttribArray(aNormal);
        GLES20.glVertexAttribPointer(aNormal, 3, GLES20.GL_FLOAT, false, 24, cubeBuffer);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 36);
    }

    private void drawPortrait(CharacterAnimator.Pose pose) {
        int characterTexture = activeCharacterTexture();
        CharacterSpriteAtlas.Frame frame = currentCharacterFrame;
        if (characterTexture == 0 || (frame == null && portrait == null && animatedGif == null)) return;

        GLES20.glDisable(GLES20.GL_DEPTH_TEST);
        GLES20.glEnable(GLES20.GL_BLEND);
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA);
        GLES20.glUseProgram(spriteProgram);

        float aspect = frame != null ? (float)frame.width / Math.max(1, frame.height)
                : (animatedGif != null && animatedGif.isReady() ? animatedGif.getAspect()
                : (portrait == null ? .68f : (float)portrait.getWidth() / Math.max(1, portrait.getHeight())));
        float u0 = frame == null ? 0f : frame.u0;
        float u1 = frame == null ? 1f : frame.u1;
        float vTop = frame == null ? 0f : frame.vTop;
        float vBottom = frame == null ? 1f : frame.vBottom;
        float spriteHeight = world.isMenu() ? 1.35f : .98f;
        float screenAspect = (float)width / (float)height;
        float spriteWidth = spriteHeight * aspect / screenAspect;
        float centerX = world.isMenu() ? 0f : .76f;
        float bottom = world.isMenu() ? -1.02f + pose.offsetY : -.99f + pose.offsetY * .35f;
        float cx = centerX + pose.offsetX;
        float cy = bottom + spriteHeight * .5f;
        float halfW = spriteWidth * .5f * pose.scale;
        float halfH = spriteHeight * .5f * pose.scale;
        float angle = (float)Math.toRadians(pose.rotation);
        float co = (float)Math.cos(angle), si = (float)Math.sin(angle);
        float[][] corners = {{-halfW,-halfH,u0,vBottom},{halfW,-halfH,u1,vBottom},
                {-halfW,halfH,u0,vTop},{halfW,halfH,u1,vTop}};
        float[] data = new float[16];
        for (int i = 0; i < 4; i++) {
            float x = corners[i][0], y = corners[i][1];
            data[i*4] = cx + x*co - y*si;
            data[i*4+1] = cy + x*si + y*co;
            data[i*4+2] = corners[i][2];
            data[i*4+3] = corners[i][3];
        }
        spriteBuffer.clear();
        spriteBuffer.put(data).position(0);
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, characterTexture);
        GLES20.glUniform1i(sSampler, 0);
        GLES20.glUniform1f(sAlpha, pose.alpha);
        GLES20.glEnableVertexAttribArray(sPos);
        GLES20.glVertexAttribPointer(sPos, 2, GLES20.GL_FLOAT, false, 16, spriteBuffer);
        spriteBuffer.position(2);
        GLES20.glEnableVertexAttribArray(sUv);
        GLES20.glVertexAttribPointer(sUv, 2, GLES20.GL_FLOAT, false, 16, spriteBuffer);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4);
        GLES20.glDisable(GLES20.GL_BLEND);
        GLES20.glEnable(GLES20.GL_DEPTH_TEST);
    }

    private Bitmap makePortraitCutout(Bitmap source) {
        int w = source.getWidth();
        int h = source.getHeight();
        Bitmap output = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas imageCanvas = new Canvas(output);
        imageCanvas.drawBitmap(source, 0f, 0f, null);

        Bitmap mask = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas maskCanvas = new Canvas(mask);
        Paint white = new Paint(Paint.ANTI_ALIAS_FLAG);
        white.setColor(0xFFFFFFFF);
        Path silhouette = new Path();
        float[][] points = {
                {.0367f,.195f},{.061f,.138f},{.124f,.084f},{.202f,.044f},
                {.292f,.025f},{.392f,.023f},{.480f,.010f},{.586f,.018f},
                {.684f,.035f},{.776f,.069f},{.861f,.114f},{.949f,.182f},
                {.984f,.264f},{.963f,.333f},{.929f,.400f},{.955f,.460f},
                {.931f,.525f},{.918f,.591f},{.931f,.686f},{.918f,.786f},
                {.900f,.881f},{.898f,.999f},{.094f,.999f},{.088f,.921f},
                {.065f,.840f},{.053f,.752f},{.029f,.667f},{.008f,.585f},
                {.016f,.503f},{.039f,.430f},{.012f,.356f},{.016f,.277f}
        };
        silhouette.moveTo(points[0][0] * w, points[0][1] * h);
        for (int i = 1; i < points.length; i++) {
            silhouette.lineTo(points[i][0] * w, points[i][1] * h);
        }
        silhouette.close();
        maskCanvas.drawPath(silhouette, white);

        Paint dstIn = new Paint(Paint.ANTI_ALIAS_FLAG);
        dstIn.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
        imageCanvas.drawBitmap(mask, 0f, 0f, dstIn);
        dstIn.setXfermode(null);
        mask.recycle();
        if (source != output) source.recycle();
        return output;
    }

    private void loadCharacterAtlas() {
        characterAtlas = CharacterSpriteAtlas.load(context);
        if (characterAtlas != null && !characterAtlas.uploadTexture()) {
            characterAtlas = null;
            currentCharacterFrame = null;
        }
    }

    private void loadLayeredCharacterRig() {
        layeredRigVersion = LayeredCharacterRig.installedRigVersion(context);
        layeredRig = LayeredCharacterRig.load(context);
        if (layeredRig != null && !layeredRig.uploadTexture()) {
            layeredRig = null;
            currentLayerFrames = null;
        }
    }

    /** Reload a newly imported rig on the OpenGL thread without restarting the activity. */
    private void refreshUserLayeredRig(long nowNs) {
        if (nowNs - lastRigProbeNs < 1_000_000_000L) return;
        lastRigProbeNs = nowNs;
        long version = LayeredCharacterRig.installedRigVersion(context);
        if (version == layeredRigVersion) return;

        LayeredCharacterRig replacement = LayeredCharacterRig.load(context);
        if (replacement == null || !replacement.uploadTexture()) {
            if (replacement != null) replacement.releaseTexture();
            if (version == 0L) {
                LayeredCharacterRig previous = layeredRig;
                layeredRig = null;
                currentLayerFrames = null;
                layeredRigVersion = 0L;
                if (previous != null) previous.releaseTexture();
            } else {
                // A failed non-empty install must not replace the last valid rig.
                layeredRigVersion = version;
            }
            return;
        }

        LayeredCharacterRig previous = layeredRig;
        layeredRig = replacement;
        currentLayerFrames = null;
        layeredRigVersion = version;
        if (previous != null) previous.releaseTexture();
    }

    /** Resolve once so the chosen texture and its drawing/UV path always agree. */
    private CharacterRenderSource getCharacterRenderSource() {
        boolean rigReady = layeredRig != null && currentLayerFrames != null
                && !currentLayerFrames.isEmpty() && layeredRig.getTextureId() != 0;
        boolean rigHasClip = rigReady && layeredRig.hasAnimation(world.getAnimator().getClip());
        boolean gifReady = animatedGif != null && animatedGif.isReady()
                && animatedGif.getTextureId() != 0;
        boolean flipbookReady = characterAtlas != null && currentCharacterFrame != null
                && characterAtlas.getTextureId() != 0;
        boolean portraitReady = portraitTexture != 0 && portrait != null;
        return CharacterRenderSource.choose(
                rigReady, rigHasClip, gifReady, flipbookReady, portraitReady);
    }

    private int activeCharacterTexture() {
        switch (getCharacterRenderSource()) {
            case LAYERED_RIG:
                return layeredRig == null ? 0 : layeredRig.getTextureId();
            case GIF:
                return animatedGif == null ? 0 : animatedGif.getTextureId();
            case FLIPBOOK:
                return characterAtlas == null ? 0 : characterAtlas.getTextureId();
            case PORTRAIT:
                return portraitTexture;
            default:
                return 0;
        }
    }

    private void loadPortrait() {
        try {
            InputStream stream = context.getAssets().open("famm_portrait.webp");
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inScaled = false;
            portrait = BitmapFactory.decodeStream(stream, null, options);
            stream.close();
            if (portrait != null) portrait = makePortraitCutout(portrait);
            if (portrait != null) {
                int[] texture = new int[1];
                GLES20.glGenTextures(1, texture, 0);
                portraitTexture = texture[0];
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, portraitTexture);
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR);
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR);
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE);
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE);
                GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, portrait, 0);
            }
        } catch (Exception ignored) {
            portrait = null;
        }
    }

    private FloatBuffer makeCube() {
        float[] vertices = new float[36 * 6];
        int[] cursor = {0};
        face(vertices,cursor,new float[]{-.5f,-.5f,.5f},new float[]{.5f,-.5f,.5f},
                new float[]{.5f,.5f,.5f},new float[]{-.5f,.5f,.5f},0,0,1);
        face(vertices,cursor,new float[]{.5f,-.5f,-.5f},new float[]{-.5f,-.5f,-.5f},
                new float[]{-.5f,.5f,-.5f},new float[]{.5f,.5f,-.5f},0,0,-1);
        face(vertices,cursor,new float[]{-.5f,-.5f,-.5f},new float[]{-.5f,-.5f,.5f},
                new float[]{-.5f,.5f,.5f},new float[]{-.5f,.5f,-.5f},-1,0,0);
        face(vertices,cursor,new float[]{.5f,-.5f,.5f},new float[]{.5f,-.5f,-.5f},
                new float[]{.5f,.5f,-.5f},new float[]{.5f,.5f,.5f},1,0,0);
        face(vertices,cursor,new float[]{-.5f,.5f,.5f},new float[]{.5f,.5f,.5f},
                new float[]{.5f,.5f,-.5f},new float[]{-.5f,.5f,-.5f},0,1,0);
        face(vertices,cursor,new float[]{-.5f,-.5f,-.5f},new float[]{.5f,-.5f,-.5f},
                new float[]{.5f,-.5f,.5f},new float[]{-.5f,-.5f,.5f},0,-1,0);
        FloatBuffer buffer = ByteBuffer.allocateDirect(vertices.length * 4)
                .order(ByteOrder.nativeOrder()).asFloatBuffer();
        buffer.put(vertices).position(0);
        return buffer;
    }

    private void face(float[] out, int[] cursor, float[] a, float[] b, float[] c, float[] d,
                      float nx, float ny, float nz) {
        float[][] points = {a,b,c,a,c,d};
        for (float[] p : points) {
            out[cursor[0]++] = p[0]; out[cursor[0]++] = p[1]; out[cursor[0]++] = p[2];
            out[cursor[0]++] = nx; out[cursor[0]++] = ny; out[cursor[0]++] = nz;
        }
    }

    private int buildProgram(String vertex, String fragment) {
        int vs = compileShader(GLES20.GL_VERTEX_SHADER, vertex);
        int fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fragment);
        int program = GLES20.glCreateProgram();
        GLES20.glAttachShader(program, vs);
        GLES20.glAttachShader(program, fs);
        GLES20.glLinkProgram(program);
        int[] status = new int[1];
        GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, status, 0);
        if (status[0] == 0) {
            String error = GLES20.glGetProgramInfoLog(program);
            GLES20.glDeleteProgram(program);
            throw new IllegalStateException("Shader link failed: " + error);
        }
        GLES20.glDeleteShader(vs);
        GLES20.glDeleteShader(fs);
        return program;
    }

    private int compileShader(int type, String source) {
        int shader = GLES20.glCreateShader(type);
        GLES20.glShaderSource(shader, source);
        GLES20.glCompileShader(shader);
        int[] status = new int[1];
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0);
        if (status[0] == 0) {
            String error = GLES20.glGetShaderInfoLog(shader);
            GLES20.glDeleteShader(shader);
            throw new IllegalStateException("Shader compile failed: " + error);
        }
        return shader;
    }
}
