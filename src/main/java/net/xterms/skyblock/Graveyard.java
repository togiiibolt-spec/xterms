package net.xterms.skyblock;

import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.*;
import org.bukkit.persistence.PersistentDataType;
import java.util.concurrent.ThreadLocalRandom;

final class Graveyard {
    private final XTermsSkyblock plugin;
    final NamespacedKey key;
    private long nextBoss;

    Graveyard(XTermsSkyblock plugin) {
        this.plugin = plugin;
        key = new NamespacedKey(plugin, "mob");
    }

    ConfigurationSection stats(Entity e) {
        String id = e.getPersistentDataContainer().get(key, PersistentDataType.STRING);
        return id == null ? null : plugin.getConfig().getConfigurationSection("mobs." + id);
    }

    void tick() {
        World w = plugin.worlds.graveyard;
        if (w.getPlayers().isEmpty()) return;
        var mobs = w.getEntitiesByClass(Zombie.class);
        boolean boss = mobs.stream().anyMatch(z -> "boss".equals(z.getPersistentDataContainer().get(key, PersistentDataType.STRING)));
        long now = System.currentTimeMillis();
        if (!boss && now >= nextBoss) {
            spawn("boss");
            nextBoss = now + plugin.getConfig().getLong("graveyard.boss-interval-seconds", 600) * 1000;
            w.getPlayers().forEach(p -> Text.send(p, "The Crypt Boss has risen!", NamedTextColor.DARK_RED));
        }
        int room = Math.min(3, plugin.getConfig().getInt("graveyard.max-mobs", 18) - mobs.size());
        for (int i = 0; i < room; i++) spawn(roll());
    }

    private String roll() {
        ConfigurationSection all = plugin.getConfig().getConfigurationSection("mobs");
        if (all == null) return "zombie";
        int total = all.getKeys(false).stream().mapToInt(k -> all.getInt(k + ".weight")).sum();
        if (total <= 0) return "zombie";
        int n = ThreadLocalRandom.current().nextInt(total);
        for (String k : all.getKeys(false)) {
            n -= all.getInt(k + ".weight");
            if (n < 0) return k;
        }
        return "zombie";
    }

    private void spawn(String id) {
        ConfigurationSection c = plugin.getConfig().getConfigurationSection("mobs." + id);
        if (c == null) return;
        ThreadLocalRandom r = ThreadLocalRandom.current();
        int x, z;
        do { x = r.nextInt(-22, 23); z = r.nextInt(-22, 23); } while (Math.abs(x) <= 9 && Math.abs(z) <= 9);
        Location at = new Location(plugin.worlds.graveyard, x + 0.5, Worlds.Y + 2, z + 0.5);
        plugin.worlds.graveyard.spawn(at, Zombie.class, mob -> {
            mob.getPersistentDataContainer().set(key, PersistentDataType.STRING, id);
            mob.setAdult();
            mob.setPersistent(false);
            mob.setCanPickupItems(false);
            mob.getEquipment().clear();
            var hp = mob.getAttribute(Attribute.MAX_HEALTH);
            double health = Math.max(1, Math.min(1024, c.getDouble("health", 20)));
            if (hp != null) { hp.setBaseValue(health); mob.setHealth(health); }
            mob.customName(Text.of(c.getString("name", id), id.equals("boss") ? NamedTextColor.DARK_RED : NamedTextColor.GRAY));
            mob.setCustomNameVisible(true);
        });
    }
}
