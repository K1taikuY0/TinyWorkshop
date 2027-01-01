package cn.craftwork;
import cn.craftwork.rules.Crafting;
import cn.craftwork.rules.Breeding;
import cn.craftwork.rules.Production;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.configuration.file.YamlConfiguration;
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
    final File db;
    final Map<String,Node> all=new LinkedHashMap<>();
    final Map<String,Node> where=new HashMap<>();
    final Map<String,ArmorStand> models=new HashMap<>();
    final Map<UUID,Long> bought=new HashMap<>();
    static final NamespacedKey LINK=key("storage");
    static final BlockFace[] SIDE={BlockFace.NORTH,BlockFace.SOUTH,BlockFace.WEST,BlockFace.EAST};
    boolean dirty;
    long clock;
    static String pos(Block b){return b.getWorld().getUID()+":"+b.getX()+":"+b.getY()+":"+b.getZ();}
    static boolean helper(String id){return id.equals("farmer")||id.equals("miner");}
    static final class Node {
        String token,kind,product,position;
        UUID owner;
        int level=1,charge=0,limit=0;
        Production.Stock store;
        Node(String kind,UUID owner,long time) {
            this.kind=kind;this.owner=owner;token=UUID.randomUUID().toString();
            product=kind.equals("miner")?"iron":"wheat";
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
        long period(Settings c){return Production.period(kind.equals("miner")?c.ironSeconds():c.wheatSeconds(),level);}
        void settle(long time,Settings c){
            if(!helper(kind))return;
            if(!position.isEmpty()&&c.on("helpers")&&(c.on("farm")||product.equals("iron")||product.equals("wheat")))store=store.advance(time,period(c),c.capacity());
            else store=new Production.Stock(store.count(),time);
        }
        ItemStack portable(){
            var out=make(kind);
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
    static String label(String s){return s.equals("iron")?"粗铁":name(s);}
    Stations(Workshop w) throws Exception {
        plugin=w;db=new File(w.getDataFolder(),"stations.yml");
        read();
    }
    void read() throws Exception {
        if(!db.exists())return;
        var data=new YamlConfiguration();data.load(db);
        for(String t:data.getKeys(false)) {
            String s=t+".";
            var a=new Node(data.getString(s+"kind"),UUID.fromString(data.getString(s+"owner")),0);
            a.token=t;a.position=data.getString(s+"position","");a.product=data.getString(s+"product",a.product);
            a.level=data.getInt(s+"level",1);a.limit=data.getInt(s+"limit",0);
            a.charge=data.getInt(s+"charge",0);a.store=new Production.Stock(data.getInt(s+"stock",0),data.getLong(s+"tick",System.currentTimeMillis()));
            if(!Crafting.isStation(a.kind)||a.level<1||a.store.count()<0||a.store.count()>512||(!a.product.equals("iron")&&!Breeding.CROPS.contains(a.product)))
                throw new IOException("无效工位记录 "+t);
            if(!a.position.isEmpty()){
                if(!a.position.matches("[0-9a-f-]{36}:-?[0-9]+:-?[0-9]+:-?[0-9]+")||where.put(a.position,a)!=null)throw new IOException("工位坐标冲突 "+t);
            }
            all.put(t,a);
        }
    }
    void save(){
        if(!dirty)return;
        var cfg=new YamlConfiguration();
        for(Node a:all.values()){
            String s=a.token+".";
            cfg.set(s+"owner",a.owner.toString());cfg.set(s+"kind",a.kind);cfg.set(s+"position",a.position);
            cfg.set(s+"product",a.product);cfg.set(s+"level",a.level);cfg.set(s+"stock",a.store.count());
            cfg.set(s+"tick",a.store.tick());cfg.set(s+"charge",a.charge);cfg.set(s+"limit",a.limit);
        }
        try {
            var temp=db.toPath().resolveSibling("stations.tmp");
            Files.writeString(temp,cfg.saveToString());
            try{Files.move(temp,db.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}
            catch(AtomicMoveNotSupportedException ex){Files.move(temp,db.toPath(),StandardCopyOption.REPLACE_EXISTING);}
            dirty=false;
        }catch(IOException ex){plugin.getLogger().severe("工位保存失败，稍后重试 "+ex);}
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
    void settle(long now){
        for(Node a:all.values())if(helper(a.kind)&&!a.position.isEmpty()) {
            a.settle(now,plugin.cfg);dirty=true;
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
            x.customName(text(name(a.kind)+" · "+label(a.product)+" Lv."+a.level,net.kyori.adventure.text.format.NamedTextColor.YELLOW));
            x.setCustomNameVisible(true);
            var eq=x.getEquipment();
            eq.setHelmet(ItemStack.of(a.kind.equals("farmer")?Material.CARVED_PUMPKIN:Material.IRON_HELMET));
            eq.setChestplate(ItemStack.of(Material.LEATHER_CHESTPLATE));
            eq.setItemInMainHand(ItemStack.of(a.kind.equals("farmer")?Material.WOODEN_HOE:Material.STONE_PICKAXE));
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
        if(!Crafting.isStation(id)||e.getBlock().getType()!=Material.BARREL||!plugin.cfg.recipeEnabled(id)){
            e.setCancelled(true);return;
        }
        var p=e.getPlayer();
        if(helper(id)){
            long used=where.values().stream().filter(a->a.mine(p)&&helper(a.kind)).count();
            if(used>=plugin.cfg.limit()){e.setCancelled(true);tip(p,"小人名额已满，空手潜行右键收回一个");return;}
            var link=it.getPersistentDataContainer().get(LINK,PersistentDataType.STRING);
            if(link!=null){
                Node a=all.get(link);
                if(a==null||!a.mine(p)||!a.kind.equals(id)||!a.position.isEmpty()){
                    e.setCancelled(true);tip(p,"已绑定的小人只可由原主人放置一次");return;
                }
            }
        }
        if(where.containsKey(pos(e.getBlock()))){e.setCancelled(true);tip(p,"这里已有工位记录，请联系管理");}
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void place(BlockPlaceEvent e) {
        if(!e.canBuild())return;
        Block b=e.getBlockPlaced();
        var it=e.getItemInHand();String id=id(it);
        if(b.getType()==Material.IRON_BARS) {
            var pd=b.getChunk().getPersistentDataContainer();
            if(id.equals("shaft"))pd.set(at("shaft",b),PersistentDataType.BYTE,(byte)1);
            else pd.remove(at("shaft",b));
            return;
        }
        if(!Crafting.isStation(id)||!(b.getState() instanceof Barrel barrel))return;
        long now=System.currentTimeMillis();
        var token=it.getPersistentDataContainer().get(LINK,PersistentDataType.STRING);
        Node a=token==null?new Node(id,e.getPlayer().getUniqueId(),now):all.get(token);
        if(a==null)return;
        a.position=pos(b);a.store=new Production.Stock(a.store.count(),now);
        barrel.getPersistentDataContainer().set(NODE,PersistentDataType.STRING,a.token);
        barrel.update(false,false);
        all.put(a.token,a);where.put(a.position,a);changed();
        msg(e.getPlayer(),switch(id){
            case "miner","farmer"->name(id)+"开工。空手收货，潜行空手收回。";
            case "hammer"->"放铁锭和煤进桶，自动锻主轴。";
            case "assembler"->"用主轴连接蒸汽锤，放入铜锭和火把。";
            default->"左上格放商品，其他格留给收款。每件售价 1 颗绿宝石。";
        });
    }
    Node find(Block b) {
        if(b==null||b.getType()!=Material.BARREL)return null;
        Node a=where.get(pos(b));
        if(a==null)return null;
        if(b.getState() instanceof Barrel barrel&&a.token.equals(barrel.getPersistentDataContainer().get(NODE,PersistentDataType.STRING)))return a;
        return null;
    }
    boolean click(Player p,Block b,ItemStack hand){
        Node a=find(b);if(a==null)return false;
        if(!a.mine(p)){
            if(a.kind.equals("stall")&&plugin.cfg.on("trade"))buy(p,b);
            else tip(p,"这是其他玩家的工位");
            return true;
        }
        if(hand.getType().isAir()&&p.isSneaking()){
            if(!helper(a.kind)){tip(p,"先清空工位，再挖掉收回");return true;}
            a.settle(System.currentTimeMillis(),plugin.cfg);
            take(b,a,p);return true;
        }
        if(!helper(a.kind)){
            if(a.kind.equals("assembler")&&id(hand).equals("lamp")&&plugin.cfg.on("industry")){
                a.limit=a.limit==0?plugin.cfg.stock():0;
                changed();tip(p,a.limit==0?"已取消常备数量":"常备 "+a.limit+" 盏 · 把红石块放在装配机旁");return true;
            }
            return false;
        }
        if(!plugin.cfg.on("helpers")){tip(p,"小人暂停中，可空手潜行收回");return true;}
        long now=System.currentTimeMillis();
        a.settle(now,plugin.cfg);dirty=true;
        if(hand.getType().isAir()){
            int before=a.store.count();
            ItemStack item=produce(a.product,1);
            int k=Math.min(before,room(p.getInventory(),item));
            if(k>0) {
                put(p.getInventory(),item,k);
                a.store=new Production.Stock(before-k,a.store.tick());
                changed();
            }
            long wait=Math.max(1,(a.period(plugin.cfg)-Math.max(0,now-a.store.tick())+999)/1000);
            tip(p,(before>0&&k==0?"背包已满":"收获 "+label(a.product)+" × "+k)+" · 库存 "+a.store.count()+" · "+wait+" 秒后再收");
        }else if(p.isSneaking()&&plain(hand,a.kind.equals("miner")?Material.RAW_IRON:Material.WHEAT)){
            if(a.level>=plugin.cfg.maxLevel())tip(p,"小人已满级");
            else if(hand.getAmount()<plugin.cfg.upgrade())tip(p,"手持 "+plugin.cfg.upgrade()+" 份材料即可升级");
            else {
                spend(p,plugin.cfg.upgrade());a.level++;a.store=new Production.Stock(a.store.count(),now);
                removeModel(a);changed();tip(p,"已升级 Lv."+a.level+" · 每 "+(a.period(plugin.cfg)/1000)+" 秒一份");
            }
        }else if(a.kind.equals("farmer")&&(id(hand).startsWith("seed_")||plain(hand,Material.WHEAT_SEEDS))){
            String target=id(hand).isEmpty()?"wheat":Breeding.Crop.parse(id(hand).substring(5)).kind();
            if(a.store.count()>0)tip(p,"请先空手收完上一茬");
            else if(!target.equals("wheat")&&(!plugin.cfg.on("farm")||!p.getPersistentDataContainer().has(key("grown_"+target))))
                tip(p,"自己先种出并收获一茬");
            else if(!a.product.equals(target)){
                a.product=target;a.store=new Production.Stock(0,now);removeModel(a);changed();tip(p,"改种 "+label(target));
            }
        }else tip(p,"空手收货 · 潜行空手收回 · 潜行手持 "+plugin.cfg.upgrade()+" 份"+(a.kind.equals("miner")?"粗铁":"小麦")+"升级");
        return true;
    }
    void buy(Player p,Block b) {
        if(!(b.getState() instanceof Barrel barrel))return;
        var inv=barrel.getInventory();
        var good=inv.getItem(0);
        if(good==null||good.getType().isAir()||good.getType()==Material.EMERALD||good.getPersistentDataContainer().has(LINK)){
            tip(p,"摊主还没上架可售物品");return;
        }
        String title=id(good);
        String label=title.isEmpty()?good.getType().name():title.startsWith("seed_")?name(Breeding.Crop.parse(title.substring(5)).kind())+"种子":
            title.startsWith("crop_")?name(title.substring(5)):name(title);
        if(!p.isSneaking()||!plain(p.getInventory().getItemInMainHand(),Material.EMERALD)){
            tip(p,label+" × 1 · 手持 1 颗绿宝石潜行右键购买");return;
        }
        if(System.currentTimeMillis()-bought.getOrDefault(p.getUniqueId(),0L)<600)return;
        if(room(p.getInventory(),good)<1||room(inv,ItemStack.of(Material.EMERALD))<1){
            tip(p,"背包或收款格已满");return;
        }
        var one=good.clone();one.setAmount(1);
        var rem=good.clone();
        if(rem.getAmount()>1){rem.setAmount(rem.getAmount()-1);inv.setItem(0,rem);}else inv.setItem(0,null);
        spend(p,1);put(p.getInventory(),one,1);
        inv.addItem(ItemStack.of(Material.EMERALD));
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
            a.settle(System.currentTimeMillis(),plugin.cfg);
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
    public void dispense(BlockDispenseEvent e){if(!id(e.getItem()).isEmpty())e.setCancelled(true);}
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

    static int index(Inventory inv,Material m){
        var c=inv.getStorageContents();
        for(int i=0;i<c.length;i++)if(plain(c[i],m))return i;
        return -1;
    }
    static void use(Inventory inv,int slot){
        var item=Objects.requireNonNull(inv.getItem(slot));
        if(item.getAmount()==1)inv.setItem(slot,null);
        else{item.setAmount(item.getAmount()-1);inv.setItem(slot,item);}
    }
    boolean powered(Node hammer,Inventory bin){
        if(hammer.charge==0){
            int fuel=index(bin,Material.COAL);
            if(fuel<0)fuel=index(bin,Material.CHARCOAL);
            if(fuel<0)return false;
            use(bin,fuel);hammer.charge=plugin.cfg.coal();
        }
        hammer.charge--;dirty=true;return true;
    }
    static boolean safe(Block b,BlockFace face,int distance) {
        return b.getWorld().isChunkLoaded((b.getX()+face.getModX()*distance)>>4,(b.getZ()+face.getModZ()*distance)>>4);
    }
    void runMachine(Node a,Block b) {
        if(!(b.getState() instanceof Barrel barrel))return;
        var bin=barrel.getInventory();
        if(a.kind.equals("hammer")){
            int iron=index(bin,Material.IRON_INGOT);
            if(iron<0)return;
            var shaft=make("shaft");
            if(room(bin,shaft)>0&&powered(a,bin)){use(bin,iron);bin.addItem(shaft);}
        }else if(a.kind.equals("assembler")){
            int copper=index(bin,Material.COPPER_INGOT), torch=index(bin,Material.TORCH);
            if(copper<0||torch<0)return;
            var out=make("lamp");
            if(room(bin,out)==0)return;
            if(a.limit>0){
                int stock=0;boolean electric=false;
                for(var slot:bin.getStorageContents())if(id(slot).equals("lamp"))stock+=slot.getAmount();
                for(var side:SIDE)if(safe(b,side,1)&&b.getRelative(side).getType()==Material.REDSTONE_BLOCK)electric=true;
                if(b.getRelative(BlockFace.UP).getType()==Material.REDSTONE_BLOCK||
                   b.getRelative(BlockFace.DOWN).getType()==Material.REDSTONE_BLOCK)electric=true;
                if(!electric||Production.missing(a.limit,stock,1)==0)return;
            }
            for(BlockFace face:SIDE){
                if(!safe(b,face,1)||!safe(b,face,2)||!isShaft(b.getRelative(face)))continue;
                Block other=b.getRelative(face,2);
                Node hammer=find(other);
                if(hammer!=null&&hammer.owner.equals(a.owner)&&hammer.kind.equals("hammer")
                  &&other.getState() instanceof Barrel source&&powered(hammer,source.getInventory())){
                    use(bin,copper);use(bin,torch);bin.addItem(out);return;
                }
            }
        }
    }
    void tick(){
        clock++;
        if(clock%60==0){save();bought.values().removeIf(t->t<System.currentTimeMillis()-1000L);}
        boolean run=clock%plugin.cfg.cycle()==0;
        if(!run&&clock%5!=1)return;
        for(var a:List.copyOf(where.values())){
            if(a.kind.equals("stall")||(!helper(a.kind)&&!run))continue;
            Block b=a.block();
            if(b==null||!plugin.cfg.in(b.getWorld())||find(b)!=a){removeModel(a);continue;}
            if(helper(a.kind)){
                if(clock%5==1)show(a,b);
            }else if(plugin.cfg.on("industry"))runMachine(a,b);
        }
    }
}
