package dev.scripis;

import java.io.IOException;
import org.junit.Test;
import static org.junit.Assert.*;

public class ReleasesTest {
    @Test public void recognizesEmptyAndStableReleases() throws IOException {
        assertNull(Releases.parse(Releases.PAGE, Releases.PAGE));
        assertEquals("v1.10.0", Releases.parse(Releases.PAGE, "/WynnDev-rill/Scripis/releases/tag/v1.10.0"));
        assertTrue(Releases.newer("v1.10.0", "1.3.0"));
        assertFalse(Releases.newer("v1.3.0", "1.3.0"));
        assertFalse(Releases.newer("1.2.9", "1.3.0"));
    }

    @Test public void rejectsUnrelatedOrUnexpectedRedirects() {
        assertThrows(IOException.class, () -> Releases.parse(Releases.PAGE, "https://example.com/tag/v2.0.0"));
        assertThrows(IOException.class, () -> Releases.parse(Releases.PAGE, Releases.PAGE + "/tag/v2.0.0-beta"));
        assertThrows(IOException.class, () -> Releases.parse(Releases.PAGE, null));
    }
}
