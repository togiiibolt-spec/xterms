package net.xterms.skyblock;

import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.data.Ageable;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.hanging.HangingBreakByEntityEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.*;
import org.bukkit.event.world.StructureGrowEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Vector;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

final class Listeners implements Listener {
    private final XTermsSkyblock plugin;
    private final Map<UUID, Long> blink = new HashMap<>();
    private final Map<UUID, Long> nova = new HashMap<>();
    private boolean casting;

    Listeners(XTermsSkyblock plugin) { this.plugin = plugin; }

    // ---- players ----
    @EventHandler public void join(PlayerJoinEvent e) {
        plugin.db.ensurePlayer(e.getPlayer().getUniqueId(), plugin.getConfig().getLong("starting-coins", 100));
    }
    @EventHandler public void quit(PlayerQuitEvent e) {
        plugin.skills.unload(e.getPlayer().getUniqueId());
        blink.remove(e.getPlayer().getUniqueId());
        nova.remove(e.getPlayer().getUniqueId());
    }
    @EventHandler public void respawn(PlayerRespawnEvent e) {
        World w = e.getPlayer().getWorld();
        if (w.equals(plugin.worlds.graveyard)) e.setRespawnLocation(new Location(w, 0.5, Worlds.Y + 1, 0.5));
        else if (w.equals(plugin.worlds.islands)) {
            Database.Island i = plugin.db.island(e.getPlayer().getUniqueId());
            if (i != null) e.setRespawnLocation(plugin.worlds.home(i));
        }
    }

    // ---- protection ----
    private boolean denied(Player p, Location at) {
        if (p.hasPermission("xterms.admin.bypass")) return false;
        if (at.getWorld().equals(plugin.worlds.graveyard)) return true;
        return at.getWorld().equals(plugin.worlds.islands) && !plugin.worlds.owns(p, at);
    }
    private void guard(Cancellable e, Player p, Location at) { if (denied(p, at)) e.setCancelled(true); }

    @EventHandler(priority = EventPriority.LOW) public void breakGuard(BlockBreakEvent e) { guard(e, e.getPlayer(), e.getBlock().getLocation()); }
    @EventHandler(priority = EventPriority.LOW) public void placeGuard(BlockPlaceEvent e) { guard(e, e.getPlayer(), e.getBlock().getLocation()); }
    @EventHandler public void fill(PlayerBucketFillEvent e) { guard(e, e.getPlayer(), e.getBlock().getLocation()); }
    @EventHandler public void empty(PlayerBucketEmptyEvent e) { guard(e, e.getPlayer(), e.getBlock().getLocation()); }
    @EventHandler public void entity(PlayerInteractEntityEvent e) { guard(e, e.getPlayer(), e.getRightClicked().getLocation()); }
    @EventHandler public void stand(PlayerArmorStandManipulateEvent e) { guard(e, e.getPlayer(), e.getRightClicked().getLocation()); }
    @EventHandler public void hanging(HangingBreakByEntityEvent e) {
        Player p = attacker(e.getRemover());
        if (p != null) guard(e, p, e.getEntity().getLocation());
    }

    @EventHandler public void interact(PlayerInteractEvent e) {
        Player p = e.getPlayer();
        Block b = e.getClickedBlock();
        if (b != null && denied(p, b.getLocation())) { e.setCancelled(true); return; }
        if (e.getHand() == EquipmentSlot.HAND && e.getAction().isRightClick()
                && plugin.items.active(p).contains(CustomItem.RIFT_EDGE)) blink(p);
        if (e.getHand() == EquipmentSlot.HAND && e.getAction().isRightClick()
                && plugin.items.active(p).contains(CustomItem.XTERMS_NOVA)) shockwave(p);
    }

    private void shockwave(Player p) {
        long now = System.currentTimeMillis();
        if (now < nova.getOrDefault(p.getUniqueId(), 0L)) return;
        nova.put(p.getUniqueId(), now + 8000);
        double power = CustomItem.XTERMS_NOVA.damage
                * (1 + plugin.items.active(p).stream().mapToInt(c -> c.strength).sum() / 100.0);
        casting = true;
        try {
            for (Entity en : p.getNearbyEntities(6, 4, 6))
                if (en instanceof Monster m) m.damage(power, p);
        } finally { casting = false; }
    }

