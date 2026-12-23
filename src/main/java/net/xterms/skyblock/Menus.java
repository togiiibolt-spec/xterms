package net.xterms.skyblock;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import java.util.*;
import java.util.function.Consumer;

final class Menus implements Listener {
    static final class Menu implements InventoryHolder {
        final Map<Integer, Consumer<Player>> actions = new HashMap<>();
        Inventory inv;
        @Override public Inventory getInventory() { return inv; }

        Menu(String title) { this(title, 27); }
        Menu(String title, int size) { inv = Bukkit.createInventory(this, size, Text.of("XTERMS • " + title, NamedTextColor.DARK_PURPLE)); }

        void button(int slot, ItemStack item, Consumer<Player> action) {
            inv.setItem(slot, item);
            if (action != null) actions.put(slot, action);
        }
    }

    private final XTermsSkyblock plugin;
    Menus(XTermsSkyblock plugin) { this.plugin = plugin; }

    static ItemStack icon(Material m, String name, String... lines) {
        ItemStack s = new ItemStack(m);
        ItemMeta meta = s.getItemMeta();
        meta.displayName(Text.of(name, NamedTextColor.AQUA));
        meta.lore(Arrays.stream(lines).map(l -> (Component) Text.of(l, NamedTextColor.GRAY)).toList());
        s.setItemMeta(meta);
        return s;
    }

    private void back(Menu m) { m.button(22, icon(Material.ARROW, "Back"), this::main); }

    void main(Player p) {
        Menu m = new Menu("SkyBlock");
        m.button(10, icon(Material.PLAYER_HEAD, "Your Profile"), this::profile);
        m.button(11, icon(Material.EXPERIENCE_BOTTLE, "Skills"), this::skills);
        m.button(12, icon(Material.GRASS_BLOCK, "Your Island"), plugin.worlds::goIsland);
        m.button(13, icon(Material.GOLD_INGOT, "Bank"), this::bank);
        m.button(14, icon(Material.IRON_SWORD, "Armory Shop"), this::shop);
        m.button(15, icon(Material.ZOMBIE_HEAD, "Graveyard"), plugin.worlds::goGraveyard);
        m.button(16, icon(Material.COMPASS, "Hub"), plugin.worlds::goHub);
        m.button(19, icon(Material.BOOK, "Collections"), x -> plugin.progress.collections(x));
        m.button(21, icon(Material.WRITABLE_BOOK, "Daily Quests"), x -> plugin.progress.quests(x));
        m.button(23, icon(Material.BONE, "Pets"), x -> plugin.progress.pets(x));
        m.button(25, icon(Material.ARMOR_STAND, "Minions"), x -> plugin.progress.minions(x));
        m.button(3, icon(Material.GOLD_BLOCK, "Auction House"), x -> plugin.market.auctions(x, 0, "", ""));
        m.button(5, icon(Material.EMERALD, "Bazaar"), plugin.market::bazaar);
        p.openInventory(m.inv);
    }

    void profile(Player p) {
        Menu m = new Menu("Profile");
        var b = plugin.db.balance(p.getUniqueId());
        int def = plugin.items.active(p).stream().mapToInt(c -> c.defense).sum() + plugin.progress.bonus(p.getUniqueId())[1];
        int str = plugin.items.active(p).stream().mapToInt(c -> c.strength).sum() + plugin.progress.bonus(p.getUniqueId())[0];
        m.button(13, icon(Material.PLAYER_HEAD, p.getName(), "Purse: " + b.purse(), "Bank: " + b.bank(),
                "Strength: " + str, "Defense: " + def), null);
        back(m);
        p.openInventory(m.inv);
    }

