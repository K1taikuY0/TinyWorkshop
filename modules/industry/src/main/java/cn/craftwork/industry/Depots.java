package cn.craftwork.industry;

import cn.craftwork.*;
import cn.craftwork.industry.Stations.Node;
import cn.craftwork.rules.Production;
import java.util.*;
import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.block.data.Lightable;
import static cn.craftwork.Items.*;

/** Only loaded, verified barrels participate. Delivery chooses one cabinet per helper, even when radii overlap. */
final class Depots {
    private final Stations sites;
    private static final int RANGE_SQUARED=Supplies.RANGE*Supplies.RANGE;
    Depots(Stations sites){this.sites=sites;}
    private record Bin(Node node,Block block){}
    String status(Node a){
        return !sites.plugin.on("supply")?"补给已暂停":!sites.plugin.on("helpers")?"小人已暂停":
            a.paused?"自动收货已关":"自动收货 · 每名小人留 "+a.reserve+" 份";
    }
    private Block verified(Node node){
        Block b=node.block();
        return b!=null&&sites.plugin.cfg.in(b.getWorld())&&sites.find(b)==node?b:null;
    }
    private static double distance(Block origin,Block target){
        return origin.getWorld().equals(target.getWorld())?origin.getLocation().distanceSquared(target.getLocation()):Double.MAX_VALUE;
    }
    private static Bin closest(Block origin,List<Bin> bins,boolean collecting){
        Bin best=null;double nearest=RANGE_SQUARED;
        for(var bin:bins){
            if(collecting&&bin.node.paused)continue;
            double distance=distance(origin,bin.block);
            if(distance>nearest||distance==nearest&&best!=null&&bin.node.token.compareTo(best.node.token)>=0)continue;
            best=bin;nearest=distance;
        }
        return best;
    }
    private Map<UUID,List<Bin>> byOwner(){
        var map=new HashMap<UUID,List<Bin>>();
        for(var node:sites.where.values())if(node.kind.equals("depot")){
            var b=verified(node);
            if(b!=null)map.computeIfAbsent(node.owner,k->new ArrayList<>()).add(new Bin(node,b));
        }
        return map;
    }
    Node candidate(Node assembler,Block origin){
        if(!sites.plugin.on("supply"))return null;
        var bin=closest(origin,byOwner().getOrDefault(assembler.owner,List.of()),false);
        return bin==null?null:bin.node;
    }
    Barrel linked(Node assembler,Block origin){
        if(!sites.plugin.on("supply")||assembler.supply.isEmpty())return null;
        var depot=sites.all.get(assembler.supply);
        if(depot==null||!depot.kind.equals("depot")||!depot.owner.equals(assembler.owner))return null;
        Block b=verified(depot);
        if(b==null||distance(origin,b)>RANGE_SQUARED)return null;
        return (Barrel)b.getState();
    }
    String missing(Block b){
        if(!sites.plugin.on("magic"))return "魔法已暂停";
        if(b.getY()+1>=b.getWorld().getMaxHeight()||!sites.plugin.markedLight(b.getRelative(BlockFace.UP)))
            return "柜顶缺一盏微光杖标记的灯笼";
        for(var face:BlockPositions.HORIZONTAL)if(BlockPositions.loaded(b,face,1)){
            Block fire=b.getRelative(face);
            if((fire.getType()==Material.CAMPFIRE||fire.getType()==Material.SOUL_CAMPFIRE)
                    &&fire.getBlockData() instanceof Lightable data&&data.isLit())return "";
        }
        return "柜旁同高缺一堆点燃的营火";
    }
    private void award(Node a,Block b,String milestone){
        var player=Bukkit.getPlayer(a.owner);
        if(player!=null&&b.getWorld().equals(player.getWorld()))sites.plugin.achieve(player,milestone);
    }
    private int deliver(Map<UUID,List<Bin>> bins,Node only){
        if(!sites.plugin.on("supply")||!sites.plugin.on("helpers")||bins.isEmpty())return 0;
        long now=System.currentTimeMillis();int total=0;
        for(var node:sites.where.values()){
            if(!Stations.helper(node.kind)||only!=null&&!node.owner.equals(only.owner)
                    ||!bins.containsKey(node.owner)||node.custom()&&!sites.plugin.on("farm"))continue;
            Block origin=verified(node);
            if(origin==null)continue;
            var target=closest(origin,bins.get(node.owner),true);
            if(target==null||only!=null&&only!=target.node)continue;
            var stock=node.store.advance(now,node.period(sites.plugin.cfg),node.capacity(sites.plugin.cfg));
            int ready=stock.count()-target.node.reserve;
            if(ready<=0)continue;
            var inventory=((Barrel)target.block.getState()).getInventory();
            var sample=produce(node.product,1);
            int moved=Math.min(ready,room(inventory,sample));
            if(moved<=0)continue;
            put(inventory,sample,moved);
            node.store=new Production.Stock(stock.count()-moved,stock.tick());
            total+=moved;sites.dirty=true;
            award(target.node,target.block,"depot_delivery");
            award(target.node,target.block,"collect");
        }
        if(total>0)sites.save();
        return total;
    }
    int collect(Node depot){return deliver(byOwner(),depot);}
    void pulse(){
        if(!sites.plugin.on("supply"))return;
        var bins=byOwner();
        deliver(bins,null);
        if(!sites.plugin.on("magic"))return;
        for(var group:bins.values())for(var bin:group){
            if(!bin.node.stove||!missing(bin.block).isEmpty())continue;
            int next=Stash.cook(((Barrel)bin.block.getState()).getInventory(),bin.node.cursor);
            if(next<0)continue;
            bin.node.cursor=next;sites.dirty=true;
            award(bin.node,bin.block,"stove");
        }
    }
}
