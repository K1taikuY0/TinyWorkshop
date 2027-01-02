package cn.craftwork.farm;

import cn.craftwork.*;
import java.util.*;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.EntityBreedEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.*;
import org.bukkit.persistence.PersistentDataType;
import static cn.craftwork.Items.*;

/** Vanilla mating produces a child with the union of the two parents' talents. */
final class Ranch implements Listener {
    enum Stock {
        DAIRY(EntityType.COW,"牛","奶香",Material.WHEAT,Material.MILK_BUCKET,"小麦和空桶","牛奶桶与饼干 × 4"),
        WOOL(EntityType.SHEEP,"羊","厚绒",Material.WHEAT,Material.WHITE_WOOL,"小麦","同色羊毛 × 2"),
        HEN(EntityType.CHICKEN,"鸡","拾羽",Material.WHEAT_SEEDS,Material.FEATHER,"小麦种子","鸡蛋与羽毛 × 2");
        final EntityType type;final String title,trait,price,prize;
        final Material food,icon;
        Stock(EntityType type,String title,String trait,Material food,Material icon,String price,String prize){
            this.type=type;this.title=title;this.trait=trait;this.food=food;this.icon=icon;this.price=price;this.prize=prize;
        }
        static Stock of(Entity entity){
            for(var k:values())if(entity.getType()==k.type)return k;
            return null;
        }
        List<ItemStack> goods(Animals a){
            return switch(this){
                case DAIRY->List.of(ItemStack.of(Material.MILK_BUCKET),ItemStack.of(Material.COOKIE,4));
                case WOOL->List.of(ItemStack.of(Material.valueOf(Objects.requireNonNullElse(((Sheep)a).getColor(),DyeColor.WHITE).name()+"_WOOL"),2));
                case HEN->List.of(ItemStack.of(Material.EGG),ItemStack.of(Material.FEATHER,2));
            };
        }
    }
    private final Workshop w;
    private static final NamespacedKey NEXT=key("care_next");
    Ranch(Workshop w){this.w=w;}
    static String talent(LivingEntity a,Stock kind){
        return a.getPersistentDataContainer().getOrDefault(TRAIT,PersistentDataType.STRING,
            (a.getUniqueId().hashCode()&1)==0?kind.trait:"随铃");
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void child(EntityBreedEvent e){
        var a=e.getEntity();Stock kind=Stock.of(a);
        if(kind==null||!w.on("animals")||!w.cfg.in(a.getWorld()))return;
        String all=talent(e.getMother(),kind)+talent(e.getFather(),kind);
        String result=all.contains(kind.trait)?kind.trait+(all.contains("随铃")?"、随铃":""):"随铃";
        a.getPersistentDataContainer().set(TRAIT,PersistentDataType.STRING,result);
        if(e.getBreeder() instanceof Player p){
            w.achieve(p,"ranch_"+kind.name().toLowerCase(Locale.ROOT));
            msg(p,"小"+kind.title+"继承了"+result+" · 工坊指南针右键查看。");
        }
    }
    private boolean near(Player p,Animals a){
        return w.on("animals")&&a.isValid()&&!a.isDead()&&p.isOnline()&&!p.isDead()&&p.getGameMode()!=GameMode.SPECTATOR
            &&p.getWorld().equals(a.getWorld())&&w.cfg.in(p.getWorld())&&p.getLocation().distanceSquared(a.getLocation())<=36;
    }
    static long wait(Animals a,long now){
        return Math.max(0,(a.getPersistentDataContainer().getOrDefault(NEXT,PersistentDataType.LONG,0L)-now+999)/1000);
    }
    boolean care(Player p,Animals a,Stock kind,long now){
        if(!near(p,a)||Stock.of(a)!=kind||!a.isAdult()||p.getGameMode()!=GameMode.SURVIVAL||!talent(a,kind).contains(kind.trait)
            ||wait(a,now)>0){msg(p,"需要靠近已成年的动物，等它准备好后再照料。");return false;}
        var costs=new ArrayList<>(List.of(Backpack.vanilla(kind.food,1)));
        if(kind==Stock.DAIRY)costs.add(Backpack.vanilla(Material.BUCKET,1));
        var result=Backpack.trade(p,costs,kind.goods(a));
        if(result!=Backpack.Result.OK){
            msg(p,result==Backpack.Result.NEED?"需要"+kind.price+"。":"背包空间不足，未扣材料。");return false;
        }
        a.getPersistentDataContainer().set(NEXT,PersistentDataType.LONG,now+600000L);
        w.achieve(p,"care");tip(p,kind.trait+" · 得到"+kind.prize);return true;
    }
    void panel(Player p,Animals a,Stock kind){
        if(!near(p,a))return;
        var traits=talent(a,kind);long delay=wait(a,System.currentTimeMillis());
        var buttons=new ArrayList<Panel.Button>();
        buttons.add(new Panel.Button(4,kind.food,"animal_traits",traits,
            List.of("原版繁殖时保留父母双方的特长","随铃可用钟右键领路，"+kind.trait+"成年后可照料"),null));
        if(traits.contains(kind.trait)){
            String title=!a.isAdult()?"长大后可照料":delay>0?"休息 "+delay+" 秒":"喂"+kind.price;
            buttons.add(new Panel.Button(20,kind.icon,"care_"+kind.name().toLowerCase(Locale.ROOT),title,
                List.of("得到"+kind.prize+"，每只十分钟一次"),a.isAdult()&&delay==0?()->{
                    if(care(p,a,kind,System.currentTimeMillis()))panel(p,a,kind);
                }:null));
        }
        buttons.add(new Panel.Button(24,Material.BELL,"pasture","查看牧场特长",List.of(),()->w.dispatch(p,"ranch")));
        w.panel().ifPresent(view->view.show(p,"牧场 · "+(a.isAdult()?"成年":"小")+kind.title,buttons));
    }
    @EventHandler(priority=EventPriority.HIGH,ignoreCancelled=true)
    public void tap(PlayerInteractEntityEvent e){
        if(e.getHand()!=EquipmentSlot.HAND||!(e.getRightClicked() instanceof Animals a))return;
        var p=e.getPlayer();var kind=Stock.of(a);
        if(kind==null||!near(p,a))return;
        var hand=p.getInventory().getItemInMainHand();
        if(id(hand).equals("compass")&&w.panel().isPresent()){
            e.setCancelled(true);panel(p,a,kind);
        }else if(hand.getType()==Material.BELL){
            e.setCancelled(true);String skills=talent(a,kind);
            if(skills.contains("随铃"))a.getPathfinder().moveTo(p,1.1);
            tip(p,kind.title+" · "+skills+" · 工坊指南针右键照料");
        }
    }
}
