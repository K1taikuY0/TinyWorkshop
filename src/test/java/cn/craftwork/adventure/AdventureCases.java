package cn.craftwork.adventure;

import cn.craftwork.*;
import static cn.craftwork.OfflineTest.*;
import cn.craftwork.rules.Breeding;
import cn.craftwork.rules.Production;

import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;
import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.block.data.Ageable;
import org.bukkit.entity.*;
import org.bukkit.inventory.*;
import org.bukkit.event.inventory.*;
import cn.craftwork.adventure.*;
import cn.craftwork.industry.*;
import cn.craftwork.magic.*;
import cn.craftwork.farm.*;
import cn.craftwork.guide.*;
import cn.craftwork.guide.Paths;
import org.bukkit.event.player.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffectType;
import java.nio.file.*;
import java.util.*;
import static cn.craftwork.Items.*;

public final class AdventureCases {
    public static void bossStartStopAndFirstVictory(){
        world.setDifficulty(Difficulty.NORMAL);
        Block b=world.getBlockAt(75,70,40);
        b.setType(Material.CARVED_PUMPKIN);b.getRelative(0,-1,0).setType(Material.HAY_BLOCK);
        b.getRelative(0,-2,-5).setType(Material.STONE);
        p.teleport(new Location(world,75,69,41));
        p.setGameMode(GameMode.SURVIVAL);
        world.getChunkAt(75>>4,35>>4).load();
        var wheat=ItemStack.of(Material.WHEAT,2);
        use(p,b,wheat,true);
        assertEquals(1,adventure.boss.fights.size());
        var f=adventure.boss.fights.values().iterator().next();
        use(p,b,ItemStack.of(Material.WHEAT,2),true);assertEquals(1,adventure.boss.fights.size());
        f.mob.teleport(new Location(world,76,69,40));adventure.boss.tick();
        assertTrue(f.stun>0);assertFalse(f.mob.hasAI());
        var src=new org.mockbukkit.mockbukkit.damage.DamageSourceMock(org.bukkit.damage.DamageType.GENERIC,p,p,p.getLocation());
        server.getPluginManager().callEvent(new EntityDeathEvent(f.mob,src,new ArrayList<>()));
        assertTrue(adventure.boss.fights.isEmpty());
        assertNotNull(find(p,"crown"));assertTrue(p.getPersistentDataContainer().has(key("first_win")));
        assertFalse(friend.getPersistentDataContainer().has(key("first_win")));
        f.mob.remove();
    }
    public static void mineBonusAndUpgradePreserveDamage() throws Exception{
        var path=new java.io.File(w.getDataFolder(),"config.yml").toPath();
        var original=Files.readString(path);
        try{
            Files.writeString(path,original.replace("chance-percent: 25","chance-percent: 100"));reload();
            p.setGameMode(GameMode.SURVIVAL);
            Block b=world.getBlockAt(8,21,8);b.setType(Material.IRON_ORE);
            var mined=b.getState();b.setType(Material.AIR);
            var normal=world.dropItem(b.getLocation(),ItemStack.of(Material.RAW_IRON));
            server.getPluginManager().callEvent(new BlockDropItemEvent(b,mined,p,new ArrayList<>(List.of(normal))));
            assertNotNull(find(p,"magnet"));
            var pick=ItemStack.of(Material.IRON_PICKAXE);
            var meta=(org.bukkit.inventory.meta.Damageable)pick.getItemMeta();
            meta.setDamage(27);pick.setItemMeta(meta);
            p.getInventory().setItemInOffHand(make("magnet",2));
            Block bench=site();bench.setType(Material.CRAFTING_TABLE);
            use(p,bench,pick,true);
            var result=p.getInventory().getItemInMainHand();
            assertTrue(result.getPersistentDataContainer().has(Exploration.PROBE));
            assertEquals(27,((org.bukkit.inventory.meta.Damageable)result.getItemMeta()).getDamage());
            assertEquals(1,p.getInventory().getItemInOffHand().getAmount());
            Block wall=world.getBlockAt(9,24,9);wall.setType(Material.STONE);
            wall.getRelative(3,0,0).setType(Material.IRON_ORE);
            wall.getChunk().load();
            assertEquals("东",Exploration.scan(wall));
        }finally{Files.writeString(path,original);reload();}
    }
    public static void adminGateRoundTripAndUnsafeDestination(){
        world.getChunkAt(0,0).load();
        var start=new Location(world,5.5,72,5.5);
        var end=new Location(world,12.5,72,11.5);
        start.getBlock().getRelative(0,-1,0).setType(Material.LODESTONE);
        start.getBlock().getRelative(0,-2,0).setType(Material.COPPER_BLOCK);
        end.getBlock().getRelative(0,-1,0).setType(Material.STONE);
        p.teleport(end);p.performCommand("wf setgate sea");assertFalse(adventure.explore.gates.contains("sea"));
        p.setOp(true);
        try{p.performCommand("wf setgate sea");}finally{p.setOp(false);}
        assertTrue(adventure.explore.gates.contains("sea"));p.teleport(start);
        end.getBlock().setType(Material.STONE);
        p.performCommand("wf go sea");assertEquals(start.getBlock(),p.getLocation().getBlock());assertFalse(p.getPersistentDataContainer().has(Exploration.HOME));
        end.getBlock().setType(Material.AIR);
        p.performCommand("wf go sea");assertEquals(end.getBlock(),p.getLocation().getBlock());assertTrue(p.getPersistentDataContainer().has(Exploration.HOME));
        p.performCommand("wf back");assertEquals(start.getBlock(),p.getLocation().getBlock());assertFalse(p.getPersistentDataContainer().has(Exploration.HOME));
    }