    void skills(Player p) {
        Menu m = new Menu("Skills");
        Material[] icons = {Material.IRON_SWORD, Material.IRON_PICKAXE, Material.WHEAT, Material.OAK_LOG, Material.FISHING_ROD};
        for (Skill s : Skill.values()) {
            long xp = plugin.skills.xp(p.getUniqueId(), s);
            int lvl = Skill.levelOf(xp);
            long from = Skill.totalFor(lvl), to = Skill.totalFor(lvl + 1);
            int filled = lvl >= Skill.MAX_LEVEL ? 20 : (int) ((xp - from) * 20 / (to - from));
            m.button(9 + s.ordinal() * 2, icon(icons[s.ordinal()], s.title() + " " + lvl,
                    "|".repeat(filled) + ".".repeat(20 - filled),
                    lvl >= Skill.MAX_LEVEL ? "Max level" : (xp - from) + " / " + (to - from) + " XP"), null);
        }
        back(m);
        p.openInventory(m.inv);
    }

    void bank(Player p) {
        Menu m = new Menu("Bank");
        var b = plugin.db.balance(p.getUniqueId());
        m.button(11, icon(Material.HOPPER, "Deposit all", "Purse: " + b.purse()), x -> {
            plugin.db.deposit(x.getUniqueId(), plugin.db.balance(x.getUniqueId()).purse());
            bank(x);
        });
        m.button(13, icon(Material.GOLD_BLOCK, "Balance: " + b.bank(), "Use /bank for exact amounts"), null);
        m.button(15, icon(Material.DISPENSER, "Withdraw all"), x -> {
            plugin.db.withdraw(x.getUniqueId(), plugin.db.balance(x.getUniqueId()).bank());
            bank(x);
        });
        back(m);
        p.openInventory(m.inv);
    }

    void shop(Player p) { shop(p, 0); }

    void shop(Player p, int page) {
        Menu m = new Menu("Armory " + (page + 1), 54);
        CustomItem[] all = CustomItem.values();
        for (int i = page * 45; i < Math.min(all.length, page * 45 + 45); i++) {
            CustomItem c = all[i];
            ItemStack s = plugin.items.create(c);
            ItemMeta meta = s.getItemMeta();
            List<Component> lore = new ArrayList<>(plugin.items.lore(c));
            lore.add(Text.of("Click to buy: " + c.price + " coins", NamedTextColor.YELLOW));
            meta.lore(lore);
            s.setItemMeta(meta);
            m.button(i - page * 45, s, x -> buy(x, c));
        }
        if (page > 0) m.button(45, icon(Material.ARROW, "Previous"), x -> shop(x, page - 1));
        if ((page + 1) * 45 < all.length) m.button(53, icon(Material.ARROW, "Next"), x -> shop(x, page + 1));
        m.button(49, icon(Material.BARRIER, "Back"), this::main);
        p.openInventory(m.inv);
    }

    private void buy(Player p, CustomItem c) {
        if (plugin.skills.level(p.getUniqueId(), Skill.COMBAT) < c.level)
            Text.send(p, "Requires Combat " + c.level, NamedTextColor.RED);
        else if (p.getInventory().firstEmpty() < 0)
            Text.send(p, "Your inventory is full.", NamedTextColor.RED);
        else if (!plugin.db.spend(p.getUniqueId(), c.price))
            Text.send(p, "Not enough coins in your purse.", NamedTextColor.RED);
        else {
            p.getInventory().addItem(plugin.items.create(c));
            Text.send(p, "Bought " + c.title, NamedTextColor.GREEN);
        }
    }

    @EventHandler public void click(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof Menu m)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p) || e.getClick() != ClickType.LEFT) return;
        Consumer<Player> action = m.actions.get(e.getRawSlot());
        if (action == null) return;
        Bukkit.getScheduler().runTask(plugin, () -> {
            // Only act if this menu is still open, so queued double clicks cannot fire twice.
            if (p.getOpenInventory().getTopInventory().getHolder() == m) action.accept(p);
        });
    }

    @EventHandler public void drag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof Menu) e.setCancelled(true);
    }
}
