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

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class OfflineTest {
    public static IndustryPlugin industry;
    public static FarmPlugin farm;
    public static MagicPlugin magic;
    public static AdventurePlugin adventure;
    public static GuidePlugin guide;
    public static long timer(){return w.timer;}
    public static int active(){return w.active.size();}
    public static void reload() throws Exception {w.applyConfig();}
    static <T extends WorkshopModule> T loadPart(Class<T> c) throws Exception {
        var actual=Path.of(c.getProtectionDomain().getCodeSource().getLocation().toURI());
        assertEquals(Path.of(System.getProperty("tinyworkshop.jars")).toAbsolutePath(),actual.getParent());
        try(var zip=new java.util.zip.ZipFile(actual.toFile());var in=zip.getInputStream(zip.getEntry("plugin.yml"))){
            var plugin=MockBukkit.loadWith(c,in);
            assertTrue(plugin.isEnabled(),c.getName());
            return plugin;
        }
    }
    public static ServerMock server;
    public static WorldMock world;
    public static Workshop w;
    public static PlayerMock p,friend;
    static int x=1;
    public static Block site(){return world.getBlockAt(x++,70,2);}
    public static PlayerInteractEvent use(PlayerMock who,Block b,ItemStack item,boolean sneak){
        who.getInventory().setItemInMainHand(item);who.setSneaking(sneak);
        var e=new PlayerInteractEvent(who,b==null?Action.RIGHT_CLICK_AIR:Action.RIGHT_CLICK_BLOCK,item,b,BlockFace.UP,EquipmentSlot.HAND);
        server.getPluginManager().callEvent(e);return e;
    }
    public static BlockPlaceEvent place(PlayerMock who,Block b,Material type,ItemStack item){
        var old=b.getState();b.setType(type,false);
        var event=new BlockPlaceEvent(b,old,b.getRelative(BlockFace.DOWN),item,who,true,EquipmentSlot.HAND);
        server.getPluginManager().callEvent(event);
        if(event.isCancelled())b.setType(old.getType(),false);
        return event;
    }
    public static void grow(Block b){
        Ageable d=(Ageable)b.getBlockData();d.setAge(d.getMaximumAge());b.setBlockData(d,false);
    }
    public static ItemStack find(Player who,String prefix){
        return Arrays.stream(who.getInventory().getStorageContents()).filter(i->id(i).startsWith(prefix)).findFirst().orElseThrow(()->new AssertionError("Missing "+prefix));
    }
    public static Inventory inv(Block b){return ((Barrel)b.getState()).getInventory();}
    public static ItemStack air(){return ItemStack.empty();}
    @BeforeAll static void start() throws Exception{
        server=MockBukkit.mock();
        world=server.addSimpleWorld("lab");
        w=MockBukkit.load(Workshop.class);
        assertTrue(w.isEnabled());
        assertEquals(0,active());
        guide=loadPart(GuidePlugin.class);
        farm=loadPart(FarmPlugin.class);
        magic=loadPart(MagicPlugin.class);
        industry=loadPart(IndustryPlugin.class);
        adventure=loadPart(AdventurePlugin.class);
        p=server.addPlayer("Seeder");friend=server.addPlayer("Neighbor");
        p.setOp(false);friend.setOp(false);
    }
    @AfterAll static void stop(){MockBukkit.unmock();}
    @AfterEach void inspectStations(TestInfo info){IndustryCases.inspectStations(info);}
    @BeforeEach void clear(){p.getInventory().clear();friend.getInventory().clear();p.setSneaking(false);friend.setSneaking(false);}
    @Test @Order(1) void loadedRecipesAndRealJar(){
        assertTrue(Workshop.tagged(new ItemStack[]{make("wand"),null}));
        assertFalse(Workshop.tagged(new ItemStack[]{ItemStack.of(Material.WHEAT),null}));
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
    @Test @Order(2) void guideKitPermissionsAndCompass(){
        for(String sub:List.of(""," farm"," helpers"," industry"," magic"," recipes"," boss"," books"))assertTrue(p.performCommand("wf"+sub));
        assertEquals(1,guides(p).size());assertFalse(p.getInventory().contains(Material.WRITTEN_BOOK));
        assertTrue(p.performCommand("wf books"));
        assertEquals(1,guides(p).size());assertFalse(p.getInventory().contains(Material.WRITTEN_BOOK));
        p.closeInventory();assertTrue(p.performCommand("wf kit"));
        assertFalse(p.getInventory().contains(Material.BARREL));
        p.setOp(true);
        try{p.performCommand("wf kit");assertNotNull(find(p,"farmer"));assertNotNull(find(p,"wand"));}
        finally{p.setOp(false);}
    }
    @Test @Order(3) void cropFarmAndCook(){ FarmCases.cropFarmAndCook(); }
    @Test @Order(4) void wrongOrImmatureCrossKeepsBoth(){ FarmCases.wrongOrImmatureCrossKeepsBoth(); }
    @Test @Order(5) void allConfiguredCrossesWithDirection(){ FarmCases.allConfiguredCrossesWithDirection(); }
    @Test @Order(6) void minionCollectionOwnershipPauseAndResume() throws Exception{ IndustryCases.minionCollectionOwnershipPauseAndResume(); }
    @Test @Order(7) void shiftDeniedByPermissionAndFullStore(){ IndustryCases.shiftDeniedByPermissionAndFullStore(); }
    @Test @Order(8) void factoryAndRestock(){ IndustryCases.factoryAndRestock(); }
    @Test @Order(9) void stallAtomicSingleItem(){
        Block b=site();place(p,b,Material.BARREL,make("stall"));
        inv(b).setItem(0,produce("glow",4));
        use(friend,b,ItemStack.of(Material.EMERALD,2),false);assertEquals(4,inv(b).getItem(0).getAmount());
        use(friend,b,ItemStack.of(Material.EMERALD,2),true);assertEquals(3,inv(b).getItem(0).getAmount());
        assertEquals(1,find(friend,"crop_glow").getAmount());
        assertEquals(1,friend.getInventory().getItemInMainHand().getAmount());
        assertTrue(inv(b).contains(Material.EMERALD,1));
    }
    @Test @Order(10) void wandAndTaggedItems(){ MagicCases.wandAndTaggedItems(); }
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
    @Test @Order(13) void fullBagThenPartialCollectionDoesNotLoseStock(){ IndustryCases.fullBagThenPartialCollectionDoesNotLoseStock(); }
    public static Inventory invWithFullSlots(){
        var inventory=server.createInventory(null,9);
        for(int i=0;i<9;i++)inventory.setItem(i,ItemStack.of(Material.STONE,64));
        return inventory;
    }
    @Test @Order(14) void ownerAndGuestAccessToMachine(){ IndustryCases.ownerAndGuestAccessToMachine(); }
    @Test @Order(15) void noFreeProductionWithNoFuelOrForgedShaft(){ IndustryCases.noFreeProductionWithNoFuelOrForgedShaft(); }
    @Test @Order(16) void cookingAndEatingEffects(){ FarmCases.cookingAndEatingEffects(); }
    @Test @Order(17) void pigInheritance(){ FarmCases.pigInheritance(); }
    @Test @Order(18) void schedulerAndMinionVisuals(){ IndustryCases.schedulerAndMinionVisuals(); }
    @Test @Order(19) void bossStartStopAndFirstVictory(){ AdventureCases.bossStartStopAndFirstVictory(); }
    @Test @Order(20) void disabledWorldAndCancelledInteraction(){ FarmCases.disabledWorldAndCancelledInteraction(); }
    @Test @Order(21) void mineBonusAndUpgradePreserveDamage() throws Exception{ AdventureCases.mineBonusAndUpgradePreserveDamage(); }
    @Test @Order(22) void adminGateRoundTripAndUnsafeDestination(){ AdventureCases.adminGateRoundTripAndUnsafeDestination(); }
    @Test @Order(23) void creativeCopiedHelperCannotDuplicateLiveRecord(){ IndustryCases.creativeCopiedHelperCannotDuplicateLiveRecord(); }
    @Test @Order(24) void rightClickAirAndNoOrdinaryCropHijack(){ FarmCases.rightClickAirAndNoOrdinaryCropHijack(); }
    @Test @Order(25) void recipeGraphRejectsMissingInputsAndCycles(){
        var map=new HashMap<String,String>();
        for(var e:w.cfg.breeding().routes())map.put(e.result(),e.field()+"+"+e.hand());
        map.put("honey","glow+KELP");
        assertThrows(IllegalArgumentException.class,()->new Breeding(map,Settings::isItem));
        assertEquals("glow:速生,丰产",Breeding.Crop.parse("glow:速生,丰产").id());
    }
    @Test @Order(26) void switchProfileKeepsPartialElapsedTime() throws Exception { IndustryCases.switchProfileKeepsPartialElapsedTime(); }
    @Test @Order(27) void harvestThenSwitchMinionAndPersist() throws Exception { IndustryCases.harvestThenSwitchMinionAndPersist(); }
    @Test @Order(28) void achievementCrownCanBeEquippedAndTakenBackOnlyOnce(){
        p.getPersistentDataContainer().remove(TROPHY);use(p,null,make("crown"),true);
        assertTrue(p.getPersistentDataContainer().has(TROPHY));
        p.performCommand("wf crown");p.performCommand("wf crown");
        assertFalse(p.getPersistentDataContainer().has(TROPHY));
        assertEquals(1,find(p,"crown").getAmount());
    }
    @Test @Order(29) void hopperAndPistonCannotPullStation(){ IndustryCases.hopperAndPistonCannotPullStation(); }
    @Test @Order(30) void markerPersistenceAndConfigWithQuickPlay() throws Exception{ MagicCases.markerPersistenceAndConfigWithQuickPlay(); }

    public static void ticks(int n){server.getScheduler().performTicks(n);}
    public static void full(PlayerMock who){
        for(int i=0;i<who.getInventory().getStorageContents().length;i++)who.getInventory().setItem(i,ItemStack.of(Material.DIRT,64));
    }
    public static List<ItemStack> guides(Player who){
        return Arrays.stream(who.getInventory().getContents()).filter(i->id(i).equals("compass")).toList();
    }
    public static Inventory top(Player who){
        Inventory top=who.getOpenInventory().getTopInventory();
        assertInstanceOf(Screen.class,top.getHolder());
        return top;
    }
    public static InventoryClickEvent press(PlayerMock who,int slot,ClickType type){
        var e=new InventoryClickEvent(who.getOpenInventory(),InventoryType.SlotType.CONTAINER,slot,type,InventoryAction.PICKUP_ALL);
        server.getPluginManager().callEvent(e);
        assertTrue(e.isCancelled());
        return e;
    }
    public static void click(PlayerMock who,int slot){press(who,slot,ClickType.LEFT);ticks(1);}
    public static String label(ItemStack stack){
        if(stack==null)return "";
        var m=stack.getItemMeta();
        var out=net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText();
        String s=m.hasItemName()?out.serialize(m.itemName()):"";
        if(m.hasLore())for(var line:m.lore())s+=" "+out.serialize(line);
        return s;
    }
    public static String displayed(Player who){
        return Arrays.stream(top(who).getContents()).map(OfflineTest::label).reduce("",String::concat);
    }
    @Test @Order(31) void starterCompassImmediatelyOpensPersonalHome(){
        var who=server.addPlayer("NewHere");ticks(2);
        assertEquals(1,guides(who).size());assertTrue(who.getInventory().all(Material.WRITTEN_BOOK).isEmpty());
        use(who,null,guides(who).getFirst(),false);
        assertEquals(54,top(who).getSize());
        assertTrue(displayed(who).contains("小人  制作"));assertEquals(6,Arrays.stream(top(who).getContents()).filter(i->i!=null&&!i.getType().isAir()&&i.getType()!=Material.CYAN_STAINED_GLASS_PANE&&i.getType()!=Material.BARRIER).count());
        assertTrue(displayed(who).contains("领取开局材料"));
        assertEquals(38,guide.paths.steps().size());
        click(who,4);assertTrue(displayed(who).contains("确认领取"));
        press(who,31,ClickType.LEFT);press(who,31,ClickType.LEFT);ticks(1);
        assertTrue(guide.orders.started(who));assertFalse(guide.orders.start(who));
        assertTrue(who.getInventory().contains(Material.WHEAT,8));assertFalse(who.getInventory().contains(Material.WHEAT,9));
        assertFalse(displayed(who).contains("领取开局材料"));
    }
    @Test @Order(32) void reconnectAndRespawnDoNotRefillStashedCompass(){
        var who=server.addPlayer("KeepsBooks");ticks(2);
        assertEquals(1,guides(who).size());
        who.getInventory().clear();
        assertTrue(who.disconnect());assertTrue(who.reconnect());ticks(2);
        server.getPluginManager().callEvent(new PlayerRespawnEvent(who,who.getLocation(),false,false,false,PlayerRespawnEvent.RespawnReason.DEATH));ticks(2);
        assertEquals(0,guides(who).size());
        assertTrue(who.performCommand("wf books"));assertEquals(1,guides(who).size());
        var held=guides(who).getFirst();
        who.getInventory().clear();who.getInventory().setItemInOffHand(held);
        assertTrue(who.performCommand("wf books"));assertTrue(who.performCommand("wf books"));
        assertEquals(1,guides(who).size());
    }
    @Test @Order(33) void aFullBagDefersTheCompassAndNeverDropsIt(){
        var who=server.addPlayer("FullBag");full(who);
        long before=world.getEntitiesByClass(Item.class).size();ticks(2);
        assertEquals(0,guides(who).size());
        assertEquals(before,world.getEntitiesByClass(Item.class).size());
        who.getInventory().setItem(17,null);ticks(41);
        assertEquals(1,guides(who).size());
        assertEquals(64,who.getInventory().getItem(16).getAmount());
        assertTrue(who.disconnect());who.getInventory().setItem(20,null);assertTrue(who.reconnect());ticks(2);
        assertEquals(1,guides(who).size());
        ticks(41);assertEquals(1,guides(who).size());
    }
    @Test @Order(34) void migrateOnlyTaggedLegacyBooksIncludingFullBag(){
        var who=server.addPlayer("LegacyReader");full(who);
        var plain=ItemStack.of(Material.WRITTEN_BOOK);
        plain.editMeta(m->m.itemName(net.kyori.adventure.text.Component.text("工坊手册")));
        who.getInventory().setItem(2,plain);
        who.getInventory().setItem(3,tag(Material.WRITTEN_BOOK,"guide",1,"工坊手册",List.of()));
        who.getInventory().setItem(7,tag(Material.WRITTEN_BOOK,"guide",1,"观微笔记",List.of()));ticks(2);
        assertEquals(1,guides(who).size());assertEquals("compass",id(who.getInventory().getItem(3)));
        assertTrue(plain.isSimilar(who.getInventory().getItem(2)));
        assertEquals(1,who.getInventory().all(Material.WRITTEN_BOOK).size());
        use(who,null,tag(Material.WRITTEN_BOOK,"guide",1,"旧版",List.of()),false);
        assertTrue(displayed(who).contains("领取开局材料"));ticks(2);
        assertEquals(1,guides(who).size());
    }
    @Test @Order(35) void onlyWorkshopCompassesAreKeptOnDeathAndKeepInventoryIsRespected(){
        var who=server.addPlayer("KeepGuides");ticks(2);
        var src=new org.mockbukkit.mockbukkit.damage.DamageSourceMock(org.bukkit.damage.DamageType.GENERIC,who,who,who.getLocation());
        var drops=new ArrayList<>(guides(who));drops.add(ItemStack.of(Material.WRITTEN_BOOK));drops.add(ItemStack.of(Material.DIAMOND));
        var death=new PlayerDeathEvent(who,src,drops,0,net.kyori.adventure.text.Component.empty(),false);
        death.setKeepInventory(false);server.getPluginManager().callEvent(death);
        assertEquals(1,death.getItemsToKeep().size());
        assertTrue(death.getItemsToKeep().stream().allMatch(i->id(i).equals("compass")));
        assertEquals(List.of(Material.WRITTEN_BOOK,Material.DIAMOND),death.getDrops().stream().map(ItemStack::getType).toList());
        var keep=new PlayerDeathEvent(who,src,new ArrayList<>(guides(who)),0,net.kyori.adventure.text.Component.empty(),false);
        keep.setKeepInventory(true);server.getPluginManager().callEvent(keep);
        assertTrue(keep.getItemsToKeep().isEmpty());assertEquals(1,keep.getDrops().size());
    }
    @Test @Order(36) void disabledWorldWaitsAndSilentJoinStillIssuesCompass() throws Exception{
        var path=new java.io.File(w.getDataFolder(),"config.yml").toPath();
        String original=Files.readString(path);
        var trial=server.addSimpleWorld("starter");
        try{
            Files.writeString(path,original.replace("worlds: []","worlds: [starter]").replace("show-join-tip: true","show-join-tip: false"));w.applyConfig();
            var who=server.addPlayer("Traveller");ticks(2);
            assertTrue(guides(who).isEmpty());who.performCommand("wf books");assertTrue(guides(who).isEmpty());
            assertTrue(who.teleport(new Location(trial,2,70,2)));
            server.getPluginManager().callEvent(new PlayerChangedWorldEvent(who,world));ticks(2);
            assertEquals(1,guides(who).size());assertFalse(w.cfg.join());
        }finally{Files.writeString(path,original);w.applyConfig();}
    }
    @Test @Order(37) void recipesReflectInventoryAndLiveConfiguration() throws Exception{
        var path=w.getDataFolder().toPath().resolve("config.yml");String original=Files.readString(path);
        var who=server.addPlayer("RecipeReader");ticks(2);
        who.getInventory().setItem(9,ItemStack.of(Material.WHEAT,3));
        who.getInventory().setItem(10,produce("honey",8));
        who.performCommand("wf recipes");click(who,19);
        assertEquals(Material.STICK,top(who).getItem(20).getType());
        assertTrue(displayed(who).contains("缺 5 · 小麦"));
        try{
            Files.writeString(path,original.replace("W: WHEAT, S: STICK","W: DIAMOND, S: STICK"));w.applyConfig();
            who.performCommand("wf recipes");click(who,19);assertEquals(Material.DIAMOND,top(who).getItem(10).getType());
            assertTrue(displayed(who).contains("缺 8"));
        }finally{Files.writeString(path,original);w.applyConfig();}
    }
    @Test @Order(38) void manualReissueWithFullInventoryOnlyRetriesOnce(){
        var who=server.addPlayer("MoreSpace");ticks(2);full(who);
        who.performCommand("wf compass");who.performCommand("wf compass");ticks(42);assertTrue(guides(who).isEmpty());
        who.getInventory().setItem(17,null);ticks(41);
        assertEquals(1,guides(who).size());assertEquals("compass",id(who.getInventory().getItem(17)));
        who.performCommand("wf compass");ticks(41);assertEquals(1,guides(who).size());
    }
    @Test @Order(39) void allRecipeButtonsAndBreedingDetailOpen(){
        var who=server.addPlayer("PanelReader");ticks(2);who.performCommand("wf recipes");
        for(int slot=19;slot<=25;slot++){
            assertNotNull(top(who).getItem(slot));click(who,slot);
            assertTrue(displayed(who).contains("左图摆放"));click(who,45);
        }
        who.performCommand("wf crops");
        for(int slot:new int[]{11,13,15,29,31,33}){
            click(who,slot);assertTrue(displayed(who).contains("炼药锅"));click(who,45);
        }
        who.performCommand("wf magic");click(who,23);
        assertEquals(Material.CAMPFIRE,top(who).getItem(22).getType());
        assertEquals(4,top(who).all(Material.LANTERN).size());
    }
    @Test @Order(40) void disabledLanesAndRecipesDisappear() throws Exception {
        var path=w.getDataFolder().toPath().resolve("config.yml");String original=Files.readString(path);
        try{
            Files.writeString(path,original.replace(": true",": false"));w.applyConfig();
            var who=server.addPlayer("NoModules");ticks(2);who.performCommand("wf");
            assertEquals(0,w.active.size());assertTrue(guide.paths.steps().isEmpty());
            assertNull(top(who).getItem(28));assertNull(top(who).getItem(11));
            assertFalse(displayed(who).contains("首领与战利品"));
            assertTrue(guide.orders.today().getLast().crop().isEmpty());
        }finally{Files.writeString(path,original);w.applyConfig();}
    }
    @Test @Order(41) void oldStationsKeepOwnerProgressAndFuel(@org.junit.jupiter.api.io.TempDir Path dir) throws Exception{ IndustryCases.oldStationsKeepOwnerProgressAndFuel(dir); }
    @Test @Order(42) void badStationCoordinatesFailBeforeReplacingData(@org.junit.jupiter.api.io.TempDir Path dir) throws Exception{ IndustryCases.badStationCoordinatesFailBeforeReplacingData(dir); }

    @Test @Order(43) void changingMachineInputsUpdatesBothGuideAndRealMultiBlock() throws Exception { IndustryCases.changingMachineInputsUpdatesBothGuideAndRealMultiBlock(); }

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

    @Test @Order(45) void invalidInputsDoNotChangeLiveRulesOrPanel() throws Exception {
        Path config=w.getDataFolder().toPath().resolve("config.yml");
        String original=Files.readString(config);
        var reader=server.addPlayer("OldVolume");ticks(2);
        var live=w.cfg;reader.performCommand("wf industry");click(reader,19);var before=displayed(reader);var keys=Set.copyOf(w.active);
        try{
            for(String bad:List.of("[]","[COAL]","[CHARCOAL]","[AIR]","IRON_INGOT","[NOT_A_MATERIAL]","[1, IRON_INGOT]","[STICK, STICK, STICK, STICK, STICK]")){
                Files.writeString(config,original.replace("hammer: [IRON_INGOT]","hammer: "+bad));
                assertThrows(IllegalArgumentException.class,w::applyConfig,bad);
                assertSame(live,w.cfg);assertEquals(before,displayed(reader));assertEquals(keys,w.active);
            }
        } finally {Files.writeString(config,original);}
    }

    @Test @Order(46) void blockedOutputLeavesFuelAndIronExactlyWhereTheyWere(){ IndustryCases.blockedOutputLeavesFuelAndIronExactlyWhereTheyWere(); }
    @Test @Order(47) void ordersHavePreviewAndNoDoubleSpend(){
        var who=server.addPlayer("Courier");ticks(2);who.setGameMode(GameMode.SURVIVAL);
        var a=guide.orders.today().getFirst();
        who.getInventory().setItem(9,ItemStack.of(Material.WHEAT,a.amount()*2));
        who.performCommand("wf orders");click(who,20);
        assertTrue(displayed(who).contains("确认交货"));assertFalse(a.delivered(who));
        click(who,30);assertEquals(a.amount()*2,who.getInventory().getItem(9).getAmount());
        click(who,20);press(who,32,ClickType.LEFT);press(who,32,ClickType.RIGHT);ticks(1);
        assertTrue(a.delivered(who));assertEquals(a.amount(),who.getInventory().getItem(9).getAmount());
        assertTrue(who.getInventory().contains(Material.EMERALD,a.pay()));
        assertFalse(guide.orders.submit(who,a));
        assertEquals(2,guide.orders.remaining(who));
    }
    @Test @Order(48) void fullStorageAndWrongMaterialAreNeverDebited(){
        var who=server.addPlayer("NoRoom");ticks(2);full(who);
        assertFalse(guide.orders.start(who));assertFalse(guide.orders.started(who));
        var a=guide.orders.today().getFirst();
        who.getInventory().setItem(12,produce("honey",64));
        assertFalse(guide.orders.submit(who,a));assertFalse(a.delivered(who));
        who.getInventory().setItem(12,ItemStack.of(Material.WHEAT,64));
        assertFalse(guide.orders.submit(who,a));assertEquals(64,who.getInventory().getItem(12).getAmount());
        who.getInventory().setItem(12,ItemStack.of(Material.WHEAT,a.amount()));
        assertTrue(guide.orders.submit(who,a));
        assertEquals(Material.EMERALD,who.getInventory().getItem(12).getType());
    }
    @Test @Order(49) void dayChangeRejectsStaleOrdersAndUsesLocalMidnight(){
        var who=server.addPlayer("Midnight");ticks(2);var tz=java.time.ZoneId.of("Asia/Shanghai");
        var before=new Orders(w,guide.paths,java.time.Clock.fixed(java.time.Instant.parse("2027-01-01T15:59:59Z"),tz));
        var after=new Orders(w,guide.paths,java.time.Clock.fixed(java.time.Instant.parse("2027-01-01T16:00:00Z"),tz));
        var expired=before.today().getFirst();
        who.getInventory().setItem(4,ItemStack.of(Material.WHEAT,64));
        assertFalse(after.submit(who,expired));assertEquals(64,who.getInventory().getItem(4).getAmount());
        assertTrue(before.submit(who,expired));assertTrue(after.submit(who,after.today().getFirst()));
        assertFalse(before.submit(who,expired));assertEquals(2,after.remaining(who));
        var harvest=after.today().getLast();who.getInventory().setItem(2,produce(harvest.crop(),harvest.amount()));
        assertTrue(after.submit(who,harvest));assertTrue(harvest.delivered(who));
        assertFalse(harvest.delivered(p));
    }
    @Test @Order(50) void clicksCannotMoveIconsOrRunAfterClosing(){
        var who=server.addPlayer("Observer");ticks(2);
        who.performCommand("wf start");
        for(var kind:List.of(ClickType.SHIFT_LEFT,ClickType.NUMBER_KEY,ClickType.DROP,ClickType.DOUBLE_CLICK,ClickType.MIDDLE,ClickType.SWAP_OFFHAND))
            press(who,31,kind);
        press(who,57,ClickType.LEFT);
        var drag=new InventoryDragEvent(who.getOpenInventory(),null,ItemStack.of(Material.STONE),false,Map.of(31,ItemStack.of(Material.STONE)));
        server.getPluginManager().callEvent(drag);assertTrue(drag.isCancelled());ticks(2);
        assertFalse(guide.orders.started(who));
        press(who,31,ClickType.LEFT);who.closeInventory();ticks(2);assertFalse(guide.orders.started(who));
        who.setGameMode(GameMode.CREATIVE);assertFalse(guide.orders.start(who));
        who.setGameMode(GameMode.SURVIVAL);assertTrue(guide.orders.start(who));assertFalse(guide.orders.start(who));
    }
    @Test @Order(51) void goalsArePersonalTrackableAndRewardedOnlyOnce(){
        var who=server.addPlayer("Explorer");ticks(2);
        who.performCommand("wf magic");click(who,40);click(who,20);click(who,31);
        assertEquals("glow",guide.paths.next(who).id());
        use(who,null,make("wand"),false);assertTrue(w.done(who,"glow"));
        assertNotEquals("glow",guide.paths.next(who).id());
        w.achieve(who,"mark");w.achieve(who,"helper");w.achieve(who,"helper");
        assertEquals(3,guide.paths.completed(who));who.performCommand("wf awards");
        click(who,20);assertTrue(who.getInventory().contains(Material.BELL,1));
        assertFalse(guide.orders.award(who,Orders.PRIZES.getFirst()));
        assertFalse(who.getInventory().contains(Material.BELL,2));
        assertFalse(guide.orders.award(who,Orders.PRIZES.getLast()));
    }
    @Test @Order(52) void liveCompassCanInspectCollectUpgradeAndReturn(){IndustryCases.stationPanel();}
    @Test @Order(53) void rangeAndStalePanelFailClosed(){IndustryCases.stalePanel();}
    @Test @Order(54) void anUpdatedOfferMustBeConfirmedAgain(){IndustryCases.marketPanel();}
    @Test @Order(55) void wardNeedsFourMarkedLightsAndOnlyBuffsNearPlayers(){MagicCases.ward();}
    @Test @Order(56) void forgeWarnsAndExposesBeforePayingEachFighter(){AdventureCases.forge();}
    @Test @Order(57) void tideStunNeedsBellRangeAndHasACooldown(){AdventureCases.tide();}
    @Test @Order(58) void brokenShrineEndsWithoutGivingLoot(){AdventureCases.dismiss();}
    @Test @Order(59) void areaRelicsAreReusableWithPerPlayerCooldown(){
        var a=server.addPlayer("RelicUser");var b=server.addPlayer("RelicFriend");ticks(2);
        b.teleport(a.getLocation());
        use(a,null,make("shell"),false);
        assertTrue(a.hasPotionEffect(PotionEffectType.WATER_BREATHING));assertTrue(b.hasPotionEffect(PotionEffectType.NIGHT_VISION));
        b.removePotionEffect(PotionEffectType.NIGHT_VISION);use(a,null,make("shell"),false);
        assertFalse(b.hasPotionEffect(PotionEffectType.NIGHT_VISION));assertEquals("shell",id(a.getInventory().getItemInMainHand()));
        use(a,null,make("ember"),false);assertTrue(b.hasPotionEffect(PotionEffectType.HASTE));
    }
    @Test @Order(60) void customModelsAreOptInAndReloadFailureKeepsLastRules() throws Exception{
        var path=w.getDataFolder().toPath().resolve("art.yml");var old=Files.readString(path);
        try{
            assertFalse(GuidePlugin.compass().getItemMeta().hasItemModel());
            Files.writeString(path,"compass: tinyworkshop:items/compass\nmenu_home: tinyworkshop:ui/home\n");w.applyConfig();
            assertEquals("tinyworkshop:items/compass",GuidePlugin.compass().getItemMeta().getItemModel().toString());
            p.performCommand("wf recipes");
            assertEquals("tinyworkshop:ui/home",top(p).getItem(49).getItemMeta().getItemModel().toString());
            var prev=w.cfg;Files.writeString(path,"compass: 'Broken Model!'\n");
            assertThrows(IllegalArgumentException.class,w::applyConfig);assertSame(prev,w.cfg);
            assertTrue(GuidePlugin.compass().getItemMeta().hasItemModel());
        }finally{Files.writeString(path,old);w.applyConfig();}
    }

    @Test @Order(61) void compassReadsFieldAndLetsPlayerCookFromStorage(){
        var who=server.addPlayer("Kitchen");ticks(2);var patch=site();patch.setType(Material.WHEAT);grow(patch);
        who.teleport(patch.getLocation());use(who,patch,GuidePlugin.compass(),false);
        assertTrue(displayed(who).contains("已成熟"));assertTrue(displayed(who).contains("向日葵"));
        click(who,40);assertTrue(displayed(who).contains("浮标麦"));assertTrue(displayed(who).contains("萤叶稻"));
        var pot=site();pot.setType(Material.CAULDRON);who.getInventory().setItem(15,produce("honey",3));
        use(who,pot,GuidePlugin.compass(),false);assertTrue(displayed(who).contains("蜜香餐包"));
        press(who,11,ClickType.LEFT);press(who,11,ClickType.LEFT);ticks(1);
        assertEquals(2,find(who,"meal_honey").getAmount());assertEquals(2,find(who,"crop_honey").getAmount());
        assertTrue(w.done(who,"cook"));pot.setType(Material.WATER_CAULDRON);click(who,11);
        assertEquals(2,find(who,"crop_honey").getAmount());
        var table=site();table.setType(Material.CRAFTING_TABLE);
        use(who,table,GuidePlugin.compass(),false);assertTrue(displayed(who).contains("九宫格"));
    }
    @Test @Order(62) void structurePanelsShowActualBlocksAndBossPreviewDoesNotSummon(){
        var who=server.addPlayer("Builder");ticks(2);
        var fire=world.getBlockAt(214,70,192);fire.getChunk().load();fire.setType(Material.CAMPFIRE);
        who.teleport(fire.getLocation());var light=fire.getRelative(0,0,2);light.setType(Material.LANTERN);
        use(who,fire,GuidePlugin.compass(),false);assertTrue(label(top(who).getItem(20)).contains("西 · 缺灯笼"));
        assertTrue(label(top(who).getItem(40)).contains("南 · 需要标记"));
        use(who,light,make("wand"),false);use(who,fire,GuidePlugin.compass(),false);
        assertTrue(label(top(who).getItem(40)).contains("南 · 已标记"));
        fire.setType(Material.BLAST_FURNACE);fire.getRelative(0,-1,0).setType(Material.COPPER_BLOCK);
        use(who,fire,GuidePlugin.compass(),false);
        assertTrue(displayed(who).contains("炉心火种"));assertTrue(displayed(who).contains("煤炭"));
        click(who,24);assertTrue(displayed(who).contains("南瓜大王"));assertTrue(displayed(who).contains("回声潜王"));
    }
    @Test @Order(63) void compassOnPigShowsBothTraitsWithoutChangingTheAnimal(){
        var who=server.addPlayer("Pigkeeper");ticks(2);var pig=world.spawn(who.getLocation(),Pig.class);
        pig.getPersistentDataContainer().set(TRAIT,PersistentDataType.STRING,"寻菌、随铃");
        who.getInventory().setItemInMainHand(GuidePlugin.compass());
        var e=new PlayerInteractEntityEvent(who,pig,EquipmentSlot.HAND);server.getPluginManager().callEvent(e);
        assertTrue(e.isCancelled());assertTrue(displayed(who).contains("双特长"));
        assertTrue(displayed(who).contains("寻菌、随铃"));pig.remove();
    }
    @Test @Order(64) void stationMachinesOpenActualOwnerBarrelAndDisplayMissingInputs(){
        var owner=server.addPlayer("Machines");ticks(2);
        var b=world.getBlockAt(216,70,194);b.getChunk().load();owner.teleport(b.getLocation());
        assertFalse(place(owner,b,Material.BARREL,make("hammer")).isCancelled());
        use(owner,b,GuidePlugin.compass(),false);assertTrue(displayed(owner).contains("铁锭"));
        inv(b).setItem(0,ItemStack.of(Material.IRON_INGOT));click(owner,4);assertTrue(displayed(owner).contains("缺煤"));
        inv(b).setItem(1,ItemStack.of(Material.COAL));click(owner,4);
        assertTrue(displayed(owner).contains("就绪"));assertTrue(inv(b).contains(Material.COAL));
        click(owner,22);assertEquals(InventoryType.BARREL,owner.getOpenInventory().getTopInventory().getType());
        owner.closeInventory();
    }
    @Test @Order(65) void snapshotTheActualChestScreens() throws Exception{MenuSamples.capture();}
    @Test @Order(999) void optionalLeavesCanBeRemovedWithoutOpeningOtherPlayersStorage(){
        var who=server.addPlayer("Standalone");ticks(2);
        var b=world.getBlockAt(220,70,194);b.getChunk().load();who.teleport(b.getLocation());
        place(who,b,Material.BARREL,make("hammer"));inv(b).setItem(0,ItemStack.of(Material.GOLD_INGOT));
        var pm=server.getPluginManager();pm.disablePlugin(magic);
        assertTrue(w.on("farm"));assertFalse(w.on("magic"));assertEquals(6,active());
        assertNull(server.getRecipe(key("wand")));who.performCommand("wf");
        assertFalse(displayed(who).contains("魔法  灯阵"));
        pm.disablePlugin(industry);assertEquals(0,active());assertTrue(w.sites().isEmpty());
        var breaking=new BlockBreakEvent(b,friend);pm.callEvent(breaking);assertTrue(breaking.isCancelled());
        assertTrue(inv(b).contains(Material.GOLD_INGOT));who.performCommand("wf");
        assertFalse(displayed(who).contains("小人  制作"));
        pm.disablePlugin(guide);assertTrue(w.panel().isEmpty());
        assertTrue(who.performCommand("wf farm"));assertTrue(who.performCommand("wf status"));
        assertFalse(use(who,null,make("wand"),false).useItemInHand()==org.bukkit.event.Event.Result.ALLOW);
        pm.disablePlugin(farm);pm.disablePlugin(adventure);
        assertEquals(0,active());assertTrue(w.isEnabled());assertFalse(w.on("farm"));
    }

    @Test @Order(66) void wildVariantsUseNaturalSpawnsAndRespectToggles() throws Exception{
        var path=w.getDataFolder().toPath().resolve("config.yml");var old=Files.readString(path);
        var who=server.addPlayer("Ranger");ticks(2);
        try{
            Files.writeString(path,old.replace("wild:\n  chance-percent: 8","wild:\n  chance-percent: 100"));w.applyConfig();
            assertEquals(100,w.cfg.wildPercent());
            for(var mob:List.of(world.spawn(who.getLocation(),Zombie.class),world.spawn(who.getLocation(),Spider.class),world.spawn(who.getLocation(),Drowned.class))){
                server.getPluginManager().callEvent(new CreatureSpawnEvent(mob,CreatureSpawnEvent.SpawnReason.SPAWNER));
                assertNull(mob.customName());
                server.getPluginManager().callEvent(new CreatureSpawnEvent(mob,CreatureSpawnEvent.SpawnReason.NATURAL));
                assertNotNull(mob.customName());assertTrue(mob.getPersistentDataContainer().has(key("wild_kind")));
                mob.setKiller(who);
                var src=new org.mockbukkit.mockbukkit.damage.DamageSourceMock(org.bukkit.damage.DamageType.GENERIC,who,who,who.getLocation());
                var event=new EntityDeathEvent(mob,src,new ArrayList<>());server.getPluginManager().callEvent(event);
                assertEquals(1,event.getDrops().size());
                assertEquals(switch(mob.getType()){case SPIDER->Material.COPPER_INGOT;case DROWNED->Material.LILY_PAD;default->Material.SUNFLOWER;},
                             event.getDrops().getFirst().getType());mob.remove();
            }
            Files.writeString(path,old.replace("wild:\n  chance-percent: 8","wild:\n  chance-percent: 0"));w.applyConfig();
            assertFalse(w.on("wild"));var mob=world.spawn(who.getLocation(),Zombie.class);
            server.getPluginManager().callEvent(new CreatureSpawnEvent(mob,CreatureSpawnEvent.SpawnReason.NATURAL));
            assertNull(mob.customName());mob.remove();
        }finally{Files.writeString(path,old);w.applyConfig();}
    }

    private static void singleRoute(boolean tech)throws Exception{
        String route=tech?"industry":"magic",other=tech?"magic":"industry";
        var config=w.getDataFolder().toPath().resolve("config.yml");var original=Files.readString(config);
        var who=server.addPlayer(tech?"Mechanic":"Stargazer");ticks(2);
        try{
            Files.writeString(config,original.replace("  "+other+": true","  "+other+": false"));reload();
            assertTrue(w.on(route));assertFalse(w.on(other));assertTrue(w.on("helpers"));
            assertTrue(guide.paths.lane(other).isEmpty());
            assertEquals(tech,w.recipeOn("hammer"));assertEquals(!tech,w.recipeOn("wand"));
            who.performCommand("wf "+route);click(who,31);
            assertEquals(route,guide.paths.route(who));assertEquals(route,guide.paths.next(who).lane());
            assertTrue(label(top(who).getItem(4)).contains("任务"));click(who,4);
            assertTrue(label(top(who).getItem(4)).contains("领取开局材料"));assertFalse(guide.orders.started(who));
            var b=world.getBlockAt(tech?623:633,70,631);b.getChunk().load();
            who.teleport(b.getLocation().clone().add(1,0,0));who.setGameMode(GameMode.SURVIVAL);
            var bag=who.getInventory();bag.clear();
            if(tech)IndustryCases.shafts(who,b);
            else MagicCases.sigils(who,b);
            String component=tech?"shaft":"sigil";
            int chosen=tech?22:24,missing=tech?24:22;
            assertEquals(2,Backpack.tagged(component,1).have(who));
            bag.addItem(ItemStack.of(Material.GUNPOWDER,4));
            who.performCommand("wf minions");click(who,23);click(who,15);
            assertNull(top(who).getItem(20));assertNull(top(who).getItem(missing));
            assertTrue(label(top(who).getItem(chosen)).contains("制作"));
            click(who,chosen);
            var minion=find(who,"helper_gunpowder");
            assertEquals(tech?Helpers.Style.GEAR:Helpers.Style.RUNE,Helpers.style(minion));
            assertTrue(w.done(who,"enhance"));assertEquals(0,Backpack.vanilla(Material.GUNPOWDER,1).have(who));
            var site=b.getRelative(2,0,1);
            assertFalse(place(who,site,Material.BARREL,minion).isCancelled());
            assertEquals(1,Backpack.tagged(component,1).have(who));
            bag.setItemInOffHand(ItemStack.of(tech?Material.IRON_PICKAXE:Material.IRON_BOOTS));
            who.performCommand("wf "+route);click(who,tech?23:25);click(who,tech?20:24);click(who,22);
            assertTrue((tech?Equipment.Mod.DRILL:Equipment.Mod.PACE).installed(bag.getItemInOffHand()));
            assertTrue(w.done(who,tech?"tool":"wear"));assertEquals(0,Backpack.tagged(component,1).have(who));
            assertFalse(w.done(who,tech?"inscribe":"forge"));
            // Simulate the remaining completed goals only for checking milestone availability.
            for(var goal:guide.paths.steps())if(!goal.id().equals("trade"))w.achieve(who,goal.id());
            assertEquals(29,guide.paths.completed(who));assertTrue(guide.orders.award(who,Orders.PRIZES.getLast()));
            assertTrue(bag.contains(Material.NAME_TAG,2));assertFalse(guide.orders.award(who,Orders.PRIZES.getLast()));
        }finally{Files.writeString(config,original);reload();}
    }
    @Test @Order(67) void noMagicNeededToForgeMakeAndEquip()throws Exception{singleRoute(true);}
    @Test @Order(68) void noIndustryNeededToInscribeMakeAndEquip()throws Exception{singleRoute(false);}
    @Test @Order(69) void switchPriorityDoesNotLockTheOtherRoute(){
        var who=server.addPlayer("SwitchPlayer");ticks(2);who.performCommand("wf start");click(who,31);
        who.performCommand("wf industry");click(who,31);assertEquals("industry",guide.paths.route(who));
        for(var goal:guide.paths.lane("industry")){
            assertEquals("industry",guide.paths.next(who).lane());w.achieve(who,goal.id());
        }
        assertFalse(Set.of("industry","magic").contains(guide.paths.next(who).lane()));
        who.performCommand("wf magic");click(who,31);assertEquals("magic",guide.paths.next(who).lane());
        assertTrue(w.done(who,"forge"));who.performCommand("wf magic");click(who,31);assertEquals("",guide.paths.route(who));
    }
    @Test @Order(70) void allHelpersCanBeCraftedFromTheirDisplayedMenus(){GuideCases.everyHelper();}
    @Test @Order(71) void allProfilesKeepItemsTicksAndOwnership(@org.junit.jupiter.api.io.TempDir Path dir)throws Exception{IndustryCases.helperProfiles(dir);}
    @Test @Order(72) void taggedSuppliesAndInsufficientSpaceAreNeverDebited(){GuideCases.materials();}
    @Test @Order(73) void nearbyConversionRetainsProgressAndIsPermanent(){IndustryCases.install();}
    @Test @Order(74) void ordinaryPackingRoundTripForFourteenPairs(){GuideCases.packing();}
    @Test @Order(75) void allVanillaProductsConsumeExactlyOneCycle(){IndustryCases.supplies();}
    @Test @Order(76) void partialOutputSpaceAndMissingInputsPreserveFuel(){IndustryCases.atomic();}
    @Test @Order(77) void livePlansDropTheLampTargetAndPersist(@org.junit.jupiter.api.io.TempDir Path dir)throws Exception{IndustryCases.plans(dir);}
    @Test @Order(78) void onlyAMarkedNearbyLampAcceptsOrdinaryCrystals(){MagicCases.lamp();}
    @Test @Order(79) void gearKeepsDurabilityNameAndEnchantsAndRejectsStaleConfirmation(){GuideCases.equipment();}
    @Test @Order(80) void nightSightAndTravelDoNotReplaceStrongerEffects(){MagicCases.effects();}
    @Test @Order(81) void miningAndForestryAreBoundedAndProtectBuildings(){IndustryCases.tools();}
    @Test @Order(82) void replantReservesOnlyOneSeedAndRespectsSneaking(){FarmCases.replant();}
    @Test @Order(83) void cancelledAndSpecialCropsNeverPayForAReplant(){FarmCases.skipReplant();}
    @Test @Order(84) void pageActionsArePersonalSingleUseAndDiscardedAfterClosing(){GuideCases.pages();}
    @Test @Order(85) void starterToFirstHelperFromJustThreeChoices(){GuideCases.startHere();}
    @Test @Order(86) void allJobsHaveRealOutputsAndLimits(){IndustryCases.allProducts();}
    @Test @Order(87) void fullIndustrialCampWithoutMagic()throws Exception{SupplyCases.singleRoute(true);}
    @Test @Order(88) void fullMagicCampWithoutIndustry()throws Exception{SupplyCases.singleRoute(false);}
    @Test @Order(89) void nearestOwnerAndPartialCapacity(){SupplyCases.pickup();}

    @Test @Order(90) void twoAssemblersOneHammerAndOneCabinet(){SupplyCases.linkedChain();}
    @Test @Order(91) void partialKitsAndSpecificRocketPower(){SupplyCases.refill();}
    @Test @Order(92) void storeOnlyPlainMatchesOutsideHotbar(){SupplyCases.tidy();}

    @Test @Order(93) void allSevenDishesAreBoundedAndFair(){SupplyCases.stove();}
    @Test @Order(94) void staleAndForeignCabinetActionsAreRejected(){SupplyCases.stale();}
    @Test @Order(95) void legacyConfigAndCabinetSettings(@org.junit.jupiter.api.io.TempDir Path dir)throws Exception{SupplyCases.persist(dir);}

    @Test @Order(96) void groveShelterRewardAndBystanders(){AdventureCases.grove();}
    @Test @Order(97) void fieldKitchenAndEffects(){FarmCases.meals();}
    @Test @Order(98) void tideRodKeepsNameWearAndEnchant(){FarmCases.rod();}
    @Test @Order(99) void actualCatchOnlyAndRodModifier(){FarmCases.catchFish();}

    @Test @Order(100) void batchLimitsAndNewRecipes(@org.junit.jupiter.api.io.TempDir Path dir)throws Exception{SupplyCases.caps(dir);}
    @Test @Order(101) void adminCampKitDoesNotDropOrPartiallyPay(){
        var who=server.addPlayer("CampAdmin");ticks(2);var bag=who.getInventory();bag.clear();
        who.performCommand("wf kit camp");assertEquals(0,Backpack.tagged("depot",1).have(who));
        who.setOp(true);
        try{
            full(who);bag.setItem(8,null);who.performCommand("wf kit camp");
            assertEquals(0,Backpack.tagged("depot",1).have(who));assertNull(bag.getItem(8));
            bag.clear();who.performCommand("wf kit camp");
            assertEquals(1,Backpack.tagged("depot",1).have(who));assertEquals(2,Backpack.tagged("assembler",1).have(who));
            assertEquals(1,Backpack.tagged("helper_cod",1).have(who));
            assertTrue(bag.contains(Material.CAMPFIRE));assertTrue(bag.contains(Material.FLOWERING_AZALEA));
        }finally{who.setOp(false);}
    }

    @Test @Order(102) void disablingSupplyFreezesButKeepsExistingInventory()throws Exception{SupplyCases.disabled();}
    @Test @Order(103) void chaptersAreRetroactiveAndBothRoutesWork()throws Exception{TowerCases.eligibility();}
    @Test @Order(104) void towerGeometryClockFaceAndBlockedSpawns()throws Exception{TowerCases.geometry();}
    @Test @Order(105) void personalOptInAndLateOrStaleLobbyClicks()throws Exception{TowerCases.lobby();}
    @Test @Order(106) void ordinarySoloRunCleanupBuffAndRewards()throws Exception{TowerCases.victory(false);}
    @Test @Order(107) void weeklyHeroicDuoWithNewPlayer()throws Exception{TowerCases.victory(true);}
    @Test @Order(108) void towerBystandersResupplyAndMissingMobs()throws Exception{TowerCases.safety();}
    @Test @Order(109) void shanghaiWeeklyAndDailyCutovers(){MarketCases.calendar();}
    @Test @Order(110) void communityLateJoinReloadAndRollback(@org.junit.jupiter.api.io.TempDir Path dir)throws Exception{MarketCases.project(dir);}
    @Test @Order(111) void failedProjectWriteRefund(@org.junit.jupiter.api.io.TempDir Path dir)throws Exception{MarketCases.storageFailure(dir);}
    @Test @Order(112) void vouchersSkillsAndDailyNoDoublePay(){MarketCases.redeem();}
    @Test @Order(113) void solarSpendingAndStorage(@org.junit.jupiter.api.io.TempDir Path dir)throws Exception{IndustryCases.electricity(dir);}
    @Test @Order(114) void gardenWardLimitAndCooldown()throws Exception{MagicCases.garden();}
    @Test @Order(115) void harvestSpecializationOneInFive()throws Exception{FarmCases.harvestPerk();}
    @Test @Order(116) void expandedTravelKitRetainsExcess()throws Exception{SupplyCases.largeKit();}
    @Test @Order(117) void dairyHensWoolAndTraitInheritance()throws Exception{FarmCases.ranch();}
    @Test @Order(118) void expeditionBlueprintsRetainEnchantmentsAndCooldown()throws Exception{AdventureCases.equipment();}
    @Test @Order(119) void eightBestiaryVariantsUnlockOnce()throws Exception{AdventureCases.bestiary();}
    @Test @Order(120) void reaperLeavesYoungAndHybridCrops()throws Exception{FarmCases.reaper();}
    @Test @Order(121) void starterThroughTowerUsingIndustry()throws Exception{AdventureCases.finishLine(true);}
    @Test @Order(122) void starterThroughTowerUsingMagic()throws Exception{AdventureCases.finishLine(false);}
    @Test @Order(123) void onlyPresentAndActiveMembersGetTowerVictory(){TowerCases.liveTeamAndDeath();}
    @Test @Order(124) void towerMaximumPartyBoundariesOutsidersAndTimeout(){TowerCases.limitAndProximity();}
    @Test @Order(125) void workshopOneReadsOldConfigsAndRejectsInvalidTowerOptions(@org.junit.jupiter.api.io.TempDir Path dir)throws Exception{
        var path=dir.resolve("config.yml");
        var original=Files.readString(w.getDataFolder().toPath().resolve("config.yml"));
        String legacy=original.replaceAll("(?m)^  (tower|market): true\\R","")
            .replaceAll("(?s)\\ntower:\\n.*?weekly-goal: 12","");Files.writeString(path,legacy);
        var old=Settings.load(path.toFile());assertEquals(12,old.weeklyGoal());
        assertEquals(4,old.tower().team());assertEquals(300,old.tower().seconds());
        assertTrue(old.on("tower"));assertTrue(old.on("market"));
        for(var pair:List.of("normal-seals: 2","simultaneous: 3","max-team: 4","weekly-goal: 12","seconds: 300")){
            String bad=original.replace(pair,pair.split(":")[0]+": -1");assertNotEquals(original,bad);
            Files.writeString(path,bad);assertThrows(IllegalArgumentException.class,()->Settings.load(path.toFile()));
        }
        Files.writeString(path,original.replace("  boss: true","  boss: false"));
        assertFalse(Settings.load(path.toFile()).on("tower"));
    }
    @Test @Order(126) void offhandJumpsDirectlyToMaterialWithoutConsumingSample(){
        var who=server.addPlayer("RapidCrafter");ticks(2);var bag=who.getInventory();bag.clear();who.setGameMode(GameMode.SURVIVAL);
        bag.setItemInOffHand(ItemStack.of(Material.SPRUCE_LOG));bag.addItem(ItemStack.of(Material.SPRUCE_LOG,8),ItemStack.of(Material.STICK));
        who.performCommand("wf minions");click(who,33);click(who,20);
        assertEquals("helper_spruce_log",id(find(who,"helper_spruce_log")));
        assertEquals(1,bag.getItemInOffHand().getAmount());assertEquals(0,Backpack.vanilla(Material.SPRUCE_LOG,1).have(who));
    }
}
