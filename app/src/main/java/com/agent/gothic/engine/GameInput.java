package com.agent.gothic.engine;

public final class GameInput {
    public volatile float forward;
    public volatile float strafe;
    public volatile boolean sprint;
    private float turnDelta;
    private boolean interactPressed;

    public synchronized void addTurn(float delta) {
        turnDelta += delta;
    }

    public synchronized float consumeTurn() {
        float value = turnDelta;
        turnDelta = 0f;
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

    public void clearMovement() {
        forward = 0f;
        strafe = 0f;
        sprint = false;
    }
}
