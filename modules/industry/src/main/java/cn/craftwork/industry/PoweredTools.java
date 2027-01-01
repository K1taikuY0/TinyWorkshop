package cn.craftwork.industry;

import cn.craftwork.*;
import cn.craftwork.Equipment.Mod;
import java.util.*;
import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.block.data.type.Leaves;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;

/** Additional breaks run through Player.breakBlock so vanilla durability, drops and protection listeners apply. */
final class PoweredTools implements Listener {
    private final IndustryPlugin module;
    private final Workshop core;
    private final Set<UUID> busy=new HashSet<>();
    PoweredTools(IndustryPlugin plugin,Workshop core){this.module=plugin;this.core=core;}
    private static boolean ore(Material material){return material.name().endsWith("_ORE")||material==Material.ANCIENT_DEBRIS;}
    private static boolean naturalLog(Material material){return material.name().endsWith("_LOG")&&!material.name().startsWith("STRIPPED_");}
    private static boolean inRange(Player p,Block b){
        if(!p.getWorld().equals(b.getWorld())||!b.getWorld().isChunkLoaded(b.getX()>>4,b.getZ()>>4))return false;
        return p.getLocation().distanceSquared(b.getLocation().clone().add(.5,.5,.5))<=14*14;
    }
    static boolean leavesNear(Block b){
        var world=b.getWorld();
        for(int y=0;y<=2;y++)for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++){
            if(b.getY()+y>=world.getMaxHeight()||!world.isChunkLoaded((b.getX()+x)>>4,(b.getZ()+z)>>4))continue;
            if(b.getRelative(x,y,z).getBlockData() instanceof Leaves leaves&&!leaves.isPersistent())return true;
        }
        return false;
    }
    static List<Block> plan(Block origin,Material material,Mod job){
        if(job==Mod.AXE){
            if(!naturalLog(material))return List.of();
            var logs=new ArrayList<Block>();
            for(int y=1;y<12&&origin.getY()+y<origin.getWorld().getMaxHeight();y++){
                Block next=origin.getRelative(0,y,0);
                if(next.getType()!=material)break;
                logs.add(next);
            }
            return logs.isEmpty()||!leavesNear(logs.getLast())?List.of():logs;
        }
        if(job!=Mod.DRILL||!ore(material))return List.of();
        var queue=new ArrayDeque<Block>();queue.add(origin);
        var seen=new HashSet<Block>();seen.add(origin);
        var candidates=new ArrayList<Block>();
        while(!queue.isEmpty()&&candidates.size()<8){
            var b=queue.remove();
            for(var face:List.of(BlockFace.UP,BlockFace.DOWN,BlockFace.NORTH,BlockFace.SOUTH,BlockFace.WEST,BlockFace.EAST)){
                if(b.getY()+face.getModY()<b.getWorld().getMinHeight()||b.getY()+face.getModY()>=b.getWorld().getMaxHeight()||
                    !BlockPositions.loaded(b,face,1))continue;
                var next=b.getRelative(face);
                if(!seen.add(next)||next.getType()!=material)continue;
                queue.add(next);candidates.add(next);
                if(candidates.size()==8)break;
            }
        }
        return candidates;
    }
    static boolean hasDurability(ItemStack item){
        if(!(item.getItemMeta() instanceof Damageable damage)||damage.isUnbreakable())return true;
        int max=damage.hasMaxDamage()?damage.getMaxDamage():item.getType().getMaxDurability();
        return max-damage.getDamage()>2;
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void broke(BlockBreakEvent event){
        Player p=event.getPlayer();Block start=event.getBlock();
        if(!p.isSneaking()||busy.contains(p.getUniqueId())||p.getGameMode()!=GameMode.SURVIVAL||
            !core.on("industry")||!core.cfg.in(p.getWorld()))return;
        var hand=p.getInventory().getItemInMainHand();
        var job=Mod.DRILL.installed(hand)?Mod.DRILL:Mod.AXE.installed(hand)?Mod.AXE:null;
        if(job==null||!hasDurability(hand))return;
        var material=start.getType();var blocks=plan(start,material,job);
        if(blocks.isEmpty())return;
        int held=p.getInventory().getHeldItemSlot();var tool=hand.getType();
        Bukkit.getScheduler().runTask(module,()->{
            if(!p.isOnline()||p.isDead()||p.getGameMode()!=GameMode.SURVIVAL||!core.on("industry")||
                !core.cfg.in(p.getWorld())||!inRange(p,start)||start.getType()==material||!busy.add(p.getUniqueId()))return;
            try{
                int n=0;
                if(event.isCancelled())return;
                for(Block b:blocks){
                    var now=p.getInventory().getItemInMainHand();
                    if(!inRange(p,b)||b.getType()!=material||p.getInventory().getHeldItemSlot()!=held||
                        now.getType()!=tool||!job.installed(now)||!hasDurability(now)||!p.isSneaking())break;
                    if(!p.breakBlock(b))break;
                    n++;
                }
                if(n>0)Items.tip(p,job.title+" · 额外采集 "+n+" 块");
            }finally{busy.remove(p.getUniqueId());}
        });
    }
}
