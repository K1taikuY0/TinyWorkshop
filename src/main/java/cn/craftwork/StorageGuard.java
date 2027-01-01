package cn.craftwork;

import org.bukkit.Material;
import org.bukkit.block.*;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.Inventory;
import static cn.craftwork.Items.*;

/** An absent industry plugin must not turn private storage back into a public vanilla barrel. */
final class StorageGuard implements Listener {
    private final Workshop core;
    StorageGuard(Workshop core){this.core=core;}
    private boolean resting(){return !core.installed("industry");}
    private boolean marked(Block b){
        if(!resting())return false;
        if(b.getType()==Material.IRON_BARS)return b.getChunk().getPersistentDataContainer().has(at("shaft",b));
        return b.getType()==Material.BARREL&&b.getState() instanceof Barrel barrel&&barrel.getPersistentDataContainer().has(NODE);
    }
    private boolean marked(Inventory inv){
        return resting()&&inv.getType()==InventoryType.BARREL&&inv.getHolder() instanceof Barrel barrel
            &&barrel.isPlaced()&&barrel.getPersistentDataContainer().has(NODE);
    }
    @EventHandler(ignoreCancelled=true) public void open(InventoryOpenEvent e){
        if(marked(e.getInventory())){e.setCancelled(true);msg(e.getPlayer(),"工位维护中，物品已保留。");}
    }
    @EventHandler(ignoreCancelled=true) public void broken(BlockBreakEvent e){
        if(marked(e.getBlock())){e.setCancelled(true);tip(e.getPlayer(),"工位维护中，请等工业插件恢复。");}
    }
    @EventHandler(ignoreCancelled=true) public void move(InventoryMoveItemEvent e){
        if(marked(e.getSource())||marked(e.getDestination()))e.setCancelled(true);
    }
    @EventHandler(ignoreCancelled=true) public void explode(EntityExplodeEvent e){if(resting())e.blockList().removeIf(this::marked);}
    @EventHandler(ignoreCancelled=true) public void explode(BlockExplodeEvent e){if(resting())e.blockList().removeIf(this::marked);}
    @EventHandler(ignoreCancelled=true) public void burn(BlockBurnEvent e){if(marked(e.getBlock()))e.setCancelled(true);}
    @EventHandler(ignoreCancelled=true) public void extend(BlockPistonExtendEvent e){
        if(resting()&&e.getBlocks().stream().anyMatch(this::marked))e.setCancelled(true);
    }
    @EventHandler(ignoreCancelled=true) public void retract(BlockPistonRetractEvent e){
        if(resting()&&e.getBlocks().stream().anyMatch(this::marked))e.setCancelled(true);
    }
    @EventHandler(ignoreCancelled=true) public void dispense(BlockDispenseEvent e){
        if(!id(e.getItem()).isEmpty())e.setCancelled(true);
    }
}
