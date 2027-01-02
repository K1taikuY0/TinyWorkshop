package cn.craftwork.farm;

import cn.craftwork.*;
import java.util.Set;
import org.bukkit.*;
import org.bukkit.entity.Item;
import org.bukkit.event.*;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.persistence.PersistentDataType;
import static cn.craftwork.Items.*;

final class Fishing implements Listener {
    private final Workshop core;
    private static final Set<Material> FISH=Set.of(Material.COD,Material.SALMON,Material.TROPICAL_FISH,Material.PUFFERFISH);
    Fishing(Workshop core){this.core=core;}
    static int maxWait(int min,int max){return Math.max(min,(int)(max*0.8));}
    @EventHandler(priority=EventPriority.HIGH,ignoreCancelled=true)
    public void cast(PlayerFishEvent event){
        var p=event.getPlayer();
        if(event.getState()!=PlayerFishEvent.State.FISHING||!core.on("farm")||
            !core.cfg.in(p.getWorld())||p.getGameMode()!=GameMode.SURVIVAL)return;
        var rod=event.getHand()==EquipmentSlot.OFF_HAND?p.getInventory().getItemInOffHand():p.getInventory().getItemInMainHand();
        if(!Angling.fitted(rod))return;
        var hook=event.getHook();
        hook.setMaxWaitTime(maxWait(hook.getMinWaitTime(),hook.getMaxWaitTime()));
        hook.getPersistentDataContainer().set(Angling.ROD,PersistentDataType.BYTE,(byte)1);
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void catchFish(PlayerFishEvent event){
        var p=event.getPlayer();
        if(!core.on("farm")||!core.cfg.in(p.getWorld())||p.getGameMode()!=GameMode.SURVIVAL)return;
        if(event.getState()==PlayerFishEvent.State.BITE&&event.getHook().getPersistentDataContainer().has(Angling.ROD)){
            tip(p,"潮声钓竿 · 咬钩了，现在收竿！");
            p.playSound(p.getLocation(),Sound.BLOCK_NOTE_BLOCK_PLING,.7f,1.4f);
        }
        if(event.getState()==PlayerFishEvent.State.CAUGHT_FISH&&event.getCaught() instanceof Item item
                &&FISH.contains(item.getItemStack().getType())&&plain(item.getItemStack(),item.getItemStack().getType()))
            core.achieve(p,"fishing");
    }
}
