package net.xterms.skyblock;

import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.generator.WorldInfo;
import java.util.Random;

final class Worlds {
    static final int SPACING = 512, Y = 64;
    private final XTermsSkyblock plugin;
    final World islands, graveyard;

    Worlds(XTermsSkyblock plugin) {
        this.plugin = plugin;
        islands = load("xterms_islands");
        graveyard = load("xterms_graveyard");
        graveyard.setDifficulty(Difficulty.NORMAL);
        buildGraveyard();
    }

    private World load(String name) {
        World w = new WorldCreator(name).generator(new ChunkGenerator() {
            @Override public Location getFixedSpawnLocation(World world, Random random) {
                return new Location(world, 0.5, Y + 1, 0.5);
            }
        }).createWorld();
        if (w == null) throw new IllegalStateException("Could not create world " + name);
        return w;
    }

    Location home(Database.Island i) {
        return new Location(islands, i.id() * SPACING + 0.5, Y + 1, 0.5);
    }

    boolean owns(Player p, Location at) {
        Database.Island i = plugin.db.island(p.getUniqueId());
        if (i == null) return false;
        int r = Math.min(200, plugin.getConfig().getInt("island.radius", 64));
        return Math.abs(at.getBlockX() - i.id() * SPACING) <= r && Math.abs(at.getBlockZ()) <= r;
    }

    void goIsland(Player p) {
        Database.Island i = plugin.db.island(p.getUniqueId());
        if (i == null) {
            i = plugin.db.createIsland(p.getUniqueId());
            buildIsland(i.id() * SPACING);
            p.getInventory().addItem(plugin.items.create(CustomItem.ROOKIE_BLADE));
            Text.send(p, "Your island is ready!", NamedTextColor.GREEN);
        }
        p.setFallDistance(0);
        p.teleport(home(i));
    }

    void goHub(Player p) { p.teleport(Bukkit.getWorlds().get(0).getSpawnLocation()); }

    void goGraveyard(Player p) { p.teleport(new Location(graveyard, 0.5, Y + 1, 0.5)); }

    private void buildIsland(int cx) {
        for (int x = -3; x <= 3; x++)
            for (int z = -3; z <= 3; z++) {
                islands.getBlockAt(cx + x, Y, z).setType(Material.GRASS_BLOCK);
                islands.getBlockAt(cx + x, Y - 1, z).setType(Material.DIRT);
                islands.getBlockAt(cx + x, Y - 2, z).setType(Material.DIRT);
            }
        islands.generateTree(new Location(islands, cx - 2, Y + 1, -2), TreeType.TREE);
        // Cobblestone generator materials
        islands.getBlockAt(cx + 3, Y + 1, 2).setType(Material.CHEST);
        org.bukkit.block.Chest chest = (org.bukkit.block.Chest) islands.getBlockAt(cx + 3, Y + 1, 2).getState();
        chest.getBlockInventory().addItem(
                new org.bukkit.inventory.ItemStack(Material.LAVA_BUCKET),
                new org.bukkit.inventory.ItemStack(Material.ICE, 2),
                new org.bukkit.inventory.ItemStack(Material.WHEAT_SEEDS, 8),
                new org.bukkit.inventory.ItemStack(Material.BREAD, 16),
                new org.bukkit.inventory.ItemStack(Material.WOODEN_PICKAXE));
    }

    private void buildGraveyard() {
        if (graveyard.getBlockAt(0, Y, 0).getType() != Material.AIR) return;
        for (int x = -24; x <= 24; x++)
            for (int z = -24; z <= 24; z++) {
                Block b = graveyard.getBlockAt(x, Y, z);
                boolean safe = Math.abs(x) <= 5 && Math.abs(z) <= 5;
                b.setType(safe ? Material.STONE_BRICKS : Material.PODZOL);
                if (Math.abs(x) == 24 || Math.abs(z) == 24)
                    for (int h = 1; h <= 3; h++) graveyard.getBlockAt(x, Y + h, z).setType(Material.IRON_BARS);
                else if (!safe && x % 6 == 0 && z % 5 == 0)
                    graveyard.getBlockAt(x, Y + 1, z).setType(Material.MOSSY_COBBLESTONE_WALL);
            }
    }
}
