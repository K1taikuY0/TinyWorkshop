package cn.craftwork;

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
import org.bukkit.event.player.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffectType;
import java.nio.file.*;
import java.util.*;
import static cn.craftwork.Items.*;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class OfflineTest {
    static ServerMock server;
    static WorldMock world;
    static Workshop w;
    static PlayerMock p,friend;
    static int x=1;
    static Block site(){return world.getBlockAt(x++,70,2);}
    static PlayerInteractEvent use(PlayerMock who,Block b,ItemStack item,boolean sneak){
        who.getInventory().setItemInMainHand(item);who.setSneaking(sneak);
        var e=new PlayerInteractEvent(who,b==null?Action.RIGHT_CLICK_AIR:Action.RIGHT_CLICK_BLOCK,item,b,BlockFace.UP,EquipmentSlot.HAND);
        server.getPluginManager().callEvent(e);return e;
    }
    static BlockPlaceEvent place(PlayerMock who,Block b,Material type,ItemStack item){
        var old=b.getState();b.setType(type,false);
        var event=new BlockPlaceEvent(b,old,b.getRelative(BlockFace.DOWN),item,who,true,EquipmentSlot.HAND);
        server.getPluginManager().callEvent(event);
        if(event.isCancelled())b.setType(old.getType(),false);
        return event;
    }
    static void grow(Block b){
        Ageable d=(Ageable)b.getBlockData();d.setAge(d.getMaximumAge());b.setBlockData(d,false);
    }
    static ItemStack find(Player who,String prefix){
        return Arrays.stream(who.getInventory().getStorageContents()).filter(i->id(i).startsWith(prefix)).findFirst().orElseThrow(()->new AssertionError("Missing "+prefix));
    }
    static Inventory inv(Block b){return ((Barrel)b.getState()).getInventory();}
    static ItemStack air(){return ItemStack.empty();}
    @BeforeAll static void start(){
        server=MockBukkit.mock();
        world=server.addSimpleWorld("lab");
        w=MockBukkit.load(Workshop.class);
        assertTrue(w.isEnabled());
        p=server.addPlayer("Seeder");friend=server.addPlayer("Neighbor");
        p.setOp(false);friend.setOp(false);
    }
    @AfterAll static void stop(){MockBukkit.unmock();}
    @AfterEach void inspectStations(TestInfo info){
        if(w==null)return;
        for(var a:w.stations.where.values()){
            if(a.kind.equals("farmer")&&a.block()!=null&&w.stations.find(a.block())==null){
                fail("MISSING after "+info.getDisplayName()+" "+a.position+" "+Stations.pos(a.block())+" "+a.token+" "+(a.block().getState() instanceof Barrel z?z.getPersistentDataContainer().get(NODE,PersistentDataType.STRING):"no barrel"));
            }
        }
    }
    @BeforeEach void clear(){p.getInventory().clear();friend.getInventory().clear();p.setSneaking(false);friend.setSneaking(false);}
    @Test @Order(1) void loadedRecipesAndRealJar(){
        assertEquals(7,w.active.size());
        for(var key:w.active){
            var recipe=(ShapedRecipe)server.getRecipe(key);
            assertNotNull(recipe);
            assertEquals(key.getKey(),id(recipe.getResult()));
            assertTrue(recipe.getIngredientMap().values().stream().anyMatch(Objects::nonNull));
        }
        assertEquals(6,w.cfg.cross().size());
        assertEquals(3,w.cfg.limit());
    }
    @Test @Order(2) void guideKitPermissionsBooks(){
        for(String sub:List.of(""," farm"," helpers"," industry"," magic"," recipes"," boss"," books"))assertTrue(p.performCommand("wf"+sub));
        assertEquals(2,p.getInventory().all(Material.WRITTEN_BOOK).size());
        assertTrue(p.performCommand("wf books"));
        assertEquals(2,p.getInventory().all(Material.WRITTEN_BOOK).size());
        assertTrue(p.performCommand("wf kit"));
        assertFalse(p.getInventory().contains(Material.BARREL));
        p.setOp(true);
        try{p.performCommand("wf kit");assertNotNull(find(p,"farmer"));assertNotNull(find(p,"wand"));}
        finally{p.setOp(false);}
    }
    @Test @Order(3) void cropFarmAndCook(){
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
    @Test @Order(4) void wrongOrImmatureCrossKeepsBoth(){
        Block b=site();b.setType(Material.WHEAT,false);
        use(p,b,ItemStack.of(Material.SUNFLOWER),true);
        assertEquals(Material.SUNFLOWER,p.getInventory().getItemInMainHand().getType());
        grow(b);use(p,b,ItemStack.of(Material.LILY_PAD),true);
        assertEquals(Material.LILY_PAD,p.getInventory().getItemInMainHand().getType());assertTrue(Farm.ripe(b));
        use(p,b,ItemStack.of(Material.SUNFLOWER),false);
        assertTrue(Farm.ripe(b));assertTrue(p.getInventory().all(Material.WHEAT_SEEDS).isEmpty());
    }
    @Test @Order(5) void allConfiguredCrossesWithDirection(){
        for(var entry:w.cfg.cross().entrySet()){
            var pair=entry.getKey().split("\\+");
            Block b=site();b.setType(Material.WHEAT,false);grow(b);
            Farm.set(b,new Core.Crop(pair[0],""));
            var mat=Core.CROPS.contains(pair[1])?produce(pair[1],1):ItemStack.of(Material.valueOf(pair[1]));
            p.getInventory().clear();use(p,b,mat,true);
            assertNotNull(find(p,"seed_"+entry.getValue()));assertFalse(Farm.ripe(b));
        }
        var a=new Core.Crop("glow","丰产");var d=new Core.Crop("glow","巨大");
        assertEquals("丰产,巨大",a.cross("glow",d,1).traits());
    }
    @Test @Order(6) void minionCollectionOwnershipPauseAndResume() throws Exception{
        Block b=site();assertFalse(place(p,b,Material.BARREL,make("farmer")).isCancelled());
        var a=w.stations.find(b);assertNotNull(a);
        a.store=new Core.Stock(0,System.currentTimeMillis()-86_400_000);
        use(friend,b,air(),false);
        assertEquals(0,a.store.count());assertFalse(friend.getInventory().contains(Material.WHEAT));
        use(p,b,air(),false);
        assertTrue(p.getInventory().contains(Material.WHEAT,w.cfg.capacity()));
        assertEquals(0,a.store.count());
        use(p,b,ItemStack.of(Material.WHEAT,16),true);assertEquals(2,a.level);
        a.store=new Core.Stock(8,System.currentTimeMillis());
        use(p,b,air(),true);assertEquals(Material.AIR,b.getType());
        var item=find(p,"farmer").clone();
        assertEquals("",a.position);
        var reloaded=new Stations(w);assertEquals(8,reloaded.all.get(a.token).store.count());
        assertTrue(place(friend,site(),Material.BARREL,item).isCancelled());
        var second=site();assertFalse(place(p,second,Material.BARREL,item).isCancelled());
        assertEquals(2,w.stations.find(second).level);assertEquals(8,w.stations.find(second).store.count());
        assertTrue(place(p,site(),Material.BARREL,item).isCancelled());
    }
    @Test @Order(7) void shiftDeniedByPermissionAndFullStore(){
        var b=site();place(p,b,Material.BARREL,make("miner"));
        var a=w.stations.find(b);assertNotNull(a);
        var e=new BlockBreakEvent(b,friend);server.getPluginManager().callEvent(e);
        assertTrue(e.isCancelled());assertSame(a,w.stations.find(b));
        a.store=new Core.Stock(64,System.currentTimeMillis()-8000_000);
        for(int i=1;i<36;i++)p.getInventory().setItem(i,ItemStack.of(Material.STONE,64));
        use(p,b,air(),false);
        assertTrue(p.getInventory().contains(Material.RAW_IRON,64));
        assertEquals(0,a.store.count());
        var last=site();assertFalse(place(p,last,Material.BARREL,make("farmer")).isCancelled());
        assertTrue(place(p,site(),Material.BARREL,make("farmer")).isCancelled());
    }
    @Test @Order(8) void factoryAndRestock(){
        var h=site();var shaft=site();var a=site();
        place(p,h,Material.BARREL,make("hammer"));
        place(p,a,Material.BARREL,make("assembler"));
        var hn=w.stations.find(h);var an=w.stations.find(a);
        assertNotNull(hn);assertNotNull(an);
        inv(h).addItem(ItemStack.of(Material.COAL,3),ItemStack.of(Material.IRON_INGOT));
        w.stations.runMachine(hn,h);
        assertEquals(7,hn.charge);
        assertTrue(inv(h).contains(Material.IRON_BARS));
        inv(a).addItem(ItemStack.of(Material.COPPER_INGOT,14),ItemStack.of(Material.TORCH,14));
        w.stations.runMachine(an,a);
        assertFalse(inv(a).contains(Material.LANTERN));
        place(p,shaft,Material.IRON_BARS,make("shaft"));
        assertTrue(Stations.isShaft(shaft));
        use(p,a,make("lamp"),false);assertEquals(8,an.limit);
        w.stations.runMachine(an,a);assertFalse(inv(a).contains(Material.LANTERN));
        a.getRelative(BlockFace.DOWN).setType(Material.REDSTONE_BLOCK);
        for(int i=0;i<15;i++)w.stations.runMachine(an,a);
        assertEquals(8,inv(a).all(Material.LANTERN).values().stream().mapToInt(ItemStack::getAmount).sum());
        inv(a).removeItem(make("lamp",2));
        for(int i=0;i<4;i++)w.stations.runMachine(an,a);
        assertEquals(8,inv(a).all(Material.LANTERN).values().stream().mapToInt(ItemStack::getAmount).sum());
        assertTrue(inv(a).contains(Material.COPPER_INGOT,4));
        assertFalse(inv(a).contains(Material.COPPER_INGOT,5));
    }
    @Test @Order(9) void stallAtomicSingleItem(){
        Block b=site();place(p,b,Material.BARREL,make("stall"));
        inv(b).setItem(0,produce("glow",4));
        use(friend,b,ItemStack.of(Material.EMERALD,2),false);assertEquals(4,inv(b).getItem(0).getAmount());
        use(friend,b,ItemStack.of(Material.EMERALD,2),true);assertEquals(3,inv(b).getItem(0).getAmount());
        assertEquals(1,find(friend,"crop_glow").getAmount());
        assertEquals(1,friend.getInventory().getItemInMainHand().getAmount());
        assertTrue(inv(b).contains(Material.EMERALD,1));
    }
    @Test @Order(10) void wandAndTaggedItems(){
        use(p,site(),make("wand"),false);
        assertTrue(p.hasPotionEffect(PotionEffectType.NIGHT_VISION));
        assertTrue(Workshop.tagged(new ItemStack[]{make("wand"),null}));
        assertFalse(Workshop.tagged(new ItemStack[]{ItemStack.of(Material.WHEAT),null}));
        var lan=site();lan.setType(Material.LANTERN);use(p,lan,make("wand"),false);
        assertTrue(w.magic.lights.containsKey(Stations.pos(lan)));
        use(p,lan,make("wand"),true);assertFalse(w.magic.lights.containsKey(Stations.pos(lan)));
    }
    @Test @Order(11) void reloadAndBadSettings() throws Exception {
        var path=new java.io.File(w.getDataFolder(),"config.yml").toPath();
        String original=Files.readString(path);
        try{
            Settings old=w.cfg;
            Files.writeString(path,original.replace("limit: 3","limit: -2"));
            assertThrows(IllegalArgumentException.class,w::applyConfig);
            assertSame(old,w.cfg);
            Files.writeString(path,original.replace("limit: 3","limit: 7").replace("trade: true","trade: false"));
            w.applyConfig();assertEquals(7,w.cfg.limit());assertFalse(w.cfg.on("trade"));assertEquals(6,w.active.size());
        }finally{Files.writeString(path,original);w.applyConfig();}
    }
    @Test @Order(12) void noBacklogAfterFullStore(){
        var s=new Core.Stock(0,0);
        assertEquals(0,s.advance(299999,300000,64).count());
        assertEquals(1,s.advance(300000,300000,64).count());
        var full=s.advance(86_400_000,300000,64);
        assertEquals(64,full.count());
        assertEquals(0,new Core.Stock(0,full.tick()).advance(86_400_001,300000,64).count());
        assertEquals(s,s.advance(-1,30,4));
        assertEquals(2,Core.missing(8,6,9));
        assertEquals(0,Core.missing(8,11,9));
        assertEquals(1,Core.missing(8,6,1));
    }
    @Test @Order(13) void fullBagThenPartialCollectionDoesNotLoseStock(){
        Stations.Node node=w.stations.all.values().stream().filter(n->n.kind.equals("miner")).findFirst().orElseThrow();
        node.store=new Core.Stock(64,System.currentTimeMillis()-8_000_000);
        for(int i=1;i<36;i++)p.getInventory().setItem(i,ItemStack.of(Material.STONE,64));
        p.getInventory().setItem(10,ItemStack.of(Material.RAW_IRON,60));
        assertEquals(4,room(p.getInventory(),produce("iron",1))-64);
        p.getInventory().setItem(0,ItemStack.of(Material.STONE,64));
        put(p.getInventory(),produce("iron",1),4);
        assertEquals(64,p.getInventory().getItem(10).getAmount());
        assertEquals(64,node.store.count());
        assertEquals(0,room(invWithFullSlots(),produce("iron",1)));
    }
    static Inventory invWithFullSlots(){
        var inventory=server.createInventory(null,9);
        for(int i=0;i<9;i++)inventory.setItem(i,ItemStack.of(Material.STONE,64));
        return inventory;
    }
    @Test @Order(14) void ownerAndGuestAccessToMachine(){
        Block b=site();place(p,b,Material.BARREL,make("hammer"));
        assertTrue(w.stations.click(friend,b,air()));
        assertFalse(w.stations.click(p,b,air()));
        assertSame(w.stations.find(b),w.stations.holder(inv(b)));
        inv(b).addItem(ItemStack.of(Material.COAL));
        var e=new BlockBreakEvent(b,p);server.getPluginManager().callEvent(e);
        assertTrue(e.isCancelled());assertEquals(Material.BARREL,b.getType());
        inv(b).clear();
        server.getPluginManager().callEvent(new BlockBreakEvent(b,p));assertEquals(Material.AIR,b.getType());
        assertNotNull(find(p,"hammer"));
    }
    @Test @Order(15) void noFreeProductionWithNoFuelOrForgedShaft(){
        Block h=site(),shaft=site(),a=site();
        place(p,h,Material.BARREL,make("hammer"));place(p,a,Material.BARREL,make("assembler"));
        place(p,shaft,Material.IRON_BARS,ItemStack.of(Material.IRON_BARS));
        inv(h).addItem(ItemStack.of(Material.IRON_INGOT));inv(a).addItem(ItemStack.of(Material.TORCH),ItemStack.of(Material.COPPER_INGOT));
        w.stations.runMachine(w.stations.find(h),h);assertFalse(inv(h).contains(Material.IRON_BARS));
        inv(h).addItem(ItemStack.of(Material.COAL));
        w.stations.runMachine(w.stations.find(a),a);assertFalse(inv(a).contains(Material.LANTERN));
        assertTrue(inv(a).contains(Material.TORCH));assertTrue(inv(h).contains(Material.COAL));
    }
    @Test @Order(16) void cookingAndEatingEffects(){
        var food=meal("firefly");
        server.getPluginManager().callEvent(new PlayerItemConsumeEvent(friend,food,EquipmentSlot.HAND));
        assertTrue(friend.hasPotionEffect(PotionEffectType.NIGHT_VISION));assertTrue(friend.hasPotionEffect(PotionEffectType.WATER_BREATHING));
        var b=site();b.setType(Material.STONE);use(p,b,meal("glow"),false);
        assertEquals(1,w.magic.marks.size());assertTrue(p.getInventory().getItemInMainHand().isEmpty());
        w.magic.marks.clear();
    }
    @Test @Order(17) void pigInheritance(){
        Pig mother=world.spawn(new Location(world,2,70,6),Pig.class),father=world.spawn(new Location(world,3,70,6),Pig.class);
        Pig child=world.spawn(new Location(world,2,70,7),Pig.class);
        mother.getPersistentDataContainer().set(TRAIT,PersistentDataType.STRING,"寻菌");
        father.getPersistentDataContainer().set(TRAIT,PersistentDataType.STRING,"随铃");
        server.getPluginManager().callEvent(new EntityBreedEvent(child,mother,father,p,ItemStack.of(Material.CARROT),0));
        assertEquals("寻菌、随铃",Farm.talent(child));
    }
    @Test @Order(18) void schedulerAndMinionVisuals(){
        server.getScheduler().performTicks(35);
        assertTrue(w.timer>=3);assertTrue(w.stations.clock>0);
        assertFalse(w.stations.models.isEmpty());
        for(var model:w.stations.models.values()){
            assertTrue(model.isMarker());assertTrue(model.isSmall());assertTrue(model.isInvulnerable());
            assertNotNull(model.getEquipment().getHelmet());
        }
    }
    @Test @Order(19) void bossStartStopAndFirstVictory(){
        world.setDifficulty(Difficulty.NORMAL);
        Block b=world.getBlockAt(75,70,40);
        b.setType(Material.CARVED_PUMPKIN);b.getRelative(0,-1,0).setType(Material.HAY_BLOCK);
        b.getRelative(0,-2,-5).setType(Material.STONE);
        p.teleport(new Location(world,75,69,41));
        p.setGameMode(GameMode.SURVIVAL);
        world.getChunkAt(75>>4,35>>4).load();
        var wheat=ItemStack.of(Material.WHEAT,2);
        use(p,b,wheat,true);
        assertEquals(1,w.boss.fights.size());
        var f=w.boss.fights.values().iterator().next();
        use(p,b,ItemStack.of(Material.WHEAT,2),true);assertEquals(1,w.boss.fights.size());
        f.mob.teleport(new Location(world,76,69,40));w.boss.tick();
        assertTrue(f.stun>0);assertFalse(f.mob.hasAI());
        var src=new org.mockbukkit.mockbukkit.damage.DamageSourceMock(org.bukkit.damage.DamageType.GENERIC,p,p,p.getLocation());
        server.getPluginManager().callEvent(new EntityDeathEvent(f.mob,src,new ArrayList<>()));
        assertTrue(w.boss.fights.isEmpty());
        assertNotNull(find(p,"crown"));assertTrue(p.getPersistentDataContainer().has(key("first_win")));
        assertFalse(friend.getPersistentDataContainer().has(key("first_win")));
        f.mob.remove();
    }
    @Test @Order(20) void disabledWorldAndCancelledInteraction(){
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
                Files.writeString(path,original.replace("worlds: []","worlds: [another_world]"));w.applyConfig();
                use(p,b,sunflower,true);assertTrue(Farm.ripe(b));assertFalse(p.getInventory().contains(Material.WHEAT_SEEDS));
                assertTrue(place(p,site(),Material.BARREL,make("hammer")).isCancelled());
            }finally{Files.writeString(path,original);w.applyConfig();}
        }catch(Exception e){throw new AssertionError(e);}
    }
    @Test @Order(21) void mineBonusAndUpgradePreserveDamage() throws Exception{
        var path=new java.io.File(w.getDataFolder(),"config.yml").toPath();
        var original=Files.readString(path);
        try{
            Files.writeString(path,original.replace("chance-percent: 25","chance-percent: 100"));w.applyConfig();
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
        }finally{Files.writeString(path,original);w.applyConfig();}
    }
    @Test @Order(22) void adminGateRoundTripAndUnsafeDestination(){
        world.getChunkAt(0,0).load();
        var start=new Location(world,5.5,72,5.5);
        var end=new Location(world,12.5,72,11.5);
        start.getBlock().getRelative(0,-1,0).setType(Material.LODESTONE);
        start.getBlock().getRelative(0,-2,0).setType(Material.COPPER_BLOCK);
        end.getBlock().getRelative(0,-1,0).setType(Material.STONE);
        p.teleport(end);p.performCommand("wf setgate sea");assertFalse(w.explore.gates.contains("sea"));
        p.setOp(true);
        try{p.performCommand("wf setgate sea");}finally{p.setOp(false);}
        assertTrue(w.explore.gates.contains("sea"));p.teleport(start);
        end.getBlock().setType(Material.STONE);
        p.performCommand("wf go sea");assertEquals(start.getBlock(),p.getLocation().getBlock());assertFalse(p.getPersistentDataContainer().has(Exploration.HOME));
        end.getBlock().setType(Material.AIR);
        p.performCommand("wf go sea");assertEquals(end.getBlock(),p.getLocation().getBlock());assertTrue(p.getPersistentDataContainer().has(Exploration.HOME));
        p.performCommand("wf back");assertEquals(start.getBlock(),p.getLocation().getBlock());assertFalse(p.getPersistentDataContainer().has(Exploration.HOME));
    }
    @Test @Order(23) void creativeCopiedHelperCannotDuplicateLiveRecord(){
        var n=w.stations.all.values().stream().filter(a->a.kind.equals("miner")).findFirst().orElseThrow();
        var item=n.portable();
        assertTrue(place(friend,site(),Material.BARREL,item).isCancelled());
        assertFalse(n.position.isEmpty());assertSame(n,w.stations.where.get(n.position));
    }
    @Test @Order(24) void rightClickAirAndNoOrdinaryCropHijack(){
        p.removePotionEffect(PotionEffectType.NIGHT_VISION);
        w.magic.cooldowns.clear();
        use(p,null,make("wand"),false);assertTrue(p.hasPotionEffect(PotionEffectType.NIGHT_VISION));
        Block b=site();b.setType(Material.WHEAT);grow(b);
        var e=use(p,b,air(),false);
        assertNotEquals(org.bukkit.event.Event.Result.DENY,e.useInteractedBlock());
        assertTrue(Farm.ripe(b));
    }
    @Test @Order(25) void recipeGraphRejectsMissingInputsAndCycles(){
        var map=new HashMap<>(w.cfg.cross());map.remove("wheat+SUNFLOWER");
        map.put("glow+KELP","honey");
        assertThrows(IllegalArgumentException.class,()->Core.validate(map));
        assertEquals("glow:速生,丰产",Core.Crop.parse("glow:速生,丰产").id());
    }
    @Test @Order(26) void switchProfileKeepsPartialElapsedTime() throws Exception {
        var path=new java.io.File(w.getDataFolder(),"config.yml").toPath();
        String original=Files.readString(path);
        var a=w.stations.all.values().stream().filter(n->n.kind.equals("miner")).findFirst().orElseThrow();
        a.store=new Core.Stock(1,System.currentTimeMillis()-450_000);
        try{
            Files.writeString(path,original.replace("iron-seconds: 900","iron-seconds: 10"));
            w.applyConfig();
            assertEquals(1,a.store.count());
            long waited=System.currentTimeMillis()-a.store.tick();
            assertTrue(waited>=4900&&waited<=6000,"scaled elapsed "+waited);
            var copy=new Stations(w).all.get(a.token);
            assertEquals(a.store,copy.store);
        }finally{Files.writeString(path,original);w.applyConfig();}
    }
    @Test @Order(27) void harvestThenSwitchMinionAndPersist() throws Exception {
        var a=w.stations.all.values().stream().filter(n->n.kind.equals("farmer")).findFirst().orElseThrow();
        a.store=new Core.Stock(0,System.currentTimeMillis());
        var b=a.block();assertNotNull(b);
        assertSame(a,w.stations.find(b),"station not in world after reload "+a.position+" "+b.getType());
        assertTrue(a.mine(p));
        p.getPersistentDataContainer().remove(key("grown_leaf"));
        use(p,b,seed(new Core.Crop("leaf",""),1),false);
        assertEquals("wheat",a.product);
        var plant=site();place(p,plant,Material.WHEAT,seed(new Core.Crop("leaf","丰产"),1));grow(plant);
        use(p,plant,air(),false);assertEquals(2,find(p,"crop_leaf").getAmount());
        assertTrue(p.getPersistentDataContainer().has(key("grown_leaf")));assertEquals(0,a.store.count());
        var change=use(p,b,seed(new Core.Crop("leaf",""),1),false);
        assertEquals(org.bukkit.event.Event.Result.DENY,change.useInteractedBlock());assertEquals("leaf",a.product);
        assertEquals("leaf",new Stations(w).all.get(a.token).product);
        p.getInventory().clear();a.store=new Core.Stock(0,System.currentTimeMillis()-a.period(w.cfg)*3-10);
        use(p,b,air(),false);assertEquals(3,find(p,"crop_leaf").getAmount());
        assertEquals(0,new Stations(w).all.get(a.token).store.count());
        assertEquals(0,a.store.count());
    }
    @Test @Order(28) void achievementCrownCanBeEquippedAndTakenBackOnlyOnce(){
        p.getPersistentDataContainer().remove(TROPHY);use(p,null,make("crown"),true);
        assertTrue(p.getPersistentDataContainer().has(TROPHY));
        p.performCommand("wf crown");p.performCommand("wf crown");
        assertFalse(p.getPersistentDataContainer().has(TROPHY));
        assertEquals(1,find(p,"crown").getAmount());
    }
    @Test @Order(29) void hopperAndPistonCannotPullStation(){
        var n=w.stations.all.values().stream().filter(a->a.kind.equals("stall")).findFirst().orElseThrow();
        var storage=inv(n.block());
        var hopper=server.createInventory(null,9);
        var e=new org.bukkit.event.inventory.InventoryMoveItemEvent(storage,ItemStack.of(Material.EMERALD),hopper,false);
        server.getPluginManager().callEvent(e);assertTrue(e.isCancelled());
        var shove=new BlockPistonExtendEvent(site(),List.of(n.block()),BlockFace.SOUTH);
        server.getPluginManager().callEvent(shove);assertTrue(shove.isCancelled());
    }
    @Test @Order(30) void markerPersistenceAndConfigWithQuickPlay() throws Exception{
        var lantern=site();lantern.setType(Material.LANTERN);
        use(friend,lantern,make("wand"),false);
        w.magic.lights.clear();w.magic.restore(lantern.getChunk());
        assertTrue(w.magic.lights.containsKey(Stations.pos(lantern)));
        use(friend,lantern,make("wand"),true);
        w.magic.restore(lantern.getChunk());
        assertFalse(w.magic.lights.containsKey(Stations.pos(lantern)));
        var path=new java.io.File(w.getDataFolder(),"config.yml").toPath();
        String original=Files.readString(path);
        var stream=OfflineTest.class.getResourceAsStream("/quick.yml");
        assertNotNull(stream);
        try(stream){
            Files.write(path,stream.readAllBytes());w.applyConfig();
            assertEquals(5,w.cfg.wheatSeconds());assertEquals(10,w.cfg.ironSeconds());
            assertEquals(2,w.cfg.cycle());assertEquals(7,w.active.size());
        }finally{Files.writeString(path,original);w.applyConfig();}
    }
}
