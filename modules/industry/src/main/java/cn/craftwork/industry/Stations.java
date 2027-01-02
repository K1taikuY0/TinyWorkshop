package cn.craftwork.industry;

import cn.craftwork.*;
import cn.craftwork.rules.Crafting;
import cn.craftwork.rules.Breeding;
import cn.craftwork.rules.Production;

import java.io.*;
import java.util.*;
import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.*;
import org.bukkit.persistence.PersistentDataType;

import static cn.craftwork.Items.*;

final class Stations implements Listener {
    final Workshop plugin;
    final StationStore db;
    final MachineRunner machines=new MachineRunner(this);
    final Depots depots=new Depots(this);
    final Map<String,Node> all=new LinkedHashMap<>();
    final Map<String,Node> where=new HashMap<>();
    final Map<String,ArmorStand> models=new HashMap<>();
    final Map<UUID,Long> bought=new HashMap<>();
    static final NamespacedKey LINK=key("storage");
    boolean dirty;
    long clock;
    static boolean helper(String id){return Helpers.helper(id);}
    static final class Node {
        String token,kind,product,position;
        UUID owner;
        int level=1,charge=0,limit=0,solar=0;
        String supply="";
        boolean paused,stove;
        int reserve,cursor;
        Production.Stock store;
        Assembly plan=Assembly.LAMP;
        Helpers.Style style=Helpers.Style.BASIC;
        Node(String kind,UUID owner,long time) {
            this.kind=kind;this.owner=owner;token=UUID.randomUUID().toString();
            product=helper(kind)?Helpers.job(kind).product():"wheat";
            store=new Production.Stock(0,time);
            position="";
        }
        Block block(){
            if(position.isEmpty())return null;
            String[] a=position.split(":");
            var w=Bukkit.getWorld(UUID.fromString(a[0]));
            int x=Integer.parseInt(a[1]),y=Integer.parseInt(a[2]),z=Integer.parseInt(a[3]);
            if(w==null||!w.isChunkLoaded(x>>4,z>>4))return null;
            return w.getBlockAt(x,y,z);
        }
        boolean mine(Player p){return p.getUniqueId().equals(owner);}
        long period(Settings c){return Helpers.job(kind).period(c,level,style);}
        int capacity(Settings c){return style.capacity(c);}
        Material payment(){return Helpers.job(kind).output();}
        boolean custom(){return helper(kind)&&Helpers.byProduct(product)==null;}
        String title(){return (style==Helpers.Style.BASIC?"":style.title+" · ")+name(kind);}
        void settle(long time,Settings c){
            if(!helper(kind))return;
            if(!position.isEmpty()&&c.on("helpers")&&(c.on("farm")||!custom()))store=store.advance(time,period(c),capacity(c));
            else store=new Production.Stock(store.count(),time);
        }
        ItemStack portable(){
            var out=helper(kind)?Helpers.item(Helpers.job(kind),style):make(kind);
            if(helper(kind)){
                var m=out.getItemMeta();
                m.getPersistentDataContainer().set(LINK,PersistentDataType.STRING,token);
                m.lore(List.of(text("等级 "+level+" · "+label(product)+" × "+store.count(),net.kyori.adventure.text.format.NamedTextColor.GRAY),
                         text("已收回，生产暂停 · 原主人可再次放下",net.kyori.adventure.text.format.NamedTextColor.GRAY)));
                out.setItemMeta(m);
            }
            return out;
        }
    }
    static String label(String s){return Helpers.label(s);}
    Stations(Workshop w) throws Exception {
        plugin=w;
        db=new StationStore(w.getDataFolder().toPath().resolve("stations.yml"));
        for(var node:db.load(System.currentTimeMillis())){
            all.put(node.token,node);
            if(!node.position.isEmpty())where.put(node.position,node);
        }
    }
    void save(){
        if(!dirty)return;
        try {
            db.save(all.values());
            dirty=false;
        } catch(IOException ex){
            plugin.getLogger().severe("工位保存失败，稍后重试 "+ex);
        }
    }
    void changed(){dirty=true;save();}
    void removeModel(Node a){
        var m=models.remove(a.token);if(m!=null)m.remove();
    }
    void close(){
        for(var a:models.values())a.remove();
        models.clear();
        if(!plugin.cfg.on("helpers")||!plugin.cfg.on("farm"))settle(System.currentTimeMillis());
        save();
    }
    void settle(Node a,long now){
        if(!plugin.on("farm")&&a.custom())
            a.store=new Production.Stock(a.store.count(),now);
        else a.settle(now,plugin.cfg);
    }
    void settle(long now){
        for(Node a:all.values())if(helper(a.kind)&&!a.position.isEmpty()) {
            settle(a,now);dirty=true;
        }
    }
    void show(Node a,Block b){
        var current=models.get(a.token);
        if(!plugin.cfg.on("helpers")||!b.getRelative(BlockFace.UP).getType().isAir()){removeModel(a);return;}
        if(current!=null&&current.isValid())return;
        var stand=b.getWorld().spawn(b.getLocation().clone().add(.5,1,.5),ArmorStand.class,x->{
            x.setSmall(true);x.setArms(true);x.setMarker(true);x.setGravity(false);x.setBasePlate(false);
            x.setInvulnerable(true);x.setPersistent(false);x.setSilent(true);
            x.setDisabledSlots(EquipmentSlot.HAND,EquipmentSlot.OFF_HAND,EquipmentSlot.FEET,
                EquipmentSlot.LEGS,EquipmentSlot.CHEST,EquipmentSlot.HEAD);
            x.customName(text(a.title()+" · "+label(a.product)+" Lv."+a.level,net.kyori.adventure.text.format.NamedTextColor.YELLOW));
            x.setCustomNameVisible(true);
            var eq=x.getEquipment();
            eq.setHelmet(ItemStack.of(a.kind.equals("farmer")?Material.CARVED_PUMPKIN:Material.IRON_HELMET));
            eq.setChestplate(ItemStack.of(Material.LEATHER_CHESTPLATE));
            var job=Helpers.job(a.kind);
            eq.setItemInMainHand(ItemStack.of(switch(job.family()){
                case CROP->Material.WOODEN_HOE;case ORE->Material.STONE_PICKAXE;
                case WATER->Material.FISHING_ROD;case ANIMAL->Material.SHEARS;case MONSTER->Material.IRON_SWORD;}));
            eq.setItemInOffHand(ItemStack.of(job.output()));
        });
        models.put(a.token,stand);
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void checkPlace(BlockPlaceEvent e){
        var it=e.getItemInHand();String id=id(it);
        if(id.isEmpty())return;
        if(!plugin.cfg.in(e.getBlock().getWorld())){e.setCancelled(true);return;}
        if(id.startsWith("seed_")){
            if(!plugin.cfg.on("farm")||e.getBlock().getType()!=Material.WHEAT)e.setCancelled(true);
            return;
        }
        if(id.equals("lamp")||id.equals("shaft")){
            if(!plugin.cfg.on("industry"))e.setCancelled(true);
            return;
        }
        if(!Helpers.station(id)||e.getBlock().getType()!=Material.BARREL||!plugin.cfg.recipeEnabled(id)){
            e.setCancelled(true);return;
        }
        var p=e.getPlayer();
        if(helper(id)){
            long used=where.values().stream().filter(a->a.mine(p)&&helper(a.kind)).count();
            if(used>=Camp.slots(plugin,p)){e.setCancelled(true);tip(p,"小人已满 · 潜行空手收回，或 /wf camp 扩建");return;}
            var link=it.getPersistentDataContainer().get(LINK,PersistentDataType.STRING);
            if(link!=null){
                Node a=all.get(link);
                if(a==null||!a.mine(p)||!a.kind.equals(id)||!a.position.isEmpty()){
                    e.setCancelled(true);tip(p,"已绑定的小人只可由原主人放置一次");return;
                }
            }
        }
        if(where.containsKey(BlockPositions.pos(e.getBlock()))){e.setCancelled(true);tip(p,"这里已有工位记录，请联系管理");}
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void place(BlockPlaceEvent e) {
        if(!e.canBuild())return;
        Block b=e.getBlockPlaced();
        var it=e.getItemInHand();String id=id(it);
        if(id.equals("lamp"))plugin.achieve(e.getPlayer(),"lamp");
        if(b.getType()==Material.IRON_BARS) {
            var pd=b.getChunk().getPersistentDataContainer();
            if(id.equals("shaft"))pd.set(at("shaft",b),PersistentDataType.BYTE,(byte)1);
            else pd.remove(at("shaft",b));
            return;
        }
        if(!Helpers.station(id)||!(b.getState() instanceof Barrel barrel))return;
        long now=System.currentTimeMillis();
        var token=it.getPersistentDataContainer().get(LINK,PersistentDataType.STRING);
        Node a=token==null?new Node(id,e.getPlayer().getUniqueId(),now):all.get(token);
        if(a==null)return;
        if(token==null&&helper(id))a.style=Helpers.style(it);
        a.position=BlockPositions.pos(b);a.store=new Production.Stock(a.store.count(),now);
        barrel.getPersistentDataContainer().set(NODE,PersistentDataType.STRING,a.token);
        barrel.update(false,false);
        all.put(a.token,a);where.put(a.position,a);changed();
        if(helper(id))plugin.achieve(e.getPlayer(),"helper");
        msg(e.getPlayer(),helper(id)?a.title()+"开工 · 每 "+Helpers.duration(a.period(plugin.cfg))+" 一份。指南针右键管理。":switch(id){
            case "depot"->"自动收取八格内自己的小人产物。空手开柜，指南针右键管理。";
            case "hammer"->"放入"+inputs(plugin.cfg.processing().hammer())+"，用煤或木炭锻主轴。";
            case "assembler"->"用主轴连接蒸汽锤，指南针右键选产品。默认生产铜矿灯。";
            default->"左上格放商品，其他格留给收款。每件售价 1 颗绿宝石。";
        });
    }
    Node find(Block b) {
        if(b==null||b.getType()!=Material.BARREL)return null;
        Node a=where.get(BlockPositions.pos(b));
        if(a==null)return null;
        if(b.getState() instanceof Barrel barrel&&a.token.equals(barrel.getPersistentDataContainer().get(NODE,PersistentDataType.STRING)))return a;
        return null;
    }
    boolean click(Player p,Block b,ItemStack hand){
        Node a=find(b);if(a==null)return false;
        if(!a.mine(p)){
            if(a.kind.equals("stall")&&plugin.cfg.on("trade")&&hand.getType().isAir()&&plugin.panel().isPresent())
                new StationPanels(this).show(p,b);
            else if(a.kind.equals("stall")&&plugin.cfg.on("trade"))buy(p,b);
            else tip(p,"这是其他玩家的工位");
            return true;
        }
        if(hand.getType().isAir()&&p.isSneaking()){
            if(!helper(a.kind)){tip(p,"先清空工位，再挖掉收回");return true;}
            settle(a,System.currentTimeMillis());
            take(b,a,p);return true;
        }
        if(!helper(a.kind)){
            if(a.kind.equals("assembler")&&id(hand).equals("lamp")&&plugin.cfg.on("industry")){
                if(a.plan!=Assembly.LAMP){tip(p,"先用指南针把装配机切回铜矿灯");return true;}
                a.limit=a.limit==0?plugin.cfg.stock():0;
                changed();tip(p,a.limit==0?"已取消常备数量":"常备 "+a.limit+" 盏 · 把红石块放在装配机旁");return true;
            }
            if(hand.getType().isAir()&&!a.kind.equals("stall"))
                tip(p,a.kind.equals("depot")?depots.status(a):machines.status(a,b,plugin.cfg));
            return false;
        }
        if(!plugin.cfg.on("helpers")){tip(p,"小人暂停中，可空手潜行收回");return true;}
        long now=System.currentTimeMillis();
        settle(a,now);dirty=true;
        if(hand.getType().isAir()){
            collectOne(p,a,now);
        }else if(p.isSneaking()&&plain(hand,a.payment())){
            if(a.level>=plugin.cfg.maxLevel())tip(p,"小人已满级");
            else if(hand.getAmount()<plugin.cfg.upgrade())tip(p,"手持 "+plugin.cfg.upgrade()+" 份材料即可升级");
            else {
                spend(p,plugin.cfg.upgrade());a.level++;a.store=new Production.Stock(a.store.count(),now);
                removeModel(a);changed();plugin.achieve(p,"upgrade");tip(p,"已升级 Lv."+a.level+" · 每 "+(a.period(plugin.cfg)/1000)+" 秒一份");
            }
        }else if(a.kind.equals("farmer")&&(id(hand).startsWith("seed_")||plain(hand,Material.WHEAT_SEEDS))){
            String target=id(hand).isEmpty()?"wheat":Breeding.Crop.parse(id(hand).substring(5)).kind();
            if(a.store.count()>0)tip(p,"请先空手收完上一茬");
            else if(!target.equals("wheat")&&(!plugin.on("farm")||!p.getPersistentDataContainer().has(key("grown_"+target))))
                tip(p,"自己先种出并收获一茬");
            else if(!a.product.equals(target)){
                a.product=target;a.store=new Production.Stock(0,now);removeModel(a);changed();if(!target.equals("wheat"))plugin.achieve(p,"switch");tip(p,"改种 "+label(target));
            }
        }else tip(p,"空手收货 · 潜行空手收回 · 潜行手持 "+plugin.cfg.upgrade()+" 份"+name(a.payment().name())+"升级");
        return true;
    }
    void collectOne(Player p,Node a,long now){
            int before=a.store.count();
            ItemStack item=produce(a.product,1);
            int k=Math.min(before,room(p.getInventory(),item));
            if(k>0) {
                put(p.getInventory(),item,k);
                a.store=new Production.Stock(before-k,a.store.tick());
                plugin.achieve(p,"collect");
                changed();
            }
            long wait=Math.max(1,(a.period(plugin.cfg)-Math.max(0,now-a.store.tick())+999)/1000);
            tip(p,(before>0&&k==0?"背包已满":"收获 "+label(a.product)+" × "+k)+" · 库存 "+a.store.count()+" · "+wait+" 秒后再收");
    }
    void buy(Player p,Block b) {buy(p,b,null);}
    void buy(Player p,Block b,ItemStack expected) {
        if(!(b.getState() instanceof Barrel barrel))return;
        var inv=barrel.getInventory();
        var good=inv.getItem(0);
        if(good==null||good.getType().isAir()||good.getType()==Material.EMERALD||good.getPersistentDataContainer().has(LINK)){
            tip(p,"摊主还没上架可售物品");return;
        }
        if(expected!=null&&!good.isSimilar(expected)){msg(p,"摊位商品变了，请重新确认。");return;}
        String title=id(good);
        String label=title.isEmpty()?good.getType().name():title.startsWith("seed_")?name(Breeding.Crop.parse(title.substring(5)).kind())+"种子":
            title.startsWith("crop_")?name(title.substring(5)):name(title);
        if(expected==null&&(!p.isSneaking()||!plain(p.getInventory().getItemInMainHand(),Material.EMERALD))){
            tip(p,label+" × 1 · 手持 1 颗绿宝石潜行右键购买");return;
        }
        if(System.currentTimeMillis()-bought.getOrDefault(p.getUniqueId(),0L)<600)return;
        if(room(inv,ItemStack.of(Material.EMERALD))<1){
            tip(p,"小摊收款格已满");return;
        }
        var one=good.clone();one.setAmount(1);
        if(expected!=null){
            var result=Backpack.trade(p,i->plain(i,Material.EMERALD),1,List.of(one));
            if(result!=Backpack.Result.OK){
                msg(p,result==Backpack.Result.NEED?"请准备一颗普通绿宝石。":"背包已满，未付款。");return;
            }
        }else{
            if(room(p.getInventory(),good)<1){tip(p,"背包已满");return;}
            spend(p,1);put(p.getInventory(),one,1);
        }
        var rem=good.clone();
        if(rem.getAmount()>1){rem.setAmount(rem.getAmount()-1);inv.setItem(0,rem);}else inv.setItem(0,null);
        inv.addItem(ItemStack.of(Material.EMERALD));
        plugin.achieve(p,"trade");
        bought.put(p.getUniqueId(),System.currentTimeMillis());tip(p,"购得 "+label+" × 1");
    }
    void take(Block b,Node a,Player p){
        if(b.getState() instanceof Barrel barrel&&!barrel.getInventory().isEmpty()){tip(p,"先清空木桶");return;}
        ItemStack item=a.portable();
        if(room(p.getInventory(),item)<1){tip(p,"请留一格背包空间");return;}
        where.remove(a.position);a.position="";removeModel(a);if(!helper(a.kind))all.remove(a.token);
        b.setType(Material.AIR);give(p,item);changed();tip(p,name(a.kind)+"已收回");
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void broken(BlockBreakEvent e){
        Block b=e.getBlock();Node a=find(b);
        if(a!=null){
            e.setCancelled(true);
            var p=e.getPlayer();
            if(!a.mine(p)&&!p.hasPermission("tinyworkshop.manage")){tip(p,"仅主人可收回");return;}
            if(!a.mine(p)){
                if(helper(a.kind)){tip(p,"该小人属于其他玩家，请让主人收回");return;}
                if(b.getState() instanceof Barrel c&&!c.getInventory().isEmpty()){tip(p,"工位仍有存货");return;}
            }
            settle(a,System.currentTimeMillis());
            take(b,a,p);return;
        }
        if(isShaft(b)){
            e.setDropItems(false);
            b.getChunk().getPersistentDataContainer().remove(at("shaft",b));
            if(e.getPlayer().getGameMode()!=GameMode.CREATIVE)give(e.getPlayer(),make("shaft"));
        }
    }
    Node holder(Inventory inv){
        if(inv.getType()!=org.bukkit.event.inventory.InventoryType.BARREL)return null;
        var holder=inv.getHolder();
        if(holder instanceof Barrel b && b.isPlaced())return find(b.getBlock());
        return null;
    }
    @EventHandler(ignoreCancelled=true)
    public void open(InventoryOpenEvent e) {
        Node a=holder(e.getInventory());
        if(a!=null&&(helper(a.kind)||!a.owner.equals(e.getPlayer().getUniqueId())))e.setCancelled(true);
    }
    @EventHandler(ignoreCancelled=true)
    public void move(InventoryMoveItemEvent e){
        if(holder(e.getSource())!=null||holder(e.getDestination())!=null)e.setCancelled(true);
    }
    @EventHandler(ignoreCancelled=true)
    public void boom(EntityExplodeEvent e){e.blockList().removeIf(b->find(b)!=null||isShaft(b));}
    @EventHandler(ignoreCancelled=true)
    public void explosion(BlockExplodeEvent e){e.blockList().removeIf(b->find(b)!=null||isShaft(b));}
    @EventHandler(ignoreCancelled=true)
    public void extend(BlockPistonExtendEvent e){if(e.getBlocks().stream().anyMatch(b->find(b)!=null||isShaft(b)))e.setCancelled(true);}
    @EventHandler(ignoreCancelled=true)
    public void retract(BlockPistonRetractEvent e){if(e.getBlocks().stream().anyMatch(b->find(b)!=null||isShaft(b)))e.setCancelled(true);}
    @EventHandler(ignoreCancelled=true)
    public void fire(BlockBurnEvent e){if(find(e.getBlock())!=null)e.setCancelled(true);}
    static boolean isShaft(Block b){
        return b.getType()==Material.IRON_BARS&&b.getChunk().getPersistentDataContainer().has(at("shaft",b));
    }

    void runMachine(Node node,Block block){
        machines.run(node,block,plugin.cfg);
    }
    List<WorkshopView.Entry> entries(Player p){
        List<WorkshopView.Entry> rows=new ArrayList<>();
        long now=System.currentTimeMillis();
        for(var a:all.values()){
            if(!a.mine(p)||a.position.isEmpty())continue;
            String[] coords=a.position.split(":");
            var world=Bukkit.getWorld(UUID.fromString(coords[0]));
            String location=(world==null?"未加载世界":world.getName())+"  "+coords[1]+" "+coords[2]+" "+coords[3];
            Block b=a.block();
            String state,hint;
            Material icon;
            if(helper(a.kind)){
                icon=a.payment();
                boolean paused=world==null||!plugin.cfg.in(world)||!plugin.cfg.on("helpers")||
                    (!plugin.on("farm")&&a.custom());
                var stock=paused?a.store:a.store.advance(now,a.period(plugin.cfg),a.capacity(plugin.cfg));
                long wait=Math.max(1,(a.period(plugin.cfg)-Math.max(0,now-stock.tick())+999)/1000);
                state=label(a.product)+" "+stock.count()+"/"+a.capacity(plugin.cfg)+" · Lv."+a.level;
                hint=paused?"暂停生产":stock.count()>=a.capacity(plugin.cfg)?"仓库已满 · 请收货":"下份约 "+wait+" 秒";
            }else if(a.kind.equals("depot")){
                icon=Material.BARREL;
                state=b==null?"区块未加载 · 暂停":find(b)!=a?"找不到补给柜":depots.status(a);
                hint=(a.stove?"萤火灶 · ":"")+"指南针右键管理和补给";
            }else if(a.kind.equals("stall")){
                icon=Material.EMERALD;
                state="小摊 · 每件 1 颗绿宝石";
                hint="左上格放商品，留空格收款";
            }else{
                icon=a.kind.equals("hammer")?Material.ANVIL:Material.PISTON;
                state=b==null?"区块未加载 · 暂停":find(b)!=a?"找不到对应工位":machines.status(a,b,plugin.cfg);
                hint=a.kind.equals("hammer")?"蒸汽 "+a.charge+" · 电量 "+a.solar+"/"+Solar.CAP:a.limit>0?(a.plan==Assembly.LAMP?"常备 "+a.limit+" 盏":a.plan.label()+" · 上限 "+a.limit):"正在装配 · "+a.plan.label();
            }
            rows.add(new WorkshopView.Entry(icon,a.title(),location,state,hint));
        }
        return List.copyOf(rows);
    }
    int collect(Player p){
        if(!plugin.cfg.on("helpers")||!plugin.cfg.in(p.getWorld())||p.isDead()||p.getGameMode()==GameMode.SPECTATOR)return 0;
        long now=System.currentTimeMillis();
        int total=0;
        for(var a:where.values()){
            if(!helper(a.kind)||!a.mine(p))continue;
            var b=a.block();
            if(!plugin.on("farm")&&a.custom())continue;
            if(b==null||!b.getWorld().equals(p.getWorld())||b.getLocation().distanceSquared(p.getLocation())>48*48||find(b)!=a)continue;
            settle(a,now);
            dirty=true;
            var item=produce(a.product,1);
            int k=Math.min(room(p.getInventory(),item),a.store.count());
            if(k>0){
                put(p.getInventory(),item,k);
                a.store=new Production.Stock(a.store.count()-k,a.store.tick());
                total+=k;
            }
        }
        if(total>0){changed();plugin.achieve(p,"collect");}
        return total;
    }
    void tick(){
        clock++;
        if(clock%60==0){save();bought.values().removeIf(t->t<System.currentTimeMillis()-1000L);}
        boolean run=clock%plugin.cfg.cycle()==0;
        if(!run&&clock%5!=1)return;
        if(run&&plugin.on("supply"))depots.pulse();
        if(run&&plugin.on("industry")){
            for(var a:where.values())if(a.kind.equals("hammer")&&a.solar<Solar.CAP){
                var b=a.block();
                if(b!=null&&plugin.cfg.in(b.getWorld())&&find(b)==a)Solar.collect(this,a,b);
            }
        }
        for(var a:List.copyOf(where.values())){
            if(a.kind.equals("stall")||a.kind.equals("depot")||(!helper(a.kind)&&!run))continue;
            Block b=a.block();
            if(b==null||!plugin.cfg.in(b.getWorld())||find(b)!=a){removeModel(a);continue;}
            if(helper(a.kind)){
                if(clock%5==1)show(a,b);
            }else if(plugin.cfg.on("industry"))runMachine(a,b);
        }
    }
}
