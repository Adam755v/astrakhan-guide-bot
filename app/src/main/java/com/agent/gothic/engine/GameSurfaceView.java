package com.agent.gothic.engine;

import android.content.Context;
import android.opengl.GLSurfaceView;

public final class GameSurfaceView extends GLSurfaceView {
    public GameSurfaceView(Context context, GameRenderer renderer) {
        super(context);
        setEGLContextClientVersion(2);
        setPreserveEGLContextOnPause(true);
        setFocusable(true);
        setFocusableInTouchMode(true);
        setRenderer(renderer);
        setRenderMode(GLSurfaceView.RENDERMODE_CONTINUOUSLY);
    }
}
