package cn.craftwork.guide;

import cn.craftwork.*;
import cn.craftwork.Helpers.*;
import java.util.*;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import static cn.craftwork.Items.*;
import static net.kyori.adventure.text.format.NamedTextColor.*;

/** Each helper is produced directly from ordinary supplies and one freely selected component. */
final class HelperDesk {
    final Workshop core;
    final Menus menus;
    HelperDesk(Workshop core,Menus menus){this.core=core;this.menus=menus;}
    void catalog(Player p){
        var s=menus.page(p,"制作小人",()->menus.lane(p,"helpers"));
        int limit=Camp.slots(core,p);
        s.head("先选材料，同时可放置 "+limit+" 个小人。","基础用木棍。进阶用主轴或印记，任选一件。");
        int i=0;
        for(var f:Family.values()){
            var list=Helpers.family(f);
            long ready=list.stream().filter(job->canMake(p,job)).count();
            s.nav(i==4?29:19+i*2,f.icon,"family_"+f.name().toLowerCase(Locale.ROOT),f.label+" · "+list.size()+" 种",
                ()->family(p,f),ready>0?"✓ 可制作 "+ready+" 种":"先取得对应原料","› "+list.getFirst().label()+"、"+list.get(1).label()+"等");
            i++;
        }
        var hand=p.getInventory().getItemInOffHand();
        var sample=Helpers.byMaterial(hand.getType());
        if(sample!=null&&plain(hand,hand.getType()))s.nav(33,sample.output(),"sample","副手 · "+sample.label(),()->detail(p,sample),
            "副手只用于查找，不会被消耗");
        else s.nav(33,Material.SPYGLASS,"sample","副手放原料可直达",null,"重新打开小人制作页，副手样品不消耗");
        s.nav(31,Material.BARREL,"stations","查看我的工位",()->menus.stations(p,0));
        s.open(p);
    }
    boolean canMake(Player p,Job job){
        if(Backpack.vanilla(job.output(),1).have(p)<job.cost())return false;
        for(var style:Style.values()){
            if((style==Style.BASIC&&job.advanced())||!style.open(core))continue;
            if(new Backpack.Cost(style::accepts,1).have(p)>0)return true;
        }
        return false;
    }
    void family(Player p,Family f){
        var s=menus.page(p,f.label+"小人",()->catalog(p));
        s.head("选择想要自动收集的材料","数字是背包已有量和制作需求。亮绿色表示材料已齐。").columns(3);
        int i=0;
        for(var job:Helpers.family(f)){
            int have=Backpack.vanilla(job.output(),1).have(p);
            int slot=10+i%6+i/6*9;i++;
            s.button(slot,job.output(),job.id(),job.label()+"  "+have+"/"+job.cost(),canMake(p,job)?GREEN:WHITE,
                ()->detail(p,job),"每 "+Helpers.duration(job.period(core.cfg,1,Style.BASIC))+" 生产 1 份",
                job.advanced()?"进阶 · 机械主轴或微光印记":"基础 · 木棍即可制作");
        }
        s.open(p);
    }
    void detail(Player p,Job job){
        var s=menus.page(p,job.title(),()->family(p,job.family()));
        var base=Backpack.vanilla(job.output(),job.cost());
        int n=base.have(p);
        s.head(job.label()+"  "+n+" / "+job.cost()+"  ·  每次消耗一件组件",
            job.advanced()?"任选一条路线，两种做法都能生产相同材料。":"可以直接用木棍做，以后再给小人安装一件组件。");
        s.columns(1);
        for(var style:Style.values()){
            if(style==Style.BASIC&&job.advanced()||!style.open(core))continue;
            String part=style.cost();
            boolean owned=new Backpack.Cost(style::accepts,1).have(p)>0;
            int gap=Math.max(0,job.cost()-n);
            int slot=20+2*style.ordinal();
            String action=!owned&&style!=Style.BASIC?"查做法":gap>0?"缺 "+gap+" "+job.label():!owned?"缺"+part:"制作";
            String title=part+" · "+Helpers.duration(job.period(core.cfg,1,style))+" · 存 "+style.capacity(core.cfg)+" · "+action;
            s.button(slot,style==Style.BASIC?Material.STICK:make(style.part).getType(),"style_"+style.part,
                title,owned&&gap==0?GREEN:YELLOW,()->{
                    if(!owned&&style!=Style.BASIC){
                        if(style==Style.GEAR)menus.line(p);else menus.sigil(p);return;
                    }
                    if(create(p,job,style)){p.closeInventory();return;}
                    detail(p,job);
                },job.label()+" × "+job.cost()+"  +  "+part+" × 1",
                switch(style){
                    case BASIC->"基础小人可以再强化一次";
                    case GEAR->"机械 · 生产间隔缩短 25%";
                    case RUNE->"微光 · 仓库容量翻倍";
                },!owned&&style!=Style.BASIC?"› 查看组件来源":owned&&gap==0?"› 制作并放入背包":"备齐材料后再试");
        }
        if(job.id().equals("farmer")||job.id().equals("miner"))
            s.nav(40,Material.CRAFTING_TABLE,"recipes","查看原工作台配方",()->menus.recipe(p,job.id(),()->detail(p,job)));
        s.open(p);
    }
    boolean create(Player p,Job job,Style style){
        if(!core.on("helpers")||!core.cfg.in(p.getWorld())||!style.open(core)||job.advanced()&&style==Style.BASIC)return false;
        if(p.getGameMode()!=GameMode.SURVIVAL){msg(p,"请在生存模式制作小人。");return false;}
        var material=Backpack.vanilla(job.output(),job.cost());
        var component=new Backpack.Cost(style::accepts,1);
        List<Backpack.Cost> cost=List.of(material,component);
        var result=Backpack.trade(p,cost,List.of(Helpers.item(job,style)));
        switch(result){
            case NEED -> msg(p,"还需要 "+job.label()+" × "+Math.max(0,job.cost()-material.have(p))+"，"+style.cost()+" × "+Math.max(0,1-component.have(p))+"。");
            case SPACE -> msg(p,"背包已满，材料已保留。");
            case OK -> msg(p,"获得"+style.title+" · "+job.title()+"。放到地上，拿指南针右键管理。");
        }
        if(result==Backpack.Result.OK&&style!=Style.BASIC)core.achieve(p,"enhance");
        return result==Backpack.Result.OK;
    }
}
