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
import org.bukkit.plugin.java.JavaPlugin;
import net.kyori.adventure.text.format.NamedTextColor;
import static cn.craftwork.Items.*;

public class Workshop extends JavaPlugin implements Listener {
    private final Map<String,WorkshopModule> featureOwners=new LinkedHashMap<>();
    private final List<WorkshopModule> modules=new ArrayList<>();
    public Settings cfg;
    final Set<NamespacedKey> active=new LinkedHashSet<>();
    long timer;
    public boolean installed(String feature){return featureOwners.containsKey(feature);}
    public boolean on(String feature){return installed(feature)&&(feature.equals("guide")||cfg.on(feature))&&(!feature.equals("tower")||installed("guide")&&on("boss"));}
    public boolean markedLight(Block block){
        return on("magic")&&featureOwners.get("magic").markedLight(block);
    }
    public boolean recipeOn(String id){
        return cn.craftwork.rules.Crafting.PRODUCTS.stream().anyMatch(p->p.id().equals(id)&&on(p.feature()));
    }
    public Optional<Panel> panel(){
        return modules.stream().filter(Panel.class::isInstance).map(Panel.class::cast).findFirst();
    }
    public Optional<WorkshopView> sites(){
        return modules.stream().filter(WorkshopView.class::isInstance).map(WorkshopView.class::cast).findFirst();
    }
    void attach(WorkshopModule part){
        for(String f:part.features())if(featureOwners.containsKey(f))throw new IllegalStateException("重复模块 "+f);
        modules.add(part);
        for(String f:part.features())featureOwners.put(f,part);
        try{recipes(cfg);}catch(RuntimeException ex){detach(part);throw ex;}
        getLogger().info("接入 "+part.getName()+" · "+active.size()+" 条工作台配方");
    }
    void detach(WorkshopModule part){
        if(!modules.remove(part))return;
        featureOwners.values().removeIf(m->m==part);
        if(isEnabled()&&getServer().isPrimaryThread())recipes(cfg);
    }
    public boolean done(Player p,String event){
        return p.getPersistentDataContainer().has(key("done_"+event));
    }
    public void achieve(Player p,String event){
        if(p==null||!p.isOnline()||!cfg.in(p.getWorld())||done(p,event))return;
        int slots=Camp.slots(this,p);
        p.getPersistentDataContainer().set(key("done_"+event),org.bukkit.persistence.PersistentDataType.BYTE,(byte)1);
        var guide=featureOwners.get("guide");
        if(guide!=null)guide.achieved(p,event);
        if(slots<Camp.slots(this,p))msg(p,"营地扩建成功 · 小人名额 +1，现可放置 "+(slots+1)+" 名。");
    }
    public boolean dispatch(CommandSender sender,String action,String... args){
        for(var part:List.copyOf(modules))if(part.command(sender,action,args))return true;
        return false;
    }
    @Override public void onEnable(){
        try{
            saveDefaultConfig();
            if(!new File(getDataFolder(),"art.yml").exists())saveResource("art.yml",false);
            cfg=Settings.load(new File(getDataFolder(),"config.yml"));
            Art.replace(Art.load(new File(getDataFolder(),"art.yml")));
            getServer().getPluginManager().registerEvents(this,this);
            getServer().getPluginManager().registerEvents(new StorageGuard(this),this);
            getServer().getScheduler().runTaskTimer(this,()->{
                timer++;
                for(var part:List.copyOf(modules)){
                    try{part.pulse(timer);}
                    catch(RuntimeException ex){
                        getLogger().log(Level.SEVERE,part.getName()+" 运行异常，已单独停用",ex);
                        getServer().getPluginManager().disablePlugin(part);
                    }
                }
            },10,10);
            getLogger().info("轻工坊核心已启用 · /wf status 查看模块");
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
            if(!recipeOn(id))continue;
            var pattern=entry.getValue();
            var recipe=new ShapedRecipe(key(id),make(id));
            recipe.shape(pattern.pattern());
            pattern.keys().forEach((ch,material)->recipe.setIngredient(ch,Material.valueOf(material)));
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
        var art=Art.load(new File(getDataFolder(),"art.yml"));
        var saved=Art.replace(art);
        cfg=next;
        try{recipes(next);}
        catch(Exception ex){cfg=old;Art.replace(saved);recipes(old);throw ex;}
        for(var part:List.copyOf(modules))part.settingsChanged(old);
    }
    @Override public void onDisable(){
        clearRecipes();Art.replace(Map.of());featureOwners.clear();modules.clear();
    }
    public boolean inspect(Player p,Block block){
        if(!cfg.in(p.getWorld())||panel().isEmpty()||p.getGameMode()==GameMode.SPECTATOR)return false;
        for(var part:List.copyOf(modules))if(part.inspect(p,block))return true;
        return false;
    }
    public boolean use(Player p,Block block,ItemStack stack){
        for(var part:modules)if(part.use(p,block,stack))return true;
        return false;
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void reserved(BlockPlaceEvent event){
        var item=id(event.getItemInHand());
        if(item.isEmpty())return;
        if(!cfg.in(event.getBlock().getWorld())){event.setCancelled(true);return;}
        boolean ok=item.equals("depot")?on("supply"):Helpers.helper(item)?on("helpers"):cn.craftwork.rules.Crafting.isStation(item)?recipeOn(item)
            : item.equals("shaft")||item.equals("lamp")?on("industry"):item.startsWith("seed_")&&on("farm");
        if(!ok)event.setCancelled(true);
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
        if(use(p,b,it))e.setCancelled(true);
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
        if(use(p,null,it)||id(it).startsWith("crop_")||id(it).equals("crown"))e.setCancelled(true);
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
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void blockBreak(BlockBreakEvent e){
        if(e.getBlock().getType()==Material.WHEAT&&e.getPlayer().getPersistentDataContainer().has(TROPHY)&&cfg.in(e.getPlayer().getWorld()))
            sparkle(e.getPlayer());
    }
    public static void sparkle(Player p){p.getWorld().spawnParticle(Particle.WAX_ON,p.getLocation().clone().add(0,1.9,0),12,.35,.15,.35,.01);}
    void guide(CommandSender p,String page){
        switch(page){
            case "mine"->{
                msg(p,"在 Y="+cfg.minY()+" 到 "+cfg.maxY()+" 挖出粗铁，有 "+cfg.mineralChance()+"% 的机会发现磁铁矿。");
                line(p,"主手拿镐，副手放磁铁矿，潜行右键工作台直接改装。再潜行右键石头，探测周围五格的铁矿方向。");
            }
            case "farm"->{
                msg(p,"拿右边的材料，潜行右键左边的成熟作物。配错不扣材料。");
                for(var route:cfg.breeding().routes()){
                    line(p,name(route.field())+" ＋ "+name(route.hand())+" → "+name(route.result())+" · "+effect(route.result()));
                }
                line(p,"耕地播种，空手右键收获并自动留种。拿收获物点空炼药锅做饭。");
                line(p,"副手放钓竿，在农牧页改装潮声钓竿。指南针点空炼药锅，选远行料理搭配收成与熟食。");
                line(p,"同品种种子交配可换特性。指南针点猪、牛、羊、鸡查看特长。");
            }
            case "industry"->{
                msg(p,"把蒸汽锤、机械主轴、装配机在同一高度挨着排成直线。");
                line(p,"蒸汽锤放"+inputs(cfg.processing().hammer())+"锻造主轴。用煤或木炭供汽。");
                line(p, "装配机放"+inputs(cfg.processing().assembler())+"，每 "+cfg.cycle()+" 秒做一盏。拿铜矿灯右键装配机，再贴上红石块，常备 "+cfg.stock()+" 盏。");
                line(p,"指南针点装配机选纸、火箭、箭、火把、木棍、面包或铜矿灯。日用品可设库存上限。空手开桶，清空后收回。");
                if(on("supply"))line(p,"指南针点装配机接入八格内自己的补给柜。煤仍放蒸汽锤，原料和成品走补给柜。");
                line(p,"电气 · 锤侧铜块上放正向阳光探测器，信号至少 8，每面每轮充一点。每次先用两点电，缺电用蒸汽。");
                line(p,"副手放镐或斧，/wf gear 消耗一根主轴即可改装，潜行连采或伐木。");
            }
            case "boss"->{
                msg(p,"平地上放干草捆，上面叠雕刻南瓜，留出五格空地。");
                line(p,"手持小麦潜行右键南瓜开战。把它引到稻草人旁，趁绊住的五秒反击。");
                line(p,"铜块上放高炉，手持煤炭潜行右键。躲开熔炉守卫的红圈，首胜得炉心火种。");
                line(p,"海晶石上放钟，手持海带潜行右键。引回声潜王靠近钟并敲响，首胜得回声螺。");
                line(p,"苔藓块上种盛开的杜鹃花丛，拿甜浆果潜行右键。倒计时回到绿圈，首胜得林风羽。");
                line(p,"朋友直接出手加入。南瓜首胜领瓜王冠，手持潜行右键佩戴，/wf crown 取回。");
            }
            case "magic"->{
                msg(p,"光杖右键获得 "+cfg.light()+" 秒夜视。对灯笼使用留下引路标记，潜行可清除。");
                if(on("supply"))line(p,"补给柜顶放标记过的灯笼，旁边点燃营火，指南针点柜子开启萤火灶。");
                line(p,"每隔八格内标记一盏，离第一盏五格内摇铃，沿线会依次闪光。");
                line(p,"守夜灯阵 · 营火四面同高两格处各标记一盏灯，拿杖点燃着的营火。");
                line(p,"指南针点标记的灯笼，紫水晶碎片和发光浆果各一份制作微光印记。可改装头盔或靴子。");
                line(p,"丰壤 · 营火下放紫水晶块，再激活灯阵，周围最多十二株作物生长。");
                line(p,"激活守夜灯阵后，拿微光杖潜行右键空气打开随身工作台。");
            }
            case "helpers"->{
                msg(p,"放下小人就开工，空手右键收货，空手潜行右键收回。基础名额 "+cfg.limit()+" 个。");
                line(p,"小麦每 "+cfg.wheatSeconds()+" 秒一份，粗铁每 "+cfg.ironSeconds()+" 秒一份。离线结算，库存满 "+cfg.capacity()+" 就停。");
                line(p,"/wf minions 查看 "+Helpers.all().size()+" 种小人。基础用木棍，强化可选主轴提速或印记扩容。");
                if(on("supply"))line(p,"/wf depot 制作补给柜，/wf camp 查看扩建。"+
                    (p instanceof Player player?"你当前可放 "+Camp.slots(this,player)+" 名。":"可额外解锁 "+cfg.campBonus()+" 名。"));
                line(p,"手持 "+cfg.upgrade()+" 份对应普通材料潜行右键升级。小麦小人清仓后可用收获过的种子换种。");
                line(p,"小摊左上格放商品，留空格收款。朋友手持绿宝石潜行右键买一件。");
            }
            case "recipes"->{
                msg(p,"工作台图案从上往下读，点号是空位，斜线换行。");
                for(var e:cfg.recipes().entrySet()){
                    if(!recipeOn(e.getKey()))continue;
                    var r=e.getValue();
                    StringBuilder sb=new StringBuilder(name(e.getKey())+"　"+r.diagram()+"　");
                    r.keys().forEach((ch,m)->sb.append(ch).append("=").append(name(m)).append("  "));
                    line(p,sb.toString());
                }
            }
            default->{
                msg(p,"/wf 打开面板　/wf compass 补领指南针　/wf recipes 工作台配方");
                line(p,"/wf next 下一步　/wf tasks 任务　/wf stations 我的工位　/wf minions 制作小人");
                line(p,"/wf armory 远征装备　 /wf ranch 牧场　 /wf solar 日光发电");
                line(p,"/wf journey 主线章节　 /wf market 每周共建　 /wf tower 灯塔守卫");
                if(on("supply"))line(p,"/wf camp 营地扩建　 /wf depot 补给柜");
                line(p,"/wf farm 种田做饭　 /wf helpers 小人与小摊");
                line(p,"/wf industry 机器与工具　 /wf magic 微光装备　 /wf boss 四场首领战");
                line(p,"/wf mine 寻脉镐　 /wf go 界门　 /wf back 返程");
                if(p.hasPermission("tinyworkshop.manage"))line(p,"管理 · /wf kit 试玩材料　 /wf reload 重载配置");
            }
        }
    }
    static void line(CommandSender p,String s){p.sendMessage(text(s,NamedTextColor.AQUA));}
    void campKit(Player p){
        var gifts=new ArrayList<ItemStack>();
        if(on("supply"))gifts.add(make("depot"));
        if(on("helpers")){
            gifts.add(make("helper_cod"));gifts.add(make("helper_sugar_cane"));gifts.add(make("helper_gunpowder"));
        }
        if(on("industry")){
            gifts.add(make("hammer"));gifts.add(make("shaft",2));gifts.add(make("assembler",2));
            gifts.add(ItemStack.of(Material.COAL,8));gifts.add(ItemStack.of(Material.SUGAR_CANE,12));
            gifts.add(ItemStack.of(Material.GUNPOWDER,12));
        }
        if(on("magic")){
            gifts.add(make("wand"));gifts.add(ItemStack.of(Material.CAMPFIRE));gifts.add(ItemStack.of(Material.LANTERN));
        }
        if(on("farm")){
            gifts.add(ItemStack.of(Material.FISHING_ROD));gifts.add(ItemStack.of(Material.COD,10));
            gifts.add(ItemStack.of(Material.SALMON,4));gifts.add(ItemStack.of(Material.STRING,2));
            gifts.add(ItemStack.of(Material.CAULDRON));gifts.add(produce("tide",2));
        }
        if(on("boss")){
            gifts.add(ItemStack.of(Material.MOSS_BLOCK));gifts.add(ItemStack.of(Material.FLOWERING_AZALEA));
            gifts.add(ItemStack.of(Material.SWEET_BERRIES,2));
        }
        if(gifts.isEmpty()){msg(p,"尚未启用相关玩法。");return;}
        var result=Backpack.trade(p,List.of(),gifts);
        msg(p,result==Backpack.Result.OK?"已给营地试用材料。/wf camp 查扩建，指南针点柜子管理。":"请先腾出背包空间，本次没有发放物品。");
    }
    void kit(Player p){
        for(String key:cfg.recipes().keySet())if(recipeOn(key))give(p,make(key));
        if(on("magic")){give(p,ItemStack.of(Material.CAMPFIRE));give(p,ItemStack.of(Material.AMETHYST_SHARD,8));}
        if(on("boss"))for(var m:List.of(Material.BLAST_FURNACE,Material.COPPER_BLOCK,Material.PRISMARINE,Material.BELL))
            give(p,ItemStack.of(m));
        if(on("mining")){give(p,make("magnet"));give(p,ItemStack.of(Material.IRON_PICKAXE));}
        if(on("gates")){if(!on("boss"))give(p,ItemStack.of(Material.COPPER_BLOCK));give(p,ItemStack.of(Material.LODESTONE));}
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
        if(page.equals("status")){
            msg(who,"轻工坊 "+getPluginMeta().getVersion()+" · "+active.size()+" 条配方 · "+modules.size()+" 个玩法插件");
            for(var m:modules)line(who,m.getName()+" "+m.getPluginMeta().getVersion()+" · "+
                String.join("、",m.features().stream().sorted().filter(this::on).toList())+m.diagnostic());
            return true;
        }
        if(dispatch(who,page,args))return true;
        if(page.equals("kit")){
            if(!(who instanceof Player p)){msg(who,"请在游戏里使用该指令");return true;}
            if(!cfg.in(p.getWorld())){msg(who,"这个世界未开启轻工坊");return true;}
            if(args.length==2&&args[1].equalsIgnoreCase("camp"))campKit(p);
            else if(args.length==1)kit(p);
            else msg(p,"使用 /wf kit 或 /wf kit camp。");
            return true;
        }
        if(Set.of("go","setgate","back","crown","books","compass","start","orders","camp","depot","next","journey","tower","market","stations","collect","menu").contains(page)){
            msg(who,"这项功能的插件未安装，/wf status 可查看。");return true;
        }
        var group=switch(page){
            case "farm","helpers","magic","industry","boss"->page;
            case "mine"->"mining";default->"";
        };
        if(!group.isEmpty()&&!on(group)){msg(who,"这项玩法暂未开启。");return true;}
        guide(who,page);
        return true;
    }
    @Override public List<String> onTabComplete(CommandSender s,Command c,String alias,String[] a){
        if(a.length==2&&a[0].equals("kit")&&s.hasPermission("tinyworkshop.manage")&&"camp".startsWith(a[1]))return List.of("camp");
        if(a.length==2&&(a[0].equals("go")||a[0].equals("setgate")&&s.hasPermission("tinyworkshop.manage")))
            return List.of("sea","forest","sky").stream().filter(t->t.startsWith(a[1])).toList();
        if(a.length!=1)return List.of();
        var values=new ArrayList<>(List.of("menu","help","compass","next","journey","tower","market","solar","ranch","armory","start","orders","awards","camp","depot","stations","collect","status",
            "recipes","farm","crops","helpers","minions","pack","tasks","gear","sigil","layout","industry","magic","ward","boss","wild","crown","mine","gates","go","back"));
        if(s.hasPermission("tinyworkshop.manage"))values.addAll(List.of("reload","kit","setgate"));
        return values.stream().filter(x->x.startsWith(a[0].toLowerCase(Locale.ROOT))).toList();
    }
}
