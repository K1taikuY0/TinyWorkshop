package cn.craftwork;

import java.io.*;
import java.util.*;
import java.util.logging.Level;
import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.command.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.BookMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import static cn.craftwork.Items.*;

public class Workshop extends JavaPlugin implements Listener {
    Settings cfg;
    Stations stations;
    Farm farm;
    Magic magic;
    HarvestBoss boss;
    final Set<NamespacedKey> active=new LinkedHashSet<>();
    Exploration explore;
    long timer;
    @Override public void onEnable(){
        try{
            saveDefaultConfig();
            cfg=Settings.load(new File(getDataFolder(),"config.yml"));
            stations=new Stations(this);
            farm=new Farm(this);magic=new Magic(this);boss=new HarvestBoss(this);explore=new Exploration(this);
            recipes(cfg);
            for(Listener x:List.of(this,farm,stations,magic,boss,explore))getServer().getPluginManager().registerEvents(x,this);
            for(var world:Bukkit.getWorlds())for(var c:world.getLoadedChunks())magic.restore(c);
            getServer().getScheduler().runTaskTimer(this,()->{
                timer++;
                magic.tick();
                if(timer%2==0){stations.tick();boss.tick();}
            },10,10);
            getLogger().info("轻工坊已启用 · "+active.size()+" 条工作台配方，输入 /wf 查看。");
        }catch(Exception ex){
            getLogger().log(Level.SEVERE,"轻工坊启动失败，请先检查配置",ex);
            getServer().getPluginManager().disablePlugin(this);
        }
    }
    void clearRecipes(){
        for(var k:active)Bukkit.removeRecipe(k);
        active.clear();
    }
    void recipes(Settings settings){
        List<ShapedRecipe> pending=new ArrayList<>();
        for(var entry:settings.recipes().entrySet()){
            String id=entry.getKey();
            if(!settings.on(Settings.GROUPS.get(id)))continue;
            var pattern=entry.getValue();
            var recipe=new ShapedRecipe(key(id),make(id));
            recipe.shape(pattern.rows());
            pattern.keys().forEach((ch,material)->recipe.setIngredient(ch,material));
            pending.add(recipe);
        }
        clearRecipes();
        for(var recipe:pending){
            if(!Bukkit.addRecipe(recipe))throw new IllegalStateException("配方冲突 "+recipe.getKey());
            active.add(recipe.getKey());
        }
    }
    void applyConfig() throws Exception {
        var next=Settings.load(new File(getDataFolder(),"config.yml"));
        var old=cfg;
        try{recipes(next);}catch(Exception ex){recipes(old);throw ex;}
        stations.settle();
        for(var a:stations.all.values()){
            stations.removeModel(a);
            if(Stations.helper(a.kind)&&!a.position.isEmpty()&&a.period(old)!=a.period(next)){
                long now=System.currentTimeMillis();
                long elapsed=Math.max(0,now-a.store.tick());
                long scaled=Math.min(a.period(next)-1,elapsed*a.period(next)/a.period(old));
                a.store=new Core.Stock(a.store.count(),now-scaled);
            }
        }
        stations.save();
        if(!next.on("boss"))boss.close();
        cfg=next;
    }
    @Override public void onDisable(){
        if(boss!=null)boss.close();
        if(stations!=null)stations.close();
        clearRecipes();
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void interact(PlayerInteractEvent e) {
        if(e.getHand()!=EquipmentSlot.HAND||e.getAction()!=Action.RIGHT_CLICK_BLOCK)return;
        var p=e.getPlayer();var b=e.getClickedBlock();
        if(b==null||p.getGameMode()==GameMode.SPECTATOR||e.useInteractedBlock()==Event.Result.DENY)return;
        ItemStack it=p.getInventory().getItemInMainHand();
        if(!cfg.in(p.getWorld())){
            if(!id(it).isEmpty())e.setCancelled(true);return;
        }
        if(stations.click(p,b,it)||farm.click(p,b,it)||magic.click(p,b,it)||boss.click(p,b,it)||explore.click(p,b,it))e.setCancelled(true);
        else if(id(it).startsWith("crop_")||id(it).equals("crown")||id(it).equals("wand")||
             id(it).equals("meal_glow")||id(it).equals("meal_buoy"))e.setUseItemInHand(Event.Result.DENY);
    }
    // Vanilla often pre-cancels air interactions with inert items like a blaze rod.
    @EventHandler(priority=EventPriority.HIGH)
    public void air(PlayerInteractEvent e){
        if(e.getHand()!=EquipmentSlot.HAND||e.getAction()!=Action.RIGHT_CLICK_AIR)return;
        var p=e.getPlayer();
        if(!cfg.in(p.getWorld())||p.getGameMode()==GameMode.SPECTATOR)return;
        ItemStack it=p.getInventory().getItemInMainHand();
        if(magic.click(p,null,it)||id(it).startsWith("crop_")||id(it).equals("crown"))e.setCancelled(true);
    }
    static boolean tagged(ItemStack[] matrix){
        for(ItemStack item:matrix)if(!id(item).isEmpty())return true;
        return false;
    }
    boolean isOurs(Recipe recipe){return recipe instanceof Keyed k&&k.getKey().getNamespace().equals("tinyworkshop");}
    @EventHandler(priority=EventPriority.HIGHEST)
    public void prepare(PrepareItemCraftEvent e){
        if(tagged(e.getInventory().getMatrix())||isOurs(e.getRecipe())&&!cfg.in(e.getView().getPlayer().getWorld()))e.getInventory().setResult(null);
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void craft(CraftItemEvent e){
        if(tagged(e.getInventory().getMatrix())||isOurs(e.getRecipe())&&!cfg.in(e.getWhoClicked().getWorld()))e.setCancelled(true);
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void crafter(CrafterCraftEvent e){
        if(e.getBlock().getState() instanceof Crafter c&&tagged(c.getInventory().getContents())||isOurs(e.getRecipe())&&!cfg.in(e.getBlock().getWorld()))e.setCancelled(true);
    }
    @EventHandler(priority=EventPriority.MONITOR)
    public void join(PlayerJoinEvent e){
        Player p=e.getPlayer();
        if(cfg.join()&&cfg.in(p.getWorld())&&!p.getPersistentDataContainer().has(INTRO)){
            msg(p,"想从哪里开始？输入 /wf 看玩法，/wf books 领两本小册子。");
            p.getPersistentDataContainer().set(INTRO,PersistentDataType.BYTE,(byte)1);
        }
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void blockBreak(BlockBreakEvent e){
        if(e.getBlock().getType()==Material.WHEAT&&e.getPlayer().getPersistentDataContainer().has(TROPHY)&&cfg.in(e.getPlayer().getWorld()))
            sparkle(e.getPlayer());
    }
    static void sparkle(Player p){p.getWorld().spawnParticle(Particle.WAX_ON,p.getLocation().clone().add(0,1.9,0),12,.35,.15,.35,.01);}
    @EventHandler
    public void quit(PlayerQuitEvent e){
        UUID who=e.getPlayer().getUniqueId();
        magic.cooldowns.remove(who);stations.bought.remove(who);explore.cooldown.remove(who);
    }
    void guide(CommandSender p,String page){
        switch(page){
            case "mine"->{
                msg(p,"在 Y="+cfg.minY()+" 到 "+cfg.maxY()+" 挖出粗铁，有 "+cfg.mineralChance()+"% 的机会发现磁铁矿。");
                line(p,"主手拿镐，副手放磁铁矿，潜行右键工作台直接改装。再潜行右键石头，探测周围五格的铁矿方向。");
            }
            case "farm"->{
                msg(p,"拿右边的材料，潜行右键左边的成熟作物。配错不扣材料。");
                for(var entry:cfg.cross().entrySet()){
                    var parts=entry.getKey().split("\\+");
                    line(p,name(parts[0])+" ＋ "+name(parts[1])+" → "+name(entry.getValue())+" · "+effect(entry.getValue()));
                }
                line(p,"耕地播种，空手右键收获并自动留种。拿收获物点空炼药锅做饭。");
                line(p,"同品种种子交配可换特性。拿铃铛点猪看它会寻菌还是随铃。");
            }
            case "industry"->{
                msg(p,"把蒸汽锤、机械主轴、装配机在同一高度挨着排成直线。");
                line(p,"先给蒸汽锤放煤和铁锭锻造主轴。留些煤，锤子还要供汽。");
                line(p,"装配机放铜锭和火把，每 "+cfg.cycle()+" 秒做一盏。拿铜矿灯右键装配机，再贴上红石块，常备 "+cfg.stock()+" 盏。");
                line(p,"空手打开机器，清空后挖掉即可收回。/wf recipes 查做法。");
            }
            case "boss"->{
                msg(p,"平地上放干草捆，上面叠雕刻南瓜，留出五格空地。");
                line(p,"手持小麦潜行右键南瓜开战。把它引到稻草人旁，趁绊住的五秒反击。");
                line(p,"朋友直接出手加入。首胜领瓜王冠，手持潜行右键佩戴，/wf crown 取回。");
            }
            case "magic"->{
                msg(p,"光杖右键获得 "+cfg.light()+" 秒夜视。对灯笼使用留下引路标记，潜行可清除。");
                line(p,"每隔八格内标记一盏，离第一盏五格内摇铃，沿线会依次闪光。");
                line(p,"吃潮米饭团可水下呼吸。手持路标餐包右键地面给朋友留下一分钟路标。");
            }
            case "helpers"->{
                msg(p,"放下小人就开工，空手右键收货，空手潜行右键收回。最多同时放 "+cfg.limit()+" 个。");
                line(p,"小麦每 "+cfg.wheatSeconds()+" 秒一份，粗铁每 "+cfg.ironSeconds()+" 秒一份。离线结算，库存满 "+cfg.capacity()+" 就停。");
                line(p,"手持 "+cfg.upgrade()+" 个小麦或粗铁潜行右键升级。收空后拿自己种过的种子右键小人换种。");
                line(p,"小摊左上格放商品，留空格收款。朋友手持绿宝石潜行右键买一件。");
            }
            case "recipes"->{
                msg(p,"工作台图案从上往下读，点号是空位，斜线换行。");
                for(var e:cfg.recipes().entrySet()){
                    if(!cfg.on(Settings.GROUPS.get(e.getKey())))continue;
                    var r=e.getValue();
                    StringBuilder sb=new StringBuilder(name(e.getKey())+"　"+String.join(" / ",r.rows()).replace(' ','·')+"　");
                    r.keys().forEach((ch,m)->sb.append(ch).append("=").append(name(m.name())).append("  "));
                    line(p,sb.toString());
                }
            }
            default->{
                msg(p,"/wf recipes 工作台配方　 /wf books 两本手册");
                line(p,"/wf farm 种田做饭　 /wf helpers 小人与小摊");
                line(p,"/wf industry 自动补灯　 /wf magic 引路灯　 /wf boss 南瓜大王");
                line(p,"/wf mine 寻脉镐　 /wf go 界门　 /wf back 返程");
                if(p.hasPermission("tinyworkshop.manage"))line(p,"管理 · /wf kit 试玩材料　 /wf reload 重载配置");
            }
        }
    }
    static void line(CommandSender p,String s){p.sendMessage(text(s,NamedTextColor.AQUA));}
    @SuppressWarnings("deprecation")
    static ItemStack book(String title,String... pages){
        var it=ItemStack.of(Material.WRITTEN_BOOK);
        var m=(BookMeta)it.getItemMeta();
        m.setTitle(title);m.setAuthor("轻工坊");
        m.setPages(pages);
        m.getPersistentDataContainer().set(ID,PersistentDataType.STRING,"guide");
        it.setItemMeta(m);return it;
    }
    void books(Player p){
        var flag=key("given_books");
        if(p.getPersistentDataContainer().has(flag)){msg(p,"已经领过，完整帮助常驻 /wf");return;}
        give(p,book("工坊手册","今天先做一盏灯\n\n/wf recipes\n查看工作台配方。\n\n做个小麦小人，放下就开工。空手右键收货，潜行空手收回。",
          "第一条生产线\n\n蒸汽锤锻出主轴，另一头接装配机。煤放在锤子里，铜和火把放进装配机。\n\n/wf industry"));
        give(p,book("观微笔记","试着培育新品种\n\n拿材料潜行右键成熟的小麦。\n\n/wf farm\n查看当前配对。\n\n把收成放进空炼药锅，做一份料理。",
          "点亮回家的路\n\n拿光杖点沿路的灯笼，摇铃看看。\n\n/wf magic\n\n去田边挑战南瓜大王。\n/wf boss"));
        p.getPersistentDataContainer().set(flag,PersistentDataType.BYTE,(byte)1);
    }
    void kit(Player p){
        for(String key:cfg.recipes().keySet())if(cfg.on(Settings.GROUPS.get(key)))give(p,make(key));
        if(cfg.on("mining")){give(p,make("magnet"));give(p,ItemStack.of(Material.IRON_PICKAXE));}
        if(cfg.on("gates")){give(p,ItemStack.of(Material.COPPER_BLOCK));give(p,ItemStack.of(Material.LODESTONE));}
        for(Material m:List.of(Material.WHEAT,Material.RAW_IRON,Material.IRON_INGOT,Material.COPPER_INGOT,Material.TORCH,Material.COAL))
            give(p,ItemStack.of(m,16));
        for(Material m:List.of(Material.SUNFLOWER,Material.GLOW_BERRIES,Material.KELP,Material.LILY_PAD,Material.WHEAT_SEEDS))
            give(p,ItemStack.of(m,4));
        for(Material m:List.of(Material.BONE_MEAL,Material.DIRT,Material.LANTERN))give(p,ItemStack.of(m,m==Material.BONE_MEAL?48:12));
        for(Material m:List.of(Material.IRON_HOE,Material.BELL,Material.HAY_BLOCK,Material.CARVED_PUMPKIN,Material.REDSTONE_BLOCK,Material.CAULDRON,Material.WATER_BUCKET,Material.EMERALD))
            give(p,ItemStack.of(m));
        msg(p,"已给试用材料。先种麦子、放小人，或查看 /wf industry。");
    }
    @Override public boolean onCommand(CommandSender who,Command command,String label,String[] args){
        String page=args.length==0?"":args[0].toLowerCase(Locale.ROOT);
        if(Set.of("kit","reload","setgate").contains(page)&&!who.hasPermission("tinyworkshop.manage")){
            msg(who,"需要轻工坊管理权限");return true;
        }
        if(page.equals("reload")){
            try{applyConfig();msg(who,"配置和工作台配方已更新。");}
            catch(Exception ex){msg(who,"未更新，检查配置。"+ex.getMessage());getLogger().warning("重载错误 "+ex);}
            return true;
        }
        if(Set.of("go","setgate","back").contains(page)){
            if(who instanceof Player p)explore.gate(p,page,args.length>1?args[1].toLowerCase(Locale.ROOT):"");
            else msg(who,"请在游戏里使用该指令");
            return true;
        }
        if(Set.of("kit","books","crown").contains(page)){
            if(!(who instanceof Player p)){msg(who,"在游戏里使用该指令");return true;}
            if(!cfg.in(p.getWorld())){msg(who,"这个世界未开启轻工坊");return true;}
            if(page.equals("kit"))kit(p);
            if(page.equals("books"))books(p);
            if(page.equals("crown")){
                var pd=p.getPersistentDataContainer();
                if(pd.has(TROPHY)){pd.remove(TROPHY);give(p,make("crown"));msg(p,"已取下瓜王冠");}
                else msg(p,"还没佩戴瓜王冠");
            }
        }else guide(who,page);
        return true;
    }
    @Override public List<String> onTabComplete(CommandSender s,Command c,String alias,String[] a){
        if(a.length==2&&(a[0].equals("go")||a[0].equals("setgate")&&s.hasPermission("tinyworkshop.manage")))
            return Exploration.GATES.stream().filter(t->t.startsWith(a[1])).toList();
        if(a.length!=1)return List.of();
        var values=new ArrayList<>(List.of("recipes","books","farm","helpers","industry","magic","boss","crown","mine","go","back"));
        if(s.hasPermission("tinyworkshop.manage"))values.addAll(List.of("reload","kit","setgate"));
        return values.stream().filter(x->x.startsWith(a[0].toLowerCase(Locale.ROOT))).toList();
    }
}
