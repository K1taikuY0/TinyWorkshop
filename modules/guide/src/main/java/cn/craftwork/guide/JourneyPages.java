package cn.craftwork.guide;

import cn.craftwork.*;
import java.util.*;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import static cn.craftwork.Items.*;
import static net.kyori.adventure.text.format.NamedTextColor.*;

final class JourneyPages {
    private final Workshop w;
    private final Menus ui;
    private final Paths paths;
    JourneyPages(Workshop w,Menus ui,Paths paths){this.w=w;this.ui=ui;this.paths=paths;}
    boolean towerNext(Player p){
        if(!w.on("tower")||w.done(p,"tower")||p.getPersistentDataContainer().has(key("tracked_goal")))return false;
        return Journey.gate(w,p,false).isEmpty();
    }
    String line(Player p){
        var current=Journey.current(w,p);
        if(current==null)return w.done(p,"heroic")?"长明已点亮 · 挑战个人最佳":w.on("tower")?"长明已点亮 · 挑战英雄守塔":"已完成全部开放章节";
        return current.title()+" · "+current.next().label();
    }
    void show(Player p){
        var chapters=Journey.chapters(w,p);
        var s=ui.page(p,"长明灯塔  ·  旅程",()->ui.tasks(p)).columns(1);
        s.head(line(p),"每章都可提前完成。工业或魔法，选一条即可。");
        int i=0;
        for(var c:chapters){
            String state=c.claimed(p)?"已领取":c.complete()?"可领奖":c.next().label();
            s.button(19+i,c.icon(),"chapter_"+c.id(),(i+1)+"  "+c.title()+"    "+state,
                c.available(p)?GREEN:c.complete()?GRAY:AQUA,()->details(p,c.id()),"› 看条件、做法与奖励");i++;
        }
        if(w.on("tower"))s.nav(31,Material.BELL,"tower","灯塔搭法与战绩",()->w.dispatch(p,"tower"));
        if(w.on("market"))s.nav(33,Material.EMERALD,"market","工坊集市 · "+Guild.balance(p)+" 券",()->w.dispatch(p,"market"));
        s.open(p);
    }
    private void go(Player p,String action){
        switch(action){
            case "tower","bosses"->w.dispatch(p,action);
            case "harvest"->{if(!w.done(p,"cross"))ui.step(p,paths.byId("cross"));else ui.step(p,paths.byId(action));}
            case "inscribe"->{if(!w.done(p,"mark"))ui.step(p,paths.byId("mark"));else ui.sigil(p);}
            default->ui.step(p,paths.byId(action));
        }
    }
    private void choose(Player p,boolean magic,String id){
        String route=magic?"magic":"industry";
        if(w.on(route)&&!route.equals(paths.route(p)))paths.select(p,route);
        details(p,id);
    }
    void details(Player p,String id){
        var c=Journey.chapters(w,p).stream().filter(ch->ch.id().equals(id)).findFirst().orElse(null);
        if(c==null){show(p);return;}
        var s=ui.page(p,"旅程  ·  "+c.title(),()->show(p)).columns(1);
        String materials=String.join("、",c.gifts().stream().map(i->name(i.getType().name())+"×"+i.getAmount()).toList());
        String tickets=w.on("market")?" · "+c.tickets()+" 工坊券":"";
        s.head(c.complete()?"本章已完成":"点下方目标查看做法，进度自动保存");
        if(c.available(p))s.head(materials+tickets);
        int i=0;
        for(var task:c.tasks()){
            var step=paths.byId(task.target());
            s.button(19+i++,step==null?c.icon():step.icon(),"chapter_step_"+task.target(),
                (task.met()?"✓  ":"›  ")+task.label(),task.met()?GREEN:AQUA,step==null&&!Set.of("bosses","tower").contains(task.target())?null:()->go(p,task.target()),"› 查看做法");
        }
        if(id.equals("home")&&w.on("farm"))s.nav(24,Material.FISHING_ROD,"fish","也可以钓一条鱼",()->go(p,"fishing"));
        if(id.equals("craft")||id.equals("ready")){
            if(w.on("industry")&&w.on("magic")&&!c.complete()){
                boolean magic=Journey.viaMagic(w,p);
                s.nav(25,magic?Material.PISTON:Material.BLAZE_ROD,"journey_switch","换成"+(magic?"工业":"魔法")+"路线",
                    ()->choose(p,!magic,id),"已完成的内容全部保留");
            }
            if(id.equals("ready"))s.nav(27,Material.BARREL,"depot","制作补给柜",()->ui.camp.depot(p));
        }
        String state=c.claimed(p)?"奖励已领取":c.complete()?"领取本章奖励":"完成后可领";
        s.button(31,Material.BUNDLE,"chapter_claim",state,c.available(p)?GOLD:GRAY,
            c.available(p)?()->{msg(p,Journey.claim(w,p,id));show(p);}:null,materials+tickets);
        s.open(p);
    }
}
