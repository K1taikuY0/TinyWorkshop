package cn.craftwork.industry;

import cn.craftwork.Supplies;
import java.util.*;
import org.bukkit.Material;
import org.bukkit.inventory.*;
import static cn.craftwork.Items.plain;

/** Main-thread snapshots. Move only stackable, matching items and never touch equipment. */
final class Stash {
    private final Inventory inventory;
    private final ItemStack[] slots;
    private Stash(Inventory inv){
        inventory=inv;
        slots=inv.getStorageContents().clone();
        for(int i=0;i<slots.length;i++)if(slots[i]!=null)slots[i]=slots[i].clone();
    }
    private void save(){inventory.setStorageContents(slots);}
    private static boolean empty(ItemStack item){return item==null||item.getType().isAir();}
    private int count(ItemStack sample){
        int n=0;
        for(var item:slots)if(!empty(item)&&item.isSimilar(sample))n+=item.getAmount();
        return n;
    }
    private int add(ItemStack sample,int requested){
        int left=requested,cap=Math.min(sample.getMaxStackSize(),inventory.getMaxStackSize());
        for(var item:slots)if(left>0&&!empty(item)&&item.isSimilar(sample)){
            int n=Math.min(left,Math.max(0,cap-item.getAmount()));
            if(n>0){item.setAmount(item.getAmount()+n);left-=n;}
        }
        for(int i=0;i<slots.length&&left>0;i++)if(empty(slots[i])){
            var stack=sample.clone();stack.setAmount(Math.min(cap,left));slots[i]=stack;left-=stack.getAmount();
        }
        return requested-left;
    }
    private void take(int i,int n){
        if(slots[i].getAmount()==n)slots[i]=null;
        else slots[i].setAmount(slots[i].getAmount()-n);
    }
    private int transfer(int i,Stash to,int needed){
        int n=to.add(slots[i],Math.min(needed,slots[i].getAmount()));
        if(n>0)take(i,n);
        return n;
    }
    private int move(ItemStack sample,int needed,Stash to){
        int n=0;
        for(int i=0;i<slots.length&&n<needed;i++){
            if(!empty(slots[i])&&slots[i].isSimilar(sample))n+=transfer(i,to,needed-n);
        }
        return n;
    }
    record Refill(int supplies,int food,int remaining,int hungry){
        int total(){return supplies+food;}
        String summary(Supplies.Kit kit){
            String missing=(remaining>0?" · 还差"+kit.supply.label()+" "+remaining:"")+(hungry>0?" · 缺食物 "+hungry:"");
            if(total()==0&&missing.isEmpty())return kit.label+"物资已齐。";
            return kit.supply.label()+" +"+supplies+" · 食物 +"+food+missing;
        }
    }
    static Refill refill(Inventory depot,PlayerInventory player,Supplies.Kit kit){
        return refill(depot,player,kit,false);
    }
    static Refill refill(Inventory depot,PlayerInventory player,Supplies.Kit kit,boolean expanded){
        var from=new Stash(depot);var bag=new Stash(player);
        var item=kit.sample();
        int shortfall=Math.max(0,Supplies.target(kit.target,expanded)-bag.count(item));
        int moved=from.move(item,shortfall,bag);
        int owned=Supplies.FOOD_TYPES.stream().mapToInt(m->bag.count(ItemStack.of(m))).sum();
        int need=Math.max(0,Supplies.target(Supplies.FOOD,expanded)-owned),food=0;
        for(var m:Supplies.FOOD_TYPES){
            if(food>=need)break;
            food+=from.move(ItemStack.of(m),need-food,bag);
        }
        if(moved+food>0){from.save();bag.save();}
        return new Refill(moved,food,shortfall-moved,need-food);
    }
    static int tidy(PlayerInventory player,Inventory depot){
        var from=new Stash(player);var bin=new Stash(depot);int moved=0;
        for(int i=9;i<from.slots.length;i++){
            var item=from.slots[i];
            if(empty(item)||item.getMaxStackSize()<=1||!plain(item,item.getType())||bin.count(item)==0)continue;
            moved+=from.transfer(i,bin,item.getAmount());
        }
        if(moved>0){from.save();bin.save();}
        return moved;
    }
    /** Advance by one dish. A failed trial never modifies the live barrel. */
    static int cook(Inventory depot,int cursor){
        var bin=new Stash(depot);
        for(int offset=0;offset<Supplies.DISHES.size();offset++){
            int index=(cursor+offset)%Supplies.DISHES.size();
            var dish=Supplies.DISHES.get(index);
            var product=ItemStack.of(dish.cooked());
            if(bin.count(product)>=Supplies.COOK_LIMIT)continue;
            for(int i=0;i<bin.slots.length;i++)if(plain(bin.slots[i],dish.raw())){
                var old=bin.slots[i].clone();
                bin.take(i,1);
                if(bin.add(product,1)>0){
                    bin.save();
                    return (index+1)%Supplies.DISHES.size();
                }
                bin.slots[i]=old;
            }
        }
        return -1;
    }
}
