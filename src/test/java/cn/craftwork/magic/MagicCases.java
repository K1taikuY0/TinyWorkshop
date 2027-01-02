package cn.craftwork.magic;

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

public final class MagicCases {
    public static void ready(){magic.magic.cooldowns.clear();}
    public static void wandAndTaggedItems(){
        use(p,site(),make("wand"),false);
        assertTrue(p.hasPotionEffect(PotionEffectType.NIGHT_VISION));

        var lan=site();lan.setType(Material.LANTERN);use(p,lan,make("wand"),false);
        assertTrue(magic.magic.lights.containsKey(BlockPositions.pos(lan)));
        use(p,lan,make("wand"),true);assertFalse(magic.magic.lights.containsKey(BlockPositions.pos(lan)));
    }
    public static void markerPersistenceAndConfigWithQuickPlay() throws Exception{
        var lantern=site();lantern.setType(Material.LANTERN);
        use(friend,lantern,make("wand"),false);
        magic.magic.lights.clear();magic.magic.restore(lantern.getChunk());
        assertTrue(magic.magic.lights.containsKey(BlockPositions.pos(lantern)));
        use(friend,lantern,make("wand"),true);
        magic.magic.restore(lantern.getChunk());
        assertFalse(magic.magic.lights.containsKey(BlockPositions.pos(lantern)));
        var path=new java.io.File(w.getDataFolder(),"config.yml").toPath();
        String original=Files.readString(path);
        var stream=OfflineTest.class.getResourceAsStream("/quick.yml");
        assertNotNull(stream);
        try(stream){
            Files.write(path,stream.readAllBytes());reload();
            assertEquals(5,w.cfg.wheatSeconds());assertEquals(10,w.cfg.ironSeconds());
            assertEquals(2,w.cfg.cycle());assertEquals(7,active());
        }finally{Files.writeString(path,original);reload();}
    }

