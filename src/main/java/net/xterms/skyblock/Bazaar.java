package net.xterms.skyblock;

import java.util.List;
import java.util.UUID;

/** Order book. Buy orders hold coins, sell offers hold items. Bought items wait in a stash. */
final class Bazaar {
    record Order(long id, UUID owner, String product, boolean buy, long price, long left) {}

    static final long MAX_AMOUNT = 10_000, MAX_PRICE = 100_000_000;
    private static final String COLS = "SELECT id,uuid,product,buy,price,amount FROM orders ";
    private final Database db;

    Bazaar(Database db) {
        this.db = db;
        db.update("CREATE TABLE IF NOT EXISTS orders(id INTEGER PRIMARY KEY AUTOINCREMENT, uuid TEXT, product TEXT, buy INTEGER, price INTEGER, amount INTEGER)");
        db.update("CREATE TABLE IF NOT EXISTS stash(uuid TEXT, product TEXT, amount INTEGER, PRIMARY KEY(uuid,product))");
        db.update("CREATE TABLE IF NOT EXISTS trades(id INTEGER PRIMARY KEY AUTOINCREMENT, product TEXT, price INTEGER, amount INTEGER, buyer TEXT, seller TEXT, at INTEGER)");
    }

    private List<Order> select(String where, Object... args) {
        return db.list(COLS + where, r -> new Order(r.getLong(1), UUID.fromString(r.getString(2)), r.getString(3),
                r.getInt(4) == 1, r.getLong(5), r.getLong(6)), args);
    }

    /** Best resting price on one side, or 0 if there is none. */
    long best(String product, boolean buy) {
        return db.list("SELECT COALESCE(" + (buy ? "MAX" : "MIN") + "(price),0) FROM orders WHERE product=? AND buy=?",
                r -> r.getLong(1), product, buy ? 1 : 0).get(0);
    }

    long lastPrice(String product) {
        List<Long> l = db.list("SELECT price FROM trades WHERE product=? ORDER BY id DESC LIMIT 1", r -> r.getLong(1), product);
        return l.isEmpty() ? 0 : l.get(0);
    }

    static boolean valid(long amount, long price) {
        return amount > 0 && amount <= MAX_AMOUNT && price > 0 && price <= MAX_PRICE && amount * price <= Database.MAX;
    }

    /**
     * Matches against the other side at the resting price. If rest is true the remainder becomes an order.
     * Returns the amount filled immediately, or -1 if nothing happened. For sells the caller has already
     * taken the items; unfilled items of an instant sell must be handed back by the caller.
     */
    long place(UUID who, String product, boolean buy, long amount, long price, boolean rest) {
        return db.tx(() -> {
            if (!valid(amount, price)) return -1L;
            if (buy && db.balance(who).purse() < amount * price) return -1L;
            long left = amount;
            String sql = "WHERE product=? AND buy=? AND uuid<>? AND " + (buy ? "price<=?" : "price>=?")
                    + " ORDER BY price " + (buy ? "ASC" : "DESC") + ", id";
            for (Order o : select(sql, product, buy ? 0 : 1, who.toString(), price)) {
                if (left == 0) break;
                long n = Math.min(left, o.left()), total = n * o.price();
                UUID buyer = buy ? who : o.owner(), seller = buy ? o.owner() : who;
                if (buy) db.spend(who, total);
                long tax = total / 80; // 1.25%
                db.earn(seller, total - tax);
                stash(buyer, product, n);
                if (n == o.left()) db.update("DELETE FROM orders WHERE id=?", o.id());
                else db.update("UPDATE orders SET amount=amount-? WHERE id=?", n, o.id());
                db.update("INSERT INTO trades(product,price,amount,buyer,seller,at) VALUES(?,?,?,?,?,?)",
                        product, o.price(), n, buyer.toString(), seller.toString(), System.currentTimeMillis());
                left -= n;
            }
            if (rest && left > 0) {
                if (buy) db.spend(who, left * price);
                db.update("INSERT INTO orders(uuid,product,buy,price,amount) VALUES(?,?,?,?,?)",
                        who.toString(), product, buy ? 1 : 0, price, left);
            }
            return amount - left;
        });
    }

    List<Order> orders(UUID u) { return select("WHERE uuid=? ORDER BY id LIMIT 45", u.toString()); }

    boolean cancel(long id, UUID u) {
        return db.tx(() -> {
            List<Order> l = select("WHERE id=? AND uuid=?", id, u.toString());
            if (l.isEmpty()) return false;
            Order o = l.get(0);
            db.update("DELETE FROM orders WHERE id=?", id);
            if (o.buy()) db.earn(u, o.left() * o.price());
            else stash(u, o.product(), o.left());
            return true;
        });
    }

    private void stash(UUID u, String product, long n) {
        db.update("INSERT INTO stash(uuid,product,amount) VALUES(?,?,?) ON CONFLICT(uuid,product) DO UPDATE SET amount=amount+excluded.amount",
                u.toString(), product, n);
    }

    long stashed(UUID u, String product) {
        List<Long> l = db.list("SELECT amount FROM stash WHERE uuid=? AND product=?", r -> r.getLong(1), u.toString(), product);
        return l.isEmpty() ? 0 : l.get(0);
    }

    boolean unstash(UUID u, String product, long n) {
        return n > 0 && db.update("UPDATE stash SET amount=amount-? WHERE uuid=? AND product=? AND amount>=?",
                n, u.toString(), product, n) == 1;
    }
}
