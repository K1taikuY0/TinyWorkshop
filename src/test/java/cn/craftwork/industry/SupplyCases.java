package cn.craftwork.industry;

import cn.craftwork.*;
import cn.craftwork.guide.GuidePlugin;
import cn.craftwork.rules.Production;
import static cn.craftwork.OfflineTest.*;
import static cn.craftwork.Items.*;
import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.*;
import java.util.*;
import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.*;
import org.bukkit.persistence.PersistentDataType;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

public final class SupplyCases {
    private static PlayerMock player(String name){
        var who=server.addPlayer(name);ticks(2);who.setGameMode(GameMode.SURVIVAL);who.getInventory().clear();
        return who;
    }
    private static Block block(PlayerMock who,int x){
        var b=world.getBlockAt(x,71,804);
        b.getChunk().load();who.teleport(b.getLocation().clone().add(1,0,0));
        return b;
    }
    private static Stations.Node placeNode(PlayerMock who,Block b,String id){
        b.getChunk().load();
        assertFalse(place(who,b,Material.BARREL,make(id)).isCancelled());
        return Objects.requireNonNull(industry.stations.find(b));
    }
    private static void look(PlayerMock who,Block b){
        who.teleport(b.getLocation().clone().add(1,0,0));use(who,b,GuidePlugin.compass(),false);
    }
    private static int amount(Inventory inv,Material m){
        return Arrays.stream(inv.getStorageContents()).filter(i->plain(i,m)).mapToInt(ItemStack::getAmount).sum();
    }
    public static void singleRoute(boolean tech) throws Exception{
        var who=player(tech?"HarborTech":"HarborMagic");var bag=who.getInventory();
        var config=w.getDataFolder().toPath().resolve("config.yml");var original=Files.readString(config);
        var b=block(who,tech?824:856);
        String route=tech?"industry":"magic",other=tech?"magic":"industry";
        try{
            Files.writeString(config,original.replace("  "+other+": true","  "+other+": false"));reload();
            assertTrue(w.on(route));assertFalse(w.on(other));
            String part=tech?"shaft":"sigil";
            bag.addItem(ItemStack.of(Material.BARREL),make(part));
            who.performCommand("wf depot");
            assertNull(top(who).getItem(tech?24:20));click(who,tech?20:24);
            var item=find(who,"depot");assertNotNull(item);assertEquals(0,Backpack.tagged(part,1).have(who));
            assertFalse(place(who,b,Material.BARREL,item).isCancelled());
            var depot=industry.stations.find(b);assertNotNull(depot);
            var job=placeNode(who,b.getRelative(0,0,2),tech?"helper_sugar_cane":"helper_cod");
            job.store=new Production.Stock(6,System.currentTimeMillis());
            assertEquals(6,industry.stations.depots.collect(depot));
            assertTrue(w.done(who,"depot_delivery"));assertEquals(3,Camp.slots(w,who));
            w.achieve(who,"fishing");assertEquals(4,Camp.slots(w,who));
            look(who,b);
            if(tech){
                assertNull(top(who).getItem(24));
                var hammer=b.getRelative(2,0,0);placeNode(who,hammer,"hammer");inv(hammer).setItem(0,ItemStack.of(Material.COAL));
                var machine=b.getRelative(4,0,0);var assembler=placeNode(who,machine,"assembler");
                assertFalse(place(who,b.getRelative(3,0,0),Material.IRON_BARS,make("shaft")).isCancelled());
                look(who,machine);click(who,33);assertEquals(depot.token,assembler.supply);
                click(who,31);click(who,20);assertEquals(Assembly.PAPER,assembler.plan);
                industry.stations.runMachine(assembler,machine);
                assertTrue(amount(inv(b),Material.PAPER)>=3);assertTrue(inv(machine).isEmpty());
            }else{
                var lamp=b.getRelative(BlockFace.UP);lamp.setType(Material.LANTERN);
                use(who,lamp,make("wand"),false);assertTrue(w.markedLight(lamp));
                var fire=b.getRelative(BlockFace.EAST);fire.setType(Material.CAMPFIRE);
                var data=(org.bukkit.block.data.Lightable)fire.getBlockData();
                data.setLit(true);fire.setBlockData(data);
                assertEquals("",industry.stations.depots.missing(b));
                look(who,b);click(who,24);assertTrue(depot.stove);
                industry.stations.depots.pulse();assertTrue(amount(inv(b),Material.COOKED_COD)>0);
                int raw=amount(inv(b),Material.COD);
                data.setLit(false);fire.setBlockData(data);industry.stations.depots.pulse();
                assertEquals(raw,amount(inv(b),Material.COD));
                data.setLit(true);fire.setBlockData(data);lamp.setType(Material.AIR);industry.stations.depots.pulse();
                assertEquals(raw,amount(inv(b),Material.COD));
            }
            assertTrue(w.done(who,tech?"linked_batch":"stove"));
            assertFalse(w.done(who,tech?"stove":"linked_batch"));
            w.achieve(who,"grove_boss");assertEquals(5,Camp.slots(w,who));
            who.performCommand("wf camp");assertTrue(displayed(who).contains("✓ 安家"));assertTrue(displayed(who).contains("✓ 远行"));
            for(int n=0;n<4;n++)placeNode(who,b.getRelative(-1-n,0,1),"farmer");
            assertTrue(place(who,b.getRelative(0,0,3),Material.BARREL,make("farmer")).isCancelled());
        }finally{Files.writeString(config,original);reload();}
    }
    public static void pickup(){
        var owner=player("DepotOwner");var pal=player("OtherDepot");var b=block(owner,888);
        var bin=placeNode(owner,b,"depot");
        var far=b.getRelative(6,0,0);var backup=placeNode(owner,far,"depot");
        var other=b.getRelative(1,0,2);var foreign=placeNode(pal,other,"depot");
        var help=placeNode(owner,b.getRelative(1,0,1),"helper_salmon");
        help.store=new Production.Stock(37,System.currentTimeMillis());
        bin.reserve=8;var depots=industry.stations.depots;
        assertEquals(0,depots.collect(foreign));assertEquals(0,depots.collect(backup));
        var inv=inv(b);
        for(int i=0;i<inv.getSize();i++)inv.setItem(i,ItemStack.of(Material.STONE,64));
        assertEquals(0,depots.collect(bin));assertEquals(37,help.store.count());
        inv.setItem(4,ItemStack.of(Material.SALMON,60));
        depots.pulse();assertEquals(64,amount(inv,Material.SALMON));assertEquals(33,help.store.count());
        assertTrue(inv(other).isEmpty());assertTrue(inv(far).isEmpty());
        inv.setItem(5,null);assertEquals(25,depots.collect(bin));assertEquals(8,help.store.count());
        assertEquals(0,depots.collect(bin));assertEquals(89,amount(inv,Material.SALMON));
        bin.paused=true;depots.pulse();assertEquals(8,amount(inv(far),Material.SALMON));
        assertEquals(0,help.store.count());assertTrue(inv(other).isEmpty());
        var distant=placeNode(owner,b.getRelative(-9,0,0),"helper_cod");
        distant.store=new Production.Stock(4,System.currentTimeMillis());bin.paused=false;
        depots.pulse();assertEquals(4,distant.store.count());
        var custom=placeNode(owner,b.getRelative(0,0,3),"farmer");
        custom.product="honey";custom.store=new Production.Stock(24,System.currentTimeMillis());
        inv.clear();depots.pulse();assertEquals(8,custom.store.count());assertTrue(inv.containsAtLeast(produce("honey",1),16));
    }
    public static void linkedChain(){
        var who=player("FireworkMaker");var other=player("Neighbor");
        var b=block(who,932);
        var bin=placeNode(who,b,"depot");
        var hammer=placeNode(who,b.getRelative(0,0,2),"hammer");
        var left=placeNode(who,b.getRelative(-2,0,2),"assembler");
        var right=placeNode(who,b.getRelative(2,0,2),"assembler");
        for(int i:new int[]{1,-1})assertFalse(place(who,b.getRelative(i,0,2),Material.IRON_BARS,make("shaft")).isCancelled());
        inv(hammer.block()).setItem(0,ItemStack.of(Material.CHARCOAL,2));
        left.plan=Assembly.PAPER;right.plan=Assembly.ROCKET;
        left.supply=right.supply=bin.token;
        var sites=industry.stations;
        var binInv=inv(b);
        binInv.addItem(ItemStack.of(Material.SUGAR_CANE,3),ItemStack.of(Material.GUNPOWDER,3));
        for(int i=2;i<binInv.getSize();i++)binInv.setItem(i,ItemStack.of(Material.STONE,64));
        sites.runMachine(left,left.block());assertEquals(3,amount(binInv,Material.SUGAR_CANE));
        assertEquals(0,hammer.charge);assertEquals(2,amount(inv(hammer.block()),Material.CHARCOAL));
        binInv.setItem(3,null);
        sites.runMachine(left,left.block());assertEquals(3,amount(binInv,Material.PAPER));
        for(int i=0;i<3;i++)sites.runMachine(right,right.block());
        assertEquals(9,Arrays.stream(binInv.getStorageContents()).filter(x->x!=null&&x.isSimilar(Assembly.ROCKET.product())).mapToInt(ItemStack::getAmount).sum());
        assertTrue(binInv.containsAtLeast(Assembly.ROCKET.product(),9));
        assertEquals(0,amount(binInv,Material.PAPER));assertEquals(0,amount(binInv,Material.GUNPOWDER));
        assertEquals(w.cfg.coal()-4,hammer.charge);
        var friendBin=placeNode(other,b.getRelative(0,0,1),"depot");
        inv(friendBin.block()).addItem(ItemStack.of(Material.SUGAR_CANE,3));
        left.supply=friendBin.token;sites.runMachine(left,left.block());
        assertEquals(3,amount(inv(friendBin.block()),Material.SUGAR_CANE));
        left.supply=bin.token;
        var next=placeNode(who,b.getRelative(-2,0,1),"depot");
        inv(next.block()).addItem(ItemStack.of(Material.SUGAR_CANE,3));
        inv(left.block()).addItem(ItemStack.of(Material.SUGAR_CANE,3));
        b.setType(Material.AIR);sites.runMachine(left,left.block());
        assertEquals(w.cfg.coal()-4,hammer.charge);
        assertEquals(3,amount(inv(next.block()),Material.SUGAR_CANE));
        assertEquals(3,amount(inv(left.block()),Material.SUGAR_CANE));
        look(who,left.block());click(who,33);assertTrue(left.supply.isEmpty());
        sites.runMachine(left,left.block());assertTrue(amount(inv(left.block()),Material.PAPER)>=3);
        assertEquals(3,amount(inv(next.block()),Material.SUGAR_CANE));
    }
    public static void refill(){
        var who=player("Restocker");var bag=who.getInventory();var b=block(who,963);
        placeNode(who,b,"depot");var bin=inv(b);
        bag.setItem(10,ItemStack.of(Material.TORCH,28));bag.setItem(11,ItemStack.of(Material.BREAD,6));
        bag.setItemInOffHand(ItemStack.of(Material.TORCH,64));
        bin.addItem(ItemStack.of(Material.TORCH,64),ItemStack.of(Material.COOKED_BEEF,16),meal("honey"));
        look(who,b);click(who,11);assertTrue(w.done(who,"ready"));
        assertEquals(32,amount(bag,Material.TORCH));assertEquals(2,amount(bag,Material.COOKED_BEEF));
        assertEquals(60,amount(bin,Material.TORCH));assertEquals(14,amount(bin,Material.COOKED_BEEF));
        click(who,11);assertEquals(60,amount(bin,Material.TORCH));assertEquals(14,amount(bin,Material.COOKED_BEEF));
        assertEquals(64,bag.getItemInOffHand().getAmount());
        var rocket=Assembly.ROCKET.product();rocket.setAmount(42);
        var powerTwo=rocket.clone();powerTwo.editMeta(org.bukkit.inventory.meta.FireworkMeta.class,m->m.setPower(2));
        bin.addItem(powerTwo.clone(),rocket.clone());click(who,15);
        assertTrue(bag.containsAtLeast(rocket,24));assertFalse(bag.containsAtLeast(rocket,25));
        assertTrue(bin.containsAtLeast(powerTwo,42));assertTrue(bin.containsAtLeast(rocket,18));
        bin.addItem(ItemStack.of(Material.ARROW,12));
        click(who,13);assertEquals(12,amount(bag,Material.ARROW));assertEquals(0,amount(bin,Material.ARROW));
        full(who);bin.addItem(ItemStack.of(Material.ARROW,12));
        var result=Stash.refill(bin,bag,Supplies.Kit.HUNT);
        assertEquals(0,result.total());assertEquals(12,amount(bin,Material.ARROW));
        assertEquals(32,result.remaining());assertEquals(8,result.hungry());
    }
    public static void tidy(){
        var who=player("Sorter");var bag=who.getInventory();var b=block(who,988);
        placeNode(who,b,"depot");var bin=inv(b);
        var custom=ItemStack.of(Material.COD,3);custom.editMeta(m->m.displayName(net.kyori.adventure.text.Component.text("keep")));
        bin.setItem(0,ItemStack.of(Material.COD,63));bin.setItem(1,produce("honey",1));
        for(int i=2;i<bin.getSize();i++)bin.setItem(i,ItemStack.of(Material.STONE,64));
        bag.setItem(1,ItemStack.of(Material.COD,4));bag.setItem(9,custom.clone());bag.setItem(10,ItemStack.of(Material.COD,6));
        bag.setItem(11,produce("honey",3));bag.setItem(12,ItemStack.of(Material.WHEAT,5));
        bag.setItemInOffHand(ItemStack.of(Material.COD,7));
        look(who,b);click(who,23);
        assertEquals(64,amount(bin,Material.COD));assertEquals(5,bag.getItem(10).getAmount());
        assertEquals(4,bag.getItem(1).getAmount());assertEquals(7,bag.getItemInOffHand().getAmount());
        bin.setItem(3,null);assertEquals(5,Stash.tidy(bag,bin));
        assertEquals(custom,bag.getItem(9));assertEquals(3,bag.getItem(11).getAmount());assertEquals(5,bag.getItem(12).getAmount());
        assertEquals(0,Stash.tidy(bag,bin));assertEquals(69,amount(bin,Material.COD));
    }