    public static void ward(){
        var owner=server.addPlayer("Lightkeeper");var pal=server.addPlayer("Ally");var far=server.addPlayer("Farther");ticks(2);
        var fire=world.getBlockAt(92,70,150);fire.getChunk().load();
        fire.setType(Material.CAMPFIRE);
        var data=(org.bukkit.block.data.Lightable)fire.getBlockData();data.setLit(true);fire.setBlockData(data);
        owner.teleport(fire.getLocation().clone().add(1,0,1));pal.teleport(fire.getLocation().clone().add(4,0,0));
        far.teleport(fire.getLocation().clone().add(11,0,0));
        for(var side:BlockPositions.HORIZONTAL){
            var lantern=fire.getRelative(side,2);lantern.getChunk().load();lantern.setType(Material.LANTERN);
            if(side!=BlockFace.NORTH)use(owner,lantern,make("wand"),false);
        }
        use(owner,fire,make("wand"),false);assertFalse(w.done(owner,"ward"));assertFalse(pal.hasPotionEffect(PotionEffectType.REGENERATION));
        use(owner,fire.getRelative(BlockFace.NORTH,2),make("wand"),false);
        use(owner,fire,make("wand"),false);assertTrue(w.done(owner,"ward"));
        assertTrue(pal.hasPotionEffect(PotionEffectType.REGENERATION));assertFalse(far.hasPotionEffect(PotionEffectType.REGENERATION));
        owner.setSneaking(true);assertTrue(magic.magic.portable(owner));
        pal.setSneaking(true);pal.getInventory().setItemInMainHand(make("wand"));assertFalse(magic.magic.portable(pal));
        owner.setSneaking(false);assertFalse(magic.magic.portable(owner));
        pal.removePotionEffect(PotionEffectType.REGENERATION);use(owner,fire,make("wand"),false);
        assertFalse(pal.hasPotionEffect(PotionEffectType.REGENERATION));
    }
    public static void sigils(PlayerMock who,Block lamp){
        lamp.setType(Material.LANTERN);use(who,lamp,make("wand"),false);
        assertTrue(magic.spells.marked(lamp));
        use(who,lamp,GuidePlugin.compass(),false);
        who.getInventory().addItem(ItemStack.of(Material.AMETHYST_SHARD,2),ItemStack.of(Material.GLOW_BERRIES,2));
        assertTrue(label(top(who).getItem(31)).contains("微光印记"));click(who,31);
        assertEquals(1,Backpack.tagged("sigil",1).have(who));
        assertTrue(magic.spells.inscribe(who,lamp));assertTrue(w.done(who,"inscribe"));
        assertEquals(0,Backpack.vanilla(Material.AMETHYST_SHARD,1).have(who));
        assertEquals(0,Backpack.vanilla(Material.GLOW_BERRIES,1).have(who));
    }
    public static void lamp(){
        var who=server.addPlayer("LampTest");ticks(2);who.setGameMode(GameMode.SURVIVAL);
        var b=world.getBlockAt(733,70,651);b.getChunk().load();who.teleport(b.getLocation());
        b.setType(Material.SOUL_LANTERN);who.getInventory().addItem(ItemStack.of(Material.AMETHYST_SHARD),ItemStack.of(Material.GLOW_BERRIES,2));
        assertFalse(magic.spells.inscribe(who,b));assertTrue(who.getInventory().contains(Material.GLOW_BERRIES,2));
        use(who,b,make("wand"),false);assertTrue(magic.spells.marked(b));
        use(who,b,GuidePlugin.compass(),false);who.teleport(b.getLocation().clone().add(15,0,0));
        assertFalse(magic.spells.inscribe(who,b));assertEquals(0,Backpack.tagged("sigil",1).have(who));
        who.teleport(b.getLocation());assertTrue(magic.spells.inscribe(who,b));
        assertFalse(magic.spells.inscribe(who,b));assertEquals(1,Backpack.tagged("sigil",1).have(who));
        assertEquals(1,Backpack.vanilla(Material.GLOW_BERRIES,1).have(who));use(who,b,make("wand"),true);
        assertFalse(magic.spells.marked(b));
    }
    public static void effects(){
        assertTrue(Spellcraft.night(7));assertFalse(Spellcraft.night(8));
        var who=server.addPlayer("NightWatch");ticks(2);
        Spellcraft.effect(who,PotionEffectType.NIGHT_VISION,300);
        assertTrue(who.hasPotionEffect(PotionEffectType.NIGHT_VISION));
        who.addPotionEffect(new org.bukkit.potion.PotionEffect(PotionEffectType.SPEED,50,2));
        Spellcraft.effect(who,PotionEffectType.SPEED,70);
        assertEquals(2,who.getPotionEffect(PotionEffectType.SPEED).getAmplifier());
    }
    public static void garden(){
        var owner=server.addPlayer("Orchard");owner.setGameMode(GameMode.SURVIVAL);
        var fire=world.getBlockAt(2760,70,1816);fire.getChunk().load();
        fire.setType(Material.CAMPFIRE);var light=(org.bukkit.block.data.Lightable)fire.getBlockData();
        light.setLit(true);fire.setBlockData(light);owner.teleport(fire.getLocation().clone().add(1,0,1));
        for(var face:BlockPositions.HORIZONTAL){
            var lamp=fire.getRelative(face,2);lamp.setType(Material.LANTERN);use(owner,lamp,make("wand"),false);
        }
        var plants=new ArrayList<Block>();
        for(int i=-4;i<=4;i++)for(int j:new int[]{-3,3}){
            var bed=fire.getRelative(i,0,j);bed.setType(Material.CARROTS,false);
            var age=(Ageable)bed.getBlockData();age.setAge(1);bed.setBlockData(age,false);plants.add(bed);
        }
        var far=fire.getRelative(5,0,0);far.setType(Material.BEETROOTS,false);
        var age=((Ageable)far.getBlockData()).getAge();
        assertEquals(0,GardenWard.bloom(w,owner,fire));fire.getRelative(0,-1,0).setType(Material.AMETHYST_BLOCK,false);
        var example=plants.getFirst();
        assertTrue(world.isChunkLoaded(example.getX()>>4,example.getZ()>>4));
        assertEquals(1,((Ageable)example.getBlockData()).getAge());
        assertEquals(Material.CARROTS,example.getState().getType());
        use(owner,fire,make("wand"),false);assertTrue(w.done(owner,"ward"));assertTrue(GardenWard.base(fire));
        assertEquals(12,plants.stream().filter(b->((Ageable)b.getBlockData()).getAge()==2).count());
        assertTrue(w.done(owner,"bloom"));
        use(owner,fire,make("wand"),false);
        assertEquals(30,plants.stream().mapToInt(b->((Ageable)b.getBlockData()).getAge()).sum());
        assertEquals(age,((Ageable)far.getBlockData()).getAge());
    }
}
