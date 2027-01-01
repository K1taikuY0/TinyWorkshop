package cn.craftwork.magic;

import cn.craftwork.*;
import java.util.*;
import org.bukkit.Bukkit;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;

public class MagicPlugin extends WorkshopModule implements Listener {
    public Magic magic;
    public Set<String> features(){return Set.of("magic");}
    protected void start(){
        magic=new Magic(core);listen(magic);listen(this);
        for(var world:Bukkit.getWorlds())for(var c:world.getLoadedChunks())magic.restore(c);
    }
    protected void pulse(long tick){magic.tick();}
    protected boolean use(Player p,Block b,ItemStack item){return magic.click(p,b,item);}
    @EventHandler public void quit(PlayerQuitEvent e){magic.cooldowns.remove(e.getPlayer().getUniqueId());}
}
