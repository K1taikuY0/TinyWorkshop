package cn.craftwork;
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
import org.bukkit.inventory.meta.BookMeta;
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
                fail("MISSING after "+info.getDisplayName()+" "+a.position+" "+BlockPositions.pos(a.block())+" "+a.token+" "+(a.block().getState() instanceof Barrel z?z.getPersistentDataContainer().get(NODE,PersistentDataType.STRING):"no barrel"));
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
        assertEquals(6,w.cfg.breeding().routes().size());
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
    @Test @Order(6) void minionCollectionOwnershipPauseAndResume() throws Exception{
        Block b=site();assertFalse(place(p,b,Material.BARREL,make("farmer")).isCancelled());
        var a=w.stations.find(b);assertNotNull(a);
        a.store=new Production.Stock(0,System.currentTimeMillis()-86_400_000);
        use(friend,b,air(),false);
        assertEquals(0,a.store.count());assertFalse(friend.getInventory().contains(Material.WHEAT));
        use(p,b,air(),false);
        assertTrue(p.getInventory().contains(Material.WHEAT,w.cfg.capacity()));
        assertEquals(0,a.store.count());
        use(p,b,ItemStack.of(Material.WHEAT,16),true);assertEquals(2,a.level);
        a.store=new Production.Stock(8,System.currentTimeMillis());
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
        a.store=new Production.Stock(64,System.currentTimeMillis()-8000_000);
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
        assertTrue(w.magic.lights.containsKey(BlockPositions.pos(lan)));
        use(p,lan,make("wand"),true);assertFalse(w.magic.lights.containsKey(BlockPositions.pos(lan)));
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
        var s=new Production.Stock(0,0);
        assertEquals(0,s.advance(299999,300000,64).count());
        assertEquals(1,s.advance(300000,300000,64).count());
        var full=s.advance(86_400_000,300000,64);
        assertEquals(64,full.count());
        assertEquals(0,new Production.Stock(0,full.tick()).advance(86_400_001,300000,64).count());
        assertEquals(s,s.advance(-1,30,4));
        assertEquals(2,Production.missing(8,6,9));
        assertEquals(0,Production.missing(8,11,9));
        assertEquals(1,Production.missing(8,6,1));
    }
    @Test @Order(13) void fullBagThenPartialCollectionDoesNotLoseStock(){
        Stations.Node node=w.stations.all.values().stream().filter(n->n.kind.equals("miner")).findFirst().orElseThrow();
        node.store=new Production.Stock(64,System.currentTimeMillis()-8_000_000);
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
        var map=new HashMap<String,String>();
        for(var e:w.cfg.breeding().routes())map.put(e.result(),e.field()+"+"+e.hand());
        map.put("honey","glow+KELP");
        assertThrows(IllegalArgumentException.class,()->new Breeding(map,Settings::isItem));
        assertEquals("glow:速生,丰产",Breeding.Crop.parse("glow:速生,丰产").id());
    }
    @Test @Order(26) void switchProfileKeepsPartialElapsedTime() throws Exception {
        var path=new java.io.File(w.getDataFolder(),"config.yml").toPath();
        String original=Files.readString(path);
        var a=w.stations.all.values().stream().filter(n->n.kind.equals("miner")).findFirst().orElseThrow();
        a.store=new Production.Stock(1,System.currentTimeMillis()-450_000);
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
        a.store=new Production.Stock(0,System.currentTimeMillis());
        var b=a.block();assertNotNull(b);
        assertSame(a,w.stations.find(b),"station not in world after reload "+a.position+" "+b.getType());
        assertTrue(a.mine(p));
        p.getPersistentDataContainer().remove(key("grown_leaf"));
        use(p,b,seed(new Breeding.Crop("leaf",""),1),false);
        assertEquals("wheat",a.product);
        var plant=site();place(p,plant,Material.WHEAT,seed(new Breeding.Crop("leaf","丰产"),1));grow(plant);
        use(p,plant,air(),false);assertEquals(2,find(p,"crop_leaf").getAmount());
        assertTrue(p.getPersistentDataContainer().has(key("grown_leaf")));assertEquals(0,a.store.count());
        var change=use(p,b,seed(new Breeding.Crop("leaf",""),1),false);
        assertEquals(org.bukkit.event.Event.Result.DENY,change.useInteractedBlock());assertEquals("leaf",a.product);
        assertEquals("leaf",new Stations(w).all.get(a.token).product);
        p.getInventory().clear();a.store=new Production.Stock(0,System.currentTimeMillis()-a.period(w.cfg)*3-10);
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
        assertTrue(w.magic.lights.containsKey(BlockPositions.pos(lantern)));
        use(friend,lantern,make("wand"),true);
        w.magic.restore(lantern.getChunk());
        assertFalse(w.magic.lights.containsKey(BlockPositions.pos(lantern)));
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

    static void ticks(int n){server.getScheduler().performTicks(n);}
    static List<ItemStack> guides(Player who){
        return Arrays.stream(who.getInventory().getContents()).filter(i->id(i).equals("guide")).toList();
    }
    static List<String> pages(Player who,String title){
        var meta=guides(who).stream().map(it->(BookMeta)it.getItemMeta()).filter(m->title.equals(m.getTitle())).findFirst().orElseThrow();
        assertEquals("轻工坊",meta.getAuthor());
        return meta.getPages().stream().map(s->s.replaceAll("§[0-9a-f]","")).toList();
    }
    static void full(PlayerMock who){
        for(int i=0;i<who.getInventory().getStorageContents().length;i++)who.getInventory().setItem(i,ItemStack.of(Material.DIRT,64));
    }
    static void checkSize(List<String> pages){
        for(String page:pages){
            String[] lines=page.split("\n",-1);
            assertTrue(lines.length<=13,page);
            for(String line:lines)assertTrue(line.chars().map(ch->ch==' '?4:ch<128?7:9).sum()<=110,line);
        }
    }
    @Test @Order(31) void starterGuidesAppearWithoutCommandsAndShowTheFirstGoal() throws Exception{
        var who=server.addPlayer("FirstDay");ticks(2);
        assertEquals(2,guides(who).size());
        var craft=pages(who,"工坊手册");var field=pages(who,"观微笔记");
        assertTrue(craft.getFirst().contains("小麦 × 8"));
        assertTrue(craft.getFirst().contains("木棍 × 1"));
        assertTrue(craft.getFirst().contains("5 分钟"));
        assertTrue(craft.getFirst().contains("空手右键"));
        assertTrue(field.getFirst().contains("向日葵"));
        assertTrue(field.getFirst().contains("蜜香麦种子"));
        assertTrue(field.get(1).contains("空炼药锅"));
        assertTrue(String.join("\n",craft).contains("蒸汽锤－主轴－装配机"));
        String folder=System.getProperty("tinyworkshop.preview");
        for(String title:List.of("工坊手册","观微笔记")){
            var actual=pages(who,title);checkSize(actual);
            if(folder!=null)Files.writeString(Path.of(folder,title+".txt"),String.join("\n\n-----\n\n",actual));
        }
    }
    @Test @Order(32) void reconnectAndRespawnDoNotRefillStashedBooks(){
        var who=server.addPlayer("KeepsBooks");ticks(2);
        assertEquals(2,guides(who).size());
        who.getInventory().clear();
        assertTrue(who.disconnect());assertTrue(who.reconnect());ticks(2);
        server.getPluginManager().callEvent(new PlayerRespawnEvent(who,who.getLocation(),false,false,false,PlayerRespawnEvent.RespawnReason.DEATH));ticks(2);
        assertEquals(0,guides(who).size());
        assertTrue(who.performCommand("wf books"));assertEquals(2,guides(who).size());
        var held=guides(who).getFirst();
        who.getInventory().clear();who.getInventory().setItemInOffHand(held);
        assertTrue(who.performCommand("wf books"));assertTrue(who.performCommand("wf books"));
        assertEquals(2,guides(who).size());
        assertFalse(pages(who,"工坊手册").isEmpty());assertFalse(pages(who,"观微笔记").isEmpty());
    }
    @Test @Order(33) void aFullBagDefersEachVolumeAndNeverDropsIt(){
        var who=server.addPlayer("FullBag");full(who);
        long before=world.getEntitiesByClass(Item.class).size();ticks(2);
        assertEquals(0,guides(who).size());
        assertEquals(before,world.getEntitiesByClass(Item.class).size());
        who.getInventory().setItem(17,null);ticks(41);
        assertEquals(1,guides(who).size());assertFalse(pages(who,"工坊手册").isEmpty());
        assertEquals(64,who.getInventory().getItem(16).getAmount());
        assertTrue(who.disconnect());who.getInventory().setItem(20,null);assertTrue(who.reconnect());ticks(2);
        assertEquals(2,guides(who).size());assertFalse(pages(who,"观微笔记").isEmpty());
        ticks(41);assertEquals(2,guides(who).size());
    }
    @Test @Order(34) void existingGuideIsUpdatedAndLookalikeIsUntouched(){
        var who=server.addPlayer("Returning");
        var old=ItemStack.of(Material.WRITTEN_BOOK);
        var meta=(BookMeta)old.getItemMeta();meta.setTitle("工坊手册");meta.setAuthor("轻工坊");meta.setPages("旧版");
        old.setItemMeta(meta);who.getInventory().setItem(0,old.clone());
        meta.getPersistentDataContainer().set(ID,PersistentDataType.STRING,"guide");old.setItemMeta(meta);
        who.getInventory().setItem(8,old);
        who.getPersistentDataContainer().set(key("given_books"),PersistentDataType.BYTE,(byte)1);ticks(2);
        assertEquals("旧版",((BookMeta)who.getInventory().getItem(0).getItemMeta()).getPage(1));
        assertTrue(((BookMeta)who.getInventory().getItem(8).getItemMeta()).getPage(1).contains("小麦小人"));
        assertEquals(2,guides(who).size());assertEquals(3,who.getInventory().all(Material.WRITTEN_BOOK).size());
    }
    @Test @Order(35) void onlyGuideStacksAreKeptOnDeathAndKeepInventoryIsRespected(){
        var who=server.addPlayer("KeepGuides");ticks(2);
        var src=new org.mockbukkit.mockbukkit.damage.DamageSourceMock(org.bukkit.damage.DamageType.GENERIC,who,who,who.getLocation());
        var drops=new ArrayList<>(guides(who));drops.add(ItemStack.of(Material.WRITTEN_BOOK));drops.add(ItemStack.of(Material.DIAMOND));
        var death=new PlayerDeathEvent(who,src,drops,0,net.kyori.adventure.text.Component.empty(),false);
        death.setKeepInventory(false);server.getPluginManager().callEvent(death);
        assertEquals(2,death.getItemsToKeep().size());
        assertTrue(death.getItemsToKeep().stream().allMatch(i->id(i).equals("guide")));
        assertEquals(List.of(Material.WRITTEN_BOOK,Material.DIAMOND),death.getDrops().stream().map(ItemStack::getType).toList());
        var keep=new PlayerDeathEvent(who,src,new ArrayList<>(guides(who)),0,net.kyori.adventure.text.Component.empty(),false);
        keep.setKeepInventory(true);server.getPluginManager().callEvent(keep);
        assertTrue(keep.getItemsToKeep().isEmpty());assertEquals(2,keep.getDrops().size());
    }
    @Test @Order(36) void disabledWorldWaitsAndSilentJoinStillIssuesGuides() throws Exception{
        var path=new java.io.File(w.getDataFolder(),"config.yml").toPath();
        String original=Files.readString(path);
        var trial=server.addSimpleWorld("starter");
        try{
            Files.writeString(path,original.replace("worlds: []","worlds: [starter]").replace("show-join-tip: true","show-join-tip: false"));w.applyConfig();
            var who=server.addPlayer("Traveller");ticks(2);
            assertTrue(guides(who).isEmpty());who.performCommand("wf books");assertTrue(guides(who).isEmpty());
            assertTrue(who.teleport(new Location(trial,2,70,2)));
            server.getPluginManager().callEvent(new PlayerChangedWorldEvent(who,world));ticks(2);
            assertEquals(2,guides(who).size());assertFalse(w.cfg.join());
        }finally{Files.writeString(path,original);w.applyConfig();}
    }
    @Test @Order(37) void recipeChangesAndFeatureTogglesUpdateTheActualCarriedBooks() throws Exception{
        var path=new java.io.File(w.getDataFolder(),"config.yml").toPath();
        String original=Files.readString(path);
        var who=server.addPlayer("Designer");ticks(2);
        try(var stream=OfflineTest.class.getResourceAsStream("/quick.yml")){
            String quick=new String(Objects.requireNonNull(stream).readAllBytes(),java.nio.charset.StandardCharsets.UTF_8).replace("\r\n","\n");
            Files.writeString(path,quick.replace("W: WHEAT, S: STICK","W: WHEAT, S: TORCH")
                .replace("wheat+SUNFLOWER","wheat+KELP").replace("wheat+KELP\n  leaf:","wheat+SUNFLOWER\n  leaf:")
                .replace("boss: true","boss: false"));w.applyConfig();
            var first=pages(who,"工坊手册");var other=pages(who,"观微笔记");
            checkSize(first);checkSize(other);assertEquals(2,guides(who).size());
            assertTrue(first.getFirst().contains("5 秒"));assertTrue(first.getFirst().contains("火把 × 1"));
            assertTrue(other.getFirst().contains("海带"));assertFalse(String.join("",other).contains("南瓜大王"));
        }finally{Files.writeString(path,original);w.applyConfig();}
        assertTrue(pages(who,"工坊手册").getFirst().contains("5 分钟"));
    }
    @Test @Order(38) void manualReissueWithFullInventoryRetriesOnlyTheMissingVolume(){
        var who=server.addPlayer("Reissue");ticks(2);
        var second=guides(who).getLast();full(who);who.getInventory().setItem(25,second);
        assertTrue(who.performCommand("wf books"));assertEquals(1,guides(who).size());
        who.getInventory().setItem(4,null);ticks(41);
        assertEquals(2,guides(who).size());assertEquals(second,who.getInventory().getItem(25));
        assertFalse(pages(who,"工坊手册").isEmpty());assertFalse(pages(who,"观微笔记").isEmpty());
    }

    @Test @Order(39) void allRecipesAndCropsFitBothPresetsWithoutSpilling() throws Exception{
        var path=new java.io.File(w.getDataFolder(),"config.yml").toPath();
        String original=Files.readString(path);
        try(var stream=OfflineTest.class.getResourceAsStream("/quick.yml")){
            for(String raw:List.of(original,new String(Objects.requireNonNull(stream).readAllBytes(),java.nio.charset.StandardCharsets.UTF_8))){
                Files.writeString(path,raw);
                Settings c=Settings.load(path.toFile());
                var craft=GuidePages.workshop(c);var field=GuidePages.field(c);
                assertEquals(10,craft.size());assertEquals(12,field.size());
                String joined=String.join("\n",craft)+"\n"+String.join("\n",field);
                assertFalse(joined.contains("接上页"),joined);
                for(String recipe:c.recipes().keySet())assertTrue(joined.contains(name(recipe)),recipe);
                for(var route:c.breeding().routes())assertTrue(joined.contains(name(route.result())+"种子"),route.result());
                checkSize(craft.stream().map(s->s.replaceAll("§[0-9a-f]","")).toList());
                checkSize(field.stream().map(s->s.replaceAll("§[0-9a-f]","")).toList());
            }
        }finally{Files.writeString(path,original);}
    }
    @Test @Order(40) void emptyFeatureSelectionDoesNotTeachDisabledRecipes() throws Exception{
        var path=new java.io.File(w.getDataFolder(),"config.yml").toPath();
        String original=Files.readString(path);
        try{
            Files.writeString(path,original.replace(": true",": false"));w.applyConfig();
            var who=server.addPlayer("NoModules");ticks(2);
            assertEquals(0,w.active.size());
            for(String title:List.of("工坊手册","观微笔记")){
                var actual=pages(who,title);
                assertEquals(1,actual.size());assertTrue(actual.getFirst().contains("暂未开放"));
                assertFalse(actual.getFirst().contains("/wf recipes"));
            }
        }finally{Files.writeString(path,original);w.applyConfig();}
    }

    @Test @Order(41) void oldStationsKeepOwnerProgressAndFuel(@org.junit.jupiter.api.io.TempDir Path dir) throws Exception{
        var path=dir.resolve("stations.yml");
        String position=world.getUID()+":-17:69:34";
        var id=UUID.randomUUID();
        var carried=UUID.randomUUID();
        var owner=p.getUniqueId();
        String legacy="""
            %s:
              owner: %s
              kind: hammer
              position: %s
              product: wheat
              level: 1
              stock: 0
              tick: 190001
              charge: 7
              limit: 0
            %s:
              owner: %s
              kind: farmer
              position: ''
              product: honey
              level: 4
              stock: 43
              tick: 190030
              charge: 0
              limit: 0
            """.formatted(id,owner,position,carried,owner);
        Files.writeString(path,legacy);
        var store=new StationStore(path);
        var original=store.load(0);
        assertEquals(2,original.size());
        store.save(original);
        var restored=store.load(200000);
        var hammer=restored.getFirst();var detached=restored.getLast();
        assertEquals(id.toString(),hammer.token);assertEquals(position,hammer.position);
        assertEquals(7,hammer.charge);assertEquals(owner,hammer.owner);
        assertEquals(carried.toString(),detached.token);assertEquals("honey",detached.product);
        assertEquals(4,detached.level);assertEquals(43,detached.store.count());
        assertEquals(190030,detached.store.tick());assertTrue(detached.position.isEmpty());
        var yaml=new org.bukkit.configuration.file.YamlConfiguration();yaml.load(path.toFile());
        assertEquals(Set.of("owner","kind","position","product","level","stock","tick","charge","limit"),
            Objects.requireNonNull(yaml.getConfigurationSection(id.toString())).getKeys(false));
    }
    @Test @Order(42) void badStationCoordinatesFailBeforeReplacingData(@org.junit.jupiter.api.io.TempDir Path dir) throws Exception{
        Path path=dir.resolve("stations.yml");StationStore store=new StationStore(path);
        assertTrue(store.load(500).isEmpty());
        String bad=UUID.randomUUID()+":\n  owner: "+p.getUniqueId()+"\n  kind: hammer\n  position: garbage\n";
        Files.writeString(path,bad);
        assertThrows(java.io.IOException.class,()->store.load(1000));
        assertEquals(bad,Files.readString(path));
        var one=new Stations.Node("miner",p.getUniqueId(),12);
        var two=new Stations.Node("farmer",friend.getUniqueId(),13);
        one.position=two.position=world.getUID()+":1:2:3";
        store.save(List.of(one,two));String written=Files.readString(path);
        assertThrows(java.io.IOException.class,()->store.load(33));
        assertEquals(written,Files.readString(path));
    }

    @Test @Order(43) void changingMachineInputsUpdatesBothGuideAndRealMultiBlock() throws Exception {
        Path config=w.getDataFolder().toPath().resolve("config.yml");
        String original=Files.readString(config);
        var reader=server.addPlayer("Smith");ticks(2);
        try {
            Files.writeString(config,original.replace("hammer: [IRON_INGOT]","hammer: [GOLD_INGOT, GOLD_INGOT]")
                .replace("assembler: [COPPER_INGOT, TORCH]","assembler: [REDSTONE, REDSTONE]"));
            w.applyConfig();
            var text=String.join("",pages(reader,"工坊手册")).replace("\n","");
            assertTrue(text.contains("金锭×2"),text);assertTrue(text.contains("红石粉×2"),text);
            var hammer=site();var shaft=site();var mill=site();
            assertFalse(place(p,hammer,Material.BARREL,make("hammer")).isCancelled());
            assertFalse(place(p,mill,Material.BARREL,make("assembler")).isCancelled());
            var source=w.stations.find(hammer);var target=w.stations.find(mill);
            var in=inv(hammer);var out=inv(mill);
            in.setItem(0,ItemStack.of(Material.IRON_INGOT));
            in.setItem(1,ItemStack.of(Material.CHARCOAL));
            in.setItem(2,ItemStack.of(Material.GOLD_INGOT));
            w.stations.runMachine(source,hammer);
            assertEquals(0,source.charge);assertTrue(in.contains(Material.CHARCOAL));
            assertTrue(in.contains(Material.GOLD_INGOT));assertFalse(in.contains(Material.IRON_BARS));
            in.setItem(4,ItemStack.of(Material.GOLD_INGOT));
            w.stations.runMachine(source,hammer);
            assertFalse(in.contains(Material.GOLD_INGOT));assertTrue(in.contains(Material.IRON_INGOT));
            assertTrue(in.contains(Material.IRON_BARS));assertEquals(7,source.charge);
            out.setItem(0,ItemStack.of(Material.REDSTONE,3));
            w.stations.runMachine(target,mill);
            assertEquals(7,source.charge);assertTrue(out.contains(Material.REDSTONE,3));
            assertFalse(place(p,shaft,Material.IRON_BARS,make("shaft")).isCancelled());
            w.stations.runMachine(target,mill);
            assertEquals(6,source.charge);assertEquals(1,out.getItem(0).getAmount());assertTrue(out.contains(Material.LANTERN));
            w.stations.runMachine(target,mill);
            assertEquals(6,source.charge);assertEquals(1,out.getItem(0).getAmount());
        } finally { Files.writeString(config,original);w.applyConfig(); }
    }

    @Test @Order(44) void previousConfigWithoutInputsUsesOriginalRecipes(@org.junit.jupiter.api.io.TempDir Path dir) throws Exception{
        var config=w.getDataFolder().toPath().resolve("config.yml");
        var legacy=new org.bukkit.configuration.file.YamlConfiguration();
        legacy.load(config.toFile());legacy.set("industry.inputs",null);
        var old=dir.resolve("config.yml").toFile();legacy.save(old);
        var rules=Settings.load(old).processing();
        assertEquals(Map.of("IRON_INGOT",1),rules.hammer().ingredients());
        assertEquals(Map.of("COPPER_INGOT",1,"TORCH",1),rules.assembler().ingredients());
        assertEquals(w.cfg.processing(),rules);
    }

    @Test @Order(45) void invalidInputsDoNotChangeLiveRulesOrBooks() throws Exception {
        Path config=w.getDataFolder().toPath().resolve("config.yml");
        String original=Files.readString(config);
        var reader=server.addPlayer("OldVolume");ticks(2);
        var live=w.cfg;var before=pages(reader,"工坊手册");var keys=Set.copyOf(w.active);
        try{
            for(String bad:List.of("[]","[COAL]","[CHARCOAL]","[AIR]","IRON_INGOT","[NOT_A_MATERIAL]","[1, IRON_INGOT]","[STICK, STICK, STICK, STICK, STICK]")){
                Files.writeString(config,original.replace("hammer: [IRON_INGOT]","hammer: "+bad));
                assertThrows(IllegalArgumentException.class,w::applyConfig,bad);
                assertSame(live,w.cfg);assertEquals(before,pages(reader,"工坊手册"));assertEquals(keys,w.active);
            }
        } finally {Files.writeString(config,original);}
    }

    @Test @Order(46) void blockedOutputLeavesFuelAndIronExactlyWhereTheyWere(){
        var block=site();place(p,block,Material.BARREL,make("hammer"));
        var hammer=w.stations.find(block);
        var storage=inv(block);
        for(int i=0;i<storage.getSize();i++)storage.setItem(i,ItemStack.of(Material.DIRT,64));
        storage.setItem(0,ItemStack.of(Material.COAL,3));
        storage.setItem(1,ItemStack.of(Material.IRON_INGOT,2));
        w.stations.runMachine(hammer,block);
        assertEquals(0,hammer.charge);
        assertEquals(3,storage.getItem(0).getAmount());assertEquals(2,storage.getItem(1).getAmount());
        storage.setItem(2,null);
        w.stations.runMachine(hammer,block);
        assertEquals(7,hammer.charge);assertTrue(storage.contains(Material.IRON_BARS));
        assertEquals(2,storage.getItem(0).getAmount());assertEquals(1,storage.getItem(1).getAmount());
    }
}
