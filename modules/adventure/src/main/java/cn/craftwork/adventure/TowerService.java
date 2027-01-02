package cn.craftwork.adventure;

import cn.craftwork.*;
import cn.craftwork.rules.Watch;
import java.util.*;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.world.WorldUnloadEvent;
import static cn.craftwork.Items.*;

final class TowerService implements Listener {
    static final class Party {
        final TowerSite site;
        final boolean heroic;
        final UUID leader;
        final long until;
        final Set<UUID> members=new LinkedHashSet<>();
        TowerBattle battle;
        Party(TowerSite site,boolean heroic,UUID leader,long now){
            this.site=site;this.heroic=heroic;this.leader=leader;
            members.add(leader);until=now+120000;
        }
        boolean leader(Player p){return leader.equals(p.getUniqueId());}
        boolean contains(Player p){return members.contains(p.getUniqueId());}
        boolean running(){return battle!=null;}
        boolean active(Player p){
            return p!=null&&contains(p)&&p.isOnline()&&!p.isDead()&&p.getGameMode()==GameMode.SURVIVAL
                &&site.near(p.getLocation(),running()?18:12);
        }
        List<Player> team(){return members.stream().map(Bukkit::getPlayer).filter(this::active).toList();}
        void say(String message){
            for(var id:members){var who=Bukkit.getPlayer(id);if(who!=null)msg(who,message);}
        }
    }
    final Workshop core;
    final HarvestBoss bosses;
    final TowerPages pages;
    final Map<String,Party> parties=new LinkedHashMap<>();
    final Map<UUID,TowerBattle> enemies=new HashMap<>();
    TowerService(Workshop core,HarvestBoss bosses){
        this.core=core;this.bosses=bosses;pages=new TowerPages(this);
    }
    Party find(Player p){
        return parties.values().stream().filter(g->g.contains(p)).findFirst().orElse(null);
    }
    boolean reserved(Location l){
        return parties.values().stream().anyMatch(g->g.site.near(l,48));
    }
    boolean current(Party g){return parties.get(g.site.id)==g;}
    boolean enabled(Player p){
        return core.on("tower")&&p.isOnline()&&!p.isDead()&&p.getGameMode()!=GameMode.SPECTATOR&&core.cfg.in(p.getWorld());
    }
    String check(TowerSite site,Player p,Party group,long now){
        if(!enabled(p)||p.getGameMode()!=GameMode.SURVIVAL)return "请在生存模式参与";
        if(!site.near(p.getLocation(),12))return "请回到钟旁十二格内";
        if(p.getWorld().getDifficulty()==Difficulty.PEACEFUL)return "和平难度无法守塔";
        if(TowerRecord.wait(p,now)>0)return "休息中 · 还需 "+TowerRecord.wait(p,now)+" 秒";
        if(find(p)!=null&&find(p)!=group)return "已有队伍 · /wf tower 查看";
        for(var f:bosses.fights.values())if(f.involved.contains(p.getUniqueId())||site.near(f.center,48))return "请先结束附近的首领战";
        return site.issue();
    }
    void open(Player p,TowerSite site,boolean heroic,long now){
        String error=check(site,p,null,now);
        if(!error.isEmpty()){msg(p,error);return;}
        if(reserved(site.center)||parties.size()>=core.cfg.tower().simultaneous()){
            msg(p,"附近已有队伍或守塔场次已满，请稍后再试。");return;
        }
        error=Journey.gate(core,p,heroic);
        if(!error.isEmpty()){msg(p,"队长还需完成 · "+error);return;}
        if(site.spawns().size()<3){msg(p,"钟外六格处至少留三处空位，地面平整，上方留三格。");return;}
        var group=new Party(site,heroic,p.getUniqueId(),now);
        parties.put(site.id,group);pages.lobby(p,group,now);
    }
    void join(Player p,Party g,long now){
        if(!current(g)||g.running()||g.until<=now){msg(p,"招募已结束，请重新对钟使用指南针。");return;}
        String error=check(g.site,p,g,now);if(!error.isEmpty()){msg(p,error);return;}
        if(!g.contains(p)&&g.members.size()>=core.cfg.tower().team()){msg(p,"这支队伍已满。");return;}
        if(g.members.add(p.getUniqueId()))g.say(p.getName()+" 加入守塔 · 现有 "+g.members.size()+" 人");
        pages.lobby(p,g,now);
    }
    void start(Player p,Party g,long now){
        if(!current(g)||!g.leader(p)||g.running()||g.until<=now){msg(p,"队伍已变更，请再次查看。");return;}
        if(!enabled(p)||!Journey.gate(core,p,g.heroic).isEmpty())return;
        var team=g.team();
        if(team.size()!=g.members.size()){msg(p,"请等队友靠近，再确认开战。");return;}
        for(var near:team){
            String error=check(g.site,near,g,now);
            if(!error.isEmpty()){msg(p,near.getName()+" · "+error);return;}
        }
        if(g.site.spawns().size()<3){msg(p,"请先清出三处刷怪空位。");return;}
        var rule=g.heroic?Watch.weekly(Guild.week(now)):Watch.Weather.CALM;
        g.battle=new TowerBattle(this,g,new Watch(team.size(),rule,core.cfg.tower().seconds(),
            g.site.id.hashCode()^(int)now,now));
        for(Player member:team){core.panel().ifPresent(view->view.dismiss(member));g.battle.bar.addPlayer(member);}
        g.say(rule.title+" · "+rule.hint+"。每波清敌并接灯。别让敌人靠近钟！");
        g.say("伤敌、接灯或添火均算参战。拿普通面包右键钟可补灯火，每人一次，消耗两份。");
    }
    void leave(Player p,Party g){
        if(!current(g)||!g.contains(p))return;
        if(!g.running()&&g.leader(p)){end(g,"队长解散了招募。");return;}
        g.members.remove(p.getUniqueId());
        if(g.running())g.battle.bar.removePlayer(p);
        if(p.isOnline())msg(p,"已离开守塔队伍。");
        if(g.members.isEmpty())end(g,"");else g.say(p.getName()+" 离开了队伍。");
    }
    void end(Party g,String reason){
        if(!parties.remove(g.site.id,g))return;
        if(g.running())g.battle.dispose();
        if(!reason.isEmpty())g.say(reason);
    }
    void close(){for(var g:List.copyOf(parties.values()))end(g,"守塔活动已关闭，可重新组队。");}
    @EventHandler public void quit(PlayerQuitEvent e){
        var g=find(e.getPlayer());if(g!=null)leave(e.getPlayer(),g);
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void unload(WorldUnloadEvent e){
        for(var g:List.copyOf(parties.values()))if(g.site.bell.getWorld().equals(e.getWorld()))end(g,"世界卸载，本次守塔结束。");
    }
    void pulse(long now){
        for(var g:List.copyOf(parties.values())){
            if(!core.on("tower")||!core.cfg.in(g.site.bell.getWorld())||g.site.bell.getWorld().getDifficulty()==Difficulty.PEACEFUL){
                end(g,"当前世界无法守塔。");continue;
            }
            if(!g.running()&&(!g.active(Bukkit.getPlayer(g.leader))||now>=g.until)){end(g,"招募已结束。");continue;}
            for(UUID id:List.copyOf(g.members)){
                var p=Bukkit.getPlayer(id);
                if(p==null)g.members.remove(id);
                else if(!g.active(p))leave(p,g);
            }
            if(!current(g))continue;
            if(g.members.isEmpty()){end(g,"队伍离场。");continue;}
            String issue=g.site.issue();
            if(!issue.isEmpty()){end(g,"灯塔中断 · "+issue+"，修复后可重试。");continue;}
            if(g.running())g.battle.tick(now);
        }
    }
}
