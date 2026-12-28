package com.NokiaOld.snake;

import org.junit.Test;
import static org.junit.Assert.*;

public class SnakeUpdatesTest {
    @Test public void comparesNumericVersions() {
        assertTrue(SnakeUpdates.isNewer("v1.10.0-debug", "1.9"));
        assertTrue(SnakeUpdates.isNewer("v2.0.0-debug", "1.99.99"));
        assertFalse(SnakeUpdates.isNewer("v1.6.0-debug", "1.6"));
        assertFalse(SnakeUpdates.isNewer("v1.5.9-debug", "1.6"));
        assertFalse(SnakeUpdates.isNewer("unknown", "1.6"));
    }
    @Test public void acceptsOnlyMatchingDebugAssetsAndSafeLinks() {
        assertTrue(SnakeUpdates.matchesAsset("Snake-1.7.0-debug.apk", "v1.7.0-debug"));
        assertFalse(SnakeUpdates.matchesAsset("Snake-1.8.0-debug.apk", "v1.7.0-debug"));
        assertFalse(SnakeUpdates.matchesAsset("Snake-1.7.0-release.apk", "v1.7.0-debug"));
        assertNull(SnakeUpdates.releaseUrl("v1.7.0-debug/../../other"));
        assertNull(SnakeUpdates.releaseUrl("https://example.com"));
        assertEquals("https://github.com/fvbadr77-jpg/snake-3d-android/releases/tag/v1.7.0-debug",
                SnakeUpdates.releaseUrl("v1.7.0-debug"));
    }
    @Test public void waitsForAvailableRamAndRespectsAndroidLowMemory() {
        long required = SnakeLocalModel.REQUIRED_AVAILABLE_RAM;
        assertFalse(SnakeLocalModel.enoughMemory(required - 1, false));
        assertFalse(SnakeLocalModel.enoughMemory(required, true));
        assertTrue(SnakeLocalModel.enoughMemory(required, false));
    }
}
