package net.xterms.skyblock;

public enum Skill {
    COMBAT, MINING, FARMING, FORAGING, FISHING;

    public static final int MAX_LEVEL = 50;

    /** Total XP needed to reach a level. */
    public static long totalFor(int level) { return 25L * level * (level + 1); }

    public static int levelOf(long xp) {
        int l = 0;
        while (l < MAX_LEVEL && xp >= totalFor(l + 1)) l++;
        return l;
    }

    public String title() { return name().charAt(0) + name().substring(1).toLowerCase(); }
}
