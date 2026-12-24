package com.agent.gothic.engine;

/** Lightweight state-based 2D sprite animation controller. Sprite sheets can replace the still fallback. */
public final class CharacterAnimator {
    public enum Clip {
        IDLE, LISTEN, TALK, GREET, WAVE, THINK, LAUGH, POINT,
        NOD, SHRUG, SURPRISE, ANNOYED, WORRIED, CELEBRATE, SHY, INSPECT
    }

    /** Face animation is independent from body animation. */
    public enum Expression {
        NEUTRAL, SMILE, HAPPY, TALKING, THINKING, LAUGHING,
        SURPRISED, ANNOYED, WORRIED, SHY, CONFUSED
    }

    public static final class Pose {
        public float offsetX;
        public float offsetY;
        public float rotation;
        public float scale = 1f;
        public float alpha = 1f;
        public float armLift;
        public float armSwing;
        public float hairSway;
    }

    private Clip clip = Clip.IDLE;
    private Expression expression = Expression.NEUTRAL;
    private float elapsed;
    private float duration;
    private final Pose pose = new Pose();

    public synchronized void play(Clip next) {
        if (next == null) next = Clip.IDLE;
        clip = next;
        expression = expressionFor(next);
        elapsed = 0f;
        duration = durationFor(next);
    }

    public synchronized Clip getClip() {
        return clip;
    }

    public synchronized Expression getExpression() {
        return expression;
    }

    private Expression expressionFor(Clip value) {
        switch (value) {
            case GREET:
            case POINT:
            case NOD:
                return Expression.SMILE;
            case WAVE:
            case CELEBRATE:
                return Expression.HAPPY;
            case TALK:
                return Expression.TALKING;
            case THINK:
            case INSPECT:
                return Expression.THINKING;
            case LAUGH:
                return Expression.LAUGHING;
            case SURPRISE:
                return Expression.SURPRISED;
            case ANNOYED:
                return Expression.ANNOYED;
            case WORRIED:
                return Expression.WORRIED;
            case SHY:
                return Expression.SHY;
            case SHRUG:
                return Expression.CONFUSED;
            default:
                return Expression.NEUTRAL;
        }
    }

    public synchronized Pose update(float dt) {
        return update(dt, 0);
    }

