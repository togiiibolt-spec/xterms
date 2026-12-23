package net.xterms.skyblock;

import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import java.time.LocalDate;
import java.util.*;

/** Collections, daily quests, pets and minions. */
final class Progress {
    enum Pet {
        WOLF("Wolf", Material.BONE, 2000, 2, 0, 0),
        TURTLE("Turtle", Material.TURTLE_SCUTE, 2000, 0, 2, 0),
        PHOENIX("Phoenix", Material.BLAZE_POWDER, 15000, 0, 0, 5),
        SHADOW("XTERMS Shadow Pet", Material.ENDER_EYE, 100000, 3, 3, 5);

        final String title;
        final Material icon;
        final int price, strengthPer, defensePer, healthPer; // bonus per 5 levels

        Pet(String title, Material icon, int price, int str, int def, int hp) {
            this.title = title; this.icon = icon; this.price = price;
            strengthPer = str; defensePer = def; healthPer = hp;
        }
    }

    private enum Quest {
        HUNT("Kill 20 graveyard mobs", 20, 500, Material.ZOMBIE_HEAD),
        MINE("Mine 100 blocks", 100, 300, Material.IRON_PICKAXE),
        HARVEST("Harvest 100 crops", 100, 300, Material.WHEAT);

        final String title;
        final int goal, reward;
        final Material icon;

        Quest(String title, int goal, int reward, Material icon) {
            this.title = title; this.goal = goal; this.reward = reward; this.icon = icon;
        }
    }

    private static final int[] MILESTONES = {50, 250, 1000, 5000, 25000};
    private static final List<Material> MINION_TYPES = List.of(
            Material.COBBLESTONE, Material.COAL, Material.IRON_INGOT, Material.GOLD_INGOT, Material.DIAMOND,
            Material.EMERALD, Material.REDSTONE, Material.LAPIS_LAZULI, Material.WHEAT, Material.CARROT,
            Material.POTATO, Material.PUMPKIN, Material.MELON_SLICE, Material.SUGAR_CANE, Material.CACTUS,
            Material.ROTTEN_FLESH, Material.BONE, Material.STRING);

    private record Minion(long id, Material type, int tier, long last) {}

    private final XTermsSkyblock plugin;
    private final Database db;

    Progress(XTermsSkyblock plugin) {
        this.plugin = plugin;
        db = plugin.db;
        db.update("CREATE TABLE IF NOT EXISTS minions(id INTEGER PRIMARY KEY AUTOINCREMENT, uuid TEXT, type TEXT, tier INTEGER, last INTEGER)");
    }

    private static String pretty(String s) { return s.toLowerCase(Locale.ROOT).replace('_', ' '); }
    private static String day() { return "quest:" + LocalDate.now().toEpochDay() + ":"; }

    // ---- collections and quests ----
    void collected(Player p, String item) {
        long total = db.add(p.getUniqueId(), "col:" + item, 1);
        for (int i = 0; i < MILESTONES.length; i++) {
            if (total == MILESTONES[i]) {
                long reward = 100L << (2 * i);
                db.earn(p.getUniqueId(), reward);
                Text.send(p, pretty(item) + " collection " + (i + 1) + "! +" + reward + " coins", NamedTextColor.GOLD);
            }
        }
    }

    void gathered(Player p, Material m, Skill s) {
        collected(p, m.name());
        if (s == Skill.MINING) quest(p, Quest.MINE);
        if (s == Skill.FARMING) quest(p, Quest.HARVEST);
    }

    void killed(Player p, String mob) {
        collected(p, "MOB_" + mob.toUpperCase(Locale.ROOT));
        quest(p, Quest.HUNT);
    }

    private void quest(Player p, Quest q) {
        if (db.add(p.getUniqueId(), day() + q.name(), 1) != q.goal) return;
        db.earn(p.getUniqueId(), q.reward);
        Text.send(p, "Daily quest done: " + q.title + " +" + q.reward + " coins", NamedTextColor.GREEN);
    }

