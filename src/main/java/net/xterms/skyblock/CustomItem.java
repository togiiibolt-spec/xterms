package net.xterms.skyblock;

import org.bukkit.Material;

enum CustomItem {
    //        name, material, rarity, slot, damage, strength, crit%, critDmg%, defense, health, price, combat level
    ROOKIE_BLADE("Rookie Blade", Material.STONE_SWORD, "COMMON", Slot.WEAPON, 8, 0, 5, 50, 0, 0, 50, 0),
    GRAVE_CLEAVER("Grave Cleaver", Material.IRON_AXE, "RARE", Slot.WEAPON, 22, 20, 15, 60, 0, 0, 1500, 4),
    RIFT_EDGE("Rift Edge", Material.DIAMOND_SWORD, "EPIC", Slot.WEAPON, 40, 40, 20, 75, 0, 0, 12000, 10),
    GRAVE_HELM("Gravewarden Helm", Material.IRON_HELMET, "RARE", Slot.HEAD, 0, 4, 0, 0, 15, 2, 800, 3),
    GRAVE_PLATE("Gravewarden Plate", Material.IRON_CHESTPLATE, "RARE", Slot.CHEST, 0, 6, 0, 0, 30, 4, 1600, 3),
    GRAVE_LEGS("Gravewarden Greaves", Material.IRON_LEGGINGS, "RARE", Slot.LEGS, 0, 5, 0, 0, 25, 3, 1300, 3),
    GRAVE_BOOTS("Gravewarden Boots", Material.IRON_BOOTS, "RARE", Slot.FEET, 0, 3, 0, 0, 12, 2, 700, 3),
    BONE_DIRK("Bone Dirk", Material.IRON_SWORD, "UNCOMMON", Slot.WEAPON, 14, 8, 25, 60, 0, 0, 400, 2),
    LUMBER_FANG("Lumber Fang", Material.GOLDEN_AXE, "UNCOMMON", Slot.WEAPON, 18, 15, 5, 50, 0, 0, 900, 3),
    LEECH_FANG("Leech Fang", Material.IRON_SWORD, "RARE", Slot.WEAPON, 26, 15, 15, 60, 0, 0, 4000, 6),
    CRYPT_MAUL("Crypt Maul", Material.DIAMOND_AXE, "EPIC", Slot.WEAPON, 55, 60, 5, 80, 0, 0, 18000, 12),
    VOID_NEEDLE("Void Needle", Material.NETHERITE_SWORD, "EPIC", Slot.WEAPON, 48, 30, 45, 120, 0, 0, 30000, 15),
    EMBER_SABER("Ember Saber", Material.GOLDEN_SWORD, "EPIC", Slot.WEAPON, 62, 45, 25, 90, 0, 0, 45000, 18),
    XTERMS_NOVA("XTERMS Nova", Material.NETHERITE_AXE, "LEGENDARY", Slot.WEAPON, 90, 80, 30, 120, 0, 0, 150000, 25),
    XTERMS_OATH("XTERMS Oathblade", Material.NETHERITE_SWORD, "LEGENDARY", Slot.WEAPON, 120, 110, 35, 150, 0, 0, 400000, 35),
    SCOUT_HELM("Scout Helm", Material.LEATHER_HELMET, "UNCOMMON", Slot.HEAD, 0, 2, 0, 0, 6, 1, 150, 1),
    SCOUT_PLATE("Scout Plate", Material.LEATHER_CHESTPLATE, "UNCOMMON", Slot.CHEST, 0, 2, 0, 0, 12, 2, 300, 1),
    SCOUT_LEGS("Scout Greaves", Material.LEATHER_LEGGINGS, "UNCOMMON", Slot.LEGS, 0, 2, 0, 0, 9, 1, 240, 1),
    SCOUT_BOOTS("Scout Boots", Material.LEATHER_BOOTS, "UNCOMMON", Slot.FEET, 0, 2, 0, 0, 6, 1, 150, 1),
    BULWARK_HELM("Bulwark Helm", Material.CHAINMAIL_HELMET, "RARE", Slot.HEAD, 0, 1, 0, 0, 35, 6, 1500, 7),
    BULWARK_PLATE("Bulwark Plate", Material.CHAINMAIL_CHESTPLATE, "RARE", Slot.CHEST, 0, 1, 0, 0, 70, 12, 3000, 7),
    BULWARK_LEGS("Bulwark Greaves", Material.CHAINMAIL_LEGGINGS, "RARE", Slot.LEGS, 0, 1, 0, 0, 56, 9, 2400, 7),
    BULWARK_BOOTS("Bulwark Boots", Material.CHAINMAIL_BOOTS, "RARE", Slot.FEET, 0, 1, 0, 0, 35, 6, 1500, 7),
    EMBER_HELM("Emberforged Helm", Material.GOLDEN_HELMET, "EPIC", Slot.HEAD, 0, 15, 0, 0, 30, 5, 8000, 14),
    EMBER_PLATE("Emberforged Plate", Material.GOLDEN_CHESTPLATE, "EPIC", Slot.CHEST, 0, 15, 0, 0, 60, 10, 16000, 14),
    EMBER_LEGS("Emberforged Greaves", Material.GOLDEN_LEGGINGS, "EPIC", Slot.LEGS, 0, 15, 0, 0, 48, 8, 12800, 14),
    EMBER_BOOTS("Emberforged Boots", Material.GOLDEN_BOOTS, "EPIC", Slot.FEET, 0, 15, 0, 0, 30, 5, 8000, 14),
    VOIDWALKER_HELM("Voidwalker Helm", Material.DIAMOND_HELMET, "EPIC", Slot.HEAD, 0, 22, 0, 0, 45, 8, 20000, 20),
    VOIDWALKER_PLATE("Voidwalker Plate", Material.DIAMOND_CHESTPLATE, "EPIC", Slot.CHEST, 0, 22, 0, 0, 90, 16, 40000, 20),
    VOIDWALKER_LEGS("Voidwalker Greaves", Material.DIAMOND_LEGGINGS, "EPIC", Slot.LEGS, 0, 22, 0, 0, 72, 12, 32000, 20),
    VOIDWALKER_BOOTS("Voidwalker Boots", Material.DIAMOND_BOOTS, "EPIC", Slot.FEET, 0, 22, 0, 0, 45, 8, 20000, 20),
    XTERMS_SOVEREIGN_HELM("XTERMS Sovereign Helm", Material.NETHERITE_HELMET, "LEGENDARY", Slot.HEAD, 0, 35, 0, 0, 80, 15, 90000, 30),
    XTERMS_SOVEREIGN_PLATE("XTERMS Sovereign Plate", Material.NETHERITE_CHESTPLATE, "LEGENDARY", Slot.CHEST, 0, 35, 0, 0, 160, 30, 180000, 30),
    XTERMS_SOVEREIGN_LEGS("XTERMS Sovereign Greaves", Material.NETHERITE_LEGGINGS, "LEGENDARY", Slot.LEGS, 0, 35, 0, 0, 128, 24, 144000, 30),
    XTERMS_SOVEREIGN_BOOTS("XTERMS Sovereign Boots", Material.NETHERITE_BOOTS, "LEGENDARY", Slot.FEET, 0, 35, 0, 0, 80, 15, 90000, 30);

    enum Slot { WEAPON, HEAD, CHEST, LEGS, FEET }

    final String title, rarity;
    final Material material;
    final Slot slot;
    final int damage, strength, critChance, critDamage, defense, health, price, level;

    CustomItem(String title, Material material, String rarity, Slot slot, int damage, int strength,
               int critChance, int critDamage, int defense, int health, int price, int level) {
        this.title = title; this.material = material; this.rarity = rarity; this.slot = slot;
        this.damage = damage; this.strength = strength; this.critChance = critChance;
        this.critDamage = critDamage; this.defense = defense; this.health = health;
        this.price = price; this.level = level;
    }
}
