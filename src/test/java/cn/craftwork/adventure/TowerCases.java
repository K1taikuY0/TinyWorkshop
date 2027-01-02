package cn.craftwork.adventure;

import cn.craftwork.*;
import cn.craftwork.rules.Watch;
import static cn.craftwork.OfflineTest.*;
import static cn.craftwork.Items.*;
import static org.junit.jupiter.api.Assertions.*;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.damage.DamageSourceMock;
import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.event.entity.*;
import org.bukkit.persistence.PersistentDataType;
import java.util.*;

public final class TowerCases {
    static TowerService service(){return adventure.towers;}
    static TowerSite site(int x){
        world.setDifficulty(Difficulty.NORMAL);
        Block b=world.getBlockAt(x,72,1944);
        for(int i=-7;i<=7;i++)for(int j=-7;j<=7;j++){
            var base=b.getRelative(i,-1,j);base.getChunk().load();
            base.setType(Material.STONE,false);base.getRelative(0,1,0).setType(Material.AIR,false);
        }
        b.setType(Material.BELL,false);b.getRelative(0,-1,0).setType(Material.OXIDIZED_COPPER,false);
        for(var face:TowerSite.FACES){
            var lamp=b.getRelative(face,2);lamp.setType(Material.LANTERN,false);
            lamp.getRelative(0,-1,0).setType(Material.STONE_BRICKS,false);
        }
        return new TowerSite(b);
    }
    static PlayerMock player(String name,TowerSite site){
        var who=server.addPlayer(name);who.setGameMode(GameMode.SURVIVAL);
        who.teleport(site.center.clone());return who;
    }
    static void unlock(Player p,boolean magic){
        for(String event:List.of("helper","fishing",magic?"inscribe":"forge",magic?"wear":"tool",
            "depot_delivery","ready",magic?"stove":"linked_batch","pumpkin","forge_boss"))w.achieve(p,event);
        assertEquals("",Journey.gate(w,p,false));
    }
    public static void eligibility(){
        var s=site(1800);var who=player("Jewel",s);
        assertTrue(w.on("tower"));assertEquals(5,Journey.chapters(w,who).size());
        assertFalse(Journey.gate(w,who,false).isEmpty());
        service().open(who,s,false,System.currentTimeMillis());assertNull(service().find(who));
        for(var event:List.of("helper","harvest","forge","wear"))w.achieve(who,event);
        assertEquals("craft",Journey.current(w,who).id());
        w.achieve(who,"tool");assertEquals("ready",Journey.current(w,who).id());
        who.getPersistentDataContainer().set(key("first_win"),PersistentDataType.BYTE,(byte)1);
        assertEquals(1,Journey.seals(w,who));unlock(who,false);
        assertFalse(Journey.gate(w,who,true).isEmpty());
        assertEquals("tower",Journey.current(w,who).id());
        assertEquals(2,Journey.seals(w,who));
        var mage=player("Ranger",s);unlock(mage,true);
        assertFalse(w.done(mage,"forge"));assertEquals("tower",Journey.current(w,mage).id());
        assertTrue(Journey.viaMagic(w,mage));
        mage.getInventory().clear();full(mage);Journey.claim(w,mage,"hunt");
        assertFalse(Journey.chapters(w,mage).get(3).claimed(mage));assertEquals(0,Guild.balance(mage));
        mage.getInventory().clear();
        mage.performCommand("wf journey");click(mage,22);click(mage,31);
        assertTrue(Journey.chapters(w,mage).get(3).claimed(mage));assertEquals(5,Guild.balance(mage));
        assertEquals(4,Backpack.vanilla(Material.LANTERN,1).have(mage));
        Journey.claim(w,mage,"hunt");assertEquals(5,Guild.balance(mage));
    }
    public static void geometry(){
        var s=site(1900);assertTrue(s.issue().isEmpty());assertEquals(12,s.spawns().size());
        assertTrue(s.touches(s.lamp(0),0));assertFalse(s.touches(s.center,0));
        s.bell.getRelative(BlockFace.NORTH,2).setType(Material.AIR,false);
        assertTrue(s.issue().contains("北侧"));assertTrue(s.issue().contains("灯笼"));
        s.bell.getRelative(BlockFace.NORTH,2).setType(Material.LANTERN,false);
        s.bell.getRelative(0,-1,0).setType(Material.WAXED_COPPER_BLOCK,false);
        assertEquals("",s.issue());
        for(var at:s.spawns())at.getBlock().getRelative(0,1,0).setType(Material.STONE,false);
        assertTrue(s.spawns().isEmpty());
    }
    public static void lobby(){
        var s=site(2000);var host=player("Pilot",s);var guest=player("Guest",s);
        unlock(host,false);
        try{
            use(host,s.bell,cn.craftwork.guide.GuidePlugin.compass(),false);
            assertTrue(label(top(host).getItem(4)).contains("就绪"));
            click(host,20);
            var team=service().find(host);assertNotNull(team);assertFalse(team.running());
            use(guest,s.bell,cn.craftwork.guide.GuidePlugin.compass(),false);click(guest,20);
            assertEquals(2,team.members.size());assertSame(team,service().find(guest));
            service().start(guest,team,System.currentTimeMillis());assertFalse(team.running());
            service().leave(guest,team);assertFalse(team.contains(guest));
            service().pulse(team.until);assertNull(service().find(host));
            service().join(guest,team,team.until);assertNull(service().find(guest));
            host.teleport(s.center.clone().add(20,0,0));
            service().open(host,s,false,System.currentTimeMillis());assertNull(service().find(host));
        }finally{service().close();}
    }
    static void kill(TowerBattle battle,Player p){
        for(var mob:List.copyOf(battle.mobs.values())){
            var src=new DamageSourceMock(DamageType.PLAYER_ATTACK,p,p,p.getLocation());
            var e=new EntityDeathEvent(mob,src,new ArrayList<>(List.of(ItemStack.of(Material.DIAMOND))));
            server.getPluginManager().callEvent(e);assertTrue(e.getDrops().isEmpty());assertEquals(0,e.getDroppedExp());mob.remove();
        }
        assertTrue(battle.mobs.isEmpty());
    }
    public static void victory(boolean heroic){
        var s=site(heroic?2200:2100);var host=player(heroic?"Hero":"Guard",s);
        unlock(host,true);
        if(heroic)for(var id:List.of("tower","tide_boss","grove_boss"))w.achieve(host,id);
        var guest=player(heroic?"Second":"First",s);
        var svc=service();long now=System.currentTimeMillis();
        try{
            svc.open(host,s,heroic,now);var g=svc.find(host);assertNotNull(g);
            if(heroic)svc.join(guest,g,now);svc.start(host,g,now);assertTrue(g.running());
            var b=g.battle;int waves=b.rules.waves();
            for(int i=1;i<=waves;i++){
                svc.pulse(now+=4000);assertEquals(i,b.rules.wave());assertEquals(b.rules.count(),b.mobs.size());
                assertEquals(i==waves,b.knight!=null);
                svc.pulse(now+=2500);int side=b.rules.side();assertTrue(side>=0);
                var catcher=heroic&&i==1?guest:host;
                catcher.teleport(s.lamp(side));svc.pulse(now+=500);assertTrue(b.rules.passed());
                catcher.teleport(s.center.clone());
                if(b.knight!=null){assertTrue(b.exposed);assertFalse(b.knight.hasAI());}
                kill(b,host);svc.pulse(now+=500);
                host.teleport(s.center.clone().add(0,0,0));
            }
            assertEquals(Watch.State.WIN,b.rules.state());
            assertTrue(svc.enemies.isEmpty());assertTrue(svc.parties.isEmpty());assertTrue(b.bar.getPlayers().isEmpty());
            assertTrue(w.done(host,"tower"));assertTrue(w.done(host,heroic?"heroic":"tower"));
            assertEquals(heroic?5:3,Guild.balance(host));assertEquals(heroic,w.done(guest,"tower"));
            assertTrue(TowerRecord.wait(host,now)>0);
            svc.open(host,s,heroic,now);assertNull(svc.find(host));
            TowerRecord.victory(w,host,heroic,now,150,0);assertEquals(heroic?5:3,Guild.balance(host));
            assertTrue(TowerRecord.stats(host,heroic).contains("2 胜"));
            TowerRecord.bless(w,host,now);
            assertTrue(host.hasPotionEffect(org.bukkit.potion.PotionEffectType.RESISTANCE));
            assertEquals(300,TowerRecord.remaining(host,"tower_bless",now));
        }finally{svc.close();}
    }
    public static void safety(){
        var s=site(2300);var host=player("Sentry",s);unlock(host,false);
        var outsider=player("Passer",s);var svc=service();long now=System.currentTimeMillis();
        try{
            svc.open(host,s,false,now);var g=svc.find(host);svc.start(host,g,now);
            svc.pulse(now+=4000);var b=g.battle;var mob=b.mobs.values().iterator().next();
            assertTrue(mob.isValid());
            var aim=new EntityTargetLivingEntityEvent(mob,outsider,EntityTargetEvent.TargetReason.CLOSEST_PLAYER);
            server.getPluginManager().callEvent(aim);assertTrue(aim.isCancelled());
            svc.pulse(now+=2500);svc.pulse(now+=6600);
            assertEquals(75,b.rules.light());host.getInventory().clear();use(host,s.bell,ItemStack.of(Material.BREAD,5),false);
            assertEquals(100,b.rules.light());assertEquals(3,Backpack.vanilla(Material.BREAD,1).have(host));
            svc.pulse(now+=5000);svc.pulse(now+=6600);b.refuel(host);assertEquals(75,b.rules.light());
            assertEquals(3,Backpack.vanilla(Material.BREAD,1).have(host));
            s.bell.getRelative(BlockFace.WEST,2).setType(Material.AIR,false);svc.pulse(now+=500);
            assertTrue(svc.enemies.isEmpty());assertFalse(mob.isValid());assertFalse(w.done(host,"tower"));
            s.bell.getRelative(BlockFace.WEST,2).setType(Material.LANTERN,false);
            svc.open(host,s,false,now);assertNotNull(svc.find(host));
            svc.start(host,svc.find(host),now);svc.pulse(now+=4000);
            svc.enemies.values().iterator().next().mobs.values().iterator().next().remove();svc.pulse(now+500);
            assertTrue(svc.parties.isEmpty());assertTrue(svc.enemies.isEmpty());assertFalse(w.done(host,"tower"));
        }finally{svc.close();}
    }
    public static void liveTeamAndDeath(){
        var svc=service();var s=site(4424);var host=player("Anchor",s);unlock(host,false);
        var guest=player("Runner",s);var bystander=player("Observer",s);
        long now=System.currentTimeMillis();
        try{
            svc.open(host,s,false,now);var g=svc.find(host);assertNotNull(g);
            svc.join(guest,g,now);svc.join(bystander,g,now);svc.start(host,g,now);
            svc.pulse(now+=4000);var battle=g.battle;
            var mob=battle.mobs.values().iterator().next();var loc=host.getLocation();
            var src=new DamageSourceMock(DamageType.PLAYER_ATTACK,guest,guest,loc);
            var hit=new EntityDamageByEntityEvent(guest,mob,EntityDamageEvent.DamageCause.ENTITY_ATTACK,src,3);
            server.getPluginManager().callEvent(hit);assertFalse(hit.isCancelled());
            assertTrue(battle.contributors.contains(guest.getUniqueId()));
            assertTrue(guest.disconnect());assertFalse(g.contains(guest));
            assertTrue(svc.find(host).running());assertTrue(battle.bar.getPlayers().contains(host));
            for(int i=0;i<3;i++){
                if(i>0)svc.pulse(now+=4000);
                svc.pulse(now+=2500);host.teleport(s.lamp(battle.rules.side()));
                svc.pulse(now+=500);host.teleport(s.center.clone());kill(battle,host);svc.pulse(now+=500);
            }
            assertTrue(w.done(host,"tower"));assertFalse(w.done(bystander,"tower"));assertFalse(w.done(guest,"tower"));
            assertEquals(0,Guild.balance(bystander));assertEquals(0,Guild.balance(guest));assertTrue(svc.parties.isEmpty());
        }finally{svc.close();}
    }
    public static void limitAndProximity(){
        var s=site(4520);var host=player("Captain",s);unlock(host,false);
        var svc=service();long now=System.currentTimeMillis();
        try{
            svc.open(host,s,true,now);assertNull(svc.find(host));
            svc.open(host,s,false,now);var group=svc.find(host);assertNotNull(group);
            for(int i=0;i<5;i++){
                var invited=player("Mate"+i,s);svc.join(invited,group,now);assertEquals(i<3,group.contains(invited));
            }
            assertEquals(4,group.members.size());svc.start(host,group,now);svc.pulse(now+=4000);
            assertFalse(svc.enemies.isEmpty());assertTrue(svc.reserved(s.center));
            var stranger=player("GuestStrike",s);
            var mob=group.battle.mobs.values().iterator().next();
            var src=new DamageSourceMock(DamageType.PLAYER_ATTACK,stranger,stranger,stranger.getLocation());
            var hit=new EntityDamageByEntityEvent(stranger,mob,EntityDamageEvent.DamageCause.ENTITY_ATTACK,src,4);
            server.getPluginManager().callEvent(hit);assertTrue(hit.isCancelled());
            host.teleport(s.center.clone().add(20,0,0));svc.pulse(now+=500);assertFalse(group.contains(host));
            assertEquals(3,group.members.size());assertFalse(group.battle.bar.getPlayers().contains(host));
            svc.pulse(now+400000);assertTrue(svc.enemies.isEmpty());assertFalse(mob.isValid());
            assertFalse(w.done(host,"tower"));assertTrue(svc.parties.isEmpty());
        }finally{svc.close();}
    }
}
