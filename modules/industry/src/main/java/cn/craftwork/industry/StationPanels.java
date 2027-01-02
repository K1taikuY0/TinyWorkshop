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
        return Backpack.trade(p,i->plain(i,m),required,List.of())==Backpack.Result.OK;
    }
    private boolean valid(Node a,Player p,Block b){
        return core.sites().filter(i->i instanceof IndustryPlugin m&&m.stations==sites).isPresent()
            &&p.isOnline()&&!p.isDead()&&p.getGameMode()!=GameMode.SPECTATOR
            &&p.getWorld().equals(b.getWorld())&&core.cfg.in(p.getWorld())
            &&p.getLocation().distanceSquared(b.getLocation().clone().add(.5,.5,.5))<=36
            &&a.block()!=null&&sites.find(b)==a;
    }
    Runnable checked(Node a,Player p,Block b,Runnable action){
        return ()->{
            if(!valid(a,p,b)||!a.mine(p)){
                p.closeInventory();msg(p,"请靠近自己的工位，再重新打开。");return;
            }
            action.run();
        };
    }
    static Panel.Button button(int slot,Material icon,String model,String label,Runnable action,String... notes){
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
        if(a.kind.equals("depot")){
            new DepotPanels(this,sites,a,p,b).show(false);return true;
        }
        List<Panel.Button> buttons=new ArrayList<>();
        Runnable refresh=checked(a,p,b,()->show(p,b));
        buttons.add(button(4,Material.CLOCK,"refresh","刷新 · "+name(a.kind),refresh,
            b.getX()+"  "+b.getY()+"  "+b.getZ(),"请保持在工位六格以内"));
        if(Stations.helper(a.kind)){
            long now=System.currentTimeMillis();
            boolean active=core.on("helpers")&&(core.on("farm")||!a.custom());
            if(active)a.settle(now,core.cfg);
            int n=a.store.count();
            long wait=Math.max(1,(a.period(core.cfg)-Math.max(0,now-a.store.tick())+999)/1000);
            buttons.add(button(20,produce(a.product,1).getType(),"collect_one","收货 · "+Stations.label(a.product),
                checked(a,p,b,()->{
                    long t=System.currentTimeMillis();
                    if(!core.on("helpers")){msg(p,"小人暂停中，可收回。");return;}
                    if(active)a.settle(t,core.cfg);
                    sites.collectOne(p,a,t);show(p,b);
                }),"库存 "+n+"/"+a.capacity(core.cfg)+" · Lv."+a.level,
                !active?"生产暂停":n>=a.capacity(core.cfg)?"仓库已满":"下一份约 "+wait+" 秒","› 只取背包能放下的数量"));
            var m=a.payment();
            int price=core.cfg.upgrade();
            if(active&&a.level<core.cfg.maxLevel()){
                int before=a.level;
                buttons.add(button(22,Material.ANVIL,"upgrade","升到 Lv."+(before+1),checked(a,p,b,()->{
                    if(a.level!=before||!core.on("helpers")||core.cfg.upgrade()!=price){show(p,b);return;}
                    if(!pay(p,m,price)){msg(p,"需要普通"+name(m.name())+" × "+price);return;}
                    long t=System.currentTimeMillis();a.settle(t,core.cfg);a.level++;
                    a.store=new Production.Stock(a.store.count(),t);
                    sites.removeModel(a);sites.changed();core.achieve(p,"upgrade");show(p,b);
                }),"消耗 "+name(m.name())+" × "+price,
                    "间隔 "+(a.period(core.cfg)/1000)+" 秒 → "+
                       Helpers.job(a.kind).period(core.cfg,before+1,a.style)/1000+" 秒",
                    "› 点击升级，重新计时"));
            }
            buttons.add(button(24,Material.BARREL,"take","收回小人",checked(a,p,b,()->{
                p.closeInventory();if(active)a.settle(System.currentTimeMillis(),core.cfg);sites.take(b,a,p);
            }),"保留等级与库存，暂停生产","› 留一格空间再收回"));
            if(active&&a.style==Helpers.Style.BASIC){
                for(var style:List.of(Helpers.Style.GEAR,Helpers.Style.RUNE)){
                    if(!style.open(core))continue;
                    var job=Helpers.job(a.kind);
                    int index=style==Helpers.Style.GEAR?38:42;
                    buttons.add(button(index,make(style.part).getType(),"bind_"+style.part,"安装"+style.cost(),
                      checked(a,p,b,()->confirm(a,p,b,style)),"消耗 1 个 · 二选一，永久保留",
                      "间隔 "+Helpers.duration(job.period(core.cfg,a.level,style))+" · 容量 "+style.capacity(core.cfg),
                      "保留等级、库存和当前生产进度"));
                }
            }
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
                status,stall?"留出空格收款":a.kind.equals("hammer")?"蒸汽余量 "+a.charge+" 次":a.plan.detail(core.cfg)+(a.limit==0?" · 连续生产":a.plan==Assembly.LAMP?" · 常备 "+a.limit+" 盏":" · 上限 "+a.limit)));
            buttons.add(button(22,Material.BARREL,"storage","打开木桶",checked(a,p,b,
                ()->p.openInventory(((Barrel)b.getState()).getInventory())),"› 装入材料或取出成品"));
            if(a.kind.equals("hammer")&&core.on("industry")){
                var solar=Solar.inspect(b);
                buttons.add(button(24,Material.DAYLIGHT_DETECTOR,"electric","电量 "+a.solar+"/"+Solar.CAP,null,
                    solar.status(),"先用 2 点电，不足时自动用蒸汽"));
                buttons.add(button(31,Material.COPPER_BLOCK,"solar","日光发电搭法",checked(a,p,b,()->core.dispatch(p,"solar"))));
            }
            if(a.kind.equals("assembler")&&core.on("industry")){
                buttons.add(button(31,a.plan.icon,"select_plan","更换产品 · "+a.plan.label(),
                    checked(a,p,b,()->plans(a,p,b)),a.plan.detail(core.cfg),"› 选择铜矿灯、纸、火箭、箭、火把、木棍或面包"));
            }
            if(a.kind.equals("assembler")&&(!a.supply.isEmpty()||core.on("industry")&&core.on("supply")))
                connection(a,p,b,buttons);
            if(a.kind.equals("assembler")&&core.on("industry")&&a.plan!=Assembly.LAMP){
                int prior=a.limit;
                var plan=a.plan;
                int next=Assembly.LIMITS.get((Assembly.LIMITS.indexOf(prior)+1)%Assembly.LIMITS.size());
                buttons.add(button(24,Material.COMPARATOR,"ceiling","上限 "+Assembly.ceiling(prior)+" → "+Assembly.ceiling(next),
                    checked(a,p,b,()->{
                        if(a.plan==plan&&a.limit==prior&&core.on("industry")){a.limit=next;sites.changed();}
                        show(p,b);
                    }),"只补完整一批，不会超过上限","按出货容器里的同款成品计数，无需红石块"));
            }
            if(a.kind.equals("assembler")&&core.on("industry")&&a.plan==Assembly.LAMP){
                int prior=a.limit;
                buttons.add(button(24,Material.LANTERN,"stock",prior>0?"取消常备":"常备 "+core.cfg.stock()+" 盏",
                    checked(a,p,b,()->{
                        if(a.plan==Assembly.LAMP&&a.limit==prior&&core.on("industry")){
                            if(prior==0&&Arrays.stream(p.getInventory().getStorageContents()).noneMatch(item->id(item).equals("lamp"))){
                                msg(p,"背包中要有铜矿灯样品，不会消耗。");return;}
                            a.limit=prior>0?0:core.cfg.stock();sites.changed();
                        }
                        show(p,b);
                    }),"启用时带一盏铜矿灯，并在机器旁贴红石块"));
            }
        }
        panel.show(p,a.title(),buttons);return true;
    }
    private void plans(Node a,Player p,Block b){
        var panel=core.panel().orElse(null);
        if(panel==null||!core.on("industry"))return;
        List<Panel.Button> buttons=new ArrayList<>();
        var previous=a.plan;
        buttons.add(button(4,Material.PISTON,"products","正在装配 · "+a.plan.label(),null,
            "切换会清除常备上限，物品留在原处"));
        int i=0;
        for(var plan:Assembly.values()){
            buttons.add(button(19+i++,plan.icon,"plan_"+plan.key(),(previous==plan?"✓ ":"")+plan.detail(core.cfg),
                checked(a,p,b,()->{
                    if(core.on("industry")&&a.plan==previous&&previous!=plan){
                        a.plan=plan;a.limit=0;sites.changed();
                        msg(p,"装配机已切换 · "+plan.detail(core.cfg));
                    }
                    show(p,b);
                }),"每轮消耗两点电或一次蒸汽"));
        }
        buttons.add(button(31,Material.ARROW,"cancel","返回装配机",checked(a,p,b,()->show(p,b))));
        panel.show(p,"选择装配产品",buttons);
    }
    private void confirm(Node a,Player p,Block b,Helpers.Style style){
        var panel=core.panel().orElse(null);
        if(panel==null||a.style!=Helpers.Style.BASIC||!style.open(core))return;
        var job=Helpers.job(a.kind);
        panel.show(p,"强化 · "+a.title(),List.of(
            button(20,make(style.part).getType(),"bind_preview",style.title+"强化",null,
                "间隔 "+Helpers.duration(a.period(core.cfg))+" → "+Helpers.duration(job.period(core.cfg,a.level,style)),
                "容量 "+a.capacity(core.cfg)+" → "+style.capacity(core.cfg),"永久选择，收回仍保留。"),
            button(22,make(style.part).getType(),"install","确认安装 · 消耗"+style.cost()+" × 1",checked(a,p,b,()->{
                if(a.style!=Helpers.Style.BASIC||!style.open(core)||!core.on("helpers"))return;
                if(p.getGameMode()!=GameMode.SURVIVAL){msg(p,"请在生存模式强化小人。");return;}
                if(Backpack.trade(p,style::accepts,1,List.of())!=Backpack.Result.OK){msg(p,"背包中需要一个"+style.cost());return;}
                long t=System.currentTimeMillis();
                a.settle(t,core.cfg);
                long period=a.period(core.cfg);a.style=style;
                a.store=a.store.retime(t,period,a.period(core.cfg));
                sites.removeModel(a);sites.changed();core.achieve(p,"enhance");msg(p,"已选择"+style.title+"强化，收回小人仍保留。");show(p,b);

            }),"保留库存、等级和当前进度"),
            button(24,Material.ARROW,"cancel","取消",checked(a,p,b,()->show(p,b)))));
    }
    private void connection(Node a,Player p,Block b,List<Panel.Button> buttons){
        String current=a.supply;
        boolean connect=current.isEmpty();
        var target=connect?sites.depots.candidate(a,b):sites.all.get(current);
        var pos=target==null?null:target.block();
        String hint=pos==null||!connect&&sites.depots.linked(a,b)==null?
            (connect?"八格内没有自己的补给柜":"原柜缺失或未加载，装配暂停"):
            "补给柜  "+pos.getX()+" "+pos.getY()+" "+pos.getZ();
        buttons.add(button(33,Material.BARREL,"connect",connect?"接入补给柜":"断开补给柜",
            checked(a,p,b,()->{
                if(!current.equals(a.supply)||p.getGameMode()!=GameMode.SURVIVAL){
                    msg(p,"请在生存模式重新打开。");return;
                }
                if(connect){
                    if(!core.on("industry")||!core.on("supply")||target==null||target!=sites.depots.candidate(a,b)){
                        msg(p,"请先在八格内放自己的补给柜，再点装配机。");show(p,b);return;
                    }
                    a.supply=target.token;
                }else a.supply="";
                sites.changed();show(p,b);
            }),hint,"连接后原料与成品都走柜子，燃料仍放锤中"));
    }

}
