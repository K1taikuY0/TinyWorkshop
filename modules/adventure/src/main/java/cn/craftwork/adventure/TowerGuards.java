package cn.craftwork.adventure;

import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.*;

/** The live enemy index is authoritative. All entities are temporary and have no vanilla loot. */
final class TowerGuards implements Listener {
    private final TowerService service;
    TowerGuards(TowerService service){this.service=service;}
    private TowerBattle guard(Entity e){return e==null?null:service.enemies.get(e.getUniqueId());}
    @EventHandler(ignoreCancelled=true)
    public void pickup(EntityPickupItemEvent e){if(guard(e.getEntity())!=null)e.setCancelled(true);}
    @EventHandler(ignoreCancelled=true)
    public void door(EntityBreakDoorEvent e){if(guard(e.getEntity())!=null)e.setCancelled(true);}
    @EventHandler(ignoreCancelled=true)
    public void change(EntityChangeBlockEvent e){if(guard(e.getEntity())!=null)e.setCancelled(true);}
    @EventHandler(ignoreCancelled=true)
    public void transform(EntityTransformEvent e){if(guard(e.getEntity())!=null)e.setCancelled(true);}
    @EventHandler(ignoreCancelled=true)
    public void burn(EntityCombustEvent e){if(guard(e.getEntity())!=null)e.setCancelled(true);}
    @EventHandler(ignoreCancelled=true)
    public void portal(EntityPortalEvent e){if(guard(e.getEntity())!=null)e.setCancelled(true);}
    @EventHandler(ignoreCancelled=true)
    public void target(EntityTargetLivingEntityEvent e){
        var b=guard(e.getEntity());
        if(b!=null&&e.getTarget()!=null&&(!(e.getTarget() instanceof Player p)||!b.party.active(p)))e.setCancelled(true);
    }
    @EventHandler(priority=EventPriority.HIGH,ignoreCancelled=true)
    public void harm(EntityDamageEvent e){
        var b=guard(e.getEntity());
        if(!(e instanceof EntityDamageByEntityEvent attack)){
            if(b!=null)e.setCancelled(true);
            return;
        }
        Entity source=attack.getDamager();
        if(source instanceof Projectile arrow&&arrow.getShooter() instanceof Entity who)source=who;
        if(b!=null){
            if(!(source instanceof Player p)||!b.party.active(p)){e.setCancelled(true);return;}
            if(b.knight==e.getEntity()&&!b.exposed){
                e.setDamage(e.getDamage()*.2);cn.craftwork.Items.tip(p,"接住灯火，让骑士失去护甲");
            }
        }
        var attacker=guard(source);
        if(attacker!=null&&(!(e.getEntity() instanceof Player target)||!attacker.party.active(target)
            ||source==attacker.knight&&attacker.exposed))e.setCancelled(true);
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void contact(EntityDamageByEntityEvent e){
        var b=guard(e.getEntity());
        if(b==null||e.getFinalDamage()<=0)return;
        Entity source=e.getDamager();
        if(source instanceof Projectile arrow&&arrow.getShooter() instanceof Entity origin)source=origin;
        if(source instanceof Player p&&b.party.active(p))b.contributors.add(p.getUniqueId());
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void loot(EntityDeathEvent e){
        if(guard(e.getEntity())==null)return;
        e.getDrops().clear();e.setDroppedExp(0);
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void death(EntityDeathEvent e){
        var b=guard(e.getEntity());if(b==null)return;
        if(!(e.getDamageSource().getCausingEntity() instanceof Player p)||!b.party.active(p)){
            service.end(b.party,"敌人异常消失，本场未计分，请重新挑战。");return;
        }
        b.contributors.add(p.getUniqueId());b.killed(e.getEntity().getUniqueId());
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void fallen(org.bukkit.event.entity.PlayerDeathEvent e){
        var p=e.getEntity();var g=service.find(p);
        if(g!=null)service.leave(p,g);
    }
}
