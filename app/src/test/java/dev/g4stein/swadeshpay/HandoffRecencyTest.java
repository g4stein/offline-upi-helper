package dev.g4stein.swadeshpay;

import org.junit.Test;
import static org.junit.Assert.*;

public class HandoffRecencyTest {
    @Test public void jsonStringsAndFractionsCannotEstablishExpiry() {
        long now = 3 * 86_400_000L;
        assertTrue(HandoffRecency.mayStillBeRecent("1", now));
        assertTrue(HandoffRecency.mayStillBeRecent(1.0d, now));
        assertTrue(HandoffRecency.mayStillBeRecent(1.5d, now));
        assertTrue(HandoffRecency.mayStillBeRecent(true, now));
        assertTrue(HandoffRecency.mayStillBeRecent(null, now));
        assertTrue(HandoffRecency.mayStillBeRecent(-1L, now));
        assertFalse(HandoffRecency.mayStillBeRecent(1, now));
    }

    @Test public void knownTimesExpireAtExactly24Hours() {
        long day = 86_400_000L;
        assertTrue(HandoffRecency.mayStillBeRecent(10L, day + 9));
        assertFalse(HandoffRecency.mayStillBeRecent(10L, day + 10));
        assertFalse(HandoffRecency.mayStillBeRecent(10L, day + 11));
    }

    @Test public void reversedClockOrExtremeValuesFailConservatively() {
        assertTrue(HandoffRecency.mayStillBeRecent(Long.MAX_VALUE, 1));
        assertTrue(HandoffRecency.mayStillBeRecent(1L, Long.MIN_VALUE));
        assertTrue(HandoffRecency.mayStillBeRecent(Long.MAX_VALUE - 1, Long.MAX_VALUE));
        assertFalse(HandoffRecency.mayStillBeRecent(1L, Long.MAX_VALUE));
    }
}
