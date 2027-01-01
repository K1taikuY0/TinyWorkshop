package cn.craftwork.industry;

import cn.craftwork.*;
import cn.craftwork.industry.Stations.Node;
import cn.craftwork.rules.Breeding;
import cn.craftwork.rules.Production;
import java.util.*;
import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import static cn.craftwork.Items.*;

/** Local controls re-resolve the same player's station at click time. No remote barrel access. */
final class StationPanels {
    private final Stations sites;
    private final Workshop core;
    StationPanels(Stations stations){sites=stations;core=stations.plugin;}
    static boolean pay(Player p,Material m,int required){
        var inv=p.getInventory();
        var items=inv.getStorageContents().clone();
        int left=required;
        for(int i=0;i<items.length&&left>0;i++){
            var item=items[i];if(!plain(item,m))continue;
            int take=Math.min(left,item.getAmount());left-=take;
            if(item.getAmount()==take)items[i]=null;
            else {items[i]=item.clone();items[i].setAmount(item.getAmount()-take);}
        }
        if(left>0)return false;
        inv.setStorageContents(items);return true;
    }
    private boolean valid(Node a,Player p,Block b){
        return core.sites().filter(i->i instanceof IndustryPlugin m&&m.stations==sites).isPresent()
            &&p.isOnline()&&!p.isDead()&&p.getGameMode()!=GameMode.SPECTATOR
            &&p.getWorld().equals(b.getWorld())&&core.cfg.in(p.getWorld())
            &&p.getLocation().distanceSquared(b.getLocation().clone().add(.5,.5,.5))<=36
            &&a.block()!=null&&sites.find(b)==a;
    }
    private Runnable checked(Node a,Player p,Block b,Runnable action){
        return ()->{
            if(!valid(a,p,b)||!a.mine(p)){
                p.closeInventory();msg(p,"请靠近自己的工位，再重新打开。");return;
            }
            action.run();
        };
    }
    private Panel.Button button(int slot,Material icon,String model,String label,Runnable action,String... notes){
        return new Panel.Button(slot,icon,model,label,List.of(notes),action);
    }
    boolean show(Player p,Block b){
        Node a=sites.find(b);var panel=core.panel().orElse(null);
        if(panel==null||a==null||!valid(a,p,b))return false;
        if(!a.mine(p)){
            if(!a.kind.equals("stall")||!core.on("trade")){tip(p,"这是其他玩家的工位");return true;}
            var inv=((Barrel)b.getState()).getInventory();
            var item=inv.getItem(0);
            if(item==null||item.getType().isAir()||item.getType()==Material.EMERALD||
                    item.getPersistentDataContainer().has(Stations.LINK)){tip(p,"暂时没有商品");return true;}
            var offer=item.clone();
            String product=id(offer);
            String label=product.isEmpty()?name(offer.getType().name()):product.startsWith("seed_")?
                name(Breeding.Crop.parse(product.substring(5)).kind())+"种子":
                product.startsWith("crop_")?name(product.substring(5)):name(product);
            panel.show(p,"小摊 · 确认购买",List.of(
                button(20,item.getType(),"offer",label+" × 1",null,"摊上剩余 "+item.getAmount()+" 件","价格 · 普通绿宝石 × 1"),
                button(24,Material.EMERALD,"buy","确认买一件",()->{
                    p.closeInventory();
                    if(!valid(a,p,b)||a.mine(p)||!core.on("trade")){msg(p,"摊位已变化或距离太远。");return;}
                    sites.buy(p,b,offer);
                },"从背包扣一颗绿宝石","若商品已更换则不成交")));
            return true;
        }
        List<Panel.Button> buttons=new ArrayList<>();
        Runnable refresh=checked(a,p,b,()->show(p,b));
        buttons.add(button(4,Material.CLOCK,"refresh","刷新 · "+name(a.kind),refresh,
            b.getX()+"  "+b.getY()+"  "+b.getZ(),"请保持在工位六格以内"));
        if(Stations.helper(a.kind)){
            long now=System.currentTimeMillis();
            boolean active=core.on("helpers")&&(core.on("farm")||Set.of("wheat","iron").contains(a.product));
            if(active)a.settle(now,core.cfg);
            int n=a.store.count();
            long wait=Math.max(1,(a.period(core.cfg)-Math.max(0,now-a.store.tick())+999)/1000);
            buttons.add(button(20,produce(a.product,1).getType(),"collect_one","收货 · "+Stations.label(a.product),
                checked(a,p,b,()->{
                    long t=System.currentTimeMillis();
                    if(active)a.settle(t,core.cfg);
                    sites.collectOne(p,a,t);show(p,b);
                }),"库存 "+n+"/"+core.cfg.capacity()+" · Lv."+a.level,
                !active?"生产暂停":n>=core.cfg.capacity()?"仓库已满":"下一份约 "+wait+" 秒","› 只取背包能放下的数量"));
            var m=a.kind.equals("miner")?Material.RAW_IRON:Material.WHEAT;
            int price=core.cfg.upgrade();
            if(active&&a.level<core.cfg.maxLevel()){
                int before=a.level;
                buttons.add(button(22,Material.ANVIL,"upgrade","升到 Lv."+(before+1),checked(a,p,b,()->{
                    if(a.level!=before||!core.on("helpers")||core.cfg.upgrade()!=price){show(p,b);return;}
                    if(!pay(p,m,price)){msg(p,"需要普通"+name(m.name())+" × "+price);return;}
                    long t=System.currentTimeMillis();a.settle(t,core.cfg);a.level++;
                    a.store=new Production.Stock(a.store.count(),t);
                    sites.removeModel(a);sites.changed();core.achieve(p,"upgrade");show(p,b);
                }),"消耗 "+name(m.name())+" × "+price,"› 点击升级，重新计时"));
            }
            buttons.add(button(24,Material.BARREL,"take","收回小人",checked(a,p,b,()->{
                p.closeInventory();if(active)a.settle(System.currentTimeMillis(),core.cfg);sites.take(b,a,p);
            }),"保留等级与库存，暂停生产","› 留一格空间再收回"));
            if(core.on("helpers")&&a.kind.equals("farmer")){
                int i=0;
                for(String kind:Breeding.CROPS){
                    int slot=28+i++;
                    if(!kind.equals("wheat")&&(!core.on("farm")||!p.getPersistentDataContainer().has(key("grown_"+kind))))continue;
                    buttons.add(button(slot,Material.WHEAT_SEEDS,"seed_"+kind,"改种 · "+name(kind),checked(a,p,b,()->{
                        long t=System.currentTimeMillis();if(active)a.settle(t,core.cfg);
                        if(a.store.count()>0){msg(p,"请先收空库存。");return;}
                        if(a.product.equals(kind))return;
                        if(!kind.equals("wheat")&&(!core.on("farm")||!p.getPersistentDataContainer().has(key("grown_"+kind))))return;
                        boolean seed=Arrays.stream(p.getInventory().getStorageContents()).anyMatch(item->
                            kind.equals("wheat")?plain(item,Material.WHEAT_SEEDS):id(item).split(":",2)[0].equals("seed_"+kind));
                        if(!seed){msg(p,"请带一粒"+name(kind)+"种子。");return;}
                        a.product=kind;a.store=new Production.Stock(0,t);sites.removeModel(a);sites.changed();
                        if(!kind.equals("wheat"))core.achieve(p,"switch");show(p,b);
                    }),"需随身带一粒对应种子，不消耗","清空库存后可换种，重新计时"));
                }
            }
        }else{
            boolean stall=a.kind.equals("stall");
            String status=stall?"左上格商品 · 每件收一颗绿宝石":sites.machines.status(a,b,core.cfg);
            buttons.add(button(20,stall?Material.EMERALD:Material.REDSTONE,"machine_status","当前状态",refresh,
                status,stall?"留出空格收款":a.kind.equals("hammer")?"蒸汽余量 "+a.charge+" 次":"常备 "+a.limit+" 盏 · 0 为连续生产"));
            buttons.add(button(22,Material.BARREL,"storage","打开木桶",checked(a,p,b,
                ()->p.openInventory(((Barrel)b.getState()).getInventory())),"› 装入材料或取出成品"));
            if(a.kind.equals("assembler")&&core.on("industry")){
                int prior=a.limit;
                buttons.add(button(24,Material.LANTERN,"stock",prior>0?"取消常备":"常备 "+core.cfg.stock()+" 盏",
                    checked(a,p,b,()->{
                        if(a.limit==prior&&core.on("industry")){
                            if(prior==0&&Arrays.stream(p.getInventory().getStorageContents()).noneMatch(item->id(item).equals("lamp"))){
                                msg(p,"背包中要有铜矿灯样品，不会消耗。");return;}
                            a.limit=prior>0?0:core.cfg.stock();sites.changed();
                        }
                        show(p,b);
                    }),"启用时带一盏铜矿灯，并在机器旁贴红石块"));
            }
        }
        panel.show(p,name(a.kind),buttons);return true;
    }
}
