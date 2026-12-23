package net.xterms.skyblock;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import java.util.*;

/** Auction House and Bazaar menus and commands. */
final class Market {
    static final List<Material> PRODUCTS = List.of(
            Material.WHEAT, Material.CARROT, Material.POTATO, Material.PUMPKIN, Material.MELON_SLICE,
            Material.SUGAR_CANE, Material.CACTUS, Material.NETHER_WART, Material.COBBLESTONE, Material.COAL,
            Material.IRON_INGOT, Material.GOLD_INGOT, Material.DIAMOND, Material.EMERALD, Material.REDSTONE,
            Material.LAPIS_LAZULI, Material.OBSIDIAN, Material.OAK_LOG, Material.ROTTEN_FLESH, Material.BONE,
            Material.STRING, Material.ENDER_PEARL);
    private static final String[] RARITIES = {"", "COMMON", "UNCOMMON", "RARE", "EPIC", "LEGENDARY"};

    private final XTermsSkyblock plugin;
    private final Auctions auctions;
    private final Bazaar bazaar;

    Market(XTermsSkyblock plugin) {
        this.plugin = plugin;
        auctions = new Auctions(plugin.db);
        bazaar = new Bazaar(plugin.db);
        Bukkit.getScheduler().runTaskTimer(plugin, () -> auctions.expire(System.currentTimeMillis()), 100, 600);
    }

    private static void say(Player p, boolean ok, String good, String bad) {
        Text.send(p, ok ? good : bad, ok ? NamedTextColor.GREEN : NamedTextColor.RED);
    }

    private static String pretty(Material m) { return m.name().toLowerCase(Locale.ROOT).replace('_', ' '); }

    private static ItemStack describe(ItemStack base, String... lines) {
        ItemStack s = base.clone();
        ItemMeta meta = s.getItemMeta();
        List<Component> lore = meta.lore() == null ? new ArrayList<>() : new ArrayList<>(meta.lore());
        for (String l : lines) lore.add(Text.of(l, NamedTextColor.YELLOW));
        meta.lore(lore);
        s.setItemMeta(meta);
        return s;
    }

    // ---- Auction House ----
    boolean ahCommand(Player p, String[] a) {
        if (a.length == 0) { auctions(p, 0, "", ""); return true; }
        if (a[0].equalsIgnoreCase("search") && a.length > 1) {
            auctions(p, 0, String.join(" ", Arrays.copyOfRange(a, 1, a.length)), "");
            return true;
        }
        boolean bidding = a[0].equalsIgnoreCase("auction");
        if ((!bidding && !a[0].equalsIgnoreCase("sell")) || a.length < 2 || a.length > 3) return false;
        long price, hours;
        try {
            price = Long.parseLong(a[1]);
            hours = a.length == 3 ? Long.parseLong(a[2]) : 24;
        } catch (NumberFormatException e) { return false; }
        ItemStack hand = p.getInventory().getItemInMainHand();
        if (hand.getType().isAir() || price <= 0 || price > Database.MAX || hours < 1 || hours > 72) {
            say(p, false, "", "Hold an item and use a price above 0 and 1-72 hours.");
            return true;
        }
        ItemStack item = hand.clone();
        CustomItem custom = plugin.items.identify(item);
        ItemMeta meta = item.getItemMeta();
        // Custom items use their server-side name; renamed vanilla items are listed by material.
        String name = custom != null ? custom.title : pretty(item.getType()) + " x" + item.getAmount()
                + (meta.hasDisplayName() ? " (renamed)" : "");
        long fee = Math.max(1, price / 100);
        boolean ok = auctions.create(p.getUniqueId(), item.serializeAsBytes(), name,
                custom != null ? custom.rarity : "COMMON", price, bidding,
                System.currentTimeMillis() + hours * 3_600_000, fee);
        if (ok) {
            p.getInventory().setItemInMainHand(null);
            p.saveData();
        }
        say(p, ok, "Listed " + name + " (fee " + fee + ")", "Could not list: check the fee and your 10 listing limit.");
        return true;
    }

