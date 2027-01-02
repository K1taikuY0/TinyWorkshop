package cn.craftwork.adventure;

import cn.craftwork.*;
import cn.craftwork.rules.Watch;
import java.util.*;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.boss.*;
import org.bukkit.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import static cn.craftwork.Items.*;
import static net.kyori.adventure.text.format.NamedTextColor.*;

final class TowerBattle {
    static final NamespacedKey MARK=key("tower_guard");
    final TowerService service;
    final TowerService.Party party;
    final Watch rules;
    final BossBar bar;
    final Map<UUID,Monster> mobs=new LinkedHashMap<>();
    final Map<UUID,Integer> catches=new HashMap<>();
    final Set<UUID> fed=new HashSet<>(),contributors=new HashSet<>();
    Monster knight;
    boolean exposed;
    TowerBattle(TowerService service,TowerService.Party party,Watch rules){
        this.service=service;this.party=party;this.rules=rules;
        bar=Bukkit.createBossBar("四秒后开战 · 找到金色火花，靠近灯笼",BarColor.YELLOW,BarStyle.SOLID);
    }
    void dispose(){
        bar.removeAll();
        for(var mob:mobs.values()){
            service.enemies.remove(mob.getUniqueId());
            if(mob.isValid())mob.remove();
        }
        mobs.clear();
    }
    void killed(UUID id){
        mobs.remove(id);service.enemies.remove(id);
        if(knight!=null&&knight.getUniqueId().equals(id))knight=null;
    }
    void refuel(Player p){
        if(!service.current(party)||!party.active(p)||!party.site.near(p.getLocation(),6))return;
        if(fed.contains(p.getUniqueId())){tip(p,"你已经添过一次灯火");return;}
        if(rules.state()!=Watch.State.WAVE||rules.light()==100){tip(p,"战斗中灯火不足时才能添火");return;}
        if(Backpack.trade(p,List.of(Backpack.vanilla(Material.BREAD,2)),List.of())!=Backpack.Result.OK){
            tip(p,"背包需要两份普通面包");return;
        }
        rules.recover(25);fed.add(p.getUniqueId());contributors.add(p.getUniqueId());party.say(p.getName()+" 添火 · 剩余 "+rules.light());
    }
    private void equip(Monster mob,boolean boss,boolean runner){
        if(mob instanceof Zombie z)z.setAdult();
        if(mob instanceof Raider raider)raider.setCanJoinRaid(false);
        mob.setPersistent(false);
        mob.getPersistentDataContainer().set(MARK,PersistentDataType.BYTE,(byte)1);
        var eq=mob.getEquipment();eq.setItemInMainHand(null);eq.setItemInOffHand(null);
        eq.setChestplate(null);eq.setLeggings(null);eq.setBoots(null);
        eq.setHelmet(ItemStack.of(boss?Material.NETHERITE_HELMET:runner?Material.LEATHER_HELMET:Material.CHAINMAIL_HELMET));
        eq.setHelmetDropChance(0);
        if(boss){eq.setItemInMainHand(ItemStack.of(Material.IRON_SWORD));eq.setItemInMainHandDropChance(0);}
        double hp=rules.health(boss);
        var max=mob.getAttribute(Attribute.MAX_HEALTH);if(max!=null)max.setBaseValue(hp);
        mob.setHealth(hp);
        var attack=mob.getAttribute(Attribute.ATTACK_DAMAGE);
        if(attack!=null)attack.setBaseValue(boss?4:rules.heroic()?5:3);
        var speed=mob.getAttribute(Attribute.MOVEMENT_SPEED);
        if(speed!=null)speed.setBaseValue(boss?.255:runner?.30:.23);
        var scale=mob.getAttribute(Attribute.SCALE);if(boss&&scale!=null)scale.setBaseValue(1.23);
        mob.customName(text(boss?"蚀光骑士 · 接灯破甲":runner?"疾行者":"熄灯近卫",boss?GOLD:RED));
        mob.setCustomNameVisible(true);
    }
    private boolean spawn(List<Player> team){
        var spots=party.site.spawns();
        if(spots.size()<3)return false;
        int n=rules.count();
        for(int i=0;i<n;i++){
            boolean boss=i==0&&rules.wave()==rules.waves();
            boolean runner=!boss&&rules.wave()>1&&i%2==1;
            var at=spots.get((rules.wave()+i)%spots.size());
            Class<? extends Monster> type=boss?Vindicator.class:runner?Zombie.class:Husk.class;
            var mob=at.getWorld().spawn(at,type,z->equip(z,boss,runner));
            if(!mob.isValid())return false;
            mobs.put(mob.getUniqueId(),mob);service.enemies.put(mob.getUniqueId(),this);
            if(boss){knight=mob;exposed=false;}
            mob.setTarget(team.get(i%team.size()));
            at.getWorld().spawnParticle(Particle.SMOKE,at,12,.3,.3,.3,.01);
        }
        party.say("第 "+rules.wave()+" 波 · "+n+" 名敌人"+(knight!=null?" · 接灯让蚀光骑士破甲":" · 靠近闪光的灯笼"));
        return true;
    }
    private void stance(long now){
        if(knight==null||exposed==rules.weak(now))return;
        exposed=!exposed;knight.setAI(!exposed);knight.setGlowing(exposed);
        knight.customName(text(exposed?"失去护甲 · 快反击":"蚀光骑士 · 接灯破甲",exposed?GREEN:GOLD));
    }
    private void present(long now,List<Player> team){
        int side=rules.side();String state;
        if(rules.state()==Watch.State.PAUSE)state="下一波 "+rules.waitFor(now)+" 秒";
        else if(side>=0){
            String name=TowerSite.NAMES.get(side);state="跑向"+name+"灯！"+rules.waitFor(now)+" 秒";
            var lamp=party.site.lamp(side).add(0,1.3,0);
            lamp.getWorld().spawnParticle(Particle.END_ROD,lamp,20,.17,.48,.17,.01);
            lamp.getWorld().spawnParticle(Particle.FLAME,lamp,14,.18,.12,.18,.01);
            for(var p:team)tip(p,state+" · 找金色火花");
        }else if(knight!=null&&exposed)state="骑士破甲 · 进攻！";
        else if(mobs.isEmpty())state="等待第一盏灯";
        else state="余敌 "+mobs.size()+" · "+rules.waitFor(now)+" 秒后接灯";
        bar.setProgress(rules.light()/100.0);
        bar.setColor(rules.light()<35?BarColor.RED:side>=0?BarColor.YELLOW:BarColor.GREEN);
        bar.setTitle("灯火 "+rules.light()+" · "+Math.max(1,rules.wave())+"/"+rules.waves()+" · "+state+" · "+rules.seconds(now)+" 秒");
    }
    void tick(long now){
        var team=party.team();
        if(team.isEmpty()){service.end(party,"队伍已离场。");return;}
        int close=0;
        for(var mob:mobs.values()){
            if(!mob.isValid()||!party.site.near(mob.getLocation(),28)){
                service.end(party,"敌人离场，本次战斗结束。回到平地即可重试。");return;
            }
            if(party.site.near(mob.getLocation(),3))close++;
            if(!(mob.getTarget() instanceof Player p)||!party.active(p)){
                mob.setTarget(team.stream().min(Comparator.comparingDouble(t->t.getLocation().distanceSquared(mob.getLocation()))).orElseThrow());
            }
        }
        int missed=rules.misses(),previous=rules.side();
        if(rules.tick(now,mobs.size(),close)&&!spawn(team)){
            service.end(party,"无法生成敌人，请检查空地和区域设置后重试。");return;
        }
        switch(rules.state()){
            case WIN -> {
                service.end(party,"长明灯塔守住了 · 灯火 "+rules.light()+" · 全队接灯 "+rules.lit()+" 次");
                for(var p:team){
                    if(contributors.contains(p.getUniqueId()))
                        TowerRecord.victory(service.core,p,rules.heroic(),now,rules.elapsed(now),catches.getOrDefault(p.getUniqueId(),0));
                    else msg(p,"本次旁观未计入战绩。下次伤敌、接灯或添火，都能获得通关奖励。");
                }
                return;
            }
            case DARK,TIMEOUT -> {service.end(party,(rules.light()==0?"灯火熄灭":"已超时")+" · 指南针右键钟可再挑战，失败无需等待。");return;}
            default -> {}
        }
        if(rules.misses()>missed)for(var p:team)tip(p,"错过灯火！剩余 "+rules.light());
        int side=rules.side();
        if(side>=0){
            if(previous!=side)for(var p:team)p.playSound(p.getLocation(),Sound.BLOCK_BELL_USE,.6f,1.45f);
            for(var p:team)if(party.site.touches(p.getLocation(),side)
                &&rules.catchLight(now,side,Guild.Skill.LIGHT.active(service.core,p))){
                contributors.add(p.getUniqueId());catches.merge(p.getUniqueId(),1,Integer::sum);
                Workshop.sparkle(p);
                for(var ally:team)tip(ally,p.getName()+" 接住了"+TowerSite.NAMES.get(side)+"灯"+(knight!=null?" · 骑士破甲！":" · 安全"));
                break;
            }
        }
        stance(now);present(now,team);
    }
}
