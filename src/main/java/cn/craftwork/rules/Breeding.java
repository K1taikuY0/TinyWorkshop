package cn.craftwork.rules;

import java.util.*;
import java.util.function.Predicate;

/** Ordered recipes. A crop in the field and an item in hand have distinct roles. */
public final class Breeding {
    public static final List<String> CROPS = List.of("wheat","honey","glow","tide","leaf","buoy","firefly");
    public static final List<String> TRAITS = List.of("丰产","速生","巨大");

    public record Crop(String kind, String traits) {
        public Crop {
            if (!CROPS.contains(kind)) throw new IllegalArgumentException("无效品种 " + kind);
            Objects.requireNonNull(traits);
        }
        public String id() {
            return kind + (traits.isEmpty() ? "" : ":" + traits);
        }
        public static Crop parse(String id) {
            var parts = id.split(":", 2);
            return new Crop(parts[0], parts.length == 1 ? "" : parts[1]);
        }
        public boolean has(String trait) {
            return Arrays.asList(traits.split(",")).contains(trait);
        }
        public Crop cross(String output, Crop other, int roll) {
            var selected = new LinkedHashSet<String>();
            if (other != null && other.kind.equals(kind)) {
                if (!traits.isEmpty()) selected.add(traits.split(",")[0]);
                if (!other.traits.isEmpty()) selected.add(other.traits.split(",")[0]);
            }
            if (selected.size() < 2) selected.add(TRAITS.get(Math.floorMod(roll, TRAITS.size())));
            return new Crop(output, String.join(",", selected));
        }
    }

    public record Cross(String field, String hand, String result) {}
    private final List<Cross> routes;

    /** Inputs follow config.yml, keyed by output. Validation happens before replacing live rules. */
    public Breeding(Map<String,String> inputs, Predicate<String> isItem) {
        var parsed = new ArrayList<Cross>();
        var pairs = new HashSet<List<String>>();
        for (String result : CROPS.subList(1, CROPS.size())) {
            String[] pair = inputs.getOrDefault(result, "").replace(" ", "").split("\\+", -1);
            if (pair.length != 2 || !CROPS.contains(pair[0]) || pair[1].isEmpty()
                    || pair[0].equals(pair[1]) || !(CROPS.contains(pair[1]) || isItem.test(pair[1])))
                throw new IllegalArgumentException("无效配对 " + result);
            if (!pairs.add(List.of(pair))) throw new IllegalArgumentException("重复配对 " + result);
            parsed.add(new Cross(pair[0], pair[1], result));
        }
        routes = List.copyOf(parsed);
        var available = new HashSet<>(Set.of("wheat"));
        boolean changed;
        do {
            changed = false;
            for (var route : routes) {
                if (available.contains(route.field) && (!CROPS.contains(route.hand) || available.contains(route.hand)))
                    changed |= available.add(route.result);
            }
        } while (changed);
        if (!available.containsAll(CROPS)) throw new IllegalArgumentException("有品种无法从小麦育成");
    }

    public List<Cross> routes() { return routes; }

    public Cross first() {
        return routes.stream().filter(r -> r.field.equals("wheat") && !CROPS.contains(r.hand))
                .findFirst().orElseThrow();
    }

    public boolean accepts(String hand) {
        return routes.stream().anyMatch(r -> r.hand.equals(hand));
    }

    public Optional<String> result(String field, String hand) {
        return routes.stream().filter(r -> r.field.equals(field) && r.hand.equals(hand))
                .map(Cross::result).findFirst();
    }

    public Optional<String> hint(String field) {
        return routes.stream().filter(r -> r.field.equals(field)).map(Cross::hand).findFirst();
    }
}
