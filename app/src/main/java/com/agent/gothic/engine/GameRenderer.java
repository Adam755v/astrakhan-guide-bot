package com.agent.gothic.engine;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.opengl.GLUtils;
import android.opengl.Matrix;
import java.io.InputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;

public final class GameRenderer implements GLSurfaceView.Renderer {
    private final Context context;
    private final GameWorld world;
    private final GameInput input;
    private int width = 1, height = 1;
    private int colorProgram, spriteProgram, portraitTexture, fullBodyProgram, fullBodyTexture;
    private int aPos, aNormal, uMvp, uColor;
    private int sPos, sUv, sSampler, sAlpha;
    private int fbPos, fbUv, fbMvp, fbSampler, fbAlpha;
    private FloatBuffer cubeBuffer, spriteBuffer, fullBodyBuffer;
    private volatile Bitmap fullBodyPending;
    private volatile boolean fullBodyLoadStarted;
    private final float[] projection = new float[16];
    private final float[] view = new float[16];
    private final float[] viewProjection = new float[16];
    private final float[] model = new float[16];
    private final float[] mvp = new float[16];
    private Bitmap portrait;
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

    private static final String FULL_BODY_VERTEX =
            "attribute vec3 aWorldPosition; attribute vec2 aUv; uniform mat4 uMvp; varying vec2 vUv;" +
            "void main(){ vUv=aUv; gl_Position=uMvp*vec4(aWorldPosition,1.0); }";
    private static final String FULL_BODY_FRAGMENT =
            "precision mediump float; uniform sampler2D uTexture; uniform float uAlpha; varying vec2 vUv;" +
            "void main(){ vec4 c=texture2D(uTexture,vUv); " +
            "float whiteBg=step(0.935,c.r)*step(0.935,c.g)*step(0.935,c.b); " +
            "float a=c.a*(1.0-whiteBg)*uAlpha; if(a<0.035) discard; gl_FragColor=vec4(c.rgb,a); }";
    private static final String FULL_BODY_SHEET_URL =
            "https://livedoor.blogimg.jp/hatima/imgs/d/5/d52cb015.png";