    void quests(Player p) {
        var m = new Menus.Menu("Daily Quests");
        for (Quest q : Quest.values()) {
            long n = Math.min(q.goal, db.count(p.getUniqueId(), day() + q.name()));
            m.button(11 + q.ordinal() * 2, Menus.icon(q.icon, q.title, n + " / " + q.goal,
                    "Reward: " + q.reward + " coins", n >= q.goal ? "COMPLETE" : "Resets daily"), null);
        }
        m.button(22, Menus.icon(Material.ARROW, "Back"), plugin.menus::main);
        p.openInventory(m.getInventory());
    }

    void collections(Player p) {
        var m = new Menus.Menu("Collections", 54);
        int slot = 0;
        for (var e : db.counts(p.getUniqueId(), "col:").entrySet()) {
            if (slot >= 45) break;
            long n = e.getValue();
            String next = Arrays.stream(MILESTONES).filter(x -> x > n).mapToObj(String::valueOf).findFirst().orElse("maxed");
            m.button(slot++, Menus.icon(Material.BOOK, pretty(e.getKey()), "Collected: " + n, "Next reward: " + next), null);
        }
        m.button(49, Menus.icon(Material.BARRIER, "Back"), plugin.menus::main);
        p.openInventory(m.getInventory());
    }

    // ---- pets ----
    private Pet active(UUID u) {
        int i = (int) db.count(u, "pet:active");
        return i > 0 && i <= Pet.values().length ? Pet.values()[i - 1] : null;
    }

    private int petLevel(UUID u, Pet pet) { return (int) Math.min(100, db.count(u, "pet:xp:" + pet.name()) / 100); }

    /** Returns {strength, defense, health} from the active pet. */
    int[] bonus(UUID u) {
        Pet pet = active(u);
        if (pet == null) return new int[3];
        int steps = petLevel(u, pet) / 5 + 1;
        return new int[]{pet.strengthPer * steps, pet.defensePer * steps, pet.healthPer * steps};
    }

    void petXp(UUID u, long xp) {
        Pet pet = active(u);
        if (pet != null) db.add(u, "pet:xp:" + pet.name(), xp);
    }

    void pets(Player p) {
        UUID u = p.getUniqueId();
        var m = new Menus.Menu("Pets");
        for (Pet pet : Pet.values()) {
            boolean owned = db.count(u, "pet:own:" + pet.name()) > 0;
            int steps = petLevel(u, pet) / 5 + 1;
            m.button(10 + pet.ordinal() * 2, Menus.icon(pet.icon, pet.title,
                    "Level " + petLevel(u, pet),
                    "Strength +" + pet.strengthPer * steps + ", Defense +" + pet.defensePer * steps + ", Health +" + pet.healthPer * steps,
                    !owned ? "Buy: " + pet.price + " coins" : active(u) == pet ? "ACTIVE" : "Click to equip"), x -> {
                if (db.count(u, "pet:own:" + pet.name()) == 0) {
                    if (!db.spend(u, pet.price)) {
                        Text.send(x, "Not enough coins.", NamedTextColor.RED);
                        return;
                    }
                    db.add(u, "pet:own:" + pet.name(), 1);
                }
                db.set(u, "pet:active", pet.ordinal() + 1);
                pets(x);
            });
        }
        m.button(22, Menus.icon(Material.ARROW, "Back"), plugin.menus::main);
        p.openInventory(m.getInventory());
    }

    // ---- minions ----
    private List<Minion> minionsOf(UUID u) {
        return db.list("SELECT id,type,tier,last FROM minions WHERE uuid=? ORDER BY id",
                r -> new Minion(r.getLong(1), Material.valueOf(r.getString(2)), r.getInt(3), r.getLong(4)), u.toString());
    }

    private static int price(Material m) {
        return switch (m) {
            case DIAMOND, EMERALD -> 10000;
            case IRON_INGOT, GOLD_INGOT, REDSTONE, LAPIS_LAZULI -> 3000;
            default -> 1000;
        };
    }

