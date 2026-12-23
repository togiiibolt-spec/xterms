package net.xterms.skyblock;

import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import java.util.*;

/** Cached skill XP, flushed periodically, on quit and on shutdown. */
final class Skills {
    private final Database db;
    java.util.function.BiConsumer<UUID, Long> onXp = (u, x) -> {};
    private final Map<UUID, EnumMap<Skill, Long>> cache = new HashMap<>();

    Skills(Database db) { this.db = db; }

    private EnumMap<Skill, Long> data(UUID u) {
        return cache.computeIfAbsent(u, id -> {
            EnumMap<Skill, Long> m = new EnumMap<>(Skill.class);
            for (Skill s : Skill.values()) m.put(s, db.xp(id, s.name()));
            return m;
        });
    }

    long xp(UUID u, Skill s) { return data(u).get(s); }
    int level(UUID u, Skill s) { return Skill.levelOf(xp(u, s)); }
    void set(UUID u, Skill s, long xp) { data(u).put(s, xp); db.setXp(u, s.name(), xp); }

    void add(Player p, Skill s, long amount) {
        UUID u = p.getUniqueId();
        int before = level(u, s);
        data(u).merge(s, amount, Long::sum);
        onXp.accept(u, amount);
        int after = level(u, s);
        if (after > before) {
            long reward = 0;
            for (int l = before + 1; l <= after; l++) reward += l * 25L;
            db.earn(u, reward);
            Text.send(p, s.title() + " level " + after + "! +" + reward + " coins", NamedTextColor.GOLD);
        }
    }

    void save(UUID u) {
        EnumMap<Skill, Long> m = cache.get(u);
        if (m != null) m.forEach((s, x) -> db.setXp(u, s.name(), x));
    }
    void unload(UUID u) { save(u); cache.remove(u); }
    void saveAll() { cache.keySet().forEach(this::save); }
}
