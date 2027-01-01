package cn.craftwork.magic;

import cn.craftwork.*;
import cn.craftwork.Equipment.Mod;
import java.util.*;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.*;
import static cn.craftwork.Items.*;

final class Spellcraft {
    private final Workshop core;
    Spellcraft(Workshop core){this.core=core;}
    boolean marked(Block b){
        return Magic.lantern(b)&&b.getChunk().getPersistentDataContainer().has(at("beacon",b));
    }
    boolean inscribe(Player p,Block b){
        if(!core.on("magic")||!core.cfg.in(p.getWorld())||!p.getWorld().equals(b.getWorld())||
            p.getGameMode()!=GameMode.SURVIVAL||!p.isOnline()||p.isDead()||
            b.getLocation().clone().add(.5,.5,.5).distanceSquared(p.getLocation())>36||!marked(b)){
            msg(p,"请在生存模式靠近标记过的灯笼。");return false;
        }
        var result=Backpack.trade(p,List.of(Backpack.vanilla(Material.AMETHYST_SHARD,1),
            Backpack.vanilla(Material.GLOW_BERRIES,1)),List.of(make("sigil")));
        if(result==Backpack.Result.OK){core.achieve(p,"inscribe");msg(p,"获得微光印记，可制作进阶小人或改装穿戴装备。");return true;}
        msg(p,result==Backpack.Result.NEED?"需要普通紫水晶碎片和发光浆果各一份。":"背包满了，材料已保留。");
        return false;
    }
    static boolean night(int light){return light<=7;}
    static void effect(Player p,PotionEffectType type,int duration){
        var previous=p.getPotionEffect(type);
        if(previous!=null&&(previous.getAmplifier()>0||previous.getDuration()<0||previous.getDuration()>=duration-60))return;
        p.addPotionEffect(new PotionEffect(type,duration,0,true,false,true));
    }
    void pulse(){
        if(!core.on("magic"))return;
        for(Player p:Bukkit.getOnlinePlayers()){
            if(p.isDead()||p.getGameMode()==GameMode.SPECTATOR||!core.cfg.in(p.getWorld()))continue;
            var inv=p.getInventory();
            if(Mod.SIGHT.installed(inv.getHelmet())&&night(p.getEyeLocation().getBlock().getLightLevel()))
                effect(p,PotionEffectType.NIGHT_VISION,300);
            if(Mod.PACE.installed(inv.getBoots())&&p.isSprinting()&&!p.isFlying()&&!p.isGliding()&&!p.isInWater()&&!p.isInsideVehicle())
                effect(p,PotionEffectType.SPEED,70);
        }
    }
}