    private static HarvestBoss.Fight summon(PlayerMock who,HarvestBoss.Kind kind,int x){
        var b=world.getBlockAt(x,70,160);b.getChunk().load();b.getRelative(0,-2,-5).getChunk().load();
        b.getRelative(0,-2,-5).setType(Material.STONE);
        b.getRelative(0,-1,0).setType(kind.base);b.setType(kind.top);
        who.teleport(b.getLocation().clone().add(1,0,0));who.setGameMode(GameMode.SURVIVAL);
        use(who,b,ItemStack.of(kind.cost,2),true);
        assertEquals(1,who.getInventory().getItemInMainHand().getAmount());
        var fight=adventure.boss.fights.values().stream().filter(f->f.kind==kind).findFirst().orElseThrow();
        assertTrue(fight.bar.getPlayers().contains(who));return fight;
    }
    private static void win(PlayerMock who,HarvestBoss.Fight fight){
        var src=new org.mockbukkit.mockbukkit.damage.DamageSourceMock(org.bukkit.damage.DamageType.GENERIC,who,who,who.getLocation());
        var event=new EntityDeathEvent(fight.mob,src,new ArrayList<>(List.of(ItemStack.of(Material.ROTTEN_FLESH))));
        server.getPluginManager().callEvent(event);
        assertTrue(event.getDrops().isEmpty());assertTrue(fight.bar.getPlayers().isEmpty());
        fight.mob.remove();assertTrue(adventure.boss.fights.isEmpty());
    }
    public static void forge(){
        var owner=server.addPlayer("SmithOne");var pal=server.addPlayer("SmithTwo");var spectator=server.addPlayer("Watcher");ticks(2);
        var f=summon(owner,HarvestBoss.Kind.FORGE,260);pal.teleport(owner.getLocation());spectator.teleport(owner.getLocation());
        try{
            var src=new org.mockbukkit.mockbukkit.damage.DamageSourceMock(org.bukkit.damage.DamageType.GENERIC,pal,pal,pal.getLocation());
            var strike=new EntityDamageByEntityEvent(pal,f.mob,EntityDamageEvent.DamageCause.ENTITY_ATTACK,src,8.0);
            server.getPluginManager().callEvent(strike);assertEquals(2.0,strike.getDamage());
            assertTrue(f.involved.contains(pal.getUniqueId()));
            var fall=new EntityDamageEvent(f.mob,EntityDamageEvent.DamageCause.FALL,src,10.0);
            server.getPluginManager().callEvent(fall);assertTrue(fall.isCancelled());
            f.ready=0;adventure.boss.tick();assertNotNull(f.strike);assertFalse(f.mob.hasAI());
            var initial=owner.getHealth();owner.teleport(owner.getLocation().clone().add(5,0,0));
            f.impact=1;adventure.boss.tick();assertEquals(initial,owner.getHealth());assertTrue(f.stun>0);
            assertNull(f.strike);assertTrue(f.mob.isGlowing());
            win(owner,f);assertNotNull(find(owner,"ember"));assertNotNull(find(pal,"ember"));
            assertTrue(w.done(pal,"forge_boss"));assertFalse(w.done(spectator,"forge_boss"));
            adventure.boss.rest.clear();adventure.boss.players.clear();
            var repeat=summon(owner,HarvestBoss.Kind.FORGE,260);win(owner,repeat);
            assertEquals(1,find(owner,"ember").getAmount());assertTrue(owner.getInventory().contains(Material.IRON_INGOT,2));
        }finally{adventure.boss.close();}
    }
    public static void tide(){
        var diver=server.addPlayer("Diver");ticks(2);
        var f=summon(diver,HarvestBoss.Kind.TIDE,320);
        try{
            var bell=f.center.getBlock();
            f.mob.teleport(f.center.clone().add(7,0,0));
            server.getPluginManager().callEvent(new BellRingEvent(bell,BlockFace.SOUTH,diver));assertEquals(0,f.stun);
            f.mob.teleport(f.center.clone().add(2,0,0));
            server.getPluginManager().callEvent(new BellRingEvent(bell,BlockFace.SOUTH,diver));assertTrue(f.stun>0);
            long first=f.stun;server.getPluginManager().callEvent(new BellRingEvent(bell,BlockFace.SOUTH,diver));assertEquals(first,f.stun);
            win(diver,f);assertNotNull(find(diver,"shell"));assertTrue(w.done(diver,"tide_boss"));
        }finally{adventure.boss.close();}
    }
    public static void dismiss(){
        var who=server.addPlayer("Walkaway");ticks(2);
        var f=summon(who,HarvestBoss.Kind.PUMPKIN,390);
        f.center.getBlock().setType(Material.AIR);adventure.boss.tick();
        assertTrue(adventure.boss.fights.isEmpty());assertTrue(f.bar.getPlayers().isEmpty());
        assertFalse(who.getPersistentDataContainer().has(key("first_win")));
    }
    public static void grove(){
        var owner=server.addPlayer("GrovePath");var pal=server.addPlayer("Sapling");var observer=server.addPlayer("Bee");ticks(2);
        var f=summon(owner,HarvestBoss.Kind.GROVE,1152);
        try{
            assertTrue(f.mob instanceof Vindicator);
            assertFalse(((Vindicator)f.mob).isCanJoinRaid());
            pal.teleport(f.center.clone().add(6,-1,0));pal.setGameMode(GameMode.SURVIVAL);
            observer.teleport(pal.getLocation());observer.setGameMode(GameMode.SURVIVAL);
            f.involved.add(pal.getUniqueId());
            var safe=owner.getHealth();var outside=pal.getHealth();var bystander=observer.getHealth();
            f.ready=1;adventure.boss.tick();assertNotNull(f.strike);
            assertTrue(f.bar.getTitle().contains("绿圈"));assertFalse(f.mob.hasAI());
            assertEquals(f.center.getBlockX(),f.strike.getBlockX());
            f.impact=1;adventure.boss.tick();
            assertEquals(safe,owner.getHealth());assertTrue(pal.getHealth()<outside);assertEquals(bystander,observer.getHealth());
            assertTrue(f.stun>0);assertTrue(f.mob.isGlowing());
            win(owner,f);assertTrue(w.done(owner,"grove_boss"));assertFalse(w.done(observer,"grove_boss"));
            var plume=find(owner,"plume");assertNotNull(plume);assertNotNull(find(pal,"plume"));
            use(owner,null,plume,false);assertTrue(pal.hasPotionEffect(PotionEffectType.SLOW_FALLING));
            pal.removePotionEffect(PotionEffectType.SLOW_FALLING);
            use(owner,null,plume,false);assertFalse(pal.hasPotionEffect(PotionEffectType.SLOW_FALLING));
            adventure.boss.rest.clear();adventure.boss.players.clear();
            var repeat=summon(owner,HarvestBoss.Kind.GROVE,1152);win(owner,repeat);
            assertEquals(2,Backpack.vanilla(Material.GLOW_BERRIES,1).have(owner));
        }finally{adventure.boss.close();}
    }

