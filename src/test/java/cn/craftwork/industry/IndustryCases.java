package cn.craftwork.industry;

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

public final class IndustryCases {
    public static void inspectStations(TestInfo info){
        if(w==null||industry==null||industry.stations==null)return;
        for(var a:industry.stations.where.values()){
            if(a.kind.equals("farmer")&&a.block()!=null&&industry.stations.find(a.block())==null){
                fail("MISSING after "+info.getDisplayName()+" "+a.position+" "+BlockPositions.pos(a.block())+" "+a.token+" "+(a.block().getState() instanceof Barrel z?z.getPersistentDataContainer().get(NODE,PersistentDataType.STRING):"no barrel"));
            }
        }
    }
    public static void minionCollectionOwnershipPauseAndResume() throws Exception{
        Block b=site();assertFalse(place(p,b,Material.BARREL,make("farmer")).isCancelled());
        var a=industry.stations.find(b);assertNotNull(a);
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
        assertEquals(2,industry.stations.find(second).level);assertEquals(8,industry.stations.find(second).store.count());
        assertTrue(place(p,site(),Material.BARREL,item).isCancelled());
    }
    public static void shiftDeniedByPermissionAndFullStore(){
        var b=site();place(p,b,Material.BARREL,make("miner"));
        var a=industry.stations.find(b);assertNotNull(a);
        var e=new BlockBreakEvent(b,friend);server.getPluginManager().callEvent(e);
        assertTrue(e.isCancelled());assertSame(a,industry.stations.find(b));
        a.store=new Production.Stock(64,System.currentTimeMillis()-8000_000);
        for(int i=1;i<36;i++)p.getInventory().setItem(i,ItemStack.of(Material.STONE,64));
        use(p,b,air(),false);
        assertTrue(p.getInventory().contains(Material.RAW_IRON,64));
        assertEquals(0,a.store.count());
        var last=site();assertFalse(place(p,last,Material.BARREL,make("farmer")).isCancelled());
        assertTrue(place(p,site(),Material.BARREL,make("farmer")).isCancelled());
    }
    public static void factoryAndRestock(){
        var h=site();var shaft=site();var a=site();
        place(p,h,Material.BARREL,make("hammer"));
        place(p,a,Material.BARREL,make("assembler"));
        var hn=industry.stations.find(h);var an=industry.stations.find(a);
        assertNotNull(hn);assertNotNull(an);
        inv(h).addItem(ItemStack.of(Material.COAL,3),ItemStack.of(Material.IRON_INGOT));
        industry.stations.runMachine(hn,h);
        assertEquals(7,hn.charge);
        assertTrue(inv(h).contains(Material.IRON_BARS));
        inv(a).addItem(ItemStack.of(Material.COPPER_INGOT,14),ItemStack.of(Material.TORCH,14));
        industry.stations.runMachine(an,a);
        assertFalse(inv(a).contains(Material.LANTERN));
        place(p,shaft,Material.IRON_BARS,make("shaft"));
        assertTrue(Stations.isShaft(shaft));
        use(p,a,make("lamp"),false);assertEquals(8,an.limit);
        industry.stations.runMachine(an,a);assertFalse(inv(a).contains(Material.LANTERN));
        a.getRelative(BlockFace.DOWN).setType(Material.REDSTONE_BLOCK);
        for(int i=0;i<15;i++)industry.stations.runMachine(an,a);
        assertEquals(8,inv(a).all(Material.LANTERN).values().stream().mapToInt(ItemStack::getAmount).sum());
        inv(a).removeItem(make("lamp",2));
        for(int i=0;i<4;i++)industry.stations.runMachine(an,a);
        assertEquals(8,inv(a).all(Material.LANTERN).values().stream().mapToInt(ItemStack::getAmount).sum());
        assertTrue(inv(a).contains(Material.COPPER_INGOT,4));
        assertFalse(inv(a).contains(Material.COPPER_INGOT,5));
    }
    public static void fullBagThenPartialCollectionDoesNotLoseStock(){
        Stations.Node node=industry.stations.all.values().stream().filter(n->n.kind.equals("miner")).findFirst().orElseThrow();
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
    public static void ownerAndGuestAccessToMachine(){
        Block b=site();place(p,b,Material.BARREL,make("hammer"));
        assertTrue(industry.stations.click(friend,b,air()));
        assertFalse(industry.stations.click(p,b,air()));
        assertSame(industry.stations.find(b),industry.stations.holder(inv(b)));
        inv(b).addItem(ItemStack.of(Material.COAL));
        var e=new BlockBreakEvent(b,p);server.getPluginManager().callEvent(e);
        assertTrue(e.isCancelled());assertEquals(Material.BARREL,b.getType());
        inv(b).clear();
        server.getPluginManager().callEvent(new BlockBreakEvent(b,p));assertEquals(Material.AIR,b.getType());
        assertNotNull(find(p,"hammer"));
    }
    public static void noFreeProductionWithNoFuelOrForgedShaft(){
        Block h=site(),shaft=site(),a=site();
        place(p,h,Material.BARREL,make("hammer"));place(p,a,Material.BARREL,make("assembler"));
        place(p,shaft,Material.IRON_BARS,ItemStack.of(Material.IRON_BARS));
        inv(h).addItem(ItemStack.of(Material.IRON_INGOT));inv(a).addItem(ItemStack.of(Material.TORCH),ItemStack.of(Material.COPPER_INGOT));
        industry.stations.runMachine(industry.stations.find(h),h);assertFalse(inv(h).contains(Material.IRON_BARS));
        inv(h).addItem(ItemStack.of(Material.COAL));
        industry.stations.runMachine(industry.stations.find(a),a);assertFalse(inv(a).contains(Material.LANTERN));
        assertTrue(inv(a).contains(Material.TORCH));assertTrue(inv(h).contains(Material.COAL));
    }
    public static void schedulerAndMinionVisuals(){
        server.getScheduler().performTicks(35);
        assertTrue(timer()>=3);assertTrue(industry.stations.clock>0);
        assertFalse(industry.stations.models.isEmpty());
        for(var model:industry.stations.models.values()){
            assertTrue(model.isMarker());assertTrue(model.isSmall());assertTrue(model.isInvulnerable());
            assertNotNull(model.getEquipment().getHelmet());
        }
    }
    public static void creativeCopiedHelperCannotDuplicateLiveRecord(){
        var n=industry.stations.all.values().stream().filter(a->a.kind.equals("miner")).findFirst().orElseThrow();
        var item=n.portable();
        assertTrue(place(friend,site(),Material.BARREL,item).isCancelled());
        assertFalse(n.position.isEmpty());assertSame(n,industry.stations.where.get(n.position));
    }
    public static void switchProfileKeepsPartialElapsedTime() throws Exception {
        var path=new java.io.File(w.getDataFolder(),"config.yml").toPath();
        String original=Files.readString(path);
        var a=industry.stations.all.values().stream().filter(n->n.kind.equals("miner")).findFirst().orElseThrow();
        a.store=new Production.Stock(1,System.currentTimeMillis()-450_000);
        try{
            Files.writeString(path,original.replace("iron-seconds: 900","iron-seconds: 10"));
            reload();
            assertEquals(1,a.store.count());
            long waited=System.currentTimeMillis()-a.store.tick();
            assertTrue(waited>=4900&&waited<=6000,"scaled elapsed "+waited);
            var copy=new Stations(w).all.get(a.token);
            assertEquals(a.store,copy.store);
        }finally{Files.writeString(path,original);reload();}
    }
    public static void harvestThenSwitchMinionAndPersist() throws Exception {
        var a=industry.stations.all.values().stream().filter(n->n.kind.equals("farmer")).findFirst().orElseThrow();
        a.store=new Production.Stock(0,System.currentTimeMillis());
        var b=a.block();assertNotNull(b);
        assertSame(a,industry.stations.find(b),"station not in world after reload "+a.position+" "+b.getType());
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
    public static void hopperAndPistonCannotPullStation(){
        var n=industry.stations.all.values().stream().filter(a->a.kind.equals("stall")).findFirst().orElseThrow();
        var storage=inv(n.block());
        var hopper=server.createInventory(null,9);
        var e=new org.bukkit.event.inventory.InventoryMoveItemEvent(storage,ItemStack.of(Material.EMERALD),hopper,false);
        server.getPluginManager().callEvent(e);assertTrue(e.isCancelled());
        var shove=new BlockPistonExtendEvent(site(),List.of(n.block()),BlockFace.SOUTH);
        server.getPluginManager().callEvent(shove);assertTrue(shove.isCancelled());
    }
    public static void oldStationsKeepOwnerProgressAndFuel(Path dir) throws Exception{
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
    public static void badStationCoordinatesFailBeforeReplacingData(Path dir) throws Exception{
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
    public static void changingMachineInputsUpdatesBothGuideAndRealMultiBlock() throws Exception {
        Path config=w.getDataFolder().toPath().resolve("config.yml");
        String original=Files.readString(config);
        var reader=server.addPlayer("Smith");ticks(2);
        try {
            Files.writeString(config,original.replace("hammer: [IRON_INGOT]","hammer: [GOLD_INGOT, GOLD_INGOT]")
                .replace("assembler: [COPPER_INGOT, TORCH]","assembler: [REDSTONE, REDSTONE]"));
            reload();
            reader.performCommand("wf industry");click(reader,19);var text=displayed(reader);
            assertTrue(text.contains("金锭×2"),text);assertTrue(text.contains("红石粉×2"),text);
            var hammer=site();var shaft=site();var mill=site();
            assertFalse(place(p,hammer,Material.BARREL,make("hammer")).isCancelled());
            assertFalse(place(p,mill,Material.BARREL,make("assembler")).isCancelled());
            var source=industry.stations.find(hammer);var target=industry.stations.find(mill);
            var in=inv(hammer);var out=inv(mill);
            in.setItem(0,ItemStack.of(Material.IRON_INGOT));
            in.setItem(1,ItemStack.of(Material.CHARCOAL));
            in.setItem(2,ItemStack.of(Material.GOLD_INGOT));
            industry.stations.runMachine(source,hammer);
            assertEquals(0,source.charge);assertTrue(in.contains(Material.CHARCOAL));
            assertTrue(in.contains(Material.GOLD_INGOT));assertFalse(in.contains(Material.IRON_BARS));
            in.setItem(4,ItemStack.of(Material.GOLD_INGOT));
            industry.stations.runMachine(source,hammer);
            assertFalse(in.contains(Material.GOLD_INGOT));assertTrue(in.contains(Material.IRON_INGOT));
            assertTrue(in.contains(Material.IRON_BARS));assertEquals(7,source.charge);
            out.setItem(0,ItemStack.of(Material.REDSTONE,3));
            industry.stations.runMachine(target,mill);
            assertEquals(7,source.charge);assertTrue(out.contains(Material.REDSTONE,3));
            assertFalse(place(p,shaft,Material.IRON_BARS,make("shaft")).isCancelled());
            industry.stations.runMachine(target,mill);
            assertEquals(6,source.charge);assertEquals(1,out.getItem(0).getAmount());assertTrue(out.contains(Material.LANTERN));
            industry.stations.runMachine(target,mill);
            assertEquals(6,source.charge);assertEquals(1,out.getItem(0).getAmount());
        } finally { Files.writeString(config,original);reload(); }
    }
    public static void blockedOutputLeavesFuelAndIronExactlyWhereTheyWere(){
        var block=site();place(p,block,Material.BARREL,make("hammer"));
        var hammer=industry.stations.find(block);
        var storage=inv(block);
        for(int i=0;i<storage.getSize();i++)storage.setItem(i,ItemStack.of(Material.DIRT,64));
        storage.setItem(0,ItemStack.of(Material.COAL,3));
        storage.setItem(1,ItemStack.of(Material.IRON_INGOT,2));
        industry.stations.runMachine(hammer,block);
        assertEquals(0,hammer.charge);
        assertEquals(3,storage.getItem(0).getAmount());assertEquals(2,storage.getItem(1).getAmount());
        storage.setItem(2,null);
        industry.stations.runMachine(hammer,block);
        assertEquals(7,hammer.charge);assertTrue(storage.contains(Material.IRON_BARS));
        assertEquals(2,storage.getItem(0).getAmount());assertEquals(1,storage.getItem(1).getAmount());
    }

    public static void stationPanel(){
        var who=server.addPlayer("Operator");ticks(2);
        var b=world.getBlockAt(170,70,90);b.getChunk().load();who.teleport(b.getLocation().clone().add(1,0,1));
        assertFalse(place(who,b,Material.BARREL,make("farmer")).isCancelled());
        var a=industry.stations.find(b);
        a.store=new Production.Stock(8,System.currentTimeMillis());
        use(who,b,GuidePlugin.compass(),false);assertTrue(displayed(who).contains("库存 8/"));
        click(who,20);assertEquals(0,a.store.count());assertTrue(who.getInventory().contains(Material.WHEAT,8));
        who.getInventory().addItem(ItemStack.of(Material.WHEAT,8));click(who,22);
        assertEquals(2,a.level);assertFalse(who.getInventory().contains(Material.WHEAT));
        who.getPersistentDataContainer().set(key("grown_honey"),PersistentDataType.BYTE,(byte)1);
        who.getInventory().addItem(seed(new Breeding.Crop("honey","丰产"),1));click(who,4);click(who,29);
        assertEquals("honey",a.product);click(who,24);assertTrue(a.position.isEmpty());
        assertEquals(Material.AIR,b.getType());assertNotNull(find(who,"farmer"));
    }
    public static void stalePanel(){
        var a=server.addPlayer("CloseBy");var b=server.addPlayer("Outsider");ticks(2);
        var site=world.getBlockAt(180,70,90);site.getChunk().load();a.teleport(site.getLocation());b.teleport(site.getLocation());
        place(a,site,Material.BARREL,make("miner"));var work=industry.stations.find(site);
        work.store=new Production.Stock(7,System.currentTimeMillis());
        use(a,site,GuidePlugin.compass(),false);assertTrue(displayed(a).contains("收货"));
        a.setLocation(new Location(world,188,70,90));click(a,20);assertEquals(7,work.store.count());
        a.teleport(new Location(world,290,70,90));assertEquals(0,industry.collect(a));assertEquals(0,industry.collect(b));
        assertEquals(7,work.store.count());
        a.teleport(new Location(world,185,70,90));full(a);assertEquals(0,industry.collect(a));
        a.getInventory().setItem(10,ItemStack.of(Material.RAW_IRON,61));assertEquals(3,industry.collect(a));
        assertEquals(4,work.store.count());assertEquals(64,a.getInventory().getItem(10).getAmount());
    }
    public static void marketPanel(){
        var seller=server.addPlayer("Seller");var buyer=server.addPlayer("Buyer");ticks(2);
        var b=world.getBlockAt(190,70,90);b.getChunk().load();seller.teleport(b.getLocation());buyer.teleport(b.getLocation());
        place(seller,b,Material.BARREL,make("stall"));var stock=inv(b);
        stock.setItem(0,ItemStack.of(Material.DIAMOND,3));buyer.getInventory().setItem(12,ItemStack.of(Material.EMERALD,2));
        use(buyer,b,GuidePlugin.compass(),false);assertTrue(displayed(buyer).contains("确认买一件"));
        stock.setItem(0,ItemStack.of(Material.COAL,7));click(buyer,24);
        assertEquals(2,buyer.getInventory().getItem(12).getAmount());assertEquals(7,stock.getItem(0).getAmount());
        use(buyer,b,air(),false);click(buyer,24);
        assertEquals(1,buyer.getInventory().getItem(12).getAmount());assertEquals(6,stock.getItem(0).getAmount());
        assertTrue(buyer.getInventory().contains(Material.COAL));assertTrue(stock.contains(Material.EMERALD));
    }
    public static void shafts(PlayerMock who,Block hammer){
        assertFalse(place(who,hammer,Material.BARREL,make("hammer")).isCancelled());
        var node=industry.stations.find(hammer);var in=inv(hammer);
        in.addItem(ItemStack.of(Material.COAL),ItemStack.of(Material.IRON_INGOT,2));
        for(int i=0;i<2;i++)industry.stations.runMachine(node,hammer);
        assertEquals(6,node.charge);assertTrue(w.done(who,"forge"));
        var result=in.getItem(in.first(Material.IRON_BARS)).clone();assertEquals("shaft",id(result));
        assertEquals(2,result.getAmount());in.clear();who.getInventory().addItem(result);
    }
    public static void helperProfiles(Path dir)throws Exception{
        var store=new StationStore(dir.resolve("catalog.yml"));
        List<Stations.Node> all=new ArrayList<>();int i=0;long now=1000000;
        for(var job:Helpers.all())for(var style:Helpers.Style.values()){
            if(job.advanced()&&style==Helpers.Style.BASIC)continue;
            var a=new Stations.Node(job.id(),p.getUniqueId(),now);a.style=style;
            a.position=world.getUID()+":"+(++i)+":80:833";a.level=2;
            assertEquals(job.product(),a.product);assertFalse(a.custom());
            assertEquals(job.output(),a.payment());a.settle(now+a.period(w.cfg)*3,w.cfg);
            assertEquals(3,a.store.count());assertEquals(style.capacity(w.cfg),a.capacity(w.cfg));
            assertEquals(job.output(),produce(a.product,1).getType());all.add(a);
        }
        store.save(all);var read=store.load(now);assertEquals(163,read.size());
        for(i=0;i<all.size();i++){
            var orig=all.get(i);var copy=read.get(i);
            assertEquals(orig.style,copy.style);assertEquals(orig.product,copy.product);assertEquals(orig.owner,copy.owner);
            assertEquals(orig.token,copy.token);assertEquals(orig.level,copy.level);assertEquals(orig.store,copy.store);
            assertEquals(copy.style,Helpers.style(copy.portable()));
            copy.settle(now+1_000_000_000L,w.cfg);
            assertEquals(copy.capacity(w.cfg),copy.store.count());
        }
    }
    public static void install(){
        var who=server.addPlayer("UpgradeOne");ticks(2);var b=world.getBlockAt(661,70,631);
        b.getChunk().load();who.teleport(b.getLocation().clone().add(1,0,0));
        assertFalse(place(who,b,Material.BARREL,make("farmer")).isCancelled());
        var node=industry.stations.find(b);node.level=2;
        long before=node.period(w.cfg);node.store=new Production.Stock(3,System.currentTimeMillis()-before/2);
        use(who,b,GuidePlugin.compass(),false);who.getInventory().addItem(make("shaft"),make("sigil"));
        click(who,38);assertEquals(Helpers.Style.BASIC,node.style);
        click(who,24);assertEquals(1,Backpack.tagged("shaft",1).have(who));
        click(who,38);click(who,22);assertEquals(Helpers.Style.GEAR,node.style);assertEquals(2,node.level);
        assertEquals(3,node.store.count());assertEquals(before*3/4,node.period(w.cfg));
        assertTrue(Math.abs(System.currentTimeMillis()-node.store.tick()-node.period(w.cfg)/2)<3000);
        assertNull(top(who).getItem(42));assertEquals(1,Backpack.tagged("sigil",1).have(who));
        click(who,24);var item=find(who,"farmer");assertEquals(Helpers.Style.GEAR,Helpers.style(item));
        assertFalse(place(who,b,Material.BARREL,item).isCancelled());
        assertSame(node,industry.stations.find(b));assertEquals(3,node.store.count());
        assertTrue(w.done(who,"enhance"));assertEquals(0,Backpack.tagged("shaft",1).have(who));
    }
    private static Block line(PlayerMock who,int x){
        var b=world.getBlockAt(x,70,645);b.getChunk().load();
        var hammer=b.getRelative(-2,0,0);hammer.getChunk().load();who.teleport(b.getLocation().clone().add(1,0,0));
        assertFalse(place(who,hammer,Material.BARREL,make("hammer")).isCancelled());
        assertFalse(place(who,b.getRelative(-1,0,0),Material.IRON_BARS,make("shaft")).isCancelled());
        assertFalse(place(who,b,Material.BARREL,make("assembler")).isCancelled());
        inv(hammer).addItem(ItemStack.of(Material.COAL));return b;
    }
    public static void supplies(){
        var who=server.addPlayer("Supplies");ticks(2);var b=line(who,675);
        var node=industry.stations.find(b);var source=industry.stations.find(b.getRelative(-2,0,0));
        int cycles=0;
        for(var plan:Assembly.values()){
            if(plan==Assembly.LAMP)continue;
            node.plan=plan;var bin=inv(b);bin.clear();
            plan.recipe(w.cfg).ingredients().forEach((m,n)->bin.addItem(ItemStack.of(Material.valueOf(m),n)));
            assertTrue(industry.stations.machines.status(node,b,w.cfg).contains("就绪"));
            industry.stations.runMachine(node,b);cycles++;
            assertEquals(8-cycles,source.charge);assertTrue(bin.containsAtLeast(plan.product(),plan.count));
            assertFalse(bin.containsAtLeast(plan.product(),plan.count+1));
            if(plan==Assembly.ROCKET)assertEquals(1,((org.bukkit.inventory.meta.FireworkMeta)plan.product().getItemMeta()).getPower());
            industry.stations.runMachine(node,b);assertEquals(8-cycles,source.charge);
        }
        assertTrue(w.done(who,"supplies"));assertFalse(w.done(who,"assemble"));assertFalse(w.done(who,"restock"));
    }
    public static void atomic(){
        var who=server.addPlayer("SmallSpace");ticks(2);var b=line(who,684);var hammer=b.getRelative(-2,0,0);
        var node=industry.stations.find(b);node.plan=Assembly.PAPER;
        var bin=inv(b);
        for(int i=0;i<bin.getSize();i++)bin.setItem(i,ItemStack.of(Material.DIRT,64));
        bin.setItem(0,ItemStack.of(Material.SUGAR_CANE,8));bin.setItem(1,ItemStack.of(Material.PAPER,63));
        industry.stations.runMachine(node,b);
        assertTrue(inv(hammer).contains(Material.COAL));assertEquals(8,bin.getItem(0).getAmount());
        assertEquals(63,bin.getItem(1).getAmount());bin.setItem(2,null);
        bin.setItem(0,ItemStack.of(Material.SUGAR_CANE,2));industry.stations.runMachine(node,b);
        assertTrue(inv(hammer).contains(Material.COAL));assertEquals(2,bin.getItem(0).getAmount());
    }
    public static void plans(Path dir)throws Exception{
        var who=server.addPlayer("NewPlan");ticks(2);var b=line(who,694);var node=industry.stations.find(b);
        var bin=inv(b);bin.setItem(5,make("lamp"));node.limit=8;
        use(who,b,GuidePlugin.compass(),false);click(who,31);click(who,20);
        assertEquals(Assembly.PAPER,node.plan);assertEquals(0,node.limit);assertEquals("lamp",id(bin.getItem(5)));
        use(who,b,make("lamp"),false);assertEquals(0,node.limit);
        var db=new StationStore(dir.resolve("assembly.yml"));db.save(List.of(node));
        var read=db.load(0).getFirst();assertEquals(Assembly.PAPER,read.plan);assertEquals(node.token,read.token);
        use(who,b,GuidePlugin.compass(),false);click(who,31);click(who,19);assertEquals(Assembly.LAMP,node.plan);
        use(who,b,make("lamp"),false);assertEquals(w.cfg.stock(),node.limit);
    }
    public static void tools(){
        var b=world.getBlockAt(712,72,645);b.getChunk().load();b.setType(Material.IRON_ORE);
        for(int i=1;i<=12;i++)b.getRelative(0,i,0).setType(Material.IRON_ORE);
        b.getRelative(1,0,0).setType(Material.GOLD_ORE);
        var vein=PoweredTools.plan(b,Material.IRON_ORE,Equipment.Mod.DRILL);
        assertEquals(8,vein.size());assertTrue(vein.stream().allMatch(v->v.getType()==Material.IRON_ORE&&!v.equals(b)));
        assertTrue(PoweredTools.plan(b,Material.STONE,Equipment.Mod.DRILL).isEmpty());
        for(int i=0;i<6;i++)b.getRelative(0,i,0).setType(Material.OAK_LOG);
        assertTrue(PoweredTools.plan(b,Material.OAK_LOG,Equipment.Mod.AXE).isEmpty());
        var leaf=b.getRelative(1,6,0);leaf.setType(Material.OAK_LEAVES);
        var data=(org.bukkit.block.data.type.Leaves)leaf.getBlockData();
        data.setPersistent(true);leaf.setBlockData(data,false);
        assertTrue(PoweredTools.plan(b,Material.OAK_LOG,Equipment.Mod.AXE).isEmpty());
        data.setPersistent(false);leaf.setBlockData(data,false);
        assertEquals(5,PoweredTools.plan(b,Material.OAK_LOG,Equipment.Mod.AXE).size());
        var tool=ItemStack.of(Material.IRON_PICKAXE);
        assertTrue(PoweredTools.hasDurability(tool));
        tool.editMeta(m->((org.bukkit.inventory.meta.Damageable)m).setDamage(tool.getType().getMaxDurability()-2));
        assertFalse(PoweredTools.hasDurability(tool));
    }
    public static void allProducts(){
        var who=server.addPlayer("Variety");ticks(2);var b=world.getBlockAt(727,70,645);b.getChunk().load();
        who.teleport(b.getLocation().clone().add(1,0,0));
        for(var job:Helpers.all()){
            who.getInventory().clear();
            var item=Helpers.item(job,Helpers.Style.RUNE);
            assertFalse(place(who,b,Material.BARREL,item).isCancelled(),job.id());
            var a=industry.stations.find(b);assertNotNull(a);assertEquals(128,a.capacity(w.cfg));
            a.store=new Production.Stock(0,System.currentTimeMillis()-a.period(w.cfg)*150);
            assertEquals(128,industry.stations.collect(who),job.id());
            assertEquals(128,Backpack.vanilla(job.output(),1).have(who));assertEquals(0,a.store.count());
            assertEquals(0,industry.stations.collect(who));use(who,b,air(),true);assertEquals(Material.AIR,b.getType());
        }
    }
    // This MockBukkit release writes the integer power to its boolean INVERTED key.
    // Model the two independent properties in the test fixture, using the real Paper interface.
    static final class Sensor extends org.mockbukkit.mockbukkit.block.data.DaylightDetectorDataMock {
        int power;
        boolean inverted;
        Sensor(){super(Material.DAYLIGHT_DETECTOR);}
        @Override public int getPower(){return power;}
        @Override public void setPower(int power){this.power=power;}
        @Override public boolean isInverted(){return inverted;}
        @Override public void setInverted(boolean inverted){this.inverted=inverted;}
        @Override public Sensor clone(){var sensor=new Sensor();sensor.power=power;sensor.inverted=inverted;return sensor;}
    }
    public static void electricity(Path dir)throws Exception{
        var who=server.addPlayer("Electrician");var b=world.getBlockAt(2520,70,1816);b.getChunk().load();
        who.teleport(b.getLocation().clone().add(0,0,1));who.setGameMode(GameMode.SURVIVAL);
        assertFalse(place(who,b,Material.BARREL,make("hammer")).isCancelled());
        var sites=industry.stations;var a=sites.find(b);assertNotNull(a);
        for(var face:List.of(BlockFace.NORTH,BlockFace.SOUTH)){
            var copper=b.getRelative(face);copper.setType(Material.WAXED_WEATHERED_COPPER);
            var detector=copper.getRelative(0,1,0);detector.setType(Material.DAYLIGHT_DETECTOR);
            var data=new Sensor();
            data.setInverted(false);data.setPower(face==BlockFace.NORTH?8:7);detector.setBlockData(data,false);
        }
        assertEquals(1,Solar.inspect(b).online());Solar.collect(sites,a,b);assertEquals(1,a.solar);
        var bag=inv(b);bag.addItem(ItemStack.of(Material.IRON_INGOT,3),ItemStack.of(Material.COAL));
        sites.runMachine(a,b);assertEquals(1,a.solar);assertEquals(7,a.charge);
        Solar.collect(sites,a,b);sites.runMachine(a,b);assertEquals(0,a.solar);assertEquals(7,a.charge);
        assertTrue(w.done(who,"solar"));bag.clear();
        var detector=b.getRelative(BlockFace.SOUTH).getRelative(0,1,0);
        var data=(org.bukkit.block.data.type.DaylightDetector)detector.getBlockData();
        data.setPower(15);data.setInverted(true);detector.setBlockData(data,false);
        assertEquals(1,Solar.inspect(b).online());
        data.setInverted(false);detector.setBlockData(data,false);assertEquals(2,Solar.inspect(b).online());
        for(int i=0;i<20;i++)Solar.collect(sites,a,b);
        sites.runMachine(a,b);assertEquals(16,a.solar);
        var store=new StationStore(dir.resolve("new.yml"));store.save(List.of(a));assertEquals(16,store.load(1000).getFirst().solar);
        b.getRelative(BlockFace.NORTH).setType(Material.AIR);b.getRelative(BlockFace.SOUTH).setType(Material.AIR);
        assertEquals(0,Solar.inspect(b).online());
    }
}
