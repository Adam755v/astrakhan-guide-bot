package com.agent.gothic;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import com.agent.gothic.engine.GameInput;
import com.agent.gothic.engine.GameRenderer;
import com.agent.gothic.engine.GameSurfaceView;
import com.agent.gothic.engine.GameWorld;
import com.agent.gothic.ui.GameHudView;

public final class MainActivity extends Activity {
    private GameSurfaceView surface;
    private GameWorld world;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.rgb(10, 5, 15));
        getWindow().setNavigationBarColor(Color.rgb(10, 5, 15));
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        hideSystemUi();

        world = new GameWorld(this);
        GameInput input = new GameInput();
        GameRenderer renderer = new GameRenderer(this, world, input);
        surface = new GameSurfaceView(this, renderer);
        GameHudView hud = new GameHudView(this, world, input);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.rgb(10, 5, 15));
        root.addView(surface, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
        root.addView(hud, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
        setContentView(root);
    }

    private void hideSystemUi() {
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE |
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION |
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN |
                View.SYSTEM_UI_FLAG_HIDE_NAVIGATION |
                View.SYSTEM_UI_FLAG_FULLSCREEN |
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
    }

    @Override protected void onResume() {
        super.onResume();
        hideSystemUi();
        if (surface != null) surface.onResume();
    }

    @Override protected void onPause() {
        if (world != null) world.save();
        if (surface != null) surface.onPause();
        super.onPause();
    }

    @Override public void onBackPressed() {
        if (world == null) {
            super.onBackPressed();
        } else if (world.isJournalOpen()) {
            world.closeJournal();
        } else if (world.isPuzzleOpen()) {
            world.closePuzzle();
        } else if (world.hasDialogue()) {
            world.closeDialogue();
        } else if (world.isPaused()) {
            world.resumeGame();
        } else if (!world.isMenu()) {
            world.openPauseMenu();
        } else {
            super.onBackPressed();
        }
    }
}
