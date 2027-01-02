package cn.craftwork;

import java.util.List;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

/** Player-facing quantities, assembly and cooking all share this definition. */
public final class Supplies {
    public static final int RANGE=8,FOOD=8,COOK_LIMIT=16;
    public static int target(int n,boolean expanded){return expanded?n+n/2:n;}
    public record Dish(Material raw,Material cooked){}
    public static final List<Dish> DISHES=List.of(
        new Dish(Material.COD,Material.COOKED_COD),new Dish(Material.SALMON,Material.COOKED_SALMON),
        new Dish(Material.BEEF,Material.COOKED_BEEF),new Dish(Material.CHICKEN,Material.COOKED_CHICKEN),
        new Dish(Material.PORKCHOP,Material.COOKED_PORKCHOP),new Dish(Material.MUTTON,Material.COOKED_MUTTON),
        new Dish(Material.POTATO,Material.BAKED_POTATO));
    public static final List<Material> FOOD_TYPES=java.util.stream.Stream.concat(
        java.util.stream.Stream.of(Material.BREAD),DISHES.stream().map(Dish::cooked)).toList();
    public enum Kit {
        MINE("挖矿",Assembly.TORCH,32), HUNT("狩猎",Assembly.ARROW,32), FLY("飞行",Assembly.ROCKET,24);
        public final String label;
        public final Assembly supply;
        public final int target;
        Kit(String label,Assembly supply,int target){this.label=label;this.supply=supply;this.target=target;}
        public ItemStack sample(){return supply.product().asOne();}
        public String title(){return label+" · "+supply.label()+" "+target;}
    }
    private Supplies(){}
}