    private void blink(Player p) {
        long now = System.currentTimeMillis();
        if (now < blink.getOrDefault(p.getUniqueId(), 0L)) return;
        Location at = p.getLocation();
        Vector step = at.getDirection().normalize();
        Location target = null;
        for (int i = 1; i <= 8; i++) {
            Location next = at.clone().add(step.clone().multiply(i));
            if (!next.getBlock().isPassable() || !next.clone().add(0, 1, 0).getBlock().isPassable()) break;
            target = next;
        }
        if (target == null) return;
        p.setFallDistance(0);
        p.teleport(target);
        blink.put(p.getUniqueId(), now + 3000);
    }

    // ---- skills ----
    private NamespacedKey mark(Block b) {
        return new NamespacedKey(plugin, "p_" + b.getX() + "_" + b.getY() + "_" + b.getZ());
    }
    private void setPlaced(Block b) { b.getChunk().getPersistentDataContainer().set(mark(b), PersistentDataType.BYTE, (byte) 1); }
    private void clearPlaced(Block b) { b.getChunk().getPersistentDataContainer().remove(mark(b)); }
    private boolean placed(Block b) { return b.getChunk().getPersistentDataContainer().has(mark(b)); }

    private static Skill skillFor(Material m) {
        if (Tag.LOGS.isTagged(m)) return Skill.FORAGING;
        return switch (m) {
            case STONE, COBBLESTONE, DEEPSLATE, COAL_ORE, IRON_ORE, COPPER_ORE, GOLD_ORE, REDSTONE_ORE,
                 LAPIS_ORE, DIAMOND_ORE, EMERALD_ORE, OBSIDIAN, END_STONE, NETHERRACK -> Skill.MINING;
            case WHEAT, CARROTS, POTATOES, NETHER_WART, MELON, PUMPKIN, SUGAR_CANE, CACTUS -> Skill.FARMING;
            default -> null;
        };
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void track(BlockPlaceEvent e) {
        if (skillFor(e.getBlock().getType()) != null) setPlaced(e.getBlock());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void gather(BlockBreakEvent e) {
        Block b = e.getBlock();
        Skill s = skillFor(b.getType());
        if (s == null) return;
        boolean wasPlaced = placed(b);
        clearPlaced(b);
        if (e.getPlayer().getGameMode() != GameMode.SURVIVAL) return;
        if (b.getBlockData() instanceof Ageable a && b.getType() != Material.SUGAR_CANE && b.getType() != Material.CACTUS) {
            if (a.getAge() < a.getMaximumAge()) return;
        } else if (wasPlaced) return;
        long xp = b.getType().name().endsWith("_ORE") ? 12 : s == Skill.MINING ? 2 : 5;
        plugin.skills.add(e.getPlayer(), s, xp);
        plugin.progress.gathered(e.getPlayer(), b.getType(), s);
    }

    @EventHandler(ignoreCancelled = true) public void grow(BlockGrowEvent e) { clearPlaced(e.getBlock()); }
    @EventHandler(ignoreCancelled = true) public void form(BlockFormEvent e) { clearPlaced(e.getBlock()); }
    @EventHandler(ignoreCancelled = true) public void tree(StructureGrowEvent e) {
        for (BlockState s : e.getBlocks()) clearPlaced(s.getBlock());
    }
    // Pushed blocks count as placed, which closes the piston XP loop.
    @EventHandler(ignoreCancelled = true) public void push(BlockPistonExtendEvent e) {
        for (Block b : e.getBlocks()) setPlaced(b.getRelative(e.getDirection()));
    }
    @EventHandler(ignoreCancelled = true) public void pull(BlockPistonRetractEvent e) {
        for (Block b : e.getBlocks()) setPlaced(b.getRelative(e.getDirection()));
    }

    // ---- fishing ----
    @EventHandler(ignoreCancelled = true) public void fish(PlayerFishEvent e) {
        if (e.getState() != PlayerFishEvent.State.CAUGHT_FISH || !(e.getCaught() instanceof Item caught)) return;
        Player p = e.getPlayer();
        if (p.getGameMode() != GameMode.SURVIVAL) return;
        plugin.skills.add(p, Skill.FISHING, 20);
        plugin.progress.collected(p, caught.getItemStack().getType().name());
        if (ThreadLocalRandom.current().nextInt(100) < 5) {
            long coins = 50 + ThreadLocalRandom.current().nextInt(451);
            plugin.db.earn(p.getUniqueId(), coins);
            Text.send(p, "Treasure! +" + coins + " coins", NamedTextColor.GOLD);
        }
    }

    // ---- combat ----
    private static Player attacker(Entity e) {
        if (e instanceof Player p) return p;
        if (e instanceof Projectile pr && pr.getShooter() instanceof Player p) return p;
        return null;
    }

    @EventHandler(ignoreCancelled = true)
    public void damage(EntityDamageByEntityEvent e) {
        Player p = attacker(e.getDamager());
        Entity victim = e.getEntity();
        if (p != null) {
            if (!(victim instanceof Monster) && !(victim instanceof Player) && denied(p, victim.getLocation())) {
                e.setCancelled(true);
                return;
            }
            double dmg = e.getDamage();
            boolean crit = false;
            List<CustomItem> gear = plugin.items.active(p);
            CustomItem weapon = gear.stream().filter(c -> c.slot == CustomItem.Slot.WEAPON).findFirst().orElse(null);
            if (!casting && e.getDamager() == p && weapon != null) {
                int str = gear.stream().mapToInt(c -> c.strength).sum() + plugin.progress.bonus(p.getUniqueId())[0];
                dmg = (1 + weapon.damage) * (1 + str / 100.0) * Math.max(0.2, p.getAttackCooldown());
                crit = ThreadLocalRandom.current().nextInt(100) < weapon.critChance;
                if (crit) dmg *= 1 + weapon.critDamage / 100.0;
                if (weapon == CustomItem.GRAVE_CLEAVER && plugin.graveyard.stats(victim) != null) dmg *= 1.5;
            }
            ConfigurationSection mob = plugin.graveyard.stats(victim);
            if (mob != null) dmg *= 100 / (100 + Math.max(0, mob.getDouble("defense")));
            e.setDamage(dmg);
            if (!casting && e.getDamager() == p && weapon == CustomItem.LEECH_FANG && victim instanceof Monster) {
                var max = p.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH);
                if (max != null && p.getHealth() > 0) p.setHealth(Math.min(max.getValue(), p.getHealth() + 1));
            }
            p.sendActionBar(Text.of((crit ? "✦ CRIT " : "⚔ ") + Math.round(dmg), crit ? NamedTextColor.GOLD : NamedTextColor.RED));
        }
        if (victim instanceof Player target) {
            Entity source = e.getDamager() instanceof Projectile pr && pr.getShooter() instanceof Entity s ? s : e.getDamager();
            ConfigurationSection mob = plugin.graveyard.stats(source);
            double dmg = mob != null ? mob.getDouble("damage", 4) : e.getDamage();
            int def = plugin.items.active(target).stream().mapToInt(c -> c.defense).sum()
                    + plugin.progress.bonus(target.getUniqueId())[1];
            e.setDamage(dmg * 100 / (100 + def));
        }
    }

    @EventHandler public void death(EntityDeathEvent e) {
        ConfigurationSection mob = plugin.graveyard.stats(e.getEntity());
        if (mob == null) return;
        e.getDrops().clear();
        e.setDroppedExp(0);
        Player p = e.getEntity().getKiller();
        if (p == null) return;
        long coins = mob.getLong("coins"), xp = mob.getLong("xp");
        plugin.db.earn(p.getUniqueId(), coins);
        plugin.skills.add(p, Skill.COMBAT, xp);
        plugin.progress.killed(p, mob.getName());
        e.getDrops().add(new ItemStack(Material.ROTTEN_FLESH, 1 + ThreadLocalRandom.current().nextInt(2)));
        Text.send(p, "Killed " + mob.getString("name") + ": +" + coins + " coins, +" + xp + " Combat XP", NamedTextColor.GREEN);
    }

    @EventHandler public void voidFall(EntityDamageEvent e) {
        if (e.getCause() != EntityDamageEvent.DamageCause.VOID || !(e.getEntity() instanceof Player p)) return;
        World w = p.getWorld();
        if (!w.equals(plugin.worlds.islands) && !w.equals(plugin.worlds.graveyard)) return;
        e.setCancelled(true);
        p.setFallDistance(0);
        if (w.equals(plugin.worlds.graveyard)) plugin.worlds.goGraveyard(p);
        else plugin.worlds.goIsland(p);
    }

    @EventHandler public void burn(EntityCombustEvent e) {
        if (plugin.graveyard.stats(e.getEntity()) != null) e.setCancelled(true);
    }
    @EventHandler public void natural(CreatureSpawnEvent e) {
        if (e.getLocation().getWorld().equals(plugin.worlds.graveyard)
                && e.getSpawnReason() != CreatureSpawnEvent.SpawnReason.CUSTOM) e.setCancelled(true);
    }
    @EventHandler public void boom(EntityExplodeEvent e) {
        if (e.getLocation().getWorld().equals(plugin.worlds.graveyard)) e.blockList().clear();
    }

    @EventHandler public void craft(PrepareItemCraftEvent e) {
        for (ItemStack s : e.getInventory().getMatrix())
            if (plugin.items.identify(s) != null) { e.getInventory().setResult(null); return; }
    }
}
