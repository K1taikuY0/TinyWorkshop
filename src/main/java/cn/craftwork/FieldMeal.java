package cn.craftwork;

import java.util.List;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import static cn.craftwork.Items.*;

/** One crop and one cooked ingredient, prepared together in the existing empty cauldron. */
public enum FieldMeal {
    COAST("coast","海岸饭团","tide",Material.COOKED_COD,"90 秒水下呼吸和海豚的恩惠"),
    RIDGE("ridge","山行便当","honey",Material.COOKED_BEEF,"90 秒速度和 20 秒恢复"),
    DUSK("dusk","暮光鱼排","glow",Material.COOKED_SALMON,"90 秒夜视和急迫");
    public final String id,title,crop,hint;
    public final Material side;
    FieldMeal(String id,String title,String crop,Material side,String hint){
        this.id=id;this.title=title;this.crop=crop;this.side=side;this.hint=hint;
    }
    public String key(){return "meal_"+id;}
    public String recipe(){return Items.name(crop)+" + "+Items.name(side.name());}
    public List<Backpack.Cost> price(){return List.of(Backpack.tagged("crop_"+crop,1),Backpack.vanilla(side,1));}
    public ItemStack item(){return tag(Material.BREAD,key(),1,title,List.of(hint,recipe()));}
}
