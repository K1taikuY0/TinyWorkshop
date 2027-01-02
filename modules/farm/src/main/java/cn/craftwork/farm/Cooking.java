package cn.craftwork.farm;

import cn.craftwork.*;

import java.util.*;
import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.block.data.Lightable;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.*;
import org.bukkit.util.Vector;
import static cn.craftwork.Items.*;

public final class Cooking implements Listener {
    private final Workshop plugin;
    public final ArrayDeque<ArrowMark> marks=new ArrayDeque<>();
    private int ticks;
    public record ArrowMark(Location point,Vector forward,int expiry) {}
    Cooking(Workshop w){plugin=w;}
    static void buff(Player p,PotionEffectType type,int seconds){
        p.addPotionEffect(new PotionEffect(type,seconds*20,0,true,false,true));
    }
    boolean use(Player p,Block block,ItemStack hand) {
        String id=id(hand);
        if(!plugin.cfg.on("farm"))return false;
        if(!id.equals("meal_glow")&&!id.equals("meal_buoy"))return false;
        Location point;
        if(id.equals("meal_buoy")){
            var ray=p.getWorld().rayTraceBlocks(p.getEyeLocation(),p.getEyeLocation().getDirection(),8,FluidCollisionMode.ALWAYS);
            if(ray==null||ray.getHitBlock()==null||ray.getHitBlock().getType()!=Material.WATER){
                tip(p,"朝着八格内的水面使用");return true;
            }
            point=ray.getHitBlock().getLocation().clone().add(.5,1.15,.5);
        }else{
            if(block==null){tip(p,"对准地面右键留下箭头");return true;}
            point=block.getLocation().clone().add(.5,1.12,.5);
        }
        Vector facing=p.getLocation().getDirection().setY(0);
        if(facing.lengthSquared()<.001)facing=new Vector(0,0,1);
        spend(p,1);
        if(marks.size()>=48)marks.removeFirst();
        marks.add(new ArrowMark(point,facing.normalize(),ticks+120));
        tip(p,"留下了一分钟的路标");return true;
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void eat(PlayerItemConsumeEvent e) {
        if(!plugin.cfg.on("farm")||!plugin.cfg.in(e.getPlayer().getWorld()))return;
        var p=e.getPlayer();
        switch(id(e.getItem())){
            case "meal_coast"->{buff(p,PotionEffectType.WATER_BREATHING,90);buff(p,PotionEffectType.DOLPHINS_GRACE,90);}
            case "meal_ridge"->{buff(p,PotionEffectType.SPEED,90);buff(p,PotionEffectType.REGENERATION,20);}
            case "meal_dusk"->{buff(p,PotionEffectType.NIGHT_VISION,90);buff(p,PotionEffectType.HASTE,90);}
            case "meal_tide"->buff(p,PotionEffectType.WATER_BREATHING,45);
            case "meal_leaf"->buff(p,PotionEffectType.DOLPHINS_GRACE,45);
            case "meal_firefly"->{buff(p,PotionEffectType.WATER_BREATHING,45);buff(p,PotionEffectType.NIGHT_VISION,45);}
        }
    }
    void tick(){
        ticks++;
        marks.removeIf(m->m.expiry()<=ticks);
        if(plugin.cfg.on("farm"))for(ArrowMark m:marks){
            var l=m.point();var world=l.getWorld();
            if(world==null||!world.isChunkLoaded(l.getBlockX()>>4,l.getBlockZ()>>4)||!plugin.cfg.in(world))continue;
            var f=m.forward();Vector side=new Vector(-f.getZ(),0,f.getX());
            for(int j=-4;j<=4;j++)world.spawnParticle(Particle.END_ROD,l.clone().add(f.clone().multiply(.19*j)),1,0,0,0,0);
            for(int j=1;j<=3;j++)for(int dir:new int[]{1,-1})
                world.spawnParticle(Particle.END_ROD,l.clone().add(f.clone().multiply(.19*(4-j))).add(side.clone().multiply(dir*j*.12)),1,0,0,0,0);
        }
    }
}
