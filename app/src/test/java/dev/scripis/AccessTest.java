package dev.scripis;

import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

public class AccessTest {
    private PackageActivity.ScreenState state(boolean installed, boolean running, boolean allowed) {
        return new PackageActivity.ScreenState(false, false, "", false, installed, running, allowed, List.of());
    }

    @Test public void selectsActionForCurrentAccess() {
        assertEquals("Unduh Shizuku", state(false, false, false).accessAction());
        assertEquals("Buka Shizuku", state(true, false, false).accessAction());
        assertEquals("Minta izin", state(true, true, false).accessAction());
        assertEquals("Tutup", state(true, true, true).accessAction());
    }

    @Test public void dismissalOnlyAppliesWhileAuthorized() {
        assertTrue(state(true, true, true).showAccess(false));
        assertFalse(state(true, true, true).showAccess(true));
        assertTrue(state(true, true, false).showAccess(true));
        assertTrue(state(true, false, false).showAccess(true));
        assertTrue(state(false, false, false).showAccess(true));
    }
}
