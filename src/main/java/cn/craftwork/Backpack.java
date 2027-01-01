package cn.craftwork;

import java.util.List;
import java.util.function.Predicate;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** Plan a complete storage-only exchange on the main thread. Equipment and offhand are excluded. */
public final class Backpack {
    private Backpack(){}
    public enum Result { OK, NEED, SPACE }
    public record Cost(Predicate<ItemStack> accepts,int count) {
        public Cost {if(count<0)throw new IllegalArgumentException("negative quantity");}
        public int have(Player p){
            int n=0;
            for(ItemStack i:p.getInventory().getStorageContents())if(i!=null&&accepts.test(i))n+=i.getAmount();
            return n;
        }
    }
    public static Cost vanilla(org.bukkit.Material type,int n){return new Cost(i->Items.plain(i,type),n);}
    public static Cost tagged(String key,int n){return new Cost(i->Items.id(i).equals(key),n);}
    public static Result trade(Player p,Predicate<ItemStack> accepts,int quantity,List<ItemStack> gifts){
        return trade(p,List.of(new Cost(accepts,quantity)),gifts);
    }
    public static Result trade(Player p,List<Cost> costs,List<ItemStack> gifts){
        var bag=p.getInventory();
        var slots=bag.getStorageContents().clone();
        for(int i=0;i<slots.length;i++)if(slots[i]!=null)slots[i]=slots[i].clone();
        for(var cost:costs){
            int left=cost.count();
            for(int i=0;i<slots.length&&left>0;i++){
                var item=slots[i];if(item==null||item.getType().isAir()||!cost.accepts().test(item))continue;
                int take=Math.min(left,item.getAmount());left-=take;
                if(take==item.getAmount())slots[i]=null;else item.setAmount(item.getAmount()-take);
            }
            if(left>0)return Result.NEED;
        }
        for(var gift:gifts){
            int left=gift.getAmount(),cap=Math.min(gift.getMaxStackSize(),bag.getMaxStackSize());
            for(var item:slots)if(left>0&&item!=null&&item.isSimilar(gift)){
                int n=Math.min(left,Math.max(0,cap-item.getAmount()));
                if(n>0){item.setAmount(item.getAmount()+n);left-=n;}
            }
            for(int i=0;i<slots.length&&left>0;i++)if(slots[i]==null||slots[i].getType().isAir()){
                var stack=gift.clone();stack.setAmount(Math.min(cap,left));slots[i]=stack;left-=stack.getAmount();
            }
            if(left>0)return Result.SPACE;
        }
        bag.setStorageContents(slots);return Result.OK;
    }
}