    void minions(Player p) {
        UUID u = p.getUniqueId();
        var m = new Menus.Menu("Minions");
        List<Minion> list = minionsOf(u);
        long now = System.currentTimeMillis();
        for (int i = 0; i < list.size() && i < MinionMath.MAX_MINIONS; i++) {
            Minion n = list.get(i);
            m.button(11 + i, Menus.icon(n.type(), pretty(n.type().name()) + " Minion " + n.tier(),
                    "Stored: " + MinionMath.stored(n.last(), now, n.tier()) + " / " + MinionMath.capacity(n.tier()),
                    "Click to manage"), x -> manage(x, n.id()));
        }
        if (list.size() < MinionMath.MAX_MINIONS)
            m.button(4, Menus.icon(Material.ARMOR_STAND, "Buy a minion"), this::buyMenu);
        m.button(22, Menus.icon(Material.ARROW, "Back"), plugin.menus::main);
        p.openInventory(m.getInventory());
    }

    private void buyMenu(Player p) {
        var m = new Menus.Menu("Buy Minion");
        for (int i = 0; i < MINION_TYPES.size(); i++) {
            Material type = MINION_TYPES.get(i);
            m.button(i, Menus.icon(type, pretty(type.name()) + " Minion", price(type) + " coins"), x -> {
                UUID u = x.getUniqueId();
                if (minionsOf(u).size() >= MinionMath.MAX_MINIONS || !db.spend(u, price(type)))
                    Text.send(x, "Limit reached or not enough coins.", NamedTextColor.RED);
                else db.update("INSERT INTO minions(uuid,type,tier,last) VALUES(?,?,1,?)",
                        u.toString(), type.name(), System.currentTimeMillis());
                minions(x);
            });
        }
        m.button(22, Menus.icon(Material.ARROW, "Back"), this::minions);
        p.openInventory(m.getInventory());
    }

    private void manage(Player p, long id) {
        Minion n = minionsOf(p.getUniqueId()).stream().filter(x -> x.id() == id).findFirst().orElse(null);
        if (n == null) { minions(p); return; }
        var m = new Menus.Menu("Minion");
        m.button(11, Menus.icon(Material.CHEST, "Collect"), x -> { collect(x, id); manage(x, id); });
        if (n.tier() < MinionMath.MAX_TIER)
            m.button(13, Menus.icon(Material.ANVIL, "Upgrade", MinionMath.upgradeCost(n.tier()) + " coins"), x -> {
                collect(x, id);
                if (db.spend(x.getUniqueId(), MinionMath.upgradeCost(n.tier())))
                    db.update("UPDATE minions SET tier=tier+1 WHERE id=? AND tier=?", id, n.tier());
                else Text.send(x, "Not enough coins.", NamedTextColor.RED);
                manage(x, id);
            });
        m.button(15, Menus.icon(Material.BARRIER, "Remove", "No refund. Stored items are lost."), x -> {
            db.update("DELETE FROM minions WHERE id=? AND uuid=?", id, x.getUniqueId().toString());
            minions(x);
        });
        m.button(22, Menus.icon(Material.ARROW, "Back"), this::minions);
        p.openInventory(m.getInventory());
    }

    private void collect(Player p, long id) {
        Minion n = minionsOf(p.getUniqueId()).stream().filter(x -> x.id() == id).findFirst().orElse(null);
        if (n == null) return;
        long now = System.currentTimeMillis();
        int max = n.type().getMaxStackSize();
        long room = 0;
        ItemStack plain = new ItemStack(n.type());
        for (ItemStack s : p.getInventory().getStorageContents()) {
            if (s == null || s.getType().isAir()) room += max;
            else if (s.isSimilar(plain)) room += max - s.getAmount();
        }
        long take = Math.min(room, MinionMath.stored(n.last(), now, n.tier()));
        if (take <= 0) return;
        // Guarded on the old timestamp so the same items cannot be collected twice.
        if (db.update("UPDATE minions SET last=? WHERE id=? AND last=?",
                MinionMath.after(n.last(), now, n.tier(), take), id, n.last()) != 1) return;
        for (long left = take; left > 0; left -= max)
            p.getInventory().addItem(new ItemStack(n.type(), (int) Math.min(left, max)));
        p.saveData();
    }
}
