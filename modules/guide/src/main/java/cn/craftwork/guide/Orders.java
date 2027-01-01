package cn.craftwork.guide;

import cn.craftwork.Workshop;
import java.time.*;
import java.util.*;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import static cn.craftwork.Items.*;

/** All changes to the player's storage are planned on a copy and committed together on the main thread. */
public final class Orders {
    public record Order(long date,int slot,Material material,String crop,int amount,int pay) {
        public String title(){return (crop.isEmpty()?name(material.name()):name(crop))+" × "+amount;}
        public Material icon(){return crop.isEmpty()?material:produce(crop,1).getType();}
        boolean accepts(ItemStack i){
            return crop.isEmpty()?plain(i,material):i!=null&&i.getType()==icon()&&id(i).equals("crop_"+crop);
        }
        public int have(Player p){
            int n=0;
            for(var i:p.getInventory().getStorageContents())if(accepts(i))n+=i.getAmount();
            return n;
        }
        public boolean delivered(Player p){
            return p.getPersistentDataContainer().getOrDefault(key("order_"+slot),PersistentDataType.LONG,-1L)>=date;
        }
    }
    public record Prize(int need,Material material,int count,String title) {
        public boolean taken(Player p){return p.getPersistentDataContainer().has(key("award_"+need));}
    }
    public static final List<Prize> PRIZES=List.of(
        new Prize(3,Material.BELL,1,"钟"),new Prize(6,Material.EMERALD,6,"绿宝石"),
        new Prize(10,Material.DIAMOND,1,"钻石"),new Prize(16,Material.PRISMARINE,4,"海晶石"),
        new Prize(22,Material.NAME_TAG,2,"命名牌"));
    private final Workshop core;
    private final Paths routes;
    private final Clock clock;
    Orders(Workshop core,Paths routes){this(core,routes,Clock.system(ZoneId.of("Asia/Shanghai")));}
    public Orders(Workshop core,Paths routes,Clock clock){this.core=core;this.routes=routes;this.clock=clock;}
    public List<Order> today(){
        long day=LocalDate.now(clock).toEpochDay();
        int i=Math.floorMod(day,3);
        var ores=List.of(Material.RAW_IRON,Material.COPPER_INGOT,Material.COAL);
        var first=new Order(day,0,Material.WHEAT,"",8+i*2,1);
        var second=new Order(day,1,ores.get(i),"",4,2);
        var third=core.on("farm")?new Order(day,2,Material.AIR,
            List.of("honey","tide","glow","leaf","buoy","firefly").get(Math.floorMod(day,6)),3,4):
            new Order(day,2,Material.IRON_INGOT,"",6,3);
        return List.of(first,second,third);
    }
    public int remaining(Player p){return (int)today().stream().filter(o->!o.delivered(p)).count();}
    public boolean started(Player p){return p.getPersistentDataContainer().has(key("starter_020"));}
    static List<ItemStack> starter(){
        return List.of(ItemStack.of(Material.WHEAT,8),ItemStack.of(Material.STICK,2),
           ItemStack.of(Material.WHEAT_SEEDS,3),ItemStack.of(Material.BONE_MEAL,8),
           ItemStack.of(Material.SUNFLOWER),ItemStack.of(Material.GLOW_BERRIES),ItemStack.of(Material.WOODEN_HOE));
    }
    private boolean allowed(Player p){
        if(!core.cfg.in(p.getWorld())||p.getGameMode()!=GameMode.SURVIVAL){
            msg(p,"请在开启工坊的世界切换至生存模式。");return false;
        }
        return true;
    }
    public boolean start(Player p){
        if(!allowed(p))return false;
        if(started(p)){msg(p,"已经领过开局材料了。");return false;}
        if(!exchange(p,null,starter()))return false;
        p.getPersistentDataContainer().set(key("starter_020"),PersistentDataType.BYTE,(byte)1);
        msg(p,"已领取材料。在工作台中央放木棍，周围摆满小麦。");
        return true;
    }
    public boolean award(Player p,Prize prize){
        if(!allowed(p)||!PRIZES.contains(prize))return false;
        if(prize.taken(p)||routes.completed(p)<prize.need){msg(p,"这份奖励暂不可领。");return false;}
        if(!exchange(p,null,List.of(ItemStack.of(prize.material,prize.count))))return false;
        p.getPersistentDataContainer().set(key("award_"+prize.need),PersistentDataType.BYTE,(byte)1);
        msg(p,"已领取 "+prize.title+" × "+prize.count);return true;
    }
    public boolean submit(Player p,Order order){
        if(!allowed(p))return false;
        if(!today().contains(order)){msg(p,"委托已刷新，请重新选择。");return false;}
        if(order.delivered(p)){msg(p,"这份委托今天已交付。");return false;}
        if(!exchange(p,order,List.of(ItemStack.of(Material.EMERALD,order.pay))))return false;
        p.getPersistentDataContainer().set(key("order_"+order.slot),PersistentDataType.LONG,order.date);
        msg(p,"交出 "+order.title()+"，收到绿宝石 × "+order.pay+"。");return true;
    }
    private boolean exchange(Player p,Order order,List<ItemStack> gifts){
        var bag=p.getInventory();
        var slots=bag.getStorageContents().clone();
        for(int i=0;i<slots.length;i++)if(slots[i]!=null)slots[i]=slots[i].clone();
        if(order!=null){
            int left=order.amount;
            for(int i=0;i<slots.length&&left>0;i++){
                var item=slots[i];if(!order.accepts(item))continue;
                int take=Math.min(left,item.getAmount());left-=take;
                if(take==item.getAmount())slots[i]=null;else item.setAmount(item.getAmount()-take);
            }
            if(left>0){msg(p,"还缺 "+left+" 份，未扣材料。");return false;}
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
            if(left>0){msg(p,"背包放不下奖励，请先腾出空间。物品未变。");return false;}
        }
        bag.setStorageContents(slots);return true;
    }
}