    public static void equipment(){
        var who=server.addPlayer("Armorer");ticks(2);who.setGameMode(GameMode.SURVIVAL);
        var bag=who.getInventory();bag.clear();
        for(var gear:ExpeditionGear.values()){
            var item=ItemStack.of(gear.icon);
            item.editMeta(org.bukkit.inventory.meta.Damageable.class,m->{
                m.setDamage(18);m.customName(net.kyori.adventure.text.Component.text("老装备"));
            });
            item.addUnsafeEnchantment(org.bukkit.enchantments.Enchantment.UNBREAKING,2);bag.setItemInOffHand(item);
            var part=gear==ExpeditionGear.HUNTER?"shaft":"sigil";bag.addItem(make(part,2));
            gear.install(w,who,part,item.clone());assertFalse(gear.installed(bag.getItemInOffHand()));
            w.achieve(who,gear.event);
            gear.install(w,who,part,ItemStack.of(gear.icon));assertFalse(gear.installed(bag.getItemInOffHand()));
            who.performCommand("wf armory");click(who,19+gear.ordinal());click(who,part.equals("shaft")?20:24);
            var upgraded=bag.getItemInOffHand();assertTrue(gear.installed(upgraded));
            assertEquals(18,((org.bukkit.inventory.meta.Damageable)upgraded.getItemMeta()).getDamage());
            assertEquals(2,upgraded.getEnchantmentLevel(org.bukkit.enchantments.Enchantment.UNBREAKING));
            assertEquals(item.getItemMeta().customName(),upgraded.getItemMeta().customName());
            gear.install(w,who,part,upgraded.clone());assertEquals(1,Backpack.tagged(part,1).have(who));
            if(gear==ExpeditionGear.HEART)bag.setChestplate(upgraded);
            bag.remove(make(part));
        }
        long now=System.currentTimeMillis();who.setHealth(9);
        assertFalse(RelicGear.rescue(w,who,10,now));assertFalse(RelicGear.rescue(w,who,1,now));
        assertTrue(RelicGear.rescue(w,who,4,now));assertFalse(RelicGear.rescue(w,who,5,now+1000));
        assertTrue(RelicGear.rescue(w,who,4,now+120000));
        int[] origin={12,70,10};
        assertFalse(RelicGear.far(origin,new Location(world,22.49,70,10.5)));
        assertTrue(RelicGear.far(origin,new Location(world,22.5,70,10.5)));
    }
    public static void bestiary(){
        var who=server.addPlayer("Naturalist");who.setGameMode(GameMode.SURVIVAL);
        var listener=new WildEncounters(w);var pos=new Location(world,2480,76,2140);pos.getChunk().load();who.teleport(pos);
        for(var t:WildEncounters.Type.values()){
            var mob=(Monster)world.spawnEntity(pos,t.source);
            mob.getPersistentDataContainer().set(key("wild_kind"),PersistentDataType.STRING,t.name());
            mob.setKiller(who);
            var src=new org.mockbukkit.mockbukkit.damage.DamageSourceMock(org.bukkit.damage.DamageType.PLAYER_ATTACK,who,who,pos);
            var event=new EntityDeathEvent(mob,src,new ArrayList<>());listener.loot(event);
            assertEquals(1,event.getDrops().size());assertEquals(t.loot,event.getDrops().getFirst().getType());
            assertEquals(1,WildEncounters.defeated(who,t));
            listener.loot(new EntityDeathEvent(mob,src,new ArrayList<>()));
            assertEquals(2,WildEncounters.defeated(who,t));mob.remove();
        }
        assertEquals(8,WildEncounters.seen(who));assertTrue(w.done(who,"hunter"));assertTrue(w.done(who,"bestiary"));
        assertEquals(8,Guild.balance(who));who.performCommand("wf wild");click(who,29);
        assertTrue(label(top(who).getItem(25)).contains("月影旅人"));
    }
    public static void finishLine(boolean tech)throws Exception{
        var who=SupplyCases.playThrough(tech);var svc=adventure.towers;int x=tech?3800:3896;
        try{
            var a=summon(who,HarvestBoss.Kind.PUMPKIN,x);win(who,a);
            assertEquals(1,Journey.seals(w,who));adventure.boss.players.remove(who.getUniqueId());
            var h=summon(who,HarvestBoss.Kind.FORGE,x+32);win(who,h);
            assertEquals("tower",Journey.current(w,who).id());assertEquals(5,Camp.slots(w,who));
            assertTrue(Journey.claim(w,who,"hunt").contains("领取「"));assertTrue(who.getInventory().contains(Material.BELL));
            who.performCommand("wf next");assertTrue(displayed(who).contains("俯视图"));
            var site=TowerCases.site(x);who.teleport(site.center.clone());
            use(who,site.bell,GuidePlugin.compass(),false);click(who,20);click(who,20);
            var party=svc.find(who);assertNotNull(party);assertTrue(party.running());
            long now=System.currentTimeMillis();var battle=party.battle;
            for(int i=0;i<3;i++){
                svc.pulse(now+=4500);svc.pulse(now+=2600);
                int light=battle.rules.side();assertTrue(light>=0);
                who.teleport(site.lamp(light));svc.pulse(now+=500);TowerCases.kill(battle,who);
                who.teleport(site.center.clone());svc.pulse(now+=500);
            }
            assertTrue(w.done(who,"tower"));assertNull(Journey.current(w,who));
            assertTrue(Journey.claim(w,who,"tower").contains("领取「"));
            assertTrue(Journey.chapters(w,who).stream().allMatch(c->c.claimed(who)));
            assertEquals(25,Guild.balance(who));assertTrue(who.getInventory().contains(Material.DIAMOND,2));
        }finally{svc.close();adventure.boss.close();}
    }
}
