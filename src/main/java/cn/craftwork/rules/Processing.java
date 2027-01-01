package cn.craftwork.rules;

import java.util.*;
import java.util.function.Predicate;

/** The same immutable two recipes feed actual production, contextual hints and both guides. */
public record Processing(Recipe hammer, Recipe assembler) {
    public static final List<String> DEFAULT_HAMMER = List.of("IRON_INGOT");
    public static final List<String> DEFAULT_ASSEMBLER = List.of("COPPER_INGOT", "TORCH");

    public static Processing load(List<String> hammer, List<String> assembler, Predicate<String> isItem) {
        return new Processing(recipe("hammer", hammer, "shaft", false, isItem),
                              recipe("assembler", assembler, "lamp", true, isItem));
    }

    public Recipe forMachine(String machine) {
        return switch (machine) {
            case "hammer" -> hammer;
            case "assembler" -> assembler;
            default -> throw new IllegalArgumentException("未知加工设备 " + machine);
        };
    }

    private static Recipe recipe(String id, List<String> inputs, String output, boolean usesShaft,
                                 Predicate<String> isItem) {
        if (inputs.isEmpty() || inputs.size() > 4) throw new IllegalArgumentException(id + " 需要 1 至 4 份原料");
        var counts = new LinkedHashMap<String, Integer>();
        for (String material : inputs) {
            if (!isItem.test(material) || (!usesShaft && Set.of("COAL", "CHARCOAL").contains(material)))
                throw new IllegalArgumentException(id + " 的加工材料无效或与燃料冲突 " + material);
            counts.merge(material, 1, Integer::sum);
        }
        return new Recipe(counts, output, usesShaft);
    }

    public record Recipe(Map<String,Integer> ingredients, String output, boolean usesShaft) {
        public Recipe {
            ingredients = Collections.unmodifiableMap(new LinkedHashMap<>(ingredients));
        }

        /** Only plain inputs are supplied by the host. An incomplete plan never consumes anything. */
        public Optional<Map<Integer,Integer>> reserve(List<Slot> slots) {
            var missing = new HashMap<>(ingredients);
            var cost = new LinkedHashMap<Integer,Integer>();
            for (var slot : slots) {
                int need = missing.getOrDefault(slot.material, 0);
                if (need == 0) continue;
                int taken = Math.min(need, slot.count);
                cost.put(slot.index, taken);
                if (need == taken) missing.remove(slot.material);
                else missing.put(slot.material, need - taken);
                if (missing.isEmpty()) return Optional.of(Collections.unmodifiableMap(cost));
            }
            return Optional.empty();
        }
    }

    public record Slot(int index, String material, int count) {
        public Slot {
            if (count <= 0 || index < 0) throw new IllegalArgumentException("原料格无效");
        }
    }
}
