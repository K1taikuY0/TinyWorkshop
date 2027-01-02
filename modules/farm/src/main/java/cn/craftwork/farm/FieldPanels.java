package cn.craftwork.farm;

import cn.craftwork.*;
import cn.craftwork.rules.Breeding;
import java.util.*;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.Ageable;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import static cn.craftwork.Items.*;

final class FieldPanels {
    private final Workshop core;
    FieldPanels(Workshop core){this.core=core;}
    boolean open(Player p,Block b){
        if(!core.on("farm"))return false;
        var panel=core.panel().orElse(null);if(panel==null)return false;
        if(b.getType()==Material.CAULDRON){kitchen(panel,p,b);return true;}
        if(b.getType()!=Material.WHEAT||!(b.getBlockData() instanceof Ageable a))return false;
        var crop=Farm.read(b);
        List<Panel.Button> actions=new ArrayList<>();
        String title=name(crop.kind());
        String state=Farm.ripe(b)?"已成熟":"还在生长 · "+a.getAge()+"/"+a.getMaximumAge();
        String traits=crop.traits().isBlank()?"普通品种":crop.traits().replace(",","、");
        actions.add(new Panel.Button(4,produce(crop.kind(),1).getType(),"crop_"+crop.kind(),title+" · "+state,
            List.of("特性 · "+traits,crop.id().equals("wheat")?"普通小麦按原版收获":"成熟后空手右键收获，自动留种",
                "杂交时拿下方材料潜行右键"),null));
        int slot=19;
        for(var pair:core.cfg.breeding().routes()){
            if(!pair.field().equals(crop.kind()))continue;
            boolean special=Breeding.CROPS.contains(pair.hand());
            var item=special?produce(pair.hand(),1):ItemStack.of(Material.valueOf(pair.hand()));
            boolean has=Arrays.stream(p.getInventory().getStorageContents()).anyMatch(i->
                special?id(i).equals("crop_"+pair.hand()):plain(i,item.getType()));
            actions.add(new Panel.Button(slot++,item.getType(),"parent_"+pair.hand().toLowerCase(Locale.ROOT),
                name(pair.hand())+" → "+name(pair.result())+"种子",List.of(has?"✓ 背包中已有亲本":"缺 "+name(pair.hand()),
                "成熟后授粉 · "+effect(pair.result())),null));
        }
        actions.add(new Panel.Button(31,Material.WHEAT_SEEDS,"traits","同种改良",
            List.of("拿同种种子潜行右键成熟作物","可以得到丰产、速生、巨大特性"),null));
        actions.add(new Panel.Button(40,Material.SUNFLOWER,"crops","打开杂交图鉴",List.of("› 查看六种作物的亲本和料理"),
            ()->core.dispatch(p,"crops","crops")));
        panel.show(p,"田间观察 · "+title,actions);return true;
    }
    private void kitchen(Panel panel,Player p,Block b){
        List<Panel.Button> actions=new ArrayList<>();
        actions.add(new Panel.Button(4,Material.CAULDRON,"cook","选择一道料理",
            List.of("点一次消耗一份对应收成","背包放不下时保留材料"),null));
        int i=0;
        for(var pair:core.cfg.breeding().routes()){
            String kind=pair.result();
            var dish=meal(kind);
            int have=Arrays.stream(p.getInventory().getStorageContents()).filter(item->id(item).equals("crop_"+kind))
                .mapToInt(ItemStack::getAmount).sum();
            int slot=11+i%3*2+i/3*18;i++;
            actions.add(new Panel.Button(slot,dish.getType(),"meal_"+kind,name("meal_"+kind)+" × "+dish.getAmount(),
                List.of(effect(kind),name(kind)+" · 背包 "+have,have>0?"› 消耗 1 份并制作":"缺 "+name(kind)),have==0?null:()->{
                    if(!core.on("farm")||!core.cfg.in(p.getWorld())||!p.getWorld().equals(b.getWorld())||
                        p.getLocation().distanceSquared(b.getLocation().clone().add(.5,.5,.5))>36||b.getType()!=Material.CAULDRON){
                        p.closeInventory();msg(p,"请回到空炼药锅旁重新打开。");return;
                    }
                    var result=Backpack.trade(p,item->id(item).equals("crop_"+kind),1,List.of(meal(kind)));
                    if(result==Backpack.Result.OK){
                        core.achieve(p,"cook");tip(p,"已制作"+name("meal_"+kind));
                    }else msg(p,result==Backpack.Result.NEED?"材料不足。":"背包放不下料理，材料已保留。");
                    kitchen(panel,p,b);
                }));
        }
        actions.add(new Panel.Button(22,Material.COOKED_COD,"field_meals","远行料理 · 三种",List.of("一道收成搭配一份熟食"),()->fieldMeals(panel,p,b)));
        actions.add(new Panel.Button(40,Material.SUNFLOWER,"crops","查看食材来源",List.of("› 打开杂交图鉴"),()->core.dispatch(p,"crops","crops")));
        panel.show(p,"料理台 · 空炼药锅",actions);
    }
    private void fieldMeals(Panel panel,Player p,Block b){
        var actions=new ArrayList<Panel.Button>();
        actions.add(new Panel.Button(4,Material.CAULDRON,"field_meals","远行料理",
            List.of("两种食材各一份，点击制作","用普通营火或熔炉烤熟肉和鱼即可"),null));
        int i=0;
        for(var dish:FieldMeal.values()){
            var costs=dish.price();boolean can=costs.stream().allMatch(cost->cost.have(p)>=cost.count());
            actions.add(new Panel.Button(20+2*i++,dish.side,dish.key(),dish.title,
                List.of(dish.hint,dish.recipe(),can?"› 点击制作":"缺食材"),!can?null:()->{
                    if(!valid(p,b)){p.closeInventory();msg(p,"请在生存模式靠近空炼药锅。");return;}
                    var result=Backpack.trade(p,costs,List.of(dish.item()));
                    if(result==Backpack.Result.OK){
                        core.achieve(p,"cook");core.achieve(p,"field_meal");tip(p,"已制作"+dish.title);
                    }else msg(p,result==Backpack.Result.NEED?"食材不足。":"背包放不下，食材已保留。");
                    fieldMeals(panel,p,b);
                }));
        }
        actions.add(new Panel.Button(31,Material.ARROW,"cook","返回普通料理",List.of(),()->{
            if(valid(p,b))kitchen(panel,p,b);
        }));
        panel.show(p,"远行料理 · 空炼药锅",actions);
    }
    private boolean valid(Player p,Block b){
        return core.on("farm")&&p.isOnline()&&!p.isDead()&&p.getGameMode()==org.bukkit.GameMode.SURVIVAL
            &&core.cfg.in(p.getWorld())&&p.getWorld().equals(b.getWorld())
            &&p.getLocation().distanceSquared(b.getLocation().clone().add(.5,.5,.5))<=36
            &&b.getWorld().isChunkLoaded(b.getX()>>4,b.getZ()>>4)&&b.getType()==Material.CAULDRON;
    }

}
