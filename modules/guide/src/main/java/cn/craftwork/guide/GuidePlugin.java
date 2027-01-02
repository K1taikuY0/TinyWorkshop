package cn.craftwork.guide;

import cn.craftwork.*;
import java.util.*;
import org.bukkit.*;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.persistence.PersistentDataType;
import static cn.craftwork.Items.*;

public class GuidePlugin extends WorkshopModule implements Listener,Panel {
    private static final NamespacedKey ISSUED=key("compass_v1");
    private final Set<UUID> waiting=new HashSet<>();
    private Menus menus;
    DialogPages pages;
    void present(Player p,Screen s){pages.show(p,s);}
    public Paths paths;
    public Orders orders;
    Market market;
    @Override public Set<String> features(){return Set.of("guide","market");}
    @Override protected void start(){
        paths=new Paths(core);orders=new Orders(core,paths);menus=new Menus(this,core,paths,orders);
        market=new Market(core,menus,core.getDataFolder().toPath());
        pages=new DialogPages(this);pages.prepare();listen(pages);listen(this);
        for(Player p:Bukkit.getOnlinePlayers())later(p);
    }
    @Override protected String diagnostic(){
        return pages!=null&&pages.ready()?" · 原版文字面板":" · 精简格子面板";
    }
    @Override protected void stop(){closeAll();waiting.clear();}
    @Override protected void settingsChanged(Settings previous){
        closeAll();market=new Market(core,menus,core.getDataFolder().toPath());
        for(Player p:Bukkit.getOnlinePlayers())later(p);
    }
    private void closeAll(){
        for(Player p:Bukkit.getOnlinePlayers())close(p);
    }
    @Override public void dismiss(Player p){close(p);}
    private void close(Player p){
        var top=p.getOpenInventory().getTopInventory();
        if(top!=null&&top.getHolder() instanceof Screen s&&s.source==this)p.closeInventory();
        if(pages!=null)pages.leave(p,false);
    }
    boolean available(Player p){
        return isEnabled()&&p.isOnline()&&!p.isDead()&&core.cfg.in(p.getWorld())&&p.getGameMode()!=GameMode.SPECTATOR;
    }
    private static boolean old(ItemStack i){return i!=null&&i.getType()==Material.WRITTEN_BOOK&&id(i).equals("guide");}
    private static boolean compass(ItemStack i){return i!=null&&i.getType()==Material.COMPASS&&id(i).equals("compass");}
    public static ItemStack compass(){
        return tag(Material.COMPASS,"compass",1,"工坊指南针",List.of(
            "右键打开面板 · 开局材料 / 下一步 / 配方","对着工位右键查看状态 · 丢失后 /wf compass"));
    }
    private void later(Player p){getServer().getScheduler().runTask(this,()->issue(p,false));}
    void issue(Player p,boolean manual){
        if(!available(p))return;
        UUID uuid=p.getUniqueId();
        var data=p.getPersistentDataContainer();
        var inv=p.getInventory();
        boolean has=false;
        var books=new ArrayList<Integer>();
        for(int i=0;i<inv.getSize();i++){
            var item=inv.getItem(i);
            if(compass(item))has=true;
            if(old(item))books.add(i);
        }
        if(!has&&books.isEmpty()&&!manual&&data.has(ISSUED)){waiting.remove(uuid);return;}
        if(!has){
            int slot=books.isEmpty()?-1:books.removeFirst();
            if(slot<0){
                var storage=inv.getStorageContents();
                for(int i=0;i<storage.length;i++)if(storage[i]==null||storage[i].getType().isAir()){slot=i;break;}
            }
            if(slot<0){
                if(waiting.add(uuid))msg(p,"留一格背包空间，指南针会自动补上。");
                return;
            }
            inv.setItem(slot,compass());
            if(core.cfg.join()||manual)msg(p,"右键工坊指南针 → 领开局材料 → 看下一步。输入 /wf 也能打开。");
        }else if(manual)msg(p,"背包已有指南针，右键使用，或输入 /wf。");
        for(int slot:books)inv.setItem(slot,null);
        data.set(ISSUED,PersistentDataType.BYTE,(byte)1);
        waiting.remove(uuid);
    }
    @Override protected void pulse(long tick){
        if(tick%120==0)pages.expire();
        if(tick%4!=0||waiting.isEmpty())return;
        for(UUID uuid:List.copyOf(waiting)){
            Player p=Bukkit.getPlayer(uuid);
            if(p==null||!core.cfg.in(p.getWorld()))waiting.remove(uuid);else issue(p,true);
        }
    }
    @EventHandler public void join(PlayerJoinEvent e){later(e.getPlayer());}
    @EventHandler public void respawn(PlayerRespawnEvent e){later(e.getPlayer());}
    @EventHandler public void world(PlayerChangedWorldEvent e){close(e.getPlayer());later(e.getPlayer());}
    @EventHandler public void quit(PlayerQuitEvent e){waiting.remove(e.getPlayer().getUniqueId());pages.leave(e.getPlayer(),true);}
    @EventHandler(ignoreCancelled=true) public void mode(PlayerGameModeChangeEvent e){
        if(e.getNewGameMode()!=GameMode.SPECTATOR)later(e.getPlayer());else close(e.getPlayer());
    }
    @EventHandler(priority=EventPriority.HIGH,ignoreCancelled=true)
    public void death(PlayerDeathEvent e){
        if(e.getKeepInventory())return;
        for(var iter=e.getDrops().iterator();iter.hasNext();){
            var i=iter.next();if(!compass(i)&&!old(i))continue;
            iter.remove();e.getItemsToKeep().add(i);
        }
    }
    @EventHandler(priority=EventPriority.LOW)
    public void interact(PlayerInteractEvent e){
        if(e.getAction()!=Action.RIGHT_CLICK_BLOCK&&e.getAction()!=Action.RIGHT_CLICK_AIR)return;
        var i=e.getItem();
        if(!compass(i)&&!old(i))return;
        var p=e.getPlayer();
        boolean allowBlock=e.useInteractedBlock()!=Event.Result.DENY;
        e.setCancelled(true);
        if(!available(p))return;
        if(e.getHand()!=EquipmentSlot.HAND&&!p.getInventory().getItemInMainHand().getType().isAir())return;
        if(old(i))later(p);
        var b=e.getClickedBlock();
        if(allowBlock&&b!=null){
            if(core.inspect(p,b))return;
            if(b.getType()==Material.CRAFTING_TABLE){menus.recipes(p);return;}
        }
        menus.home(p);
    }
    @EventHandler(priority=EventPriority.HIGHEST)
    public void click(InventoryClickEvent e){
        if(!(e.getView().getTopInventory().getHolder() instanceof Screen screen))return;
        boolean previous=e.isCancelled();
        e.setCancelled(true);
        if(previous||screen.source!=this||screen.busy||!(e.getWhoClicked() instanceof Player p)
            ||!p.getUniqueId().equals(screen.owner)||!available(p))return;
        if(e.getClick()!=ClickType.LEFT&&e.getClick()!=ClickType.RIGHT)return;
        int index=e.getRawSlot();
        if(index<0||index>=screen.getInventory().getSize())return;
        Runnable action=screen.action(index);if(action==null)return;
        screen.busy=true;
        // InventoryClickEvent must finish before changing views. Discard clicks after close, teleport or reload.
        getServer().getScheduler().runTask(this,()->{
            try{
                if(!available(p))return;
                var top=p.getOpenInventory().getTopInventory();
                if(top!=null&&top.getHolder()==screen)action.run();
            }finally{screen.busy=false;}
        });
    }
    @EventHandler(priority=EventPriority.HIGHEST)
    public void drag(InventoryDragEvent e){
        if(e.getView().getTopInventory().getHolder() instanceof Screen)e.setCancelled(true);
    }
    @Override public void show(Player p,String title,List<Panel.Button> buttons){
        if(!available(p))return;
        var screen=menus.page(p,title,()->menus.home(p));
        if(buttons.stream().anyMatch(b->b.model().equals("missing")||b.model().equals("tower_center")||b.model().equals("ward")&&b.slot()==22))screen.grid();
        if(buttons.stream().anyMatch(b->b.model().startsWith("tower_")||b.model().startsWith("care_")))screen.columns(1);
        if(buttons.stream().anyMatch(b->b.model().equals("buy")||b.model().startsWith("meal_")||b.model().startsWith("plan_")||b.model().equals("install")))screen.columns(1);
        for(var b:buttons){
            String label=b.title();
            if(b.model().equals("upgrade")&&!b.notes().isEmpty())label+=" · "+b.notes().getFirst().replace("消耗 ","");
            if(b.model().startsWith("meal_")&&!b.notes().isEmpty()&&b.click()!=null)label+=" · 需要 "+b.notes().get(1).split(" · ")[0];
            screen.nav(b.slot(),b.icon(),b.model(),label,b.click(),b.notes().toArray(String[]::new));
        }
        screen.open(p);
    }
    @Override protected void achieved(Player p,String event){
        var step=paths.byId(event);if(step==null)return;
        var data=p.getPersistentDataContainer();
        if(event.equals(data.get(key("tracked_goal"),PersistentDataType.STRING)))data.remove(key("tracked_goal"));
        int n=paths.completed(p);
        msg(p,"✓ "+step.title()+"  "+n+"/"+paths.steps().size()+
            (Orders.PRIZES.stream().anyMatch(a->a.need()==n&&!a.taken(p))?"  ·  面板里有奖励可领":"  ·  右键指南针看下一步"));
    }
    @Override protected boolean command(CommandSender sender,String act,String[] args){
        if(!(sender instanceof Player)&&Set.of("journey","market","armory","ranch","solar").contains(act)){
            msg(sender,switch(act){
                case "journey"->"安家 → 立业 → 备战 → 讨伐 → 长明 · 工业或魔法任选";
                case "market"->!core.on("market")?"共建已关闭":market.projects.state()==null?"共建记录暂停":
                    "共建 · "+market.projects.state().plan().title()+" · 已交 "+market.projects.state().total()+" 批 · 目标 "+core.cfg.weeklyGoal();
                case "armory"->"垄作锄、巡猎弓、守心胸甲 · 副手装备配主轴或印记";
                case "ranch"->"猪牛羊鸡可遗传特长 · 指南针右键照料";
                default->"阳光探测器置于蒸汽锤旁的铜块上 · 信号达到 8 时充电";
            });return true;
        }
        if(!(sender instanceof Player p)||!Set.of("","menu","next","start","compass","books","stations","collect",
            "camp","ranch","armory","solar","journey","market","depot","orders","recipes","crops","gates","ward","bosses","farm","industry","layout","tasks","minions","pack","gear","sigil","helpers","magic","boss","mine","awards").contains(act))return false;
        if(!available(p)){msg(p,"请在已开启工坊的世界以非旁观模式使用。");return true;}
        switch(act){
            case "books","compass"->issue(p,true);
            case "start"->menus.starter(p);
            case "next"->{if(menus.journey.towerNext(p))core.dispatch(p,"tower");else menus.step(p,paths.next(p));}
            case "layout"->{msg(p,pages.toggle(p)?"本次登录使用精简格子面板":"本次登录优先使用文字面板");menus.home(p);}
            case "camp"->{if(core.on("supply")&&core.on("helpers"))menus.camp.progress(p);else menus.home(p);}
            case "depot"->{if(core.on("supply"))menus.camp.depot(p);else menus.home(p);}
            case "tasks"->menus.tasks(p);
            case "journey"->menus.journey.show(p);
            case "market"->market.page(p);
            case "armory"->menus.armory(p);
            case "ranch"->{if(core.on("animals"))menus.ranch(p);else menus.home(p);}
            case "solar"->{if(core.on("industry"))menus.solar(p);else menus.home(p);}
            case "minions"->{if(core.on("helpers"))menus.desk.catalog(p);else menus.home(p);}
            case "pack"->menus.pack(p);
            case "gear"->menus.equipment(p, false);
            case "sigil"->{if(core.on("magic"))menus.sigil(p);else menus.home(p);}
            case "stations"->menus.stations(p,0);
            case "collect"->menus.collect(p,0);
            case "orders"->menus.orders(p);
            case "awards"->menus.awards(p);
            case "recipes"->menus.recipes(p);
            case "crops"->{if(core.on("farm"))menus.crops(p);else menus.home(p);}
            case "ward"->{if(core.on("magic"))menus.ward(p);else menus.home(p);}
            case "gates"->{if(core.on("gates"))menus.gates(p);else menus.home(p);}
            case "bosses"->{if(core.on("boss"))menus.bosses(p);else menus.home(p);}
            case "industry","helpers","magic","farm"->menus.lane(p,act);
            case "mine"->menus.step(p,paths.byId("prospect"));
            case "boss"->menus.lane(p,"adventure");
            default->menus.home(p);
        }
        return true;
    }
}
