package cn.craftwork.farm;

import cn.craftwork.*;
import java.util.*;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.data.Ageable;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.block.BlockBreakEvent;

/** Extra cuts use the server's real break path including protection, durability, drops and replanting. */
final class Reaper implements Listener {
    private final Workshop w;
    private final FarmPlugin module;
    private final Set<UUID> cutting=new HashSet<>();
    Reaper(Workshop w,FarmPlugin module){this.w=w;this.module=module;}
    static boolean ripe(Block b,Material crop){
        return b.getType()==crop&&Replant.SEEDS.containsKey(crop)&&b.getBlockData() instanceof Ageable a
            &&a.getAge()==a.getMaximumAge()&&Farm.read(b).id().equals("wheat");
    }
    static List<Block> square(Block origin,Material crop){
        var points=new ArrayList<Block>();var world=origin.getWorld();
        for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++){
            if(x==0&&z==0||!world.isChunkLoaded((origin.getX()+x)>>4,(origin.getZ()+z)>>4))continue;
            var target=origin.getRelative(x,0,z);if(ripe(target,crop))points.add(target);
        }
        return points;
    }
    private boolean ok(Player p,Block b,int held){
        return w.on("farm")&&p.isOnline()&&!p.isDead()&&p.getGameMode()==GameMode.SURVIVAL&&!p.isSneaking()&&
            b.getWorld().equals(p.getWorld())&&w.cfg.in(p.getWorld())&&b.getWorld().isChunkLoaded(b.getX()>>4,b.getZ()>>4)
            &&b.getLocation().distanceSquared(p.getLocation())<=64&&p.getInventory().getHeldItemSlot()==held
            &&ExpeditionGear.REAPER.installed(p.getInventory().getItemInMainHand());
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void cut(BlockBreakEvent e){
        var p=e.getPlayer();var b=e.getBlock();var crop=b.getType();
        if(!Replant.SEEDS.containsKey(crop)||cutting.contains(p.getUniqueId()))return;
        int held=p.getInventory().getHeldItemSlot();
        if(!ok(p,b,held)||!ripe(b,crop))return;
        var targets=square(b,crop);if(targets.isEmpty())return;
        Bukkit.getScheduler().runTask(module,()->{
            if(e.isCancelled()||!ok(p,b,held)||ripe(b,crop)||!cutting.add(p.getUniqueId()))return;
            int extra=0;
            try{
                for(var nearby:targets){
                    if(!ok(p,nearby,held))break;
                    if(ripe(nearby,crop)&&p.breakBlock(nearby))extra++;
                }
                if(extra>0)Items.tip(p,"垄作 · 额外收割 "+extra+" 株");
            }finally{cutting.remove(p.getUniqueId());}
        });
    }
}