    /** Optional rig duration keeps one-shot body clips aligned with their final atlas frame. */
    public synchronized Pose update(float dt, int clipDurationOverrideMs) {
        if (duration > 0f && clipDurationOverrideMs > 0) {
            duration = Math.max(100, Math.min(600000, clipDurationOverrideMs)) / 1000f;
        }
        elapsed += Math.max(0f, Math.min(dt, .05f));
        float t = elapsed;
        float wave = (float) Math.sin(t * 3.1f);
        pose.offsetX = 0f;
        pose.offsetY = wave * .008f;
        pose.rotation = wave * .35f;
        pose.scale = 1f;
        pose.alpha = 1f;
        pose.armLift = 0f;
        pose.armSwing = 0f;
        pose.hairSway = (float)Math.sin(t * 2.6f) * 1.8f;

        switch (clip) {
            case IDLE:
            case LISTEN:
                // Readable breathing, gentle weight shift and hair motion on the still-art fallback.
                pose.offsetY = (float)Math.sin(t * 2.1f) * .024f;
                pose.rotation = (float)Math.sin(t * 1.35f) * .72f;
                pose.scale = 1f + (float)Math.sin(t * 2.1f) * .012f;
                pose.armSwing = (float)Math.sin(t * 1.5f) * 4.2f;
                pose.hairSway = (float)Math.sin(t * 3.0f) * 3.2f;
                break;
            case TALK:
                pose.offsetY = (float)Math.sin(t * 12f) * .014f;
                pose.rotation = (float)Math.sin(t * 5f) * .82f;
                pose.scale = 1f + Math.abs((float)Math.sin(t * 12f)) * .008f;
                pose.armSwing = (float)Math.sin(t * 4f) * 6.5f;
                pose.hairSway = (float)Math.sin(t * 4.6f) * 2.8f;
                break;
            case GREET:
                pose.offsetY = pulse(t, 1.35f) * .045f;
                pose.rotation = (float)Math.sin(t * 5f) * 1.2f;
                pose.scale = 1f + pulse(t, 1.35f) * .012f;
                pose.armLift = pulse(t, 1.35f) * 26f;
                break;
            case WAVE:
                pose.offsetX = (float)Math.sin(t * 13f) * .009f;
                pose.rotation = (float)Math.sin(t * 9f) * 1.6f;
                pose.armLift = 25f + (float)Math.sin(t * 9f) * 14f;
                pose.armSwing = (float)Math.sin(t * 12f) * 10f;
                break;
            case THINK:
            case INSPECT:
                pose.offsetY = (float)Math.sin(t * 2.8f) * .013f;
                pose.rotation = (float)Math.sin(t * 2.4f) * 2.1f;
                pose.armLift = 7f;
                pose.armSwing = (float)Math.sin(t * 2f) * 3f;
                break;
            case LAUGH:
                pose.offsetY = Math.abs((float)Math.sin(t * 10f)) * .035f;
                pose.rotation = (float)Math.sin(t * 8f) * 1.5f;
                pose.armSwing = (float)Math.sin(t * 8f) * 8f;
                break;
            case POINT:
                pose.offsetX = (float)Math.sin(t * 3f) * .025f;
                pose.rotation = -1.3f + (float)Math.sin(t * 4f) * .35f;
                pose.armLift = 9f;
                pose.armSwing = -12f;
                break;
            case NOD:
                pose.offsetY = (float)Math.sin(t * 8f) * .018f;
                break;
            case SHRUG:
                pose.offsetX = (float)Math.sin(t * 4f) * .016f;
                pose.rotation = (float)Math.sin(t * 4f) * 1.7f;
                pose.armLift = 18f + (float)Math.sin(t * 4f) * 4f;
                break;
            case SURPRISE:
                pose.scale = 1f + pulse(t, .7f) * .045f;
                pose.offsetY = pulse(t, .7f) * .025f;
                pose.armLift = 12f;
                break;
            case ANNOYED:
                pose.offsetX = (float)Math.sin(t * 22f) * .012f;
                pose.rotation = (float)Math.sin(t * 20f) * .8f;
                break;
            case WORRIED:
                pose.offsetY = (float)Math.sin(t * 6f) * .014f;
                pose.rotation = (float)Math.sin(t * 3f) * .9f;
                pose.armLift = 5f;
                break;
            case CELEBRATE:
                pose.offsetY = Math.abs((float)Math.sin(t * 6f)) * .05f;
                pose.rotation = (float)Math.sin(t * 6f) * 1.8f;
                pose.armLift = 30f + Math.abs((float)Math.sin(t * 6f)) * 12f;
                break;
            case SHY:
                pose.offsetY = -.012f + (float)Math.sin(t * 3f) * .006f;
                pose.rotation = -1.4f;
                pose.armLift = 3f;
                break;
        }

        if (duration > 0f && elapsed >= duration) {
            clip = Clip.IDLE;
            expression = Expression.NEUTRAL;
            elapsed = 0f;
            duration = 0f;
        }
        return pose;
    }

    private float durationFor(Clip value) {
        switch (value) {
            case GREET: return 1.45f;
            case WAVE: return 1.7f;
            case THINK: return 2.1f;
            case LAUGH: return 1.3f;
            case POINT: return 1.1f;
            case NOD: return .85f;
            case SHRUG: return 1.2f;
            case SURPRISE: return .9f;
            case ANNOYED: return 1f;
            case WORRIED: return 1.7f;
            case CELEBRATE: return 1.8f;
            case SHY: return 1.4f;
            case INSPECT: return 1.25f;
            default: return 0f;
        }
    }

    private float pulse(float t, float length) {
        float p = Math.max(0f, Math.min(1f, t / length));
        return (float)Math.sin(p * Math.PI);
    }
}
