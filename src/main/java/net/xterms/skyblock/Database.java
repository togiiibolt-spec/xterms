package net.xterms.skyblock;

import java.sql.*;
import java.util.*;

/** All persistence. No Bukkit imports, so it is unit-testable. */
public final class Database implements AutoCloseable {
    public record Balance(long purse, long bank) {}
    public record Island(int id, boolean open) {}
    public static final long MAX = 1_000_000_000_000L;

    private final Connection db;

    public Database(String path) throws SQLException {
        db = DriverManager.getConnection("jdbc:sqlite:" + path);
        try (Statement s = db.createStatement()) {
            s.execute("PRAGMA journal_mode=WAL");
            s.execute("PRAGMA synchronous=NORMAL");
            s.execute("CREATE TABLE IF NOT EXISTS players(uuid TEXT PRIMARY KEY, purse INTEGER NOT NULL CHECK(purse>=0), bank INTEGER NOT NULL DEFAULT 0 CHECK(bank>=0))");
            s.execute("CREATE TABLE IF NOT EXISTS skills(uuid TEXT, skill TEXT, xp INTEGER NOT NULL, PRIMARY KEY(uuid,skill))");
            s.execute("CREATE TABLE IF NOT EXISTS islands(id INTEGER PRIMARY KEY AUTOINCREMENT, owner TEXT UNIQUE NOT NULL, open INTEGER NOT NULL DEFAULT 0)");
            s.execute("CREATE TABLE IF NOT EXISTS counters(uuid TEXT, name TEXT, amount INTEGER NOT NULL, PRIMARY KEY(uuid,name))");
            s.execute("CREATE TABLE IF NOT EXISTS transactions(id INTEGER PRIMARY KEY AUTOINCREMENT, uuid TEXT, type TEXT, amount INTEGER, at INTEGER)");
        }
    }

    interface Row<T> { T map(ResultSet r) throws SQLException; }

    /** Runs the work atomically: everything commits or nothing does. */
    synchronized <T> T tx(java.util.function.Supplier<T> work) {
        try {
            db.setAutoCommit(false);
            try {
                T out = work.get();
                db.commit();
                return out;
            } catch (RuntimeException e) {
                db.rollback();
                throw e;
            } finally {
                db.setAutoCommit(true);
            }
        } catch (SQLException e) { throw new IllegalStateException(e); }
    }

    synchronized <T> List<T> list(String sql, Row<T> row, Object... args) {
        try (PreparedStatement p = db.prepareStatement(sql)) {
            for (int i = 0; i < args.length; i++) p.setObject(i + 1, args[i]);
            try (ResultSet r = p.executeQuery()) {
                List<T> out = new ArrayList<>();
                while (r.next()) out.add(row.map(r));
                return out;
            }
        } catch (SQLException e) { throw new IllegalStateException(e); }
    }

    synchronized int update(String sql, Object... args) {
        try (PreparedStatement p = db.prepareStatement(sql)) {
            for (int i = 0; i < args.length; i++) p.setObject(i + 1, args[i]);
            return p.executeUpdate();
        } catch (SQLException e) { throw new IllegalStateException(e); }
    }

    private List<long[]> query(String sql, int cols, Object... args) {
        try (PreparedStatement p = db.prepareStatement(sql)) {
            for (int i = 0; i < args.length; i++) p.setObject(i + 1, args[i]);
            try (ResultSet r = p.executeQuery()) {
                List<long[]> out = new ArrayList<>();
                while (r.next()) {
                    long[] row = new long[cols];
                    for (int i = 0; i < cols; i++) row[i] = r.getLong(i + 1);
                    out.add(row);
                }
                return out;
            }
        } catch (SQLException e) { throw new IllegalStateException(e); }
    }

    public synchronized void ensurePlayer(UUID u, long start) {
        update("INSERT OR IGNORE INTO players(uuid,purse) VALUES(?,?)", u.toString(), start);
    }

