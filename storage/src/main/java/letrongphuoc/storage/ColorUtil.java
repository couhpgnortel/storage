package letrongphuoc.storage;

import net.md_5.bungee.api.ChatColor;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class ColorUtil {
    private static final Pattern HEX = Pattern.compile("(?i)(?:&?#|<#)([0-9a-f]{6})>?");

    private ColorUtil() {
    }

    static String color(String text) {
        if (text == null) return "";
        Matcher matcher = HEX.matcher(text);
        StringBuilder out = new StringBuilder(text.length() + 16);
        while (matcher.find()) {
            matcher.appendReplacement(out, Matcher.quoteReplacement(ChatColor.of("#" + matcher.group(1)).toString()));
        }
        matcher.appendTail(out);
        return org.bukkit.ChatColor.translateAlternateColorCodes('&', out.toString());
    }

    static List<String> color(List<String> lines) {
        List<String> colored = new ArrayList<>(lines.size());
        for (String line : lines) colored.add(color(line));
        return colored;
    }
}
