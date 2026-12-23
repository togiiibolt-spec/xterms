package net.xterms.skyblock;

import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import java.util.*;

final class Commands implements TabExecutor {
    private final XTermsSkyblock plugin;
    Commands(XTermsSkyblock plugin) { this.plugin = plugin; }

    @Override public boolean onCommand(CommandSender s, Command cmd, String label, String[] a) {
        if (cmd.getName().equals("xterms")) return admin(s, a);
        if (!(s instanceof Player p)) { Text.send(s, "Players only.", NamedTextColor.RED); return true; }
        switch (cmd.getName()) {
            case "sb" -> plugin.menus.main(p);
            case "ah" -> { return plugin.market.ahCommand(p, a); }
            case "bz" -> { return plugin.market.bzCommand(p, a); }
            case "collections" -> plugin.progress.collections(p);
            case "quests" -> plugin.progress.quests(p);
            case "pets" -> plugin.progress.pets(p);
            case "minions" -> plugin.progress.minions(p);
            case "skills" -> plugin.menus.skills(p);
            case "profile" -> plugin.menus.profile(p);
            case "hub", "spawn" -> plugin.worlds.goHub(p);
            case "warp" -> {
                String to = a.length == 1 ? a[0].toLowerCase(Locale.ROOT) : "";
                switch (to) {
                    case "hub" -> plugin.worlds.goHub(p);
                    case "island" -> plugin.worlds.goIsland(p);
                    case "graveyard" -> plugin.worlds.goGraveyard(p);
                    default -> { return false; }
                }
            }
            case "is" -> { return island(p, a); }
            case "bank" -> { return bank(p, a); }
            default -> { return false; }
        }
        return true;
    }

    private boolean island(Player p, String[] a) {
        if (a.length == 0) plugin.worlds.goIsland(p);
        else if (a.length == 1 && (a[0].equalsIgnoreCase("open") || a[0].equalsIgnoreCase("close"))) {
            boolean open = a[0].equalsIgnoreCase("open");
            plugin.db.setOpen(p.getUniqueId(), open);
            Text.send(p, "Island visiting " + (open ? "opened." : "closed."), NamedTextColor.GREEN);
        } else if (a.length == 2 && a[0].equalsIgnoreCase("visit")) {
            Player t = Bukkit.getPlayerExact(a[1]);
            Database.Island i = t == null ? null : plugin.db.island(t.getUniqueId());
            if (i == null || !i.open()) Text.send(p, "That island is not open (the owner must be online).", NamedTextColor.RED);
            else p.teleport(plugin.worlds.home(i));
        } else return false;
        return true;
    }

    private boolean bank(Player p, String[] a) {
        if (a.length == 0) { plugin.menus.bank(p); return true; }
        if (a.length != 2) return false;
        boolean dep = a[0].equalsIgnoreCase("deposit");
        if (!dep && !a[0].equalsIgnoreCase("withdraw")) return false;
        var b = plugin.db.balance(p.getUniqueId());
        long amount;
        try { amount = a[1].equalsIgnoreCase("all") ? (dep ? b.purse() : b.bank()) : Long.parseLong(a[1]); }
        catch (NumberFormatException e) { return false; }
        boolean ok = dep ? plugin.db.deposit(p.getUniqueId(), amount) : plugin.db.withdraw(p.getUniqueId(), amount);
        Text.send(p, ok ? "Done." : "Invalid amount or insufficient funds.", ok ? NamedTextColor.GREEN : NamedTextColor.RED);
        return true;
    }

    private boolean admin(CommandSender s, String[] a) {
        if (a.length == 0) return false;
        String sub = a[0].toLowerCase(Locale.ROOT);
        if (!List.of("reload", "give", "coins", "setskill").contains(sub)) return false;
        if (!s.hasPermission("xterms.admin." + sub)) { Text.send(s, "No permission.", NamedTextColor.RED); return true; }
        if (sub.equals("reload")) {
            plugin.reloadConfig();
            Text.send(s, "Config reloaded.", NamedTextColor.GREEN);
            return true;
        }
        Player t = a.length > 2 ? Bukkit.getPlayerExact(a[1]) : null;
        if (t == null) { Text.send(s, "Usage: /xterms " + sub + " <online player> <value>", NamedTextColor.RED); return true; }
        try {
            switch (sub) {
                case "give" -> t.getInventory().addItem(plugin.items.create(CustomItem.valueOf(a[2].toUpperCase(Locale.ROOT))));
                case "coins" -> {
                    if (!plugin.db.earn(t.getUniqueId(), Long.parseLong(a[2]))) throw new IllegalArgumentException();
                }
                case "setskill" -> {
                    int level = Integer.parseInt(a[3]);
                    if (level < 0 || level > Skill.MAX_LEVEL) throw new IllegalArgumentException();
                    plugin.skills.set(t.getUniqueId(), Skill.valueOf(a[2].toUpperCase(Locale.ROOT)), Skill.totalFor(level));
                }
                default -> { return false; }
            }
            plugin.getLogger().info(s.getName() + " ran /xterms " + String.join(" ", a));
            Text.send(s, "Done.", NamedTextColor.GREEN);
        } catch (IllegalArgumentException | ArrayIndexOutOfBoundsException e) {
            Text.send(s, "Invalid value.", NamedTextColor.RED);
        }
        return true;
    }

    @Override public List<String> onTabComplete(CommandSender s, Command cmd, String label, String[] a) {
        List<String> options = new ArrayList<>();
        String c = cmd.getName();
        if (a.length == 1) switch (c) {
            case "is" -> options = List.of("visit", "open", "close");
            case "warp" -> options = List.of("hub", "island", "graveyard");
            case "bank" -> options = List.of("deposit", "withdraw");
            case "xterms" -> options = List.of("reload", "give", "coins", "setskill");
            default -> {}
        }
        else if (a.length == 2 && (c.equals("xterms") || c.equals("is"))) return null; // player names
        else if (a.length == 3 && c.equals("xterms") && a[0].equals("give"))
            options = Arrays.stream(CustomItem.values()).map(Enum::name).toList();
        else if (a.length == 3 && c.equals("xterms") && a[0].equals("setskill"))
            options = Arrays.stream(Skill.values()).map(Enum::name).toList();
        String typed = a[a.length - 1].toLowerCase(Locale.ROOT);
        return options.stream().filter(o -> o.toLowerCase(Locale.ROOT).startsWith(typed)).toList();
    }
}
