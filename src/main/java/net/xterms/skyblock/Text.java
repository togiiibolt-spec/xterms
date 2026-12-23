package net.xterms.skyblock;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.command.CommandSender;

final class Text {
    static Component of(String s, NamedTextColor c) {
        return Component.text(s, c).decoration(TextDecoration.ITALIC, false);
    }
    static void send(CommandSender to, String s, NamedTextColor c) {
        to.sendMessage(of("[XTERMS] ", NamedTextColor.DARK_PURPLE).append(of(s, c)));
    }
}
