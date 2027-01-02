package cn.craftwork.industry;

import cn.craftwork.*;
import cn.craftwork.industry.Stations.Node;
import java.util.*;
import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.entity.Player;
import static cn.craftwork.Items.*;
import static cn.craftwork.industry.StationPanels.button;

/** Keep everyday actions on the first page. Changes to collection rules live one level deeper. */
final class DepotPanels {
    private final StationPanels source;
    private final Stations sites;
    private final Workshop core;
    private final Node a;
    private final Player p;
    private final Block b;
    DepotPanels(StationPanels source,Stations sites,Node a,Player p,Block b){
        this.source=source;this.sites=sites;this.core=sites.plugin;this.a=a;this.p=p;this.b=b;
    }
    private Runnable checked(Runnable action){return source.checked(a,p,b,action);}
    private Runnable action(boolean settings,Runnable action){
        return checked(()->{
            if(!core.on("supply")||p.getGameMode()!=GameMode.SURVIVAL){
                msg(p,"请在启用补给的世界以生存模式使用。");return;
            }
            action.run();show(settings);
        });
    }
    void show(boolean settings){
        var panel=core.panel().orElse(null);
        if(panel==null)return;
        var buttons=new ArrayList<Panel.Button>();
        if(settings&&core.on("supply")&&core.on("helpers")){
            buttons.add(button(4,Material.HOPPER,"supply_status",sites.depots.status(a),null,
                "只收八格内自己的小人。满柜后余货留在小人处。","有多个自动柜时，货物进最近一柜。"));
            boolean paused=a.paused;int reserve=a.reserve;
            buttons.add(button(19,Material.HOPPER,"delivery",paused?"开启自动收货":"暂停自动收货",
                action(true,()->{
                    if(core.on("helpers")&&a.paused==paused){a.paused=!paused;sites.changed();}
                }),"只影响小人收货，装配机与灶仍可工作"));
            if(!paused)buttons.add(button(20,Material.MINECART,"deliver_now","现在收货",
                action(true,()->{
                    if(!a.paused&&core.on("helpers")){
                        int n=sites.depots.collect(a);msg(p,n>0?"已收进柜里 "+n+" 份。":"暂无可收的余货，检查距离、预留和柜内空间。");
                    }
                }),"优先送到最近的自动收货柜"));
            int next=reserve==16?0:reserve+8;
            buttons.add(button(21,Material.COMPARATOR,"reserve","预留 "+reserve+" → "+next,
                action(true,()->{
                    if(core.on("helpers")&&a.reserve==reserve){a.reserve=next;sites.changed();}
                }),"每名小人留下 "+next+" 份，方便手动收货"));
            buttons.add(button(31,Material.ARROW,"back_depot","返回补给柜",checked(()->show(false))));
            panel.show(p,"收货设置",buttons);return;
        }
        buttons.add(button(22,Material.BARREL,"storage","打开补给柜",checked(
            ()->p.openInventory(((Barrel)b.getState()).getInventory())),"空手右键也可以打开"));
        if(core.on("supply"))options(buttons);
        else buttons.add(button(4,Material.HOPPER,"supply_status","补给已暂停",null,"仍可取出物品，清空后挖掉收回。"));
        panel.show(p,"补给柜",buttons);
    }
    private void options(List<Panel.Button> buttons){
        boolean expanded=Guild.Skill.SUPPLY.active(core,p);
        int targetFood=Supplies.target(Supplies.FOOD,expanded);
        int food=Supplies.FOOD_TYPES.stream().mapToInt(m->Backpack.vanilla(m,1).have(p)).sum();
        buttons.add(button(4,Material.BREAD,"rations_now","随身食物 "+food+" / "+targetFood,null,
            "点出行方案，取足物资和 "+targetFood+" 份食物。","只补差额，放不下就留在柜里。"));
        int i=0;
        var inventory=((Barrel)b.getState()).getInventory();
        for(var kit:Supplies.Kit.values()){
            var sample=kit.sample();
            int held=new Backpack.Cost(sample::isSimilar,1).have(p);
            int available=Arrays.stream(inventory.getStorageContents()).filter(x->x!=null&&x.isSimilar(sample))
                .mapToInt(org.bukkit.inventory.ItemStack::getAmount).sum();
            int target=Supplies.target(kit.target,expanded);
            String title=kit.label+" "+kit.supply.label()+" "+held+"/"+target;
            buttons.add(button(11+2*i++,kit.supply.icon,"kit_"+kit.supply.key(),title,action(false,()->{
                var result=Stash.refill(((Barrel)b.getState()).getInventory(),p.getInventory(),kit,Guild.Skill.SUPPLY.active(core,p));
                msg(p,result.summary(kit));
                if(result.total()>0)core.achieve(p,"ready");
            }),"柜内 "+available+" 份 · 随身 "+held+" 份","› 取到 "+target+" 份，另补普通熟食和面包"));
        }
        buttons.add(button(23,Material.CHEST,"tidy","存入同类材料",
            action(false,()->{
                int n=Stash.tidy(p.getInventory(),((Barrel)b.getState()).getInventory());
                msg(p,n>0?"已存入 "+n+" 份同类材料。":"没有匹配的材料或柜子已满。");
            }),"只存柜里已有的普通可堆叠物品","跳过快捷栏、副手、装备和改名物品"));
        if(core.on("magic")||a.stove){
            String missing=sites.depots.missing(b);
            boolean on=a.stove;
            buttons.add(button(24,Material.CAMPFIRE,"stove",on?"关闭萤火灶":"开启萤火灶",
                action(false,()->{
                    if(a.stove!=on)return;
                    String reason=sites.depots.missing(b);
                    if(!on&&!reason.isEmpty()){msg(p,reason);return;}
                    a.stove=!on;sites.changed();
                }),missing.isEmpty()?"每轮烤一份 · 每种留到 16 份":(on?"暂停 · ":"")+missing,
                "生鱼、肉、马铃薯放进柜中"));
        }
        if(core.on("helpers"))buttons.add(button(29,Material.HOPPER,"delivery_settings",
            a.paused?"收货设置 · 已暂停":"收货设置 · 留 "+a.reserve,checked(()->show(true)),
            "收取八格内自己的小人产物","› 暂停、立即收货或调整预留"));
        buttons.add(button(40,Material.COMPASS,"camp_help","制作与摆法",checked(()->core.dispatch(p,"depot"))));
    }
}
