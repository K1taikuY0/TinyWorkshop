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
    private static BlockDropItemEvent harvestWithHoe(PlayerMock who,Block b,Material type,int n,boolean cancelled,boolean special){
        var seed=Replant.SEEDS.get(type);
        b.getRelative(0,-1,0).setType(type==Material.NETHER_WART?Material.SOUL_SAND:Material.FARMLAND);
        b.setType(type);grow(b);var state=b.getState();
        // The mock's getState() resets age. Supply the actual pre-break data just as Paper does.
        state.setBlockData(b.getBlockData());
        assertEquals(((Ageable)b.getBlockData()).getMaximumAge(),((Ageable)state.getBlockData()).getAge(),"snapshot "+type);
        b.setType(Material.AIR,false);assertEquals(type,state.getType(),"type after "+type);
        Farm.set(b,special?new Breeding.Crop("honey",""):null);
        var drops=new ArrayList<Item>();
        drops.add(world.dropItem(b.getLocation(),ItemStack.of(seed,n)));
        var event=new BlockDropItemEvent(b,state,who,drops);event.setCancelled(cancelled);
        assertTrue(plain(drops.getFirst().getItemStack(),seed),"seed "+seed);
        assertEquals(who.getWorld(),b.getWorld());
        assertEquals(type==Material.NETHER_WART?Material.SOUL_SAND:Material.FARMLAND,b.getRelative(0,-1,0).getType(),"soil");
        server.getPluginManager().callEvent(event);
        if(!special&&!who.isSneaking()&&!cancelled&&n>1&&who.getInventory().getItemInMainHand().getType().name().endsWith("_HOE"))
            assertEquals(n-1,drops.getFirst().getItemStack().getAmount(),"reservation "+type);
        ticks(1);return event;
    }
    public static void replant(){
        var who=server.addPlayer("Gardener");ticks(2);who.setGameMode(GameMode.SURVIVAL);
        who.getInventory().setItemInMainHand(ItemStack.of(Material.WOODEN_HOE));
        var b=world.getBlockAt(749,70,651);b.getChunk().load();who.teleport(b.getLocation().clone().add(1,0,0));
        for(var crop:Replant.SEEDS.keySet()){
            var result=harvestWithHoe(who,b,crop,3,false,false);
            assertEquals(crop,b.getType());assertEquals(0,((Ageable)b.getBlockData()).getAge());
            assertEquals(2,result.getItems().getFirst().getItemStack().getAmount());
        }
        assertTrue(w.done(who,"replant"));
        var last=harvestWithHoe(who,b,Material.WHEAT,1,false,false);assertTrue(last.getItems().isEmpty());
        who.setSneaking(true);var clearing=harvestWithHoe(who,b,Material.CARROTS,3,false,false);
        assertEquals(Material.AIR,b.getType());assertEquals(3,clearing.getItems().getFirst().getItemStack().getAmount());
    }
    public static void skipReplant(){
        var who=server.addPlayer("Gardener2");ticks(2);who.setGameMode(GameMode.SURVIVAL);
        who.getInventory().setItemInMainHand(ItemStack.of(Material.IRON_HOE));
        var b=world.getBlockAt(753,70,651);b.getChunk().load();who.teleport(b.getLocation().clone().add(1,0,0));
        for(boolean special:new boolean[]{true,false}){
            var e=harvestWithHoe(who,b,Material.WHEAT,3,!special,special);
            assertEquals(Material.AIR,b.getType());assertEquals(3,e.getItems().getFirst().getItemStack().getAmount());
        }
        who.getInventory().setItemInMainHand(ItemStack.of(Material.IRON_AXE));
        var e=harvestWithHoe(who,b,Material.WHEAT,2,false,false);
        assertEquals(Material.AIR,b.getType());assertEquals(2,e.getItems().getFirst().getItemStack().getAmount());
        assertFalse(w.done(who,"replant"));
    }
    public static void meals(){
        var who=server.addPlayer("CampChef");ticks(2);who.setGameMode(GameMode.SURVIVAL);
        var b=world.getBlockAt(1285,70,820);b.getChunk().load();b.setType(Material.CAULDRON);
        who.teleport(b.getLocation().clone().add(1,0,0));
        int index=0;
        for(var meal:FieldMeal.values()){
            var bag=who.getInventory();bag.clear();
            bag.setItem(9,produce(meal.crop,1));bag.setItem(10,ItemStack.of(meal.side));
            use(who,b,GuidePlugin.compass(),false);click(who,22);click(who,20+2*index++);
            var result=find(who,meal.key());assertNotNull(result);
            assertEquals(0,Backpack.tagged("crop_"+meal.crop,1).have(who));
            assertEquals(0,Backpack.vanilla(meal.side,1).have(who));
            server.getPluginManager().callEvent(new PlayerItemConsumeEvent(who,result,EquipmentSlot.HAND));
        }
        for(var effect:List.of(PotionEffectType.WATER_BREATHING,PotionEffectType.DOLPHINS_GRACE,
            PotionEffectType.SPEED,PotionEffectType.REGENERATION,PotionEffectType.HASTE,PotionEffectType.NIGHT_VISION))
            {
                int duration=effect==PotionEffectType.REGENERATION?400:1800;
                int elapsed=effect==PotionEffectType.WATER_BREATHING||effect==PotionEffectType.DOLPHINS_GRACE?4:
                    effect==PotionEffectType.SPEED||effect==PotionEffectType.REGENERATION?2:0;
                assertEquals(duration-elapsed,who.getPotionEffect(effect).getDuration());
            }
        assertTrue(w.done(who,"field_meal"));assertTrue(w.done(who,"cook"));
        var bag=who.getInventory();bag.clear();
        bag.setItem(9,produce("tide",2));bag.setItem(10,ItemStack.of(Material.COOKED_COD,2));
        use(who,b,GuidePlugin.compass(),false);click(who,22);b.setType(Material.WATER_CAULDRON);click(who,20);
        assertEquals(2,bag.getItem(9).getAmount());assertEquals(2,bag.getItem(10).getAmount());
        assertEquals(0,Backpack.tagged("meal_coast",1).have(who));
    }
    public static void rod(){
        var who=server.addPlayer("FishGuide");ticks(2);who.setGameMode(GameMode.SURVIVAL);
        var bag=who.getInventory();bag.clear();var rod=ItemStack.of(Material.FISHING_ROD);
        rod.editMeta(meta->{((org.bukkit.inventory.meta.Damageable)meta).setDamage(8);
            meta.displayName(net.kyori.adventure.text.Component.text("river"));
            meta.addEnchant(org.bukkit.enchantments.Enchantment.LURE,2,true);});
        bag.setItemInOffHand(rod.clone());
        bag.addItem(ItemStack.of(Material.COD,4),ItemStack.of(Material.SALMON,4),ItemStack.of(Material.STRING,2));
        who.performCommand("wf farm");click(who,29);click(who,29);click(who,22);
        var changed=bag.getItemInOffHand();
        assertTrue(Angling.fitted(changed));assertEquals(8,((org.bukkit.inventory.meta.Damageable)changed.getItemMeta()).getDamage());
        assertEquals(rod.getItemMeta().displayName(),changed.getItemMeta().displayName());
        assertEquals(rod.getEnchantments(),changed.getEnchantments());
        assertFalse(Angling.install(w,who,changed));
        assertEquals(2,Backpack.vanilla(Material.COD,1).have(who));
        assertEquals(2,Backpack.vanilla(Material.SALMON,1).have(who));
        assertEquals(1,Backpack.vanilla(Material.STRING,1).have(who));
        assertEquals(480,Fishing.maxWait(100,600));assertEquals(100,Fishing.maxWait(100,110));
    }
    public static void catchFish(){
        var who=server.addPlayer("River");ticks(2);who.setGameMode(GameMode.SURVIVAL);
        var hook=new org.mockbukkit.mockbukkit.entity.FishHookMock(server,UUID.randomUUID());
        var fish=world.dropItem(who.getLocation(),ItemStack.of(Material.COD));
        var cancelled=new PlayerFishEvent(who,fish,hook,EquipmentSlot.HAND,PlayerFishEvent.State.CAUGHT_FISH);
        cancelled.setCancelled(true);server.getPluginManager().callEvent(cancelled);
        assertFalse(w.done(who,"fishing"));
        server.getPluginManager().callEvent(new PlayerFishEvent(who,fish,hook,EquipmentSlot.HAND,PlayerFishEvent.State.CAUGHT_ENTITY));
        assertFalse(w.done(who,"fishing"));
        var trash=world.dropItem(who.getLocation(),ItemStack.of(Material.BOWL));
        server.getPluginManager().callEvent(new PlayerFishEvent(who,trash,hook,EquipmentSlot.HAND,PlayerFishEvent.State.CAUGHT_FISH));
        assertFalse(w.done(who,"fishing"));
        server.getPluginManager().callEvent(new PlayerFishEvent(who,fish,hook,EquipmentSlot.HAND,PlayerFishEvent.State.CAUGHT_FISH));
        assertTrue(w.done(who,"fishing"));
        var rod=ItemStack.of(Material.FISHING_ROD);rod.editMeta(meta->meta.getPersistentDataContainer().set(Angling.ROD,PersistentDataType.BYTE,(byte)1));
        who.getInventory().setItemInMainHand(rod);
        hook.setWaitTime(100,600);
        var event=new PlayerFishEvent(who,null,hook,EquipmentSlot.HAND,PlayerFishEvent.State.FISHING);
        server.getPluginManager().callEvent(event);assertEquals(480,hook.getMaxWaitTime());
        server.getPluginManager().callEvent(new PlayerFishEvent(who,null,hook,EquipmentSlot.HAND,PlayerFishEvent.State.BITE));
        assertTrue(hook.getPersistentDataContainer().has(Angling.ROD));
    }

    public static void harvestPerk(){
        var who=server.addPlayer("Gardener");who.setGameMode(GameMode.SURVIVAL);who.getInventory().clear();
        var crop=Breeding.Crop.parse("honey");
        var data=who.getPersistentDataContainer();
        data.set(key("active_skill"),PersistentDataType.STRING,"harvest");
        assertFalse(Guild.Skill.HARVEST.active(w,who));data.set(key("skill_harvest"),PersistentDataType.BYTE,(byte)1);
        for(int i=1;i<=11;i++)assertEquals(i%5==0?2:1,farm.farm.rewards(who,crop).getFirst().getAmount());
    }
    public static void ranch(){
        var who=server.addPlayer("AnimalKeeper");who.setGameMode(GameMode.SURVIVAL);
        var pos=new Location(world,3080,71,1028);pos.getChunk().load();who.teleport(pos);var bag=who.getInventory();
        for(var kind:Ranch.Stock.values()){
            var species=switch(kind){case DAIRY->Cow.class;case WOOL->Sheep.class;case HEN->Chicken.class;};
            var mother=world.spawn(pos,species);var father=world.spawn(pos,species);var child=world.spawn(pos,species);
            mother.getPersistentDataContainer().set(TRAIT,PersistentDataType.STRING,"随铃");
            father.getPersistentDataContainer().set(TRAIT,PersistentDataType.STRING,kind.trait);
            server.getPluginManager().callEvent(new EntityBreedEvent(child,mother,father,who,ItemStack.of(kind.food),0));
            assertEquals(kind.trait+"、随铃",Ranch.talent(child,kind));
            if(child instanceof Sheep sheep)sheep.setColor(DyeColor.BLUE);
            bag.clear();bag.addItem(ItemStack.of(kind.food,4),ItemStack.of(Material.BUCKET));
            child.setBaby();assertFalse(farm.ranch.care(who,child,kind,1000));child.setAdult();
            assertTrue(farm.ranch.care(who,child,kind,1000));
            assertFalse(farm.ranch.care(who,child,kind,600999));assertEquals(3,Backpack.vanilla(kind.food,1).have(who));
            if(kind==Ranch.Stock.WOOL)assertEquals(2,Backpack.vanilla(Material.BLUE_WOOL,1).have(who));
            if(kind==Ranch.Stock.DAIRY)assertTrue(bag.contains(Material.MILK_BUCKET));
            if(kind==Ranch.Stock.HEN)assertTrue(bag.contains(Material.EGG));
            who.teleport(pos.clone().add(7,0,0));assertFalse(farm.ranch.care(who,child,kind,700000));who.teleport(pos);
            mother.remove();father.remove();child.remove();
        }
        assertTrue(w.done(who,"care"));
    }
    public static void reaper(){
        var center=world.getBlockAt(3336,71,1208);center.getChunk().load();
        for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++){
            var b=center.getRelative(x,0,z);b.setType(Material.WHEAT,false);grow(b);
        }
        assertEquals(8,Reaper.square(center,Material.WHEAT).size());
        Farm.set(center.getRelative(1,0,0),new Breeding.Crop("glow",""));
        Farm.reset(center.getRelative(0,0,-1));
        var other=center.getRelative(-1,0,0);other.setType(Material.CARROTS,false);grow(other);
        assertEquals(5,Reaper.square(center,Material.WHEAT).size());
    }
}
