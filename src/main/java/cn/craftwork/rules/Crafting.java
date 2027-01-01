package cn.craftwork.rules;

import java.util.*;
import java.util.function.Predicate;

/** Stable recipe IDs are also item IDs. Names, glyphs and Paper materials live outside this catalog. */
public final class Crafting {
    private Crafting() {}

    public record Product(String id, String feature, boolean station) {}
    public static final List<Product> PRODUCTS = List.of(
        new Product("farmer", "helpers", true),
        new Product("miner", "helpers", true),
        new Product("lamp", "industry", false),
        new Product("wand", "magic", false),
        new Product("hammer", "industry", true),
        new Product("assembler", "industry", true),
        new Product("stall", "trade", true)
    );
    public static boolean isStation(String id) {
        return PRODUCTS.stream().anyMatch(p -> p.station && p.id.equals(id));
    }

    public record Shape(List<String> rows, Map<Character,String> keys) {
        public Shape {
            rows = List.copyOf(rows);
            keys = Collections.unmodifiableMap(new LinkedHashMap<>(keys));
        }
        public int count(char key) {
            return (int) rows.stream().flatMapToInt(String::chars).filter(ch -> ch == key).count();
        }
        public String diagram() {
            return String.join(" / ", rows.stream().map(row -> row.replace(' ', '·')).toList());
        }
        public String[] pattern() { return rows.toArray(String[]::new); }
    }

    /** One builder per load. A rejected edit never mutates the currently running catalog. */
    public static final class Builder {
        private final Predicate<String> isItem;
        private final Map<String,Shape> entries = new LinkedHashMap<>();
        private final Set<List<String>> patterns = new HashSet<>();
        public Builder(Predicate<String> isItem) { this.isItem = Objects.requireNonNull(isItem); }

        public void add(String id, List<String> rows, Map<Character,String> mapping) {
            if (rows.isEmpty() || rows.size() > 3 || rows.getFirst().isEmpty() || rows.getFirst().length() > 3)
                throw new IllegalArgumentException("图案尺寸 " + id);
            if (entries.containsKey(id)) throw new IllegalArgumentException("重复物品 " + id);
            var keys = new LinkedHashMap<Character,String>();
            var pattern = new ArrayList<String>();
            for (String row : rows) {
                if (row.isBlank() || row.length() != rows.getFirst().length())
                    throw new IllegalArgumentException("图案不规则 " + id);
                for (char ch : row.toCharArray()) {
                    if (ch == ' ') { pattern.add(" "); continue; }
                    String material = mapping.getOrDefault(ch, "");
                    if (!Character.isLetter(ch) || !isItem.test(material))
                        throw new IllegalArgumentException(id + " 材料有误 " + ch);
                    keys.put(ch, material);
                    pattern.add(material);
                }
                pattern.add("/");
            }
            if (!patterns.add(pattern)) throw new IllegalArgumentException("重复图案 " + id);
            entries.put(id, new Shape(rows, keys));
        }
        public Map<String,Shape> build() {
            return Collections.unmodifiableMap(new LinkedHashMap<>(entries));
        }
    }
}
