package net.xterms.skyblock;

/** Minion production rules. Bukkit-free. */
final class MinionMath {
    static final int MAX_TIER = 10, MAX_MINIONS = 5;

    static long interval(int tier) { return (32 - 2L * tier) * 1000; }
    static long capacity(int tier) { return 64L * tier; }
    static long upgradeCost(int tier) { return 500L * tier * tier; }

    static long stored(long last, long now, int tier) {
        return Math.max(0, Math.min(capacity(tier), (now - last) / interval(tier)));
    }

    /** The new timestamp after taking some of the stored items. */
    static long after(long last, long now, int tier, long taken) {
        long have = stored(last, now, tier);
        // A full minion discards overflow time.
        return have >= capacity(tier) ? now - (have - taken) * interval(tier) : last + taken * interval(tier);
    }
}
