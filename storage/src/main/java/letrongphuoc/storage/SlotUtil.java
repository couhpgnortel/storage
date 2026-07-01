package letrongphuoc.storage;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

final class SlotUtil {
    private SlotUtil() {
    }

    static Set<Integer> parse(Object raw, int size) {
        Set<Integer> slots = new LinkedHashSet<>();
        if (raw instanceof List<?> list) list.forEach(value -> parseToken(String.valueOf(value), slots, size));
        else parseToken(String.valueOf(raw), slots, size);
        return slots;
    }

    private static void parseToken(String raw, Set<Integer> slots, int size) {
        for (String part : raw.replace("[", "").replace("]", "").split(",")) {
            String token = part.trim();
            if (token.isEmpty() || token.equalsIgnoreCase("null")) continue;
            if (token.contains("-")) addRange(token, slots, size);
            else addSlot(token, slots, size);
        }
    }

    private static void addRange(String token, Set<Integer> slots, int size) {
        String[] split = token.split("-", 2);
        try {
            int from = Integer.parseInt(split[0].trim()), to = Integer.parseInt(split[1].trim());
            for (int slot = Math.min(from, to); slot <= Math.max(from, to); slot++) add(slot, slots, size);
        } catch (NumberFormatException ignored) {
        }
    }

    private static void addSlot(String token, Set<Integer> slots, int size) {
        try {
            add(Integer.parseInt(token), slots, size);
        } catch (NumberFormatException ignored) {
        }
    }

    private static void add(int slot, Set<Integer> slots, int size) {
        if (slot >= 0 && slot < size) slots.add(slot);
    }
}
