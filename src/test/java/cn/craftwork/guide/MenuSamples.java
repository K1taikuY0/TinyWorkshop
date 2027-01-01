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
    record Sheet(String heading,Map<Integer,Cell> slots,Map<Integer,String> to,List<String> lines,int columns,boolean diagram) {}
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
        Sheet sheet=new Sheet(current.title,cells,new TreeMap<>(),DialogPages.lines(current).stream().map(plain::serialize).toList(),current.columns,current.diagram);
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
        run("home","");run("start","start");run("tasks","tasks");link("tasks",4,"start");run("orders","orders");run("recipes","recipes");
        run("awards","awards");run("gates","gates");run("crops","crops");run("wild","wild");
        run("bosses","bosses");run("ward","ward");run("line","industry",19);run("products","industry",19,31);
        run("help","tasks",32);run("empty","stations");run("minions","minions");run("pack_empty","pack");
        run("food","farm",21);run("replant","farm",23);run("gear","gear");run("wear","magic",25);
        run("sigil","sigil");
        link("home",4,"start");link("start",40,"tasks");link("tasks",20,"step_helper");
        link("tasks",22,"orders");link("tasks",24,"awards");link("tasks",30,"recipes");
        link("tasks",31,"pack");link("tasks",32,"help");
        int i=0;
        for(var lane:Paths.LANES){
            String id=lane.id(),act=id.equals("adventure")?"boss":id;
            run(id,act);link("home",20+i++,id);
            String goals="goals_"+id;
            run(goals,act,40);link(id,40,goals);
            int slot=20;
            for(var g:guide.paths.lane(id)){
                String key="step_"+g.id();
                run(key,act,40,slot);link(goals,slot++,key);
                if(!g.recipe().isEmpty())link(key,29,"recipe_"+g.recipe());
                if(screens.get(key).slots.containsKey(33))link(key,33,switch(g.id()){
                    case "helper","enhance"->"minions";case "wear","replant"->g.id();
                    case "tool"->"gear";case "inscribe"->"sigil";case "compact"->"pack";
                    case "supplies"->"products";
                    default->switch(id){
                        case "helpers"->"stations";case "farm"->"crops";case "industry"->"line";
                        case "adventure"->"bosses";default->"ward";
                    };
                });
            }
        }
        link("helpers",19,"minions");link("helpers",21,"stations");link("helpers",23,"stations");
        link("helpers",25,"pack");link("helpers",31,"step_trade");
        link("farm",19,"crops");link("farm",21,"food");link("farm",23,"replant");link("farm",25,"step_pig");
        link("industry",19,"line");link("industry",21,"industrial_recipes");link("industry",23,"gear");link("industry",25,"stations");
        run("industrial_recipes","industry",21);link("industrial_recipes",19,"recipe_hammer");
        link("industrial_recipes",20,"recipe_assembler");link("industrial_recipes",21,"recipe_lamp");link("industrial_recipes",31,"products");
        link("magic",19,"recipe_wand");link("magic",21,"sigil");link("magic",23,"ward");link("magic",25,"wear");
        link("adventure",19,"step_prospect");link("adventure",21,"wild");link("adventure",23,"bosses");link("adventure",25,"gates");
        link("ward",47,"recipe_wand");link("sigil",31,"recipe_wand");link("food",31,"crops");
        link("line",20,"recipe_hammer");link("line",22,"recipe_assembler");link("line",40,"stations");link("line",31,"products");
        link("products",31,"line");link("bosses",40,"wild");
        link("bosses",20,"step_pumpkin");link("bosses",22,"step_forge_boss");link("bosses",24,"step_tide_boss");
        link("orders",31,"crops");link("awards",31,"step_helper");link("recipes",40,"stations");link("empty",22,"minions");
        link("minions",31,"stations");link("gear",31,"line");link("wear",31,"sigil");
        int f=0;
        for(var family:Helpers.Family.values()){
            String page="family_"+family.name().toLowerCase(Locale.ROOT);
            int slot=19+f++*2;
            run(page,"minions",slot);link("minions",slot,page);
            int k=0;
            for(var job:Helpers.family(family)){
                int spot=10+k%6+k/6*9;k++;
                String key="make_"+job.id();
                run(key,"minions",slot,spot);link(page,spot,key);
                link(key,22,"line");link(key,24,"sigil");
                if(screens.get(key).slots.containsKey(40))link(key,40,"recipe_"+job.id());
            }
        }
        for(var mod:Equipment.Mod.values()){
            String parent=mod.magic()?"wear":"gear",key="equip_"+mod.name().toLowerCase(Locale.ROOT);
            int slot=20+mod.ordinal()%2*4;
            if(mod.magic())run(key,"magic",25,slot);else run(key,"gear",slot);
            link(parent,slot,key);
        }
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
            run(key,"recipes",19+i);link("recipes",19+i,key);link(key,40,"recipes");i++;
        }
        run("craft_first","start",31);link("start",31,"craft_first");
        run("ready_tasks","tasks");
        screens.get("ready_tasks").to.putAll(screens.get("tasks").to);screens.get("ready_tasks").to.remove(4);
        run("ready","");run("ready_recipe","recipes",19);
        link("craft_first",40,"ready_recipe");link("ready_recipe",40,"recipes");
        link("craft_first",22,"line");link("craft_first",24,"sigil");
        for(String route:List.of("industry","magic")){
            run("focus_"+route,route,31);link(route,31,"focus_"+route);
        }
        for(String name:List.of("ready","focus_industry","focus_magic")){
            screens.get(name).to.putAll(screens.get("home").to);link(name,4,"ready_tasks");
        }
        who.getInventory().addItem(ItemStack.of(Material.COAL,19),ItemStack.of(Material.IRON_INGOT,18),ItemStack.of(Material.COAL_BLOCK,2));
        run("pack","pack");run("pack_coal","pack",10);run("pack_iron","pack",11);
        link("pack",10,"pack_coal");link("pack",11,"pack_iron");
        who.getInventory().setItemInOffHand(ItemStack.of(Material.DIAMOND_PICKAXE));who.getInventory().addItem(make("shaft"));
        run("upgrade_tool","gear",20);
        who.getInventory().setItemInOffHand(ItemStack.of(Material.IRON_BOOTS));who.getInventory().addItem(make("sigil"));
        run("upgrade_boots","magic",25,24);who.getInventory().setItemInOffHand(null);
        var b=world.getBlockAt(501,70,501);b.getChunk().load();who.teleport(b.getLocation().clone().add(1,0,0));
        b.setType(Material.WHEAT);grow(b);look(b,"field");link("field",40,"crops");
        b.setType(Material.CAULDRON);who.getInventory().addItem(produce("honey",2));look(b,"kitchen");link("kitchen",40,"crops");
        b.setType(Material.CAMPFIRE);b.getRelative(2,0,0).setType(Material.LANTERN);look(b,"fire");link("fire",22,"ward");
        use(who,b.getRelative(2,0,0),make("wand"),false);
        look(b.getRelative(2,0,0),"lantern");link("lantern",24,"ward");
        b.setType(Material.CARVED_PUMPKIN);b.getRelative(0,-1,0).setType(Material.HAY_BLOCK);look(b,"altar");link("altar",24,"bosses");
        var pig=world.spawn(who.getLocation(),Pig.class);
        pig.getPersistentDataContainer().set(TRAIT,PersistentDataType.STRING,"寻菌、随铃");
        server.getPluginManager().callEvent(new PlayerInteractEntityEvent(who,pig,EquipmentSlot.HAND));
        record("pig");pig.remove();
        b.setType(Material.AIR);assertFalse(place(who,b,Material.BARREL,make("farmer")).isCancelled());look(b,"helper");
        click(who,38);record("bind_gear");link("helper",38,"bind_gear");link("bind_gear",24,"helper");
        click(who,24);click(who,42);record("bind_rune");link("helper",42,"bind_rune");link("bind_rune",24,"helper");
        var hammer=b.getRelative(1,0,0);assertFalse(place(who,hammer,Material.BARREL,make("hammer")).isCancelled());
        look(hammer,"machine");
        var machine=b.getRelative(3,0,0);assertFalse(place(who,machine,Material.BARREL,make("assembler")).isCancelled());
        look(machine,"assembler");
        click(who,31);record("plans");link("assembler",31,"plans");link("plans",31,"assembler");
        click(who,20);record("paper");link("plans",20,"paper");link("paper",31,"plans");
        var stall=b.getRelative(0,0,2);assertFalse(place(friend,stall,Material.BARREL,make("stall")).isCancelled());
        inv(stall).setItem(0,produce("honey",5));look(stall,"market");
        run("stations","stations");link("stations",50,"line");
        for(var entry:screens.entrySet()){
            var page=entry.getValue();
            for(var cell:page.slots.entrySet())if(cell.getValue().action&&cell.getValue().model.equals("menu_home"))link(entry.getKey(),cell.getKey(),"home");
            for(var to:page.to.values())assertTrue(screens.containsKey(to),to);
        }
        assertTrue(screens.size()>125);who.closeInventory();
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
