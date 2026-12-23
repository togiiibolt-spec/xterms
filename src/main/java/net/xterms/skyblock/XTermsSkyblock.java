package net.xterms.skyblock;

import org.bukkit.Bukkit;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import java.io.File;
import java.sql.SQLException;
import java.util.Objects;

public final class XTermsSkyblock extends JavaPlugin {
    Database db;
    Skills skills;
    Items items;
    Worlds worlds;
    Graveyard graveyard;
    Menus menus;
    Market market;
    Progress progress;

    @Override public void onEnable() {
        saveDefaultConfig();
        getDataFolder().mkdirs();
        try { db = new Database(new File(getDataFolder(), "xterms.db").getPath()); }
        catch (SQLException e) {
            getLogger().severe("Database failed: " + e.getMessage());
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        skills = new Skills(db);
        items = new Items(this, skills);
        worlds = new Worlds(this);
        graveyard = new Graveyard(this);
        menus = new Menus(this);
        market = new Market(this);
        progress = new Progress(this);
        skills.onXp = progress::petXp;
        getServer().getPluginManager().registerEvents(new Listeners(this), this);
        getServer().getPluginManager().registerEvents(menus, this);
        Commands commands = new Commands(this);
        for (String name : getDescription().getCommands().keySet()) {
            var c = Objects.requireNonNull(getCommand(name));
            c.setExecutor(commands);
            c.setTabCompleter(commands);
        }
        for (Player p : Bukkit.getOnlinePlayers()) db.ensurePlayer(p.getUniqueId(), getConfig().getLong("starting-coins", 100));
        Bukkit.getScheduler().runTaskTimer(this, graveyard::tick, 100, 100);
        Bukkit.getScheduler().runTaskTimer(this, this::applyHealth, 20, 20);
        Bukkit.getScheduler().runTaskTimer(this, skills::saveAll, 1200, 1200);
    }

    private void applyHealth() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            var a = p.getAttribute(Attribute.MAX_HEALTH);
            if (a == null) continue;
            double max = 20 + items.active(p).stream().mapToInt(c -> c.health).sum()
                    + progress.bonus(p.getUniqueId())[2];
            if (a.getBaseValue() != max) {
                a.setBaseValue(max);
                if (p.getHealth() > a.getValue()) p.setHealth(a.getValue());
            }
        }
    }

    @Override public void onDisable() {
        if (skills != null) skills.saveAll();
        if (db != null) db.close();
    }
}
