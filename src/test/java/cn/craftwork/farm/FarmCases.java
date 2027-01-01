package cn.craftwork.farm;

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

public final class FarmCases {
    public static void cropFarmAndCook(){
        Block b=site();b.setType(Material.WHEAT,false);grow(b);
        use(p,b,ItemStack.of(Material.SUNFLOWER,3),true);
        assertFalse(Farm.ripe(b));assertEquals(2,p.getInventory().getItemInMainHand().getAmount());
        var seed=find(p,"seed_honey");
        var field=site();
        assertFalse(place(p,field,Material.WHEAT,seed).isCancelled());
        assertEquals("honey",Farm.read(field).kind());grow(field);
        use(p,field,air(),false);
        assertFalse(Farm.ripe(field));assertTrue(p.getPersistentDataContainer().has(key("grown_honey")));
        var pot=site();pot.setType(Material.CAULDRON);
        var food=find(p,"crop_honey").clone();
        p.getInventory().clear();use(p,pot,food,false);
        assertEquals(2,find(p,"meal_honey").getAmount());
    }
    public static void wrongOrImmatureCrossKeepsBoth(){
        Block b=site();b.setType(Material.WHEAT,false);
        use(p,b,ItemStack.of(Material.SUNFLOWER),true);
        assertEquals(Material.SUNFLOWER,p.getInventory().getItemInMainHand().getType());
        grow(b);use(p,b,ItemStack.of(Material.LILY_PAD),true);
        assertEquals(Material.LILY_PAD,p.getInventory().getItemInMainHand().getType());assertTrue(Farm.ripe(b));
        use(p,b,ItemStack.of(Material.SUNFLOWER),false);
        assertTrue(Farm.ripe(b));assertTrue(p.getInventory().all(Material.WHEAT_SEEDS).isEmpty());
    }
    public static void allConfiguredCrossesWithDirection(){
        for(var entry:w.cfg.breeding().routes()){
            String[] pair={entry.field(),entry.hand()};
            Block b=site();b.setType(Material.WHEAT,false);grow(b);
            Farm.set(b,new Breeding.Crop(pair[0],""));
            var mat=Breeding.CROPS.contains(pair[1])?produce(pair[1],1):ItemStack.of(Material.valueOf(pair[1]));
            p.getInventory().clear();use(p,b,mat,true);
            assertNotNull(find(p,"seed_"+entry.result()));assertFalse(Farm.ripe(b));
        }
        var a=new Breeding.Crop("glow","丰产");var d=new Breeding.Crop("glow","巨大");
        assertEquals("丰产,巨大",a.cross("glow",d,1).traits());
    }
    public static void cookingAndEatingEffects(){
        var food=meal("firefly");
        server.getPluginManager().callEvent(new PlayerItemConsumeEvent(friend,food,EquipmentSlot.HAND));
        assertTrue(friend.hasPotionEffect(PotionEffectType.NIGHT_VISION));assertTrue(friend.hasPotionEffect(PotionEffectType.WATER_BREATHING));
        var b=site();b.setType(Material.STONE);use(p,b,meal("glow"),false);
        assertEquals(1,farm.cooking.marks.size());assertTrue(p.getInventory().getItemInMainHand().isEmpty());
        farm.cooking.marks.clear();
    }
    public static void pigInheritance(){
        Pig mother=world.spawn(new Location(world,2,70,6),Pig.class),father=world.spawn(new Location(world,3,70,6),Pig.class);
        Pig child=world.spawn(new Location(world,2,70,7),Pig.class);
        mother.getPersistentDataContainer().set(TRAIT,PersistentDataType.STRING,"寻菌");
        father.getPersistentDataContainer().set(TRAIT,PersistentDataType.STRING,"随铃");
        server.getPluginManager().callEvent(new EntityBreedEvent(child,mother,father,p,ItemStack.of(Material.CARROT),0));
        assertEquals("寻菌、随铃",Farm.talent(child));
    }
    public static void disabledWorldAndCancelledInteraction(){
        Block b=site();b.setType(Material.WHEAT,false);grow(b);
        p.setSneaking(true);
        var sunflower=ItemStack.of(Material.SUNFLOWER);
        p.getInventory().setItemInMainHand(sunflower);
        var ev=new PlayerInteractEvent(p,Action.RIGHT_CLICK_BLOCK,sunflower,b,BlockFace.UP,EquipmentSlot.HAND);
        ev.setCancelled(true);server.getPluginManager().callEvent(ev);
        assertTrue(Farm.ripe(b));assertFalse(p.getInventory().contains(Material.WHEAT_SEEDS));
        var path=new java.io.File(w.getDataFolder(),"config.yml").toPath();
        try {
            var original=Files.readString(path);
            try {
                Files.writeString(path,original.replace("worlds: []","worlds: [another_world]"));reload();
                use(p,b,sunflower,true);assertTrue(Farm.ripe(b));assertFalse(p.getInventory().contains(Material.WHEAT_SEEDS));
                assertTrue(place(p,site(),Material.BARREL,make("hammer")).isCancelled());
            }finally{Files.writeString(path,original);reload();}
        }catch(Exception e){throw new AssertionError(e);}
    }
    public static void rightClickAirAndNoOrdinaryCropHijack(){
        p.removePotionEffect(PotionEffectType.NIGHT_VISION);
        MagicCases.ready();
        use(p,null,make("wand"),false);assertTrue(p.hasPotionEffect(PotionEffectType.NIGHT_VISION));
        Block b=site();b.setType(Material.WHEAT);grow(b);
        var e=use(p,b,air(),false);
        assertNotEquals(org.bukkit.event.Event.Result.DENY,e.useInteractedBlock());
        assertTrue(Farm.ripe(b));
    }
}
