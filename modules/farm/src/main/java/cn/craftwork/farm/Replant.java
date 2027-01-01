package cn.craftwork.farm;

import cn.craftwork.*;
import java.util.*;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.data.Ageable;
import org.bukkit.entity.Item;
import org.bukkit.event.*;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.inventory.ItemStack;
import static cn.craftwork.Items.*;

/** Reserve exactly one seed from a successful vanilla harvest. Sneak to clear a plot. */
final class Replant implements Listener {
    static final Map<Material,Material> SEEDS=Map.of(Material.WHEAT,Material.WHEAT_SEEDS,
        Material.CARROTS,Material.CARROT,Material.POTATOES,Material.POTATO,Material.BEETROOTS,Material.BEETROOT_SEEDS,
        Material.NETHER_WART,Material.NETHER_WART);
    private final FarmPlugin module;
    private final Workshop core;
    Replant(FarmPlugin module,Workshop core){this.module=module;this.core=core;}
    static boolean take(List<Item> drops,Material seed){
        for(var it=drops.iterator();it.hasNext();){
            var item=it.next();ItemStack stack=item.getItemStack();
            if(!plain(stack,seed))continue;
            if(stack.getAmount()==1)it.remove();
            else{
                var copy=stack.clone();copy.setAmount(copy.getAmount()-1);item.setItemStack(copy);
            }
            return true;
        }
        return false;
    }
    @EventHandler(ignoreCancelled=true,priority=EventPriority.HIGHEST)
    public void drop(BlockDropItemEvent event){
        var p=event.getPlayer();Block block=event.getBlock();
        var state=event.getBlockState();var crop=state.getType();var seed=SEEDS.get(crop);
        if(seed==null||!core.on("farm")||!core.cfg.in(p.getWorld())||p.isSneaking()||p.getGameMode()!=GameMode.SURVIVAL||
            !p.getInventory().getItemInMainHand().getType().name().endsWith("_HOE")||
            !(state.getBlockData() instanceof Ageable age)||age.getAge()!=age.getMaximumAge()||
            !block.getType().isAir()||!Farm.read(block).id().equals("wheat"))return;
        var soil=crop==Material.NETHER_WART?Material.SOUL_SAND:Material.FARMLAND;
        if(block.getRelative(0,-1,0).getType()!=soil||!take(event.getItems(),seed))return;
        Bukkit.getScheduler().runTask(module,()->{
            if(event.isCancelled())return;
            boolean loaded=block.getWorld().isChunkLoaded(block.getX()>>4,block.getZ()>>4);
            if(core.on("farm")&&core.cfg.in(block.getWorld())&&loaded&&block.getType().isAir()&&
                block.getRelative(0,-1,0).getType()==soil){
                block.setType(crop,false);
                var planted=(Ageable)block.getBlockData();planted.setAge(0);
                block.setBlockData(planted,false);
                Farm.set(block,null);core.achieve(p,"replant");
            }else if(loaded)block.getWorld().dropItemNaturally(block.getLocation(),ItemStack.of(seed));
            else if(p.isOnline())give(p,ItemStack.of(seed));
        });
    }
}
