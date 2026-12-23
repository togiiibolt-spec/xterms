package net.xterms.skyblock;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class CoreTest {
    @TempDir Path dir;

    @Test void skillCurve() {
        assertEquals(0, Skill.levelOf(49));
        assertEquals(1, Skill.levelOf(50));
        assertEquals(Skill.MAX_LEVEL, Skill.levelOf(Long.MAX_VALUE));
    }

    @Test void moneyCannotBeCreatedOrGoNegative() throws Exception {
        UUID u = UUID.randomUUID();
        try (Database db = new Database(dir.resolve("t.db").toString())) {
            db.ensurePlayer(u, 100);
            db.ensurePlayer(u, 100);
            assertFalse(db.deposit(u, 101));
            assertFalse(db.deposit(u, -5));
            assertTrue(db.deposit(u, 60));
            assertFalse(db.withdraw(u, 61));
            assertFalse(db.spend(u, 41));
            assertEquals(new Database.Balance(40, 60), db.balance(u));
        }
    }

    @Test void oneIslandPerPlayer() throws Exception {
        UUID u = UUID.randomUUID();
        try (Database db = new Database(dir.resolve("i.db").toString())) {
            assertEquals(db.createIsland(u).id(), db.createIsland(u).id());
        }
    }

    @Test void auctionBidsRefundAndDeliverOnce() throws Exception {
        UUID seller = UUID.randomUUID(), a = UUID.randomUUID(), b = UUID.randomUUID();
        try (Database db = new Database(dir.resolve("a.db").toString())) {
            for (UUID u : new UUID[]{seller, a, b}) db.ensurePlayer(u, 1000);
            Auctions ah = new Auctions(db);
            assertTrue(ah.create(seller, new byte[]{1}, "Item", "RARE", 100, true, 1000, 1));
            long id = ah.browse("item", "", 0, 0).get(0).id();
            assertTrue(ah.bid(id, a, 100, 0));
            assertTrue(ah.bid(id, b, 105, 0));
            assertEquals(1000, db.balance(a).purse());
            assertFalse(ah.cancel(id, seller, 0));
            ah.expire(2000);
            ah.expire(2000);
            assertEquals(1104, db.balance(seller).purse());
            assertEquals(1, ah.deliveries(b).size());
        }
    }

    @Test void bazaarMatchesAndRefunds() throws Exception {
        UUID s = UUID.randomUUID(), b = UUID.randomUUID();
        try (Database db = new Database(dir.resolve("b.db").toString())) {
            db.ensurePlayer(s, 0);
            db.ensurePlayer(b, 1000);
            Bazaar bz = new Bazaar(db);
            assertEquals(0, bz.place(s, "WHEAT", false, 10, 8, true));
            assertEquals(10, bz.place(b, "WHEAT", true, 15, 10, true));
            assertEquals(870, db.balance(b).purse());
            assertEquals(79, db.balance(s).purse());
            assertEquals(10, bz.stashed(b, "WHEAT"));
            assertTrue(bz.cancel(bz.orders(b).get(0).id(), b));
            assertEquals(920, db.balance(b).purse());
        }
    }

    @Test void minionsNeverOverProduce() {
        long i = MinionMath.interval(1);
        assertEquals(64, MinionMath.stored(0, i * 1000, 1));
        long last = MinionMath.after(0, i * 1000, 1, 10);
        assertEquals(54, MinionMath.stored(last, i * 1000, 1));
    }
}
