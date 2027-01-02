package cn.craftwork.farm;

import cn.craftwork.*;
import java.util.Set;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public class FarmPlugin extends WorkshopModule {
    public Farm farm;
    public Cooking cooking;
    public Set<String> features(){return Set.of("farm","animals");}
    protected void start(){
        farm=new Farm(core);cooking=new Cooking(core);
        listen(farm);listen(new Fishing(core));listen(cooking);listen(new Replant(this,core));
    }
    protected void pulse(long tick){cooking.tick();}
    protected boolean inspect(Player p,Block b){return new FieldPanels(core).open(p,b);}
    protected boolean use(Player p,Block b,ItemStack item){
        return (b!=null&&farm.click(p,b,item))||cooking.use(p,b,item);
    }
}