    public static void stove(){
        var who=player("Oven");var b=block(who,1025);
        var depot=placeNode(who,b,"depot");var bin=inv(b);
        look(who,b);click(who,24);assertFalse(depot.stove);
        var named=ItemStack.of(Material.BEEF,3);named.editMeta(m->m.displayName(net.kyori.adventure.text.Component.text("reserve")));
        bin.addItem(named.clone());assertEquals(-1,Stash.cook(bin,0));assertTrue(bin.containsAtLeast(named,3));
        int cursor=0;
        for(var dish:Supplies.DISHES)bin.addItem(ItemStack.of(dish.raw(),20));
        for(int j=0;j<Supplies.COOK_LIMIT;j++){
            for(var dish:Supplies.DISHES){
                cursor=Stash.cook(bin,cursor);assertTrue(cursor>=0);
                assertEquals(j+1,amount(bin,dish.cooked()));
                assertEquals(19-j,amount(bin,dish.raw()));
            }
        }
        assertEquals(-1,Stash.cook(bin,cursor));assertTrue(bin.containsAtLeast(named,3));
        bin.clear();
        for(int i=0;i<bin.getSize();i++)bin.setItem(i,ItemStack.of(Material.STONE,64));
        bin.setItem(2,ItemStack.of(Material.COD,2));
        assertEquals(-1,Stash.cook(bin,0));assertEquals(2,amount(bin,Material.COD));
        bin.setItem(3,ItemStack.of(Material.SALMON));assertEquals(2,Stash.cook(bin,0));assertEquals(1,amount(bin,Material.COOKED_SALMON));
    }
    public static void stale(){
        var who=player("KeepsKeys");var b=block(who,1054);var bin=placeNode(who,b,"depot");
        inv(b).addItem(ItemStack.of(Material.TORCH,8));
        look(who,b);press(who,11,ClickType.LEFT);who.teleport(b.getLocation().clone().add(10,0,0));ticks(1);
        assertEquals(0,amount(who.getInventory(),Material.TORCH));assertEquals(8,amount(inv(b),Material.TORCH));
        var other=player("LostKeys");other.teleport(b.getLocation());assertTrue(w.inspect(other,b));
        assertTrue(use(other,b,air(),false).isCancelled());assertEquals(8,amount(inv(b),Material.TORCH));
        look(who,b);who.setGameMode(GameMode.CREATIVE);click(who,11);
        assertEquals(8,amount(inv(b),Material.TORCH));who.setGameMode(GameMode.SURVIVAL);
        look(who,b);bin.owner=other.getUniqueId();click(who,11);
        assertEquals(8,amount(inv(b),Material.TORCH));assertEquals(0,amount(who.getInventory(),Material.TORCH));
        bin.owner=who.getUniqueId();
        look(who,b);click(who,29);click(who,21);assertEquals(8,bin.reserve);click(who,21);assertEquals(16,bin.reserve);click(who,21);assertEquals(0,bin.reserve);
        click(who,19);assertTrue(bin.paused);assertNull(top(who).getItem(20));
    }
    public static void persist(Path dir)throws Exception{
        var store=new StationStore(dir.resolve("camp.yml"));
        var depot=new Stations.Node("depot",p.getUniqueId(),10);
        depot.reserve=16;depot.paused=true;depot.cursor=5;depot.stove=true;
        var assembler=new Stations.Node("assembler",p.getUniqueId(),10);assembler.supply=depot.token;
        var legacy=new Stations.Node("farmer",p.getUniqueId(),10);legacy.level=3;legacy.store=new Production.Stock(6,1234);
        store.save(List.of(depot,assembler,legacy));
        var loaded=store.load(99);
        assertTrue(loaded.getFirst().paused);assertTrue(loaded.getFirst().stove);assertEquals(16,loaded.getFirst().reserve);
        assertEquals(5,loaded.getFirst().cursor);assertEquals(depot.token,loaded.get(1).supply);assertFalse(loaded.getLast().paused);
        assertEquals(legacy.store,loaded.getLast().store);assertEquals(3,loaded.getLast().level);
        var path=dir.resolve("camp.yml");var good=Files.readString(path);
        for(String[] pair:new String[][]{{"reserve: 16","reserve: -1"},{"cursor: 5","cursor: 7"},{"supply: "+depot.token,"supply: bad"}}){
            String bad=good.replace(pair[0],pair[1]);assertNotEquals(good,bad);
            Files.writeString(path,bad);assertThrows(java.io.IOException.class,()->store.load(99));
            assertEquals(bad,Files.readString(path));
        }
        var old=Files.readString(w.getDataFolder().toPath().resolve("config.yml"))
            .replace("  camp-bonus: 2\n","").replace("  supply: true\n","");
        var file=dir.resolve("config.yml");Files.writeString(file,old);
        var config=Settings.load(file.toFile());assertTrue(config.on("supply"));assertEquals(2,config.campBonus());
        Files.writeString(file,old.replace("limit: 3","limit: 7"));
        assertEquals(0,Settings.load(file.toFile()).campBonus());
        Files.writeString(file,old.replace("limit: 3","limit: 7\n  camp-bonus: 3"));
        assertThrows(IllegalArgumentException.class,()->Settings.load(file.toFile()));
    }

