package dev.scripis;

import java.io.IOException;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class BatchTest {
    @Test public void selectionOrderControlsReplacement() {
        List<String> processed = new ArrayList<>();
        var result = Batch.execute(List.of("B", "A"), id -> {
            processed.add(id);
            return null;
        });
        assertEquals(List.of("B", "A"), processed);
        assertEquals(2, result.completed());
        assertNull(result.error());
    }

    @Test public void stopsAtFirstServiceErrorOrException() {
        for (boolean throwsError : new boolean[]{true, false}) {
            List<String> processed = new ArrayList<>();
            var result = Batch.execute(List.of("A", "B", "C"), id -> {
                processed.add(id);
                if (!id.equals("B")) return null;
                if (throwsError) throw new IOException("failed");
                return "failed";
            });
            assertEquals(List.of("A", "B"), processed);
            assertEquals(1, result.completed());
            assertEquals("failed", result.error());
        }
    }
}