    public GameRenderer(Context context, GameWorld world, GameInput input) {
        this.context = context.getApplicationContext();
        this.world = world;
        this.input = input;
        cubeBuffer = makeCube();
        spriteBuffer = ByteBuffer.allocateDirect(4 * 4 * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
        fullBodyBuffer = ByteBuffer.allocateDirect(4 * 5 * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
    }

    @Override public void onSurfaceCreated(javax.microedition.khronos.opengles.GL10 gl,
                                           javax.microedition.khronos.egl.EGLConfig config) {
        GLES20.glClearColor(0.035f, 0.012f, 0.055f, 1f);
        GLES20.glEnable(GLES20.GL_DEPTH_TEST);
        GLES20.glDepthFunc(GLES20.GL_LEQUAL);
        colorProgram = buildProgram(VERTEX, FRAGMENT);
        spriteProgram = buildProgram(SPRITE_VERTEX, SPRITE_FRAGMENT);
        fullBodyProgram = buildProgram(FULL_BODY_VERTEX, FULL_BODY_FRAGMENT);
        fbPos = GLES20.glGetAttribLocation(fullBodyProgram, "aWorldPosition");
        fbUv = GLES20.glGetAttribLocation(fullBodyProgram, "aUv");
        fbMvp = GLES20.glGetUniformLocation(fullBodyProgram, "uMvp");
        fbSampler = GLES20.glGetUniformLocation(fullBodyProgram, "uTexture");
        fbAlpha = GLES20.glGetUniformLocation(fullBodyProgram, "uAlpha");
        aPos = GLES20.glGetAttribLocation(colorProgram, "aPosition");
        aNormal = GLES20.glGetAttribLocation(colorProgram, "aNormal");
        uMvp = GLES20.glGetUniformLocation(colorProgram, "uMvp");
        uColor = GLES20.glGetUniformLocation(colorProgram, "uColor");
        sPos = GLES20.glGetAttribLocation(spriteProgram, "aPosition");
        sUv = GLES20.glGetAttribLocation(spriteProgram, "aUv");
        sSampler = GLES20.glGetUniformLocation(spriteProgram, "uTexture");
        sAlpha = GLES20.glGetUniformLocation(spriteProgram, "uAlpha");
        loadPortrait();
    }

    @Override public void onSurfaceChanged(javax.microedition.khronos.opengles.GL10 gl, int w, int h) {
        width = Math.max(1, w);
        height = Math.max(1, h);
        GLES20.glViewport(0, 0, width, height);
        Matrix.perspectiveM(projection, 0, 65f, (float)width / (float)height, .08f, 45f);
    }

    @Override public void onDrawFrame(javax.microedition.khronos.opengles.GL10 gl) {
        long now = System.nanoTime();
        float dt = lastFrame == 0 ? .016f : Math.min(.05f, (now - lastFrame) / 1_000_000_000f);
        lastFrame = now;
        world.update(input, dt);
        CharacterAnimator.Pose pose = world.getAnimator().update(dt);

        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);
        Matrix.setLookAtM(view, 0,
                world.getPlayerX(), 1.62f, world.getPlayerZ(),
                world.getPlayerX() + (float)Math.cos(world.getYaw()), 1.62f,
                world.getPlayerZ() + (float)Math.sin(world.getYaw()),
                0f, 1f, 0f);
        Matrix.multiplyMM(viewProjection, 0, projection, 0, view, 0);

        GLES20.glUseProgram(colorProgram);
        GLES20.glEnable(GLES20.GL_DEPTH_TEST);
        drawRoom();
        drawProps();
        uploadPendingFullBodyTexture();
        if (!world.isMenu()) drawFammCharacter(pose);
        if (portraitTexture != 0 && (world.isMenu() || world.hasDialogue())) drawPortrait(pose);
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
        // Bar counter, carved trim and bottle shelves.
        drawBox(7f, .67f, 4.1f, 5.5f, 1.25f, 1.05f, .19f, .095f, .18f);
        drawBox(7f, 1.34f, 4.1f, 5.75f, .12f, 1.22f, .72f, .32f, .56f);
        drawBox(7f, 1.43f, 3.48f, 5.2f, .07f, .09f, .88f, .48f, .71f);
        for (int row = 0; row < 2; row++) {
            drawBox(7f, 2.05f + row * .68f, 1.3f, 5.4f, .11f, .28f, .31f, .15f, .31f);
            for (int i = 0; i < 13; i++) {
                float x = 4.45f + i * .42f;
                float r = .55f + (i % 3) * .12f;
                float g = .20f + (i % 2) * .10f;
                drawBox(x, 1.81f + row * .68f, 1.32f, .12f, .36f, .15f, r, g, .63f);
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
     * Full-height stylized 3D Famm NPC. Built from the engine's own low-poly
     * primitives so she is visible behind the counter even without a sprite sheet.
     * The supplied portrait remains the dialogue/menu close-up.
     */
    /**
     * Full-body front view, rendered as a 2D plane inside the actual 3D bar.
     * The counter remains in the depth buffer and naturally hides the lower part.
     */
    private void drawFullBodySprite(CharacterAnimator.Pose pose) {
        GLES20.glUseProgram(fullBodyProgram);
        GLES20.glEnable(GLES20.GL_DEPTH_TEST);
        GLES20.glEnable(GLES20.GL_BLEND);
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA);
        GLES20.glDepthMask(false);

        float time = (float)(System.nanoTime() * 1.0e-9);
        float bob = (float)Math.sin(time * 2.0f) * .022f + pose.offsetY * .30f;
        float halfWidth = .98f * pose.scale;
        float spriteHeight = 3.82f * pose.scale;
        float rotation = (float)Math.toRadians(pose.rotation * .25f);
        float cs = (float)Math.cos(rotation);
        float sn = (float)Math.sin(rotation);
        float baseX = 7.0f, baseY = .02f + bob, baseZ = 2.55f;

        // Centre/front full-body view in the published turnaround sheet.
        // Crop excludes the expression samples on the left and the side view on the right.
        float u0 = .245f, u1 = .685f, vTop = .105f, vBottom = .955f;
        float[][] corners = {
                {-halfWidth, 0f, u0, vBottom},
                { halfWidth, 0f, u1, vBottom},
                {-halfWidth, spriteHeight, u0, vTop},
                { halfWidth, spriteHeight, u1, vTop}
        };
        float[] data = new float[20];
        for (int i = 0; i < 4; i++) {
            float lx = corners[i][0], ly = corners[i][1];
            data[i * 5] = baseX + lx * cs;
            data[i * 5 + 1] = baseY + ly;
            data[i * 5 + 2] = baseZ + lx * sn;
            data[i * 5 + 3] = corners[i][2];
            data[i * 5 + 4] = corners[i][3];
        }

        Matrix.setIdentityM(model, 0);
        Matrix.multiplyMM(mvp, 0, viewProjection, 0, model, 0);
        GLES20.glUniformMatrix4fv(fbMvp, 1, false, mvp, 0);
        GLES20.glUniform1f(fbAlpha, pose.alpha);
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, fullBodyTexture);
        GLES20.glUniform1i(fbSampler, 0);

        fullBodyBuffer.clear();
        fullBodyBuffer.put(data).position(0);
        GLES20.glEnableVertexAttribArray(fbPos);
        GLES20.glVertexAttribPointer(fbPos, 3, GLES20.GL_FLOAT, false, 20, fullBodyBuffer);
        fullBodyBuffer.position(3);
        GLES20.glEnableVertexAttribArray(fbUv);
        GLES20.glVertexAttribPointer(fbUv, 2, GLES20.GL_FLOAT, false, 20, fullBodyBuffer);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4);

        GLES20.glDepthMask(true);
        GLES20.glDisable(GLES20.GL_BLEND);
        GLES20.glUseProgram(colorProgram);
    }

    private void requestFullBodySheet() {
        if (fullBodyLoadStarted) return;
        fullBodyLoadStarted = true;
        Thread loader = new Thread(() -> {
            Bitmap loaded = null;
            File cache = new File(context.getFilesDir(), "famm_full_body_sheet.png");
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inScaled = false;
            try {
                if (cache.isFile() && cache.length() > 1024) {
                    loaded = BitmapFactory.decodeFile(cache.getAbsolutePath(), options);
                }
                if (loaded == null) {
                    HttpURLConnection connection = (HttpURLConnection)
                            new URL(FULL_BODY_SHEET_URL).openConnection();
                    connection.setConnectTimeout(7000);
                    connection.setReadTimeout(9000);
                    connection.setInstanceFollowRedirects(true);
                    connection.setRequestProperty("User-Agent", "Mozilla/5.0 (Android)");
                    connection.connect();
                    int length = connection.getContentLength();
                    if (length <= 0 || length < 8 * 1024 * 1024) {
                        try (InputStream stream = connection.getInputStream()) {
                            loaded = BitmapFactory.decodeStream(stream, null, options);
                        }
                    }
                    connection.disconnect();
                    if (loaded != null) {
                        try (FileOutputStream out = new FileOutputStream(cache)) {
                            loaded.compress(Bitmap.CompressFormat.PNG, 100, out);
                        } catch (Exception ignored) { }
                    }
                }
            } catch (Exception ignored) {
                // Offline fallback keeps the native Famm figure visible.
            }
            if (loaded != null) fullBodyPending = loaded;
        }, "Famm-FullBody-Asset");
        loader.setDaemon(true);
        loader.start();
    }

    private void uploadPendingFullBodyTexture() {
        Bitmap bitmap = fullBodyPending;
        if (bitmap == null || fullBodyTexture != 0) return;
        fullBodyPending = null;

        int[] texture = new int[1];
        GLES20.glGenTextures(1, texture, 0);
        fullBodyTexture = texture[0];
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, fullBodyTexture);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE);
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0);
        bitmap.recycle();
    }

    private void drawFammCharacter(CharacterAnimator.Pose pose) {
        if (fullBodyTexture != 0) {
            drawFullBodySprite(pose);
            return;
        }
        float t = (float)(System.nanoTime() * 1.0e-9);
        float bob = (float)Math.sin(t * 2.0f) * .025f + pose.offsetY * .25f;
        float sway = (float)Math.sin(t * 1.35f) * 2.2f + pose.rotation * .18f;
        float x = 7.0f;
        float z = 2.55f;

        // Small raised dais keeps the complete silhouette above the bar top.
        drawBox(x, 1.39f, z, 1.55f, .16f, 1.0f, .25f, .10f, .29f);
        drawBox(x, 1.49f, z, 1.32f, .045f, .82f, .72f, .31f, .57f);

        // Boots, stockings and flared dark skirt.
        drawRotatedBox(x - .22f, 1.78f + bob, z, .24f, .48f, .27f, -2f, .12f, .07f, .16f, .16f);
        drawRotatedBox(x + .22f, 1.78f + bob, z, .24f, .48f, .27f, 2f, .12f, .07f, .16f, .16f);
        drawBox(x - .22f, 1.55f + bob, z + .06f, .31f, .13f, .39f, .075f, .045f, .10f);
        drawBox(x + .22f, 1.55f + bob, z + .06f, .31f, .13f, .39f, .075f, .045f, .10f);
        drawBox(x, 2.10f + bob, z, .92f, .50f, .55f, .12f, .065f, .16f);
        drawBox(x, 2.35f + bob, z + .02f, .74f, .12f, .53f, .19f, .11f, .22f);

        // Blouse, puff sleeves, gloves and the signature dark collar.
        drawBox(x, 2.67f + bob, z, .72f, .66f, .43f, .76f, .59f, .69f);
        drawBox(x, 2.62f + bob, z + .23f, .42f, .48f, .045f, .89f, .77f, .84f);
        drawRotatedBox(x - .49f, 2.72f + bob, z, .26f, .54f, .34f, -17f + sway, .22f, .10f, .23f, .20f);
        drawRotatedBox(x + .49f, 2.72f + bob, z, .26f, .54f, .34f, 17f - sway, .22f, .10f, .23f, .20f);
        drawBox(x - .63f, 2.48f + bob, z + .12f, .23f, .17f, .26f, .87f, .82f, .91f);
        drawBox(x + .63f, 2.48f + bob, z + .12f, .23f, .17f, .26f, .87f, .82f, .91f);
        drawBox(x, 3.03f + bob, z + .06f, .58f, .16f, .48f, .09f, .055f, .13f);
        drawBox(x, 2.98f + bob, z + .30f, .19f, .25f, .035f, .76f, .63f, .79f);
        drawRotatedBox(x, 2.88f + bob, z + .34f, .28f, .12f, .04f, 0f, .95f, .80f, .91f, .20f);

        // Neck and face, turned toward the player.
        drawBox(x, 3.17f + bob, z, .22f, .22f, .22f, .94f, .65f, .74f);
        drawBox(x, 3.48f + bob, z, .66f, .69f, .49f, .96f, .68f, .77f);
        // Long pink side locks and layered fringe.
        drawBox(x - .37f, 3.20f + bob, z - .015f, .19f, .80f, .48f, .76f, .25f, .48f);
        drawBox(x + .37f, 3.20f + bob, z - .015f, .19f, .80f, .48f, .76f, .25f, .48f);
        drawBox(x, 3.79f + bob, z - .015f, .73f, .22f, .51f, .78f, .28f, .51f);
        drawRotatedBox(x - .19f, 3.66f + bob, z + .245f, .22f, .28f, .045f, -12f, .83f, .35f, .57f, .18f);
        drawRotatedBox(x + .10f, 3.67f + bob, z + .245f, .22f, .30f, .045f, 9f, .83f, .35f, .57f, .18f);

        // Horns and ears.
        drawRotatedBox(x - .39f, 3.83f + bob, z, .16f, .43f, .17f, -27f, .55f, .48f, .61f, .18f);
        drawRotatedBox(x - .49f, 4.00f + bob, z, .13f, .23f, .14f, -45f, .68f, .61f, .72f, .18f);
        drawRotatedBox(x + .39f, 3.83f + bob, z, .16f, .43f, .17f, 27f, .55f, .48f, .61f, .18f);
        drawRotatedBox(x + .49f, 4.00f + bob, z, .13f, .23f, .14f, 45f, .68f, .61f, .72f, .18f);

        // High-contrast eyes and tiny mouth make the face readable at game distance.
        drawBox(x - .16f, 3.48f + bob, z + .253f, .095f, .10f, .035f, .10f, .045f, .13f);
        drawBox(x + .16f, 3.48f + bob, z + .253f, .095f, .10f, .035f, .95f, .42f, .70f);
        drawBox(x - .16f, 3.48f + bob, z + .277f, .025f, .065f, .018f, .95f, .88f, .98f);
        drawBox(x + .16f, 3.48f + bob, z + .277f, .025f, .065f, .018f, .15f, .05f, .18f);
        drawBox(x, 3.29f + bob, z + .26f, .12f, .025f, .025f, .25f, .07f, .18f);
        drawBox(x, 3.10f + bob, z + .255f, .18f, .10f, .035f, .08f, .035f, .10f);
        // Bell and stitched cuff details.
        drawBox(x, 2.91f + bob, z + .38f, .12f, .12f, .09f, .78f, .68f, .84f);
        drawBox(x - .64f, 2.40f + bob, z + .14f, .28f, .06f, .30f, .63f, .38f, .68f);
        drawBox(x + .64f, 2.40f + bob, z + .14f, .28f, .06f, .30f, .63f, .38f, .68f);
    }

    // RGBA-compatible overload used by the low-poly offline fallback.
    // The alpha slot is reserved; the fallback model itself is rendered opaque.
    private void drawRotatedBox(float x, float y, float z, float sx, float sy, float sz,
                                float angle, float r, float g, float b, float alpha) {
        drawRotatedBox(x, y, z, sx, sy, sz, angle, r, g, b);
    }

    private void drawRotatedBox(float x, float y, float z, float sx, float sy, float sz,
                                float angle, float r, float g, float b) {
        Matrix.setIdentityM(model, 0);
        Matrix.translateM(model, 0, x, y, z);
        Matrix.rotateM(model, 0, angle, 0f, 0f, 1f);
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

    private void drawProps() {
        // Three non-consumable fantasy keys: glowing vessels.
        float[][] p = {{2.5f, 8.4f}, {11.2f, 9.6f}, {10.8f, 3.0f}};
        float[][] colors = {{1f, .28f, .72f}, {.56f, .40f, 1f}, {.30f, .86f, .82f}};
        for (int i = 0; i < 3; i++) {
            if (world.isElixirTaken(i)) continue;
            float x = p[i][0], z = p[i][1];
            float[] c = colors[i];
            drawBox(x, .14f, z, .62f, .09f, .62f, .28f, .13f, .34f);
            drawBox(x, .44f, z, .34f, .47f, .34f, c[0] * .64f, c[1] * .64f, c[2] * .64f);
            drawBox(x, .72f, z, .20f, .11f, .20f, .78f, .53f, .79f);
            drawBox(x, .82f, z, .13f, .09f, .13f, .48f, .27f, .52f);
        }
        // Magic mirror.
        drawBox(12.4f, 1.55f, 2.15f, .22f, 2.65f, 1.45f, .30f, .15f, .35f);
        drawBox(12.25f, 1.55f, 2.10f, .08f, 2.34f, 1.17f,
                world.isMirrorOpened() ? .75f : .38f,
                world.isMirrorOpened() ? .48f : .25f,
                world.isMirrorOpened() ? .93f : .52f);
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
                drawBox(17.1f, .25f, 7f, .42f, .10f, .42f, .30f, .2f, .42f);
                drawBox(17.1f, .57f, 7f, .20f, .42f, .20f, .5f, .65f, 1f);
            }
            if (!world.isSpiritFreed()) {
                drawBox(15.7f, .85f, 9f, .24f, .24f, .24f, .33f, .88f, .82f);
            }
            drawBox(17f, .25f, 4.3f, 1.0f, .18f, .82f, .35f, .22f, .42f);
        }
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
        GLES20.glDisable(GLES20.GL_DEPTH_TEST);
        GLES20.glEnable(GLES20.GL_BLEND);
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA);
        GLES20.glUseProgram(spriteProgram);

        float aspect = portrait == null ? .68f : (float)portrait.getWidth() / Math.max(1, portrait.getHeight());
        float spriteHeight = world.isMenu() ? 1.45f : 1.52f;
        float screenAspect = (float)width / (float)height;
        float spriteWidth = spriteHeight * aspect / screenAspect;
        float centerX = world.isMenu() ? 0f : .64f;
        float bottom = -1.02f + pose.offsetY;
        float cx = centerX + pose.offsetX;
        float cy = bottom + spriteHeight * .5f;
        float halfW = spriteWidth * .5f * pose.scale;
        float halfH = spriteHeight * .5f * pose.scale;
        float angle = (float)Math.toRadians(pose.rotation);
        float co = (float)Math.cos(angle), si = (float)Math.sin(angle);
        float[][] corners = {{-halfW,-halfH,0,1},{halfW,-halfH,1,1},{-halfW,halfH,0,0},{halfW,halfH,1,0}};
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
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, portraitTexture);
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

    private void loadPortrait() {
        try {
            InputStream stream = context.getAssets().open("famm_portrait.webp");
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inScaled = false;
            portrait = BitmapFactory.decodeStream(stream, null, options);
            stream.close();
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
        requestFullBodySheet();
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