    public static void caps(Path dir)throws Exception{
        var who=player("Limits");var b=block(who,1350);
        var hammer=placeNode(who,b,"hammer");
        assertFalse(place(who,b.getRelative(1,0,0),Material.IRON_BARS,make("shaft")).isCancelled());
        var machine=b.getRelative(2,0,0);var assembler=placeNode(who,machine,"assembler");
        var shared=b.getRelative(0,0,2);var depot=placeNode(who,shared,"depot");
        look(who,machine);click(who,31);click(who,20);assertEquals(Assembly.PAPER,assembler.plan);
        for(int n:new int[]{24,48,96,0,24}){click(who,24);assertEquals(n,assembler.limit);}
        inv(b).addItem(ItemStack.of(Material.COAL,2));assembler.supply=depot.token;
        var source=inv(shared);source.setItem(0,ItemStack.of(Material.SUGAR_CANE,12));source.setItem(1,ItemStack.of(Material.PAPER,22));
        var sites=industry.stations;
        sites.runMachine(assembler,machine);
        assertEquals(0,hammer.charge);assertEquals(2,amount(inv(b),Material.COAL));assertEquals(12,amount(source,Material.SUGAR_CANE));
        source.setItem(1,ItemStack.of(Material.PAPER,21));sites.runMachine(assembler,machine);
        assertEquals(24,amount(source,Material.PAPER));assertEquals(9,amount(source,Material.SUGAR_CANE));
        assertEquals(w.cfg.coal()-1,hammer.charge);
        assertFalse(w.done(who,"restock"));assertTrue(w.done(who,"linked_batch"));
        var db=new StationStore(dir.resolve("capped.yml"));db.save(List.of(assembler,depot));
        assertEquals(24,db.load(3).getFirst().limit);
        look(who,machine);click(who,31);click(who,24);
        assertEquals(Assembly.STICK,assembler.plan);assertEquals(0,assembler.limit);
        source.clear();source.addItem(ItemStack.of(Material.BAMBOO,2));sites.runMachine(assembler,machine);
        assertEquals(1,amount(source,Material.STICK));assertEquals(0,amount(source,Material.BAMBOO));
        assembler.plan=Assembly.TORCH;source.addItem(ItemStack.of(Material.COAL));sites.runMachine(assembler,machine);
        assertEquals(4,amount(source,Material.TORCH));
        assembler.plan=Assembly.BREAD;source.addItem(ItemStack.of(Material.WHEAT,3));sites.runMachine(assembler,machine);
        assertEquals(1,amount(source,Material.BREAD));
        source.clear();assembler.plan=Assembly.ROCKET;assembler.limit=24;
        source.addItem(ItemStack.of(Material.PAPER),ItemStack.of(Material.GUNPOWDER));
        var fake=Assembly.ROCKET.product();fake.setAmount(24);fake.editMeta(org.bukkit.inventory.meta.FireworkMeta.class,m->m.setPower(2));
        source.addItem(fake);sites.runMachine(assembler,machine);
        assertTrue(source.containsAtLeast(Assembly.ROCKET.product(),3));assertTrue(source.containsAtLeast(fake,24));
    }