    void auctions(Player p, int page, String search, String rarity) {
        auctions.expire(System.currentTimeMillis());
        var m = new Menus.Menu("Auctions " + (page + 1), 54);
        List<Auctions.Auction> found = auctions.browse(search, rarity, page, System.currentTimeMillis());
        for (int i = 0; i < Math.min(45, found.size()); i++) {
            Auctions.Auction a = found.get(i);
            boolean mine = a.seller().equals(p.getUniqueId());
            long minutes = Math.max(0, (a.ends() - System.currentTimeMillis()) / 60_000);
            String price = a.bidding() ? (a.bidder() == null ? "Starting bid: " : "Next bid: ") + a.minimumBid()
                    : "Buy now: " + a.price();
            m.button(i, describe(ItemStack.deserializeBytes(a.item()), price,
                    "Ends in " + minutes / 60 + "h " + minutes % 60 + "m",
                    mine ? "Click to cancel" : "Click to " + (a.bidding() ? "bid" : "buy")),
                    x -> confirm(x, mine ? "Cancel listing?" : price, () -> {
                        long now = System.currentTimeMillis();
                        boolean ok = mine ? auctions.cancel(a.id(), x.getUniqueId(), now)
                                : a.bidding() ? auctions.bid(a.id(), x.getUniqueId(), a.minimumBid(), now)
                                : auctions.buy(a.id(), x.getUniqueId(), now);
                        say(x, ok, "Done. Items wait in Claim.", "Failed: it changed, has bids, or you lack coins.");
                        auctions(x, 0, search, rarity);
                    }));
        }
        if (page > 0) m.button(45, Menus.icon(Material.ARROW, "Previous"), x -> auctions(x, page - 1, search, rarity));
        if (found.size() > 45) m.button(53, Menus.icon(Material.ARROW, "Next"), x -> auctions(x, page + 1, search, rarity));
        int next = (Arrays.asList(RARITIES).indexOf(rarity) + 1) % RARITIES.length;
        m.button(47, Menus.icon(Material.HOPPER, "Rarity: " + (rarity.isEmpty() ? "ALL" : rarity)),
                x -> auctions(x, 0, search, RARITIES[next]));
        m.button(49, Menus.icon(Material.BARRIER, "Back"), plugin.menus::main);
        m.button(51, Menus.icon(Material.CHEST, "Claim items", "Sale coins go straight to your purse"), this::claims);
        p.openInventory(m.getInventory());
    }

    private void confirm(Player p, String title, Runnable yes) {
        var m = new Menus.Menu("Confirm");
        m.button(11, Menus.icon(Material.LIME_CONCRETE, "Confirm", title), x -> yes.run());
        m.button(15, Menus.icon(Material.RED_CONCRETE, "Cancel"), x -> auctions(x, 0, "", ""));
        p.openInventory(m.getInventory());
    }

    private void claims(Player p) {
        var m = new Menus.Menu("Claim", 54);
        List<Auctions.Delivery> list = auctions.deliveries(p.getUniqueId());
        for (int i = 0; i < list.size(); i++) {
            Auctions.Delivery d = list.get(i);
            m.button(i, ItemStack.deserializeBytes(d.item()), x -> {
                if (x.getInventory().firstEmpty() < 0) say(x, false, "", "Your inventory is full.");
                else if (auctions.take(d.id(), x.getUniqueId())) {
                    x.getInventory().addItem(ItemStack.deserializeBytes(d.item()));
                    x.saveData();
                }
                claims(x);
            });
        }
        m.button(49, Menus.icon(Material.BARRIER, "Back"), x -> auctions(x, 0, "", ""));
        p.openInventory(m.getInventory());
    }

    // ---- Bazaar ----
    boolean bzCommand(Player p, String[] a) {
        if (a.length == 0) { bazaar(p); return true; }
        if (a.length == 1 && a[0].equalsIgnoreCase("orders")) { orders(p); return true; }
        if (a.length == 1 && a[0].equalsIgnoreCase("claim")) { PRODUCTS.forEach(m -> claim(p, m)); return true; }
        boolean buy = a[0].equalsIgnoreCase("buy");
        if (a.length != 4 || (!buy && !a[0].equalsIgnoreCase("sell"))) return false;
        Material item = Material.matchMaterial(a[1]);
        long amount, price;
        try { amount = Long.parseLong(a[2]); price = Long.parseLong(a[3]); }
        catch (NumberFormatException e) { return false; }
        if (item == null || !PRODUCTS.contains(item) || !Bazaar.valid(amount, price)) {
            say(p, false, "", "Unknown item, or amount/price out of range.");
        } else if (buy) {
            long filled = bazaar.place(p.getUniqueId(), item.name(), true, amount, price, true);
            say(p, filled >= 0, "Buy order placed, " + filled + " filled. Use /bz claim.", "Not enough coins.");
        } else if (!remove(p, item, amount)) {
            say(p, false, "", "You do not have that many plain items.");
        } else {
            long filled = bazaar.place(p.getUniqueId(), item.name(), false, amount, price, true);
            p.saveData();
            say(p, filled >= 0, "Sell offer placed, " + filled + " sold.", "Failed.");
        }
        return true;
    }

    private static long count(Player p, Material m) {
        ItemStack plain = new ItemStack(m);
        long n = 0;
        for (ItemStack s : p.getInventory().getStorageContents())
            if (s != null && s.isSimilar(plain)) n += s.getAmount();
        return n;
    }

