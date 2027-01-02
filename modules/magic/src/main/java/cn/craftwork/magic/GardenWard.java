package cn.craftwork.magic;

import cn.craftwork.*;
import java.util.*;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.data.Ageable;
import org.bukkit.entity.Player;
import org.bukkit.event.block.BlockGrowEvent;
import static cn.craftwork.Items.*;

/** Limit each ritual to a small loaded field and use normal growth events for protection/integration. */
final class GardenWard {
    private static final Set<Material> CROPS=EnumSet.of(Material.WHEAT,Material.POTATOES,Material.CARROTS,Material.BEETROOTS,
        Material.PUMPKIN_STEM,Material.MELON_STEM,Material.SWEET_BERRY_BUSH);
    static boolean base(Block fire){
        return fire.getY()>fire.getWorld().getMinHeight()&&fire.getRelative(0,-1,0).getType()==Material.AMETHYST_BLOCK;
    }
    private static boolean eligible(Block b){
        return CROPS.contains(b.getType())&&b.getBlockData() instanceof Ageable crop&&crop.getAge()<crop.getMaximumAge();
    }
    static int bloom(Workshop w,Player p,Block fire){
        if(!w.on("magic")||!w.cfg.in(fire.getWorld())||p.getGameMode()!=GameMode.SURVIVAL||!base(fire))return 0;
        var world=fire.getWorld();var plants=new ArrayList<Block>();
        for(int x=fire.getX()-4;x<=fire.getX()+4;x++)for(int z=fire.getZ()-4;z<=fire.getZ()+4;z++){
            if(!world.isChunkLoaded(x>>4,z>>4))continue;
            for(int y=fire.getY()-1;y<=fire.getY()+1&&y<world.getMaxHeight();y++){
                var b=world.getBlockAt(x,y,z);
                if(eligible(b)){plants.add(b);break;}
            }
        }
        Collections.shuffle(plants);int grown=0;
        for(var b:plants){
            if(grown>=12)break;
            if(!eligible(b))continue;
            var state=b.getState();var data=(Ageable)b.getBlockData().clone();
            int age=data.getAge();
            data.setAge(age+1);state.setBlockData(data);
            var grow=new BlockGrowEvent(b,state);
            Bukkit.getPluginManager().callEvent(grow);
            if(grow.isCancelled()||b.getType()!=state.getType()||!(b.getBlockData() instanceof Ageable current)
                ||current.getAge()!=age||!(state.getBlockData() instanceof Ageable next)||next.getAge()<=age)continue;
            b.setBlockData(next,false);grown++;
            world.spawnParticle(Particle.HAPPY_VILLAGER,b.getLocation().clone().add(.5,.8,.5),4,.2,.2,.2,.01);
        }
        if(grown>0)w.achieve(p,"bloom");
        return grown;
    }
}