    public synchronized Balance balance(UUID u) {
        List<long[]> r = query("SELECT purse,bank FROM players WHERE uuid=?", 2, u.toString());
        return r.isEmpty() ? new Balance(0, 0) : new Balance(r.get(0)[0], r.get(0)[1]);
    }

    /** Single guarded UPDATE, so money cannot be duplicated or go negative. */
    private boolean move(UUID u, String sql, long amount, String type) {
        if (amount <= 0 || amount > MAX) return false;
        boolean ok = update(sql, amount, u.toString()) == 1;
        if (ok) update("INSERT INTO transactions(uuid,type,amount,at) VALUES(?,?,?,?)",
                u.toString(), type, amount, System.currentTimeMillis());
        return ok;
    }

    public synchronized boolean deposit(UUID u, long a) {
        return move(u, "UPDATE players SET purse=purse-?1, bank=bank+?1 WHERE uuid=?2 AND purse>=?1", a, "deposit");
    }
    public synchronized boolean withdraw(UUID u, long a) {
        return move(u, "UPDATE players SET bank=bank-?1, purse=purse+?1 WHERE uuid=?2 AND bank>=?1", a, "withdraw");
    }
    public synchronized boolean spend(UUID u, long a) {
        return move(u, "UPDATE players SET purse=purse-?1 WHERE uuid=?2 AND purse>=?1", a, "spend");
    }
    public synchronized boolean earn(UUID u, long a) {
        return move(u, "UPDATE players SET purse=purse+?1 WHERE uuid=?2", a, "earn");
    }

    public synchronized long xp(UUID u, String skill) {
        List<long[]> r = query("SELECT xp FROM skills WHERE uuid=? AND skill=?", 1, u.toString(), skill);
        return r.isEmpty() ? 0 : r.get(0)[0];
    }
    public synchronized void setXp(UUID u, String skill, long xp) {
        update("INSERT OR REPLACE INTO skills(uuid,skill,xp) VALUES(?,?,?)", u.toString(), skill, xp);
    }

    public synchronized Island island(UUID u) {
        List<long[]> r = query("SELECT id,open FROM islands WHERE owner=?", 2, u.toString());
        return r.isEmpty() ? null : new Island((int) r.get(0)[0], r.get(0)[1] == 1);
    }
    public synchronized Island createIsland(UUID u) {
        update("INSERT OR IGNORE INTO islands(owner) VALUES(?)", u.toString());
        return island(u);
    }
    public synchronized void setOpen(UUID u, boolean open) {
        update("UPDATE islands SET open=? WHERE owner=?", open ? 1 : 0, u.toString());
    }

    synchronized long count(UUID u, String key) {
        List<long[]> r = query("SELECT amount FROM counters WHERE uuid=? AND name=?", 1, u.toString(), key);
        return r.isEmpty() ? 0 : r.get(0)[0];
    }
    synchronized long add(UUID u, String key, long n) {
        update("INSERT INTO counters(uuid,name,amount) VALUES(?,?,?) ON CONFLICT(uuid,name) DO UPDATE SET amount=amount+excluded.amount", u.toString(), key, n);
        return count(u, key);
    }
    synchronized void set(UUID u, String key, long n) {
        update("INSERT OR REPLACE INTO counters(uuid,name,amount) VALUES(?,?,?)", u.toString(), key, n);
    }
    /** All counters with a prefix, keyed without the prefix. */
    synchronized Map<String, Long> counts(UUID u, String prefix) {
        Map<String, Long> out = new TreeMap<>();
        list("SELECT name,amount FROM counters WHERE uuid=? AND instr(name,?)=1",
                r -> out.put(r.getString(1).substring(prefix.length()), r.getLong(2)), u.toString(), prefix);
        return out;
    }

    @Override public synchronized void close() {
        try { db.close(); } catch (SQLException e) { throw new IllegalStateException(e); }
    }
}
