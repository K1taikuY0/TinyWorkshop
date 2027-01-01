package cn.craftwork.guide;

import cn.craftwork.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import org.bukkit.*;
import org.bukkit.entity.Pig;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.*;
import org.bukkit.persistence.PersistentDataType;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import static org.junit.jupiter.api.Assertions.*;
import static cn.craftwork.Items.*;
import static cn.craftwork.OfflineTest.*;

/** Capture only labels and materials of a disposable test player. Never export player or world data. */
public final class MenuSamples {
    record Cell(String label,List<String> detail,String icon,String model,boolean action) {}
    record Sheet(String heading,Map<Integer,Cell> slots,Map<Integer,String> to) {}
    final Map<String,Sheet> screens=new LinkedHashMap<>();
    final PlayerMock who=server.addPlayer("Sample");
    MenuSamples(){ticks(2);who.setGameMode(GameMode.SURVIVAL);}
    private Sheet record(String key){
        var inv=top(who);
        var current=(Screen)inv.getHolder();
        var plain=PlainTextComponentSerializer.plainText();
        Map<Integer,Cell> cells=new TreeMap<>();
        for(int i=0;i<54;i++){
            var item=inv.getItem(i);
            if(item==null||item.getType().isAir()||!current.models.containsKey(i))continue;
            var m=item.getItemMeta();
            var notes=m.hasLore()?m.lore().stream().map(plain::serialize).toList():List.<String>of();
            cells.put(i,new Cell(plain.serialize(m.itemName()),notes,item.getType().name(),current.models.get(i),current.action(i)!=null));
        }
        assertFalse(cells.isEmpty());
        Sheet sheet=new Sheet(current.title,cells,new TreeMap<>());
        assertNull(screens.put(key,sheet),key);return sheet;
    }
    private Sheet run(String key,String act,int... slots){
        assertTrue(who.performCommand(("wf "+act).trim()));
        for(int slot:slots)click(who,slot);
        return record(key);
    }
    private void link(String key,int slot,String dest){
        var sheet=screens.get(key);
        var cell=sheet.slots.get(slot);assertNotNull(cell,key+" "+slot);assertTrue(cell.action,key+" "+slot);
        sheet.to.put(slot,dest);
    }
    private void walk(){
        run("home","");
        run("start","start");run("orders","orders");run("recipes","recipes");
        run("awards","awards");run("gates","gates");run("crops","crops");
        run("wild","wild");run("bosses","bosses");link("bosses",40,"wild");run("ward","ward");run("line","industry",31);
        run("help","",43);run("empty","stations");
        link("home",2,"start");link("home",4,"step_helper");link("home",6,"orders");
        link("home",22,"recipes");link("home",37,"stations");link("home",38,"stations");
        link("home",39,"crops");link("home",40,"awards");link("home",41,"bosses");link("home",42,"gates");link("home",43,"help");
        int i=0;
        for(var lane:Paths.LANES){
            String id=lane.id(),act=id.equals("adventure")?"boss":id;
            run(id,act);link("home",11+i++,id);link(id,47,"recipes");link(id,51,"awards");
            int slot=20;
            for(var g:guide.paths.lane(id)){
                String key="step_"+g.id();
                run(key,act,slot);link(id,slot++,key);
                if(!g.recipe().isEmpty())link(key,29,"recipe_"+g.recipe());
                if(g.feature().equals("boss"))link(key,33,"bosses");
                if(!id.equals("adventure"))link(key,33,switch(id){
                    case "helpers"->"stations"; case "farm"->"crops"; case "industry"->"line"; default->"ward";
                });
            }
        }
        link("industry",31,"line");link("helpers",31,"stations");link("farm",31,"crops");link("magic",31,"ward");
        link("adventure",31,"wild");link("adventure",30,"gates");link("adventure",32,"bosses");link("ward",47,"recipe_wand");
        link("line",20,"recipe_hammer");link("line",22,"recipe_assembler");link("line",40,"stations");
        link("bosses",20,"step_pumpkin");link("bosses",22,"step_forge_boss");link("bosses",24,"step_tide_boss");
        link("orders",31,"crops");link("awards",31,"step_helper");link("recipes",40,"stations");link("empty",22,"recipes");
        for(int n=0;n<3;n++){
            int slot=20+n*2;
            run("order"+n,"orders",slot);link("orders",slot,"order"+n);link("order"+n,30,"orders");
        }
        i=0;
        for(var entry:w.cfg.breeding().routes()){
            int slot=11+i%3*2+i/3*18;
            String key="cross_"+entry.result();
            run(key,"crops",slot);link("crops",slot,key);
            if(screens.get(key).slots.get(19).action)link(key,19,"cross_"+entry.field());
            if(screens.get(key).slots.get(21).action)link(key,21,"cross_"+entry.hand());
            i++;
        }
        i=0;
        for(var id:w.cfg.recipes().keySet()){
            String key="recipe_"+id;
            run(key,"recipes",19+i);link("home",28+i,key);link("recipes",19+i,key);link(key,40,"recipes");i++;
        }
        run("ready","start",31);run("ready_recipe","recipes",19);
        screens.get("ready").to.putAll(screens.get("home").to);
        link("ready",2,"recipes");link("ready",28,"ready_recipe");link("ready_recipe",40,"recipes");
        var b=world.getBlockAt(501,70,501);b.getChunk().load();who.teleport(b.getLocation().clone().add(1,0,0));
        b.setType(Material.WHEAT);grow(b);look(b,"field");link("field",40,"crops");
        b.setType(Material.CAULDRON);who.getInventory().addItem(produce("honey",2));look(b,"kitchen");link("kitchen",40,"crops");
        b.setType(Material.CAMPFIRE);b.getRelative(2,0,0).setType(Material.LANTERN);look(b,"fire");link("fire",22,"ward");
        look(b.getRelative(2,0,0),"lantern");link("lantern",24,"ward");
        b.setType(Material.CARVED_PUMPKIN);b.getRelative(0,-1,0).setType(Material.HAY_BLOCK);look(b,"altar");link("altar",24,"bosses");
        var pig=world.spawn(who.getLocation(),Pig.class);
        pig.getPersistentDataContainer().set(TRAIT,PersistentDataType.STRING,"寻菌、随铃");
        server.getPluginManager().callEvent(new PlayerInteractEntityEvent(who,pig,EquipmentSlot.HAND));
        record("pig");pig.remove();
        b.setType(Material.AIR);assertFalse(place(who,b,Material.BARREL,make("farmer")).isCancelled());look(b,"helper");
        var hammer=b.getRelative(1,0,0);assertFalse(place(who,hammer,Material.BARREL,make("hammer")).isCancelled());
        look(hammer,"machine");
        var machine=b.getRelative(3,0,0);assertFalse(place(who,machine,Material.BARREL,make("assembler")).isCancelled());
        look(machine,"assembler");
        var stall=b.getRelative(0,0,2);assertFalse(place(friend,stall,Material.BARREL,make("stall")).isCancelled());
        inv(stall).setItem(0,produce("honey",5));look(stall,"market");
        run("stations","stations");link("stations",50,"line");
        for(var entry:screens.entrySet()){
            var page=entry.getValue();
            for(var cell:page.slots.entrySet())if(cell.getValue().model.equals("menu_home"))link(entry.getKey(),cell.getKey(),"home");
            for(var to:page.to.values())assertTrue(screens.containsKey(to),to);
        }
        assertTrue(screens.size()>60);who.closeInventory();
    }
    private void look(org.bukkit.block.Block b,String id){
        use(who,b,GuidePlugin.compass(),false);record(id);
    }
    public static void capture() throws Exception {
        var sample=new MenuSamples();sample.walk();
        String file=System.getProperty("tinyworkshop.preview");
        if(file!=null)Files.writeString(Path.of(file),new com.google.gson.Gson().toJson(sample.screens));
    }
}
