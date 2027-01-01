package cn.craftwork;

import java.util.*;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.*;
import static cn.craftwork.Items.*;

final class HarvestBoss implements Listener {
    final Workshop plugin;
    final Map<UUID,Fight> fights=new HashMap<>();
    final Map<String,Long> rest=new HashMap<>();
    final Map<UUID,Long> players=new HashMap<>();
    static final class Fight {
        final Location center;
        final Husk mob;
        final String key;
        final Set<UUID> involved=new HashSet<>();
        final long end;
        long stun,ready;
        Fight(Husk z,Block pole,long end,UUID owner){
            center=pole.getLocation().clone().add(.5,0,.5);mob=z;key=BlockPositions.pos(pole);this.end=end;
            involved.add(owner);
        }
        boolean near(Player p){
            return p.getWorld().equals(center.getWorld())&&p.isOnline()&&!p.isDead()
                &&p.getGameMode()!=GameMode.SPECTATOR&&center.distanceSquared(p.getLocation())<22*22;
        }
    }
    HarvestBoss(Workshop plugin){this.plugin=plugin;}
    boolean click(Player p,Block b,ItemStack hand){
        if(!plugin.cfg.on("boss")||!p.isSneaking()||b.getType()!=Material.CARVED_PUMPKIN||
            b.getRelative(0,-1,0).getType()!=Material.HAY_BLOCK||!plain(hand,Material.WHEAT))return false;
        long now=System.currentTimeMillis();
        if(p.getWorld().getDifficulty()==Difficulty.PEACEFUL){msg(p,"和平难度下不开启首领战");return true;}
        if(fights.size()>=4||rest.getOrDefault(BlockPositions.pos(b),0L)>now||players.getOrDefault(p.getUniqueId(),0L)>now){
            tip(p,"南瓜大王还在休息，稍后再来");return true;
        }
        for(var f:fights.values())if(f.center.getWorld().equals(b.getWorld())&&f.center.distanceSquared(b.getLocation())<48*48){
            tip(p,"附近正在挑战，可以直接加入");return true;
        }
        Block spawn=null;
        for(var side:BlockPositions.HORIZONTAL){
            if(!BlockPositions.loaded(b,side,5))continue;
            Block pos=b.getRelative(side,5).getRelative(0,-1,0);
            if(pos.getRelative(0,-1,0).getType().isSolid()&&pos.getType().isAir()&&pos.getRelative(0,1,0).getType().isAir()
                &&pos.getRelative(0,2,0).getType().isAir()){
                spawn=pos;break;
            }
        }
        if(spawn==null){msg(p,"选一片平地，稻草人前后左右至少一边留出 5 格空地。");return true;}
        var boss=p.getWorld().spawn(spawn.getLocation().clone().add(.5,0,.5),Husk.class,z->{
            z.setAdult();z.setPersistent(false);
            z.getEquipment().setHelmet(ItemStack.of(Material.CARVED_PUMPKIN));z.getEquipment().setHelmetDropChance(0);
            var hp=z.getAttribute(Attribute.MAX_HEALTH);if(hp!=null)hp.setBaseValue(plugin.cfg.health());
            var damage=z.getAttribute(Attribute.ATTACK_DAMAGE);if(damage!=null)damage.setBaseValue(plugin.cfg.damage());
            var scale=z.getAttribute(Attribute.SCALE);if(scale!=null)scale.setBaseValue(1.25);
            z.setHealth(plugin.cfg.health());
            z.customName(text("南瓜大王 · 引到干草捆旁",net.kyori.adventure.text.format.NamedTextColor.GOLD));z.setCustomNameVisible(true);
        });
        if(!boss.isValid()){tip(p,"这里不允许生成首领，请换个位置");return true;}
        var fight=new Fight(boss,b,now+plugin.cfg.timeout()*1000L,p.getUniqueId());
        fights.put(boss.getUniqueId(),fight);
        players.put(p.getUniqueId(),now+plugin.cfg.rest()*1000L);
        if(p.getGameMode()==GameMode.SURVIVAL)boss.setTarget(p);
        spend(p,1);msg(p,"把南瓜大王引到稻草人旁，它会被藤蔓绊住 5 秒！想加入的朋友直接攻击它。");
        return true;
    }
    @EventHandler(ignoreCancelled=true)
    public void pickup(EntityPickupItemEvent e){if(fights.containsKey(e.getEntity().getUniqueId()))e.setCancelled(true);}
    @EventHandler(ignoreCancelled=true)
    public void door(EntityBreakDoorEvent e){if(fights.containsKey(e.getEntity().getUniqueId()))e.setCancelled(true);}
    @EventHandler(priority=EventPriority.HIGH,ignoreCancelled=true)
    public void hit(EntityDamageByEntityEvent e){
        Fight f=fights.get(e.getEntity().getUniqueId());
        if(f!=null){
            Entity source=e.getDamager();
            if(source instanceof Projectile arrow&&arrow.getShooter() instanceof Entity who)source=who;
            if(!(source instanceof Player p)||!f.near(p)){e.setCancelled(true);return;}
            f.involved.add(p.getUniqueId());
            if(System.currentTimeMillis()>=f.stun){
                e.setDamage(e.getDamage()*.25);tip(p,"护甲很厚 · 引到稻草人旁再打");
            }
        }
        Fight attacker=fights.get(e.getDamager().getUniqueId());
        if(attacker!=null&&(!attacker.involved.contains(e.getEntity().getUniqueId())||attacker.stun>System.currentTimeMillis()))e.setCancelled(true);
    }
    @EventHandler(ignoreCancelled=true)
    public void target(EntityTargetLivingEntityEvent e){
        Fight f=fights.get(e.getEntity().getUniqueId());
        if(f!=null&&e.getTarget()!=null&&(!f.involved.contains(e.getTarget().getUniqueId())||f.stun>System.currentTimeMillis()))e.setCancelled(true);
    }
    @EventHandler(priority=EventPriority.HIGH,ignoreCancelled=true)
    public void death(EntityDeathEvent e){
        var f=fights.remove(e.getEntity().getUniqueId());if(f==null)return;
        rest.put(f.key,System.currentTimeMillis()+plugin.cfg.rest()*1000L);
        e.getDrops().clear();e.setDroppedExp(0);
        for(var id:f.involved){
            Player p=Bukkit.getPlayer(id);if(p==null||!f.near(p))continue;
            var pd=p.getPersistentDataContainer();
            if(!pd.has(key("first_win"))){
                give(p,make("crown"));
                pd.set(key("first_win"),org.bukkit.persistence.PersistentDataType.BYTE,(byte)1);
                msg(p,"首胜 · 获得瓜王冠。手持它潜行右键佩戴。");
            }else{give(p,ItemStack.of(Material.PUMPKIN_PIE,2));msg(p,"收下两块南瓜派，下次再来！");}
        }
    }
    void tick(){
        long now=System.currentTimeMillis();
        rest.values().removeIf(t->t<=now);players.values().removeIf(t->t<=now);
        for(var it=fights.values().iterator();it.hasNext();){
            Fight f=it.next();Husk z=f.mob;
            var near=f.involved.stream().map(Bukkit::getPlayer).filter(Objects::nonNull).filter(f::near).toList();
            if(!z.isValid()||!plugin.cfg.on("boss")||!plugin.cfg.in(f.center.getWorld())||now>=f.end||
               !f.center.getWorld().equals(z.getWorld())||near.isEmpty()||f.center.distanceSquared(z.getLocation())>24*24){
                if(z.isValid())z.remove();
                it.remove();continue;
            }
            if(f.stun>now)continue;
            if(f.stun>0){
                f.stun=0;z.setAI(true);z.setGlowing(false);
                z.customName(text("南瓜大王 · 引到干草捆旁",net.kyori.adventure.text.format.NamedTextColor.GOLD));
            }
            if(f.ready<=now&&f.center.distanceSquared(z.getLocation())<3.2*3.2){
                f.stun=now+5000;f.ready=now+14000;
                z.setAI(false);z.setGlowing(true);
                z.customName(text("藤蔓缠住了 · 快反击",net.kyori.adventure.text.format.NamedTextColor.GREEN));
                for(var p:near)tip(p,"它被绊住了 · 反击！");
            }else if(z.getTarget()==null){
                near.stream().filter(p->p.getGameMode()==GameMode.SURVIVAL||p.getGameMode()==GameMode.ADVENTURE)
                    .min(Comparator.comparingDouble(p->p.getLocation().distanceSquared(z.getLocation()))).ifPresent(z::setTarget);
            }
        }
    }
    void close(){fights.values().forEach(f->f.mob.remove());fights.clear();}
}