    public static void disabled()throws Exception{
        var config=w.getDataFolder().toPath().resolve("config.yml");var original=Files.readString(config);
        var owner=player("OffSwitch");var b=block(owner,1442);
        var bin=placeNode(owner,b,"depot");var helper=placeNode(owner,b.getRelative(0,0,1),"helper_cod");
        helper.store=new Production.Stock(7,System.currentTimeMillis());var sites=industry.stations;
        var a=placeNode(owner,b.getRelative(2,0,0),"assembler");a.supply=bin.token;
        try{
            assertNotNull(sites.depots.linked(a,a.block()));
            Files.writeString(config,original.replace("  supply: true","  supply: false"));reload();
            assertFalse(w.on("supply"));assertNull(guide.paths.byId("stove"));assertNull(guide.paths.byId("linked_batch"));
            assertNull(guide.paths.byId("depot_delivery"));assertNull(sites.depots.linked(a,a.block()));
            assertEquals(0,sites.depots.collect(bin));sites.depots.pulse();
            assertEquals(7,helper.store.count());assertTrue(inv(b).isEmpty());
            assertTrue(place(owner,b.getRelative(1,0,1),Material.BARREL,make("depot")).isCancelled());
            look(owner,b);assertNotNull(top(owner).getItem(22));assertNull(top(owner).getItem(29));assertNull(top(owner).getItem(11));
            Files.writeString(config,original.replace("  supply: true","  supply: wrong"));
            assertThrows(IllegalArgumentException.class,OfflineTest::reload);assertFalse(w.on("supply"));
        }finally{Files.writeString(config,original);reload();}
        assertNotNull(sites.depots.linked(a,a.block()));assertEquals(7,sites.depots.collect(bin));
    }

