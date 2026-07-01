package letrongphuoc.storage;

enum SortMode {
    LOW_TO_HIGH,
    HIGH_TO_LOW;

    SortMode next() {
        return this == LOW_TO_HIGH ? HIGH_TO_LOW : LOW_TO_HIGH;
    }

    String text() {
        return this == LOW_TO_HIGH ? "thap -> cao" : "cao -> thap";
    }
}