    private static boolean remove(Player p, Material m, long amount) {
        if (count(p, m) < amount) return false;
        ItemStack plain = new ItemStack(m);
        ItemStack[] contents = p.getInventory().getStorageContents();
        for (int i = 0; i < contents.length && amount > 0; i++) {
            ItemStack s = contents[i];
            if (s == null || !s.isSimilar(plain)) continue;
            int take = (int) Math.min(amount, s.getAmount());
            s.setAmount(s.getAmount() - take);
            amount -= take;
        }
        p.getInventory().setStorageContents(contents);
        return true;
    }

    private void claim(Player p, Material m) {
        long waiting = bazaar.stashed(p.getUniqueId(), m.name());
        long room = 0;
        ItemStack plain = new ItemStack(m);
        for (ItemStack s : p.getInventory().getStorageContents()) {
            if (s == null || s.getType().isAir()) room += m.getMaxStackSize();
            else if (s.isSimilar(plain)) room += m.getMaxStackSize() - s.getAmount();
        }
        long n = Math.min(waiting, room);
        if (!bazaar.unstash(p.getUniqueId(), m.name(), n)) return;
        for (long left = n; left > 0; left -= m.getMaxStackSize())
            p.getInventory().addItem(new ItemStack(m, (int) Math.min(left, m.getMaxStackSize())));
        p.saveData();
        Text.send(p, "Claimed " + n + " " + pretty(m), NamedTextColor.GREEN);
    }

    void bazaar(Player p) {
        var menu = new Menus.Menu("Bazaar", 54);
        for (int i = 0; i < PRODUCTS.size(); i++) {
            Material m = PRODUCTS.get(i);
            menu.button(i, Menus.icon(m, pretty(m)), x -> product(x, m));
        }
        menu.button(47, Menus.icon(Material.BOOK, "My orders"), this::orders);
        menu.button(49, Menus.icon(Material.BARRIER, "Back"), plugin.menus::main);
        p.openInventory(menu.getInventory());
    }

    private void product(Player p, Material m) {
        var menu = new Menus.Menu(pretty(m));
        long ask = bazaar.best(m.name(), false), bid = bazaar.best(m.name(), true);
        menu.button(4, Menus.icon(m, pretty(m), "Lowest offer: " + ask, "Highest order: " + bid,
                "Last trade: " + bazaar.lastPrice(m.name()), "0 means none",
                "Orders: /bz buy|sell " + m.name() + " <amount> <price>"), null);
        for (int[] b : new int[][]{{10, 1}, {11, 64}}) {
            int n = b[1];
            menu.button(b[0], Menus.icon(Material.EMERALD, "Instant buy " + n, "From " + ask + " each"), x -> {
                long price = bazaar.best(m.name(), false);
                long filled = price > 0 ? bazaar.place(x.getUniqueId(), m.name(), true, n, price, false) : -1;
                say(x, filled > 0, "Bought " + filled, "No offers or not enough coins.");
                claim(x, m);
                product(x, m);
            });
        }
        menu.button(15, Menus.icon(Material.GOLD_INGOT, "Instant sell all", "Up to " + bid + " each, at the best price"), x -> {
            long price = bazaar.best(m.name(), true);
            long n = Math.min(count(x, m), Bazaar.MAX_AMOUNT);
            if (price <= 0 || !Bazaar.valid(n, price) || !remove(x, m, n)) say(x, false, "", "Nothing to sell or no buyers.");
            else {
                long filled = Math.max(0, bazaar.place(x.getUniqueId(), m.name(), false, n, price, false));
                for (long left = n - filled; left > 0; left -= m.getMaxStackSize())
                    x.getInventory().addItem(new ItemStack(m, (int) Math.min(left, m.getMaxStackSize())));
                x.saveData();
                say(x, filled > 0, "Sold " + filled, "Nothing sold.");
            }
            product(x, m);
        });
        menu.button(16, Menus.icon(Material.CHEST, "Claim", bazaar.stashed(p.getUniqueId(), m.name()) + " waiting"), x -> {
            claim(x, m);
            product(x, m);
        });
        menu.button(22, Menus.icon(Material.ARROW, "Back"), this::bazaar);
        p.openInventory(menu.getInventory());
    }

    private void orders(Player p) {
        var menu = new Menus.Menu("My orders", 54);
        List<Bazaar.Order> list = bazaar.orders(p.getUniqueId());
        for (int i = 0; i < list.size(); i++) {
            Bazaar.Order o = list.get(i);
            menu.button(i, Menus.icon(Material.valueOf(o.product()), (o.buy() ? "BUY " : "SELL ") + o.left(),
                    "Price: " + o.price(), "Click to cancel"), x -> {
                say(x, bazaar.cancel(o.id(), x.getUniqueId()), "Cancelled. Returned items wait in /bz claim.", "Already filled.");
                orders(x);
            });
        }
        menu.button(49, Menus.icon(Material.BARRIER, "Back"), this::bazaar);
        p.openInventory(menu.getInventory());
    }
}
