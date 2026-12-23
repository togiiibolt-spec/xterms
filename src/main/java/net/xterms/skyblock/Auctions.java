package net.xterms.skyblock;

import java.util.List;
import java.util.UUID;

/** Auction logic. Bukkit-free; items are opaque bytes. Money and items move in one transaction. */
final class Auctions {
    record Auction(long id, UUID seller, byte[] item, String name, String rarity,
                   long price, boolean bidding, UUID bidder, long ends) {
        long minimumBid() { return bidder == null ? price : price + Math.max(1, price / 20); }
    }
    record Delivery(long id, byte[] item) {}

    static final int MAX_ACTIVE = 10;
    private static final String COLS = "SELECT id,seller,item,name,rarity,price,bidding,bidder,ends FROM auctions ";
    private final Database db;

    Auctions(Database db) {
        this.db = db;
        db.update("CREATE TABLE IF NOT EXISTS auctions(id INTEGER PRIMARY KEY AUTOINCREMENT, seller TEXT, item BLOB, name TEXT, rarity TEXT, price INTEGER, bidding INTEGER, bidder TEXT, ends INTEGER, active INTEGER DEFAULT 1)");
        db.update("CREATE TABLE IF NOT EXISTS deliveries(id INTEGER PRIMARY KEY AUTOINCREMENT, uuid TEXT, item BLOB)");
    }

    private List<Auction> select(String where, Object... args) {
        return db.list(COLS + where, r -> {
            String b = r.getString(8);
            return new Auction(r.getLong(1), UUID.fromString(r.getString(2)), r.getBytes(3), r.getString(4),
                    r.getString(5), r.getLong(6), r.getInt(7) == 1, b == null ? null : UUID.fromString(b), r.getLong(9));
        }, args);
    }

    List<Auction> browse(String search, String rarity, int page, long now) {
        return select("WHERE active=1 AND ends>? AND instr(lower(name),lower(?))>0 AND (?='' OR rarity=?) ORDER BY ends LIMIT 46 OFFSET ?",
                now, search, rarity, rarity, page * 45);
    }

    boolean create(UUID seller, byte[] item, String name, String rarity, long price, boolean bidding, long ends, long fee) {
        return db.tx(() -> {
            if (price <= 0 || price > Database.MAX) return false;
            if (db.list("SELECT COUNT(*) FROM auctions WHERE active=1 AND seller=?", r -> r.getInt(1), seller.toString()).get(0) >= MAX_ACTIVE) return false;
            if (fee > 0 && !db.spend(seller, fee)) return false;
            db.update("INSERT INTO auctions(seller,item,name,rarity,price,bidding,ends) VALUES(?,?,?,?,?,?,?)",
                    seller.toString(), item, name, rarity, price, bidding ? 1 : 0, ends);
            return true;
        });
    }

    private Auction live(long id, long now) {
        List<Auction> l = select("WHERE id=? AND active=1 AND ends>?", id, now);
        return l.isEmpty() ? null : l.get(0);
    }

    private void deliver(UUID to, byte[] item) {
        db.update("INSERT INTO deliveries(uuid,item) VALUES(?,?)", to.toString(), item);
    }

    boolean buy(long id, UUID buyer, long now) {
        return db.tx(() -> {
            Auction a = live(id, now);
            if (a == null || a.bidding() || a.seller().equals(buyer) || !db.spend(buyer, a.price())) return false;
            db.update("UPDATE auctions SET active=0 WHERE id=?", id);
            db.earn(a.seller(), a.price());
            deliver(buyer, a.item());
            return true;
        });
    }

    /** The bid must equal the amount the player saw, so a stale menu cannot overcharge. */
    boolean bid(long id, UUID who, long amount, long now) {
        return db.tx(() -> {
            Auction a = live(id, now);
            if (a == null || !a.bidding() || a.seller().equals(who) || who.equals(a.bidder())
                    || amount != a.minimumBid() || !db.spend(who, amount)) return false;
            if (a.bidder() != null) db.earn(a.bidder(), a.price());
            db.update("UPDATE auctions SET price=?, bidder=? WHERE id=?", amount, who.toString(), id);
            return true;
        });
    }

    boolean cancel(long id, UUID seller, long now) {
        return db.tx(() -> {
            Auction a = live(id, now);
            if (a == null || !a.seller().equals(seller) || a.bidder() != null) return false;
            db.update("UPDATE auctions SET active=0 WHERE id=?", id);
            deliver(seller, a.item());
            return true;
        });
    }

    void expire(long now) {
        db.tx(() -> {
            for (Auction a : select("WHERE active=1 AND ends<=?", now)) {
                db.update("UPDATE auctions SET active=0 WHERE id=?", a.id());
                if (a.bidder() != null) db.earn(a.seller(), a.price());
                deliver(a.bidder() != null ? a.bidder() : a.seller(), a.item());
            }
            return null;
        });
    }

    List<Delivery> deliveries(UUID u) {
        return db.list("SELECT id,item FROM deliveries WHERE uuid=? LIMIT 45",
                r -> new Delivery(r.getLong(1), r.getBytes(2)), u.toString());
    }

    boolean take(long id, UUID u) {
        return db.update("DELETE FROM deliveries WHERE id=? AND uuid=?", id, u.toString()) == 1;
    }
}
