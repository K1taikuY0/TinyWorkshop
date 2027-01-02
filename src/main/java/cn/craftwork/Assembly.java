package cn.craftwork;

import cn.craftwork.rules.Processing.Recipe;
import java.util.*;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.FireworkMeta;
import static cn.craftwork.Items.*;

/** Recipes shared by the guide and the assembler. Only lamps use the custom configured inputs. */
public enum Assembly {
    LAMP(Material.LANTERN,1),
    PAPER(Material.PAPER,3,Material.SUGAR_CANE,Material.SUGAR_CANE,Material.SUGAR_CANE),
    ROCKET(Material.FIREWORK_ROCKET,3,Material.PAPER,Material.GUNPOWDER),
    ARROW(Material.ARROW,4,Material.FLINT,Material.STICK,Material.FEATHER),
    TORCH(Material.TORCH,4,Material.COAL,Material.STICK),
    STICK(Material.STICK,1,Material.BAMBOO,Material.BAMBOO),
    BREAD(Material.BREAD,1,Material.WHEAT,Material.WHEAT,Material.WHEAT);

    public final Material icon;
    public final int count;
    private final Recipe recipe;
    Assembly(Material icon,int count,Material... parts){
        this.icon=icon;this.count=count;
        var bill=new LinkedHashMap<String,Integer>();
        for(var part:parts)bill.merge(part.name(),1,Integer::sum);
        recipe=new Recipe(bill,icon.name(),true);
    }
    public static final List<Integer> LIMITS=List.of(0,24,48,96);
    public static String ceiling(int n){return n==0?"不限":String.valueOf(n);}
    public String key(){return name().toLowerCase(Locale.ROOT);}
    public String label(){return this==LAMP?Items.name("lamp"):Items.name(icon.name());}
    public Recipe recipe(Settings settings){return this==LAMP?settings.processing().assembler():recipe;}
    public String detail(Settings settings){return inputs(recipe(settings))+" → "+label()+" × "+count;}
    public ItemStack product(){
        if(this==LAMP)return make("lamp");
        var stack=ItemStack.of(icon,count);
        if(this==ROCKET)stack.editMeta(FireworkMeta.class,meta->meta.setPower(1));
        return stack;
    }
}
