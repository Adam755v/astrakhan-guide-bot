package com.agent.gothic.engine;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public final class WorldCollisionTest {
    @Test
    public void roomBoundsRejectOutsidePositions() {
        assertTrue(WorldCollision.isBlocked(.54f, 8f, false));
        assertTrue(WorldCollision.isBlocked(18.11f, 8f, false));
        assertTrue(WorldCollision.isBlocked(8f, .54f, false));
        assertTrue(WorldCollision.isBlocked(8f, 13.21f, false));
    }

    @Test
    public void furnitureFootprintsBlockTheirInteriors() {
        assertTrue(WorldCollision.isBlocked(6.5f, 4.4f, false));
        assertTrue(WorldCollision.isBlocked(3.6f, 7.6f, false));
        assertTrue(WorldCollision.isBlocked(10.6f, 7.9f, false));
    }

    @Test
    public void collectiblesAndInteractablesRemainReachable() {
        float[][] positions = {
                {2.5f, 8.4f}, {11.2f, 9.6f}, {10.8f, 3.0f},
                {12.4f, 2.35f},
                {16.2f, 4.3f}, {17.1f, 7.0f}, {15.7f, 9.0f},
                {17.0f, 4.3f},
                {2.4f, 10.2f}, {3.2f, 5.7f}, {7.0f, 2.7f}
        };
        for (float[] position : positions) {
            assertFalse("Expected reachable point " + position[0] + "," + position[1],
                    WorldCollision.isBlocked(position[0], position[1], false));
        }
    }

    @Test
    public void secretPassageRemainsClosedUntilMirrorUnlocksIt() {
        assertTrue(WorldCollision.isBlocked(14.15f, 6.8f, false));
        assertFalse(WorldCollision.isBlocked(14.15f, 6.8f, true));
    }

    @Test
    public void coordinatesOutsideRoomAreNotAffectedBySecretFlag() {
        assertTrue(WorldCollision.isBlocked(19f, 6.8f, true));
    }

    @Test
    public void nonFiniteMovementCoordinatesAreRejected() {
        assertTrue(WorldCollision.isBlocked(Float.NaN, 4f, false));
        assertTrue(WorldCollision.isBlocked(4f, Float.POSITIVE_INFINITY, false));
        assertTrue(WorldCollision.isBlocked(Float.NEGATIVE_INFINITY, 4f, true));
    }

    @Test
    public void safeFloorCoordinatesStayOpen() {
        assertFalse(WorldCollision.isBlocked(7f, 8.6f, false));
        assertFalse(WorldCollision.isBlocked(8.5f, 6.2f, false));
        assertFalse(WorldCollision.isBlocked(13.2f, 11.2f, true));
    }
}
