package net.xterms.skyblock;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import java.util.*;

/** Items store only an id; stats are always read from the server's table. */
final class Items {
    private final NamespacedKey key;
    private final Skills skills;

    Items(XTermsSkyblock plugin, Skills skills) {
        key = new NamespacedKey(plugin, "item");
        this.skills = skills;
    }

    static NamedTextColor color(String rarity) {
        return switch (rarity) {
            case "RARE" -> NamedTextColor.BLUE;
            case "EPIC" -> NamedTextColor.DARK_PURPLE;
            case "UNCOMMON" -> NamedTextColor.GREEN;
            case "LEGENDARY" -> NamedTextColor.GOLD;
            default -> NamedTextColor.WHITE;
        };
    }

    List<Component> lore(CustomItem c) {
        List<Component> l = new ArrayList<>();
        stat(l, "Damage", c.damage); stat(l, "Strength", c.strength);
        stat(l, "Crit Chance", c.critChance); stat(l, "Crit Damage", c.critDamage);
        stat(l, "Defense", c.defense); stat(l, "Health", c.health);
        if (c == CustomItem.GRAVE_CLEAVER) l.add(Text.of("Ability: +50% damage to graveyard mobs", NamedTextColor.GOLD));
        if (c == CustomItem.RIFT_EDGE) l.add(Text.of("Right-click: blink 8 blocks (3s)", NamedTextColor.GOLD));
        if (c == CustomItem.LEECH_FANG) l.add(Text.of("Ability: heal 1 HP on melee hit", NamedTextColor.GOLD));
        if (c == CustomItem.XTERMS_NOVA) l.add(Text.of("Right-click: shockwave, 6 block radius (8s)", NamedTextColor.GOLD));
        if (c.level > 0) l.add(Text.of("Requires Combat " + c.level, NamedTextColor.RED));
        l.add(Text.of(c.rarity, color(c.rarity)));
        return l;
    }

    private static void stat(List<Component> l, String name, int v) {
        if (v != 0) l.add(Text.of(name + ": +" + v, NamedTextColor.GRAY));
    }

    ItemStack create(CustomItem c) {
        ItemStack stack = new ItemStack(c.material);
        ItemMeta m = stack.getItemMeta();
        m.displayName(Text.of(c.title, color(c.rarity)));
        m.lore(lore(c));
        m.setUnbreakable(true);
        m.getPersistentDataContainer().set(key, PersistentDataType.STRING, c.name());
        stack.setItemMeta(m);
        return stack;
    }

    CustomItem identify(ItemStack s) {
        if (s == null || !s.hasItemMeta()) return null;
        String id = s.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.STRING);
        if (id == null) return null;
        try { return CustomItem.valueOf(id); } catch (IllegalArgumentException e) { return null; }
    }

    /** Held weapon plus worn armor, only if the level requirement is met. */
    List<CustomItem> active(Player p) {
        PlayerInventory inv = p.getInventory();
        List<CustomItem> out = new ArrayList<>();
        check(out, p, inv.getItemInMainHand(), CustomItem.Slot.WEAPON);
        check(out, p, inv.getHelmet(), CustomItem.Slot.HEAD);
        check(out, p, inv.getChestplate(), CustomItem.Slot.CHEST);
        check(out, p, inv.getLeggings(), CustomItem.Slot.LEGS);
        check(out, p, inv.getBoots(), CustomItem.Slot.FEET);
        return out;
    }

    private void check(List<CustomItem> out, Player p, ItemStack s, CustomItem.Slot slot) {
        CustomItem c = identify(s);
        if (c != null && c.slot == slot && skills.level(p.getUniqueId(), Skill.COMBAT) >= c.level) out.add(c);
    }
}
