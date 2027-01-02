package cn.craftwork.adventure;

import cn.craftwork.*;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.*;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.*;
import static cn.craftwork.Items.*;

final class RelicGear implements Listener {
    private static final NamespacedKey SHOT=key("hunter_shot"),READY=key("heart_ready");
    private final Workshop w;
    RelicGear(Workshop w){this.w=w;}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void draw(EntityShootBowEvent e){
        if(!w.on("wild")||!(e.getEntity() instanceof Player p)||!w.cfg.in(p.getWorld())||
           p.getGameMode()!=GameMode.SURVIVAL||e.getForce()<.99f||!ExpeditionGear.HUNTER.installed(e.getBow())||
           !(e.getProjectile() instanceof AbstractArrow arrow))return;
        var pos=p.getLocation();
        arrow.getPersistentDataContainer().set(SHOT,PersistentDataType.INTEGER_ARRAY,
            new int[]{pos.getBlockX(),pos.getBlockY(),pos.getBlockZ()});
    }
    static boolean far(int[] start,Location end){
        if(start==null||start.length!=3)return false;
        double x=end.getX()-start[0]-.5,y=end.getY()-start[1],z=end.getZ()-start[2]-.5;
        return x*x+y*y+z*z>=100;
    }
    @EventHandler(priority=EventPriority.HIGH,ignoreCancelled=true)
    public void hit(EntityDamageByEntityEvent e){
        if(!w.on("wild")||!(e.getEntity() instanceof Monster foe)||!w.cfg.in(foe.getWorld())||
           !(e.getDamager() instanceof AbstractArrow arrow)||!(arrow.getShooter() instanceof Player p)||
           !p.getWorld().equals(foe.getWorld())||p.getGameMode()!=GameMode.SURVIVAL)return;
        if(!far(arrow.getPersistentDataContainer().get(SHOT,PersistentDataType.INTEGER_ARRAY),foe.getLocation()))return;
        e.setDamage(e.getDamage()*1.20);
        foe.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING,80,0,true,false,true));
        tip(p,"巡猎 · 远射命中");
    }
    static boolean rescue(Workshop w,Player p,double damage,long now){
        if(!w.on("tower")||!w.cfg.in(p.getWorld())||!p.isOnline()||p.isDead()||p.getGameMode()!=GameMode.SURVIVAL||
           damage<=0||!ExpeditionGear.HEART.installed(p.getInventory().getChestplate()))return false;
        var attr=p.getAttribute(Attribute.MAX_HEALTH);double left=p.getHealth()-damage;
        if(attr==null||left<=0||left>attr.getValue()*.30)return false;
        var data=p.getPersistentDataContainer();
        if(data.getOrDefault(READY,PersistentDataType.LONG,0L)>now)return false;
        data.set(READY,PersistentDataType.LONG,now+120000L);
        p.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION,100,1,true,false,true));
        p.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE,100,0,true,false,true));
        tip(p,"守心 · 恢复与抗性 五秒");return true;
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void hurt(EntityDamageEvent e){
        if(e.getEntity() instanceof Player p)rescue(w,p,e.getFinalDamage(),System.currentTimeMillis());
    }
}