    public static void largeKit(){
        var who=player("LongTrip");var bag=who.getInventory();var b=block(who,2872);
        b.setType(Material.BARREL);var bin=inv(b);
        bin.addItem(ItemStack.of(Material.TORCH,64),ItemStack.of(Material.BREAD,16));
        var result=Stash.refill(bin,bag,Supplies.Kit.MINE,true);
        assertEquals(48,result.supplies());assertEquals(12,result.food());assertEquals(16,amount(bin,Material.TORCH));
        assertEquals(0,Stash.refill(bin,bag,Supplies.Kit.MINE,true).total());
    }
    /** Supply only ordinary raw materials and station items. No achievement flags are set by the fixture. */
    public static PlayerMock playThrough(boolean tech)throws Exception{
        int x=tech?3608:3704;String other=tech?"magic":"industry";
        var config=w.getDataFolder().toPath().resolve("config.yml");var original=Files.readString(config);
        try{
            Files.writeString(config,original.replace("  "+other+": true","  "+other+": false"));reload();
            var who=player(tech?"CompleteGear":"CompleteRune");var bag=who.getInventory();
            who.performCommand("wf");click(who,4);click(who,31);click(who,20);
            var b=block(who,x);var piece=find(who,"farmer").clone();
            assertFalse(place(who,b,Material.BARREL,piece).isCancelled());bag.remove(piece);
            var job=industry.stations.find(b);assertNotNull(job);assertTrue(w.done(who,"helper"));
            var plot=b.getRelative(0,0,-2);plot.setType(Material.WHEAT,false);grow(plot);
            use(who,plot,ItemStack.of(Material.SUNFLOWER),true);var seed=find(who,"seed_honey").clone();
            var bed=b.getRelative(0,0,-3);assertFalse(place(who,bed,Material.WHEAT,seed).isCancelled());
            grow(bed);use(who,bed,air(),false);
            assertEquals("craft",Journey.current(w,who).id());assertTrue(Journey.claim(w,who,"home").contains("领取「"));
            var hammer=b.getRelative(2,0,0);
            if(tech){
                var source=placeNode(who,hammer,"hammer");var in=inv(hammer);
                in.addItem(ItemStack.of(Material.IRON_INGOT,3),ItemStack.of(Material.COAL));
                for(int i=0;i<3;i++)industry.stations.runMachine(source,hammer);
                assertTrue(w.done(who,"forge"));
                for(var stack:in.getStorageContents())if(id(stack).equals("shaft"))bag.addItem(stack.clone());
                assertEquals(3,Backpack.tagged("shaft",1).have(who));in.clear();
                bag.setItemInOffHand(ItemStack.of(Material.IRON_AXE));who.performCommand("wf gear");click(who,24);click(who,22);
                assertTrue(Equipment.Mod.AXE.installed(bag.getItemInOffHand()));
            }else{
                var lamp=b.getRelative(-1,0,0);lamp.setType(Material.LANTERN);
                use(who,lamp,make("wand"),false);
                for(int i=0;i<2;i++){look(who,lamp);click(who,31);}
                assertEquals(2,Backpack.tagged("sigil",1).have(who));
                bag.setItemInOffHand(ItemStack.of(Material.IRON_HELMET));who.performCommand("wf magic");click(who,25);click(who,20);click(who,22);
                assertTrue(Equipment.Mod.SIGHT.installed(bag.getItemInOffHand()));
            }
            assertEquals("ready",Journey.current(w,who).id());assertTrue(Journey.claim(w,who,"craft").contains("领取「"));
            var depotBlock=b.getRelative(0,0,2);
            assertEquals(1,Backpack.vanilla(Material.BARREL,1).have(who));
            assertEquals(tech?2:1,Backpack.tagged(tech?"shaft":"sigil",1).have(who));
            who.performCommand("wf depot");click(who,tech?20:24);var depotItem=find(who,"depot").clone();
            assertFalse(place(who,depotBlock,Material.BARREL,depotItem).isCancelled());bag.remove(depotItem);
            var depot=industry.stations.find(depotBlock);var cabinet=inv(depotBlock);
            job.store=new Production.Stock(0,System.currentTimeMillis()-job.period(w.cfg));
            assertEquals(1,industry.stations.depots.collect(depot));assertTrue(w.done(who,"depot_delivery"));
            if(tech){
                var machine=b.getRelative(4,0,0);var assembler=placeNode(who,machine,"assembler");
                assertFalse(place(who,b.getRelative(3,0,0),Material.IRON_BARS,find(who,"shaft")).isCancelled());
                look(who,machine);click(who,33);click(who,31);click(who,20);
                cabinet.addItem(ItemStack.of(Material.SUGAR_CANE,3));
                industry.stations.runMachine(assembler,machine);
                assertEquals(3,amount(cabinet,Material.PAPER));
            }else{
                var lamp=depotBlock.getRelative(0,1,0);lamp.setType(Material.LANTERN);
                use(who,lamp,make("wand"),false);
                var fire=depotBlock.getRelative(1,0,0);fire.setType(Material.CAMPFIRE);
                var flame=(org.bukkit.block.data.Lightable)fire.getBlockData();flame.setLit(true);fire.setBlockData(flame,false);
                look(who,depotBlock);click(who,24);cabinet.addItem(ItemStack.of(Material.COD));industry.stations.depots.pulse();
                assertEquals(1,amount(cabinet,Material.COOKED_COD));
            }
            cabinet.addItem(ItemStack.of(Material.TORCH,12));look(who,depotBlock);click(who,11);
            assertTrue(w.done(who,"ready"));assertTrue(Camp.processing(w,who));assertEquals("hunt",Journey.current(w,who).id());
            assertTrue(Journey.claim(w,who,"ready").contains("领取「"));
            assertTrue(bag.contains(Material.CARVED_PUMPKIN));assertTrue(bag.contains(Material.BLAST_FURNACE));
            assertFalse(w.done(who,tech?"inscribe":"forge"));return who;
        }finally{Files.writeString(config,original);reload();}
    }
}
