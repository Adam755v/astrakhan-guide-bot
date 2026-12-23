package com.agent.gothic.engine;

/** Thread-safe input state shared by the Android HUD and the OpenGL game loop. */
public final class GameInput {
    public volatile float forward;
    public volatile float strafe;
    public volatile boolean sprint;
    private float turnDelta;
    private float pitchDelta;
    private boolean interactPressed;

    public synchronized void addTurn(float delta) {
        turnDelta += delta;
    }

    public synchronized float consumeTurn() {
        float value = turnDelta;
        turnDelta = 0f;
        return value;
    }

    public synchronized void addPitch(float delta) {
        pitchDelta += delta;
    }

    public synchronized float consumePitch() {
        float value = pitchDelta;
        pitchDelta = 0f;
        return value;
    }

    public synchronized void pressInteract() {
        interactPressed = true;
    }

    public synchronized boolean consumeInteract() {
        boolean value = interactPressed;
        interactPressed = false;
        return value;
    }

    public synchronized void clearMovement() {
        forward = 0f;
        strafe = 0f;
        sprint = false;
        turnDelta = 0f;
        pitchDelta = 0f;
    }
}
