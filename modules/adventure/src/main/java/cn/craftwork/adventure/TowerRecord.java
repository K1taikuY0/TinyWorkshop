package cn.craftwork.adventure;

import cn.craftwork.*;
import java.util.*;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.*;
import static cn.craftwork.Items.*;

/** Daily prizes and the best run are personal, even if a different player led the party. */
final class TowerRecord {
    private static String tag(boolean heroic){return heroic?"heroic":"tower";}
    static int value(Player p,String k){
        return p.getPersistentDataContainer().getOrDefault(key(k),PersistentDataType.INTEGER,0);
    }
    static String stats(Player p,boolean heroic){
        String tag=tag(heroic);int best=value(p,tag+"_best"),count=value(p,tag+"_wins");
        return count==0?"尚未通关":count+" 胜 · 最快 "+best+" 秒";
    }
    static long wait(Player p,long now){return remaining(p,"tower_next",now);}
    static long remaining(Player p,String name,long now){
        long end=p.getPersistentDataContainer().getOrDefault(key(name),PersistentDataType.LONG,0L);
        return Math.max(0,(end-now+999)/1000);
    }
    static void victory(Workshop core,Player p,boolean heroic,long now,int seconds,int saves){
        var pd=p.getPersistentDataContainer();
        String tag=tag(heroic);
        int best=value(p,tag+"_best");
        boolean record=best==0||best>seconds;
        if(record)pd.set(key(tag+"_best"),PersistentDataType.INTEGER,seconds);
        pd.set(key(tag+"_wins"),PersistentDataType.INTEGER,value(p,tag+"_wins")+1);
        pd.set(key("tower_next"),PersistentDataType.LONG,now+core.cfg.tower().cooldown()*1000L);
        boolean first=!core.done(p,"tower");
        core.achieve(p,"tower");if(heroic)core.achieve(p,"heroic");
        var dayKey=key(tag+"_day");
        String reward="";
        if(pd.getOrDefault(dayKey,PersistentDataType.LONG,-1L)<Guild.day(now)){
            pd.set(dayKey,PersistentDataType.LONG,Guild.day(now));
            reward=Guild.earn(core,p,heroic?5:3);
            p.giveExp(heroic?100:60);
            reward+=" · 经验 +"+(heroic?100:60);
        }else{p.giveExp(15);reward=" · 经验 +15";}
        msg(p,(heroic?"英雄":"普通")+"守塔成功 · "+seconds+" 秒"+(record?" 个人最佳":"")+" · 接灯 "+saves+" 次"+reward);
        if(first)msg(p,"点亮长明灯塔！/wf journey 领取终章奖励，/wf tower 可为队友施放长明祝福。");
        Workshop.sparkle(p);
    }
    static void bless(Workshop core,Player p,long now){
        if(!core.on("tower")||!core.done(p,"tower")||!core.cfg.in(p.getWorld())||
           !p.isOnline()||p.isDead()||p.getGameMode()!=GameMode.SURVIVAL)return;
        long wait=remaining(p,"tower_bless",now);
        if(wait>0){msg(p,"长明祝福还需 "+wait+" 秒。");return;}
        p.getPersistentDataContainer().set(key("tower_bless"),PersistentDataType.LONG,now+300000L);
        int n=0,seconds=core.done(p,"heroic")?90:60;
        for(var ally:p.getWorld().getPlayers()){
            if(!ally.isOnline()||ally.isDead()||ally.getGameMode()!=GameMode.SURVIVAL||
                ally.getLocation().distanceSquared(p.getLocation())>64)continue;
            for(var type:List.of(PotionEffectType.RESISTANCE,PotionEffectType.SPEED))
                ally.addPotionEffect(new PotionEffect(type,seconds*20,0,true,false,true));
            Workshop.sparkle(ally);tip(ally,"长明祝福 · 抗性提升与速度 "+seconds+" 秒");n++;
        }
        msg(p,"已为 "+n+" 人施加祝福，五分钟后可再用。");
    }
}
