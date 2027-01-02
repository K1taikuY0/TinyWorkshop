package cn.craftwork.adventure;

import cn.craftwork.*;
import cn.craftwork.rules.Watch;
import java.util.*;
import org.bukkit.*;
import org.bukkit.entity.Player;
import static cn.craftwork.Items.*;

final class TowerPages {
    private final TowerService service;
    private final Workshop w;
    TowerPages(TowerService service){this.service=service;w=service.core;}
    private Panel.Button button(int slot,Material icon,String model,String title,Runnable run,String... notes){
        return new Panel.Button(slot,icon,"tower_"+model,title,List.of(notes),run);
    }
    private void show(Player p,String title,List<Panel.Button> buttons){
        if(!service.enabled(p)){msg(p,"这里暂时无法守塔。");return;}
        w.panel().ifPresent(menu->menu.show(p,title,buttons));
    }
    private long now(){return System.currentTimeMillis();}
    void guide(Player p){
        var group=service.find(p);
        if(group!=null){lobby(p,group,now());return;}
        var a=new ArrayList<Panel.Button>();
        var weather=Watch.weekly(Guild.week(now()));
        String gate=Journey.gate(w,p,false),hero=Journey.gate(w,p,true);
        a.add(button(4,Material.BELL,"site","长明灯塔 · 1 至 "+w.cfg.tower().team()+" 人",null,
            "铜块上放钟，四面隔一格放石砖和灯笼","拿指南针右键钟，可查缺口、组队开战"));
        a.add(button(19,Material.IRON_SWORD,"normal","普通 · "+TowerRecord.stats(p,false),null,
            gate.isEmpty()?"可以带队 · 三波":("带队还需 "+gate)));
        a.add(button(21,Material.NETHERITE_SWORD,"heroic","英雄 · "+TowerRecord.stats(p,true),null,
            hero.isEmpty()?"可以带队 · 四波":"带队还需 "+hero,"本周"+weather.title+" · "+weather.hint));
        a.add(button(23,Material.MAP,"plan","查看俯视图与规则",()->plan(p)));
        a.add(button(25,Material.COMPASS,"route","查看主线与物资",()->w.dispatch(p,"journey")));
        if(w.done(p,"tower")){
            long cd=TowerRecord.remaining(p,"tower_bless",now());
            a.add(button(31,Material.NETHER_STAR,"bless",cd==0?"施放长明祝福":"祝福冷却 "+cd+" 秒",
                cd==0?()->{TowerRecord.bless(w,p,now());guide(p);}:null,
                "八格内抗性与速度 "+(w.done(p,"heroic")?90:60)+" 秒 · 冷却五分钟"));
        }else a.add(button(31,Material.NETHER_STAR,"bless","首通解锁长明祝福",null,"八格内速度与抗性，英雄通关延长至 90 秒"));
        show(p,"长明灯塔",a);
    }
    void plan(Player p){
        var a=new ArrayList<Panel.Button>();
        a.add(button(22,Material.BELL,"center","钟",null,"下方一块完整铜块，氧化也可以"));
        int i=0;
        for(int slot:new int[]{4,24,40,20}){
            a.add(button(slot,Material.LANTERN,"lamp_"+i,TowerSite.NAMES.get(i++)+"灯",null,"石砖上放灯笼，与钟同高"));
        }
        a.add(button(8,Material.STONE_BRICKS,"ground","选一片十三格见方的平地",null,"钟外六格处至少三处空位，上方留三格"));
        a.add(button(17,Material.COMPASS,"rules","指南针点钟组队，再由队长开战",null,
            "每波清敌并接灯一次，接灯后骑士破甲","敌人靠近钟会扣灯火，面包右键钟补 25 点"));
        a.add(button(35,Material.GOLD_NUGGET,"prizes","每日首胜",null,w.on("market")?"普通 3 券，英雄 5 券，各算一次":"普通 60 经验，英雄 100 经验"));
        a.add(button(43,Material.ARROW,"return","回到灯塔",()->guide(p)));
        show(p,"灯塔搭法 · 上北下南",a);
    }
    void inspect(Player p,TowerSite site){
        var existing=service.parties.get(site.id);
        if(existing!=null){lobby(p,existing,now());return;}
        var a=new ArrayList<Panel.Button>();
        String error=service.check(site,p,null,now());
        if(error.isEmpty()&&site.spawns().size()<3)error="钟外六格处再留空地，上方留三格";
        a.add(button(4,Material.BELL,"status",error.isEmpty()?"结构就绪 · 可以组队":error,null,
            "队长满足进度即可，队友用指南针点同一口钟加入"));
        for(boolean hero:new boolean[]{false,true}){
            String gate=Journey.gate(w,p,hero);
            boolean ok=gate.isEmpty()&&error.isEmpty();String diff=hero?"英雄 · 四波":"普通 · 三波";
            a.add(button(hero?24:20,hero?Material.DIAMOND_SWORD:Material.IRON_SWORD,hero?"hard":"easy",
                ok?"组建"+diff:diff,ok?()->service.open(p,site,hero,now()):null,gate.isEmpty()?"先招募，再确认开战":"带队还需 "+gate));
        }
        a.add(button(29,Material.MAP,"plan","查看俯视图与规则",()->plan(p)));
        a.add(button(31,Material.COMPASS,"route","查看主线",()->w.dispatch(p,"journey")));
        a.add(button(33,Material.CLOCK,"refresh","重新检查",()->{if(site.near(p.getLocation(),12))inspect(p,site);}));
        show(p,"守塔 · 招募",a);
    }
    void lobby(Player p,TowerService.Party g,long time){
        if(!service.current(g)){guide(p);return;}
        var a=new ArrayList<Panel.Button>();
        String team=String.join("、",g.team().stream().map(Player::getName).toList());
        if(g.running()){
            a.add(button(4,Material.BELL,"live","战斗中 · 灯火 "+g.battle.rules.light(),null,
                team,"每人可拿普通面包右键钟补一次，消耗两份"));
        }else{
            a.add(button(4,Material.CLOCK,"lobby","招募 "+g.members.size()+"/"+w.cfg.tower().team()+" · "+Math.max(0,(g.until-time+999)/1000)+" 秒",null,
                team,"指南针点钟加入，队长可单人开战"));
            a.add(button(12,Material.SHIELD,"danger","生存战斗 · 限时 "+w.cfg.tower().seconds()+" 秒",null,
                "死亡按服规处理，断线或离钟超过十八格出局",
                "每波接灯并清敌，最后一波接灯破甲","结算需伤敌、接灯或添火至少一次"));
            if(!g.contains(p))a.add(button(20,Material.CAMPFIRE,"join","加入这支队伍",()->service.join(p,g,now())));
            else if(g.leader(p))a.add(button(20,Material.IRON_SWORD,"fight","确认开战",()->service.start(p,g,now())));
        }
        a.add(button(22,Material.CLOCK,"refresh","更新队伍",()->lobby(p,g,now())));
        if(g.contains(p))a.add(button(24,Material.OAK_DOOR,"leave",g.leader(p)&&!g.running()?"解散招募":"退出队伍",
            ()->{service.leave(p,g);p.closeInventory();}));
        show(p,(g.heroic?"英雄":"普通")+"守塔",a);
    }
}
