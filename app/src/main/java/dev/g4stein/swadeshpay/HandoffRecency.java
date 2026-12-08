package dev.g4stein.swadeshpay;

/** Reads only integral times emitted by this ledger. Unknown time cannot establish expiry. */
final class HandoffRecency {
    private static final long DAY_MS = 86_400_000L;

    private HandoffRecency() {}

    static long timestamp(Object value) {
        if (!(value instanceof Long) && !(value instanceof Integer)) return 0;
        long millis = ((Number) value).longValue();
        return millis > 0 ? millis : 0;
    }

    static boolean mayStillBeRecent(Object recordedTime, long now) {
        long recorded = timestamp(recordedTime);
        return now <= 0 || recorded == 0 || recorded > now || now - recorded < DAY_MS;
    }
}
