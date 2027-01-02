package cn.craftwork.adventure;

import cn.craftwork.*;
import java.util.*;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.boss.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.BellRingEvent;
import org.bukkit.event.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.*;
import static cn.craftwork.Items.*;
import static net.kyori.adventure.text.format.NamedTextColor.*;

final class HarvestBoss implements Listener {
    enum Kind {
        PUMPKIN("pumpkin","南瓜大王","引到干草捆旁","藤蔓缠住了",Material.CARVED_PUMPKIN,Material.HAY_BLOCK,
            Material.WHEAT,Husk.class,Material.CARVED_PUMPKIN,"crown",Material.PUMPKIN_PIE,BarColor.YELLOW),
        FORGE("forge_boss","熔炉守卫","蓄力时离开红圈","过热停机",Material.BLAST_FURNACE,Material.COPPER_BLOCK,
            Material.COAL,Zombie.class,Material.IRON_HELMET,"ember",Material.IRON_INGOT,BarColor.RED),
        TIDE("tide_boss","回声潜王","引到钟旁，空手敲钟","回声震晕",Material.BELL,Material.PRISMARINE,
            Material.KELP,Drowned.class,Material.TURTLE_HELMET,"shell",Material.PRISMARINE_SHARD,BarColor.BLUE),
        GROVE("grove_boss","林冠守卫","倒计时回到树荫里","枝条缠身",Material.FLOWERING_AZALEA,Material.MOSS_BLOCK,
            Material.SWEET_BERRIES,Vindicator.class,Material.FLOWERING_AZALEA_LEAVES,"plume",Material.GLOW_BERRIES,BarColor.GREEN);
        final String id,title,hint,weak,prize;
        final Material top,base,cost,hat,again;
        final Class<? extends Monster> type;
        final BarColor color;
        Kind(String id,String title,String hint,String weak,Material top,Material base,Material cost,
            Class<? extends Monster> type,Material hat,String prize,Material again,BarColor color){
            this.id=id;this.title=title;this.hint=hint;this.weak=weak;this.top=top;this.base=base;this.cost=cost;
            this.type=type;this.hat=hat;this.prize=prize;this.again=again;this.color=color;
        }
        static Kind at(Block b){
            for(var k:values())if(b.getType()==k.top&&b.getY()>b.getWorld().getMinHeight()
                &&b.getRelative(0,-1,0).getType()==k.base)return k;
            return null;
        }
    }
    private static final NamespacedKey ENCOUNTER=key("encounter");
    final Workshop plugin;
    TowerService towers;
    final Map<UUID,Fight> fights=new HashMap<>();
    final Map<String,Long> rest=new HashMap<>();
    final Map<UUID,Long> players=new HashMap<>();
    static final class Fight {
        final Location center;
        final Monster mob;
        final Kind kind;
        final String key;
        final Set<UUID> involved=new HashSet<>();
        final long end;
        final double max;
        final BossBar bar;
        long stun,ready,impact;
        Location strike;
        Fight(Monster z,Block pole,long end,UUID owner,Kind kind,long now){
            center=pole.getLocation().clone().add(.5,0,.5);mob=z;key=BlockPositions.pos(pole);this.end=end;
            this.kind=kind;max=z.getHealth();involved.add(owner);
            ready=kind==Kind.FORGE||kind==Kind.GROVE?now+5000:0;
            bar=Bukkit.createBossBar(kind.title+" · "+kind.hint,kind.color,BarStyle.SOLID);
        }
        boolean near(Player p){
            return p.getWorld().equals(center.getWorld())&&p.isOnline()&&!p.isDead()
                &&p.getGameMode()!=GameMode.SPECTATOR&&center.distanceSquared(p.getLocation())<22*22;
        }
        List<Player> nearby(){
            return involved.stream().map(Bukkit::getPlayer).filter(Objects::nonNull).filter(this::near).toList();
        }
        void display(long now,List<Player> team){
            for(var p:List.copyOf(bar.getPlayers()))if(!team.contains(p))bar.removePlayer(p);
            for(var p:team)if(!bar.getPlayers().contains(p))bar.addPlayer(p);
            bar.setProgress(Math.clamp(mob.getHealth()/max,0.0,1.0));
            String state=stun>now?kind.weak+" "+((stun-now+999)/1000)+"秒 · 快反击":
                strike!=null?(kind==Kind.GROVE?"回到绿圈！":"离开红圈！")+Math.max(0,(impact-now+999)/1000)+"秒":kind.hint;
            bar.setTitle(kind.title+" · "+state+" · "+Math.max(0,(end-now+999)/1000)+"秒");
        }
        void expose(long now){
            stun=now+5000;ready=now+14000;
            mob.setAI(false);mob.setGlowing(true);mob.customName(text(kind.weak+" · 快反击",GREEN));
            for(var p:nearby())tip(p,kind.weak+" · 反击！");
        }
        void finish(){
            bar.removeAll();
            if(mob.isValid())mob.remove();
        }
    }
    HarvestBoss(Workshop plugin){this.plugin=plugin;}
    boolean click(Player p,Block b,ItemStack hand){
        if(!plugin.on("boss")||!p.isSneaking())return false;
        Kind kind=Kind.at(b);
        if(kind==null||!plain(hand,kind.cost))return false;
        long now=System.currentTimeMillis();
        if(p.getWorld().getDifficulty()==Difficulty.PEACEFUL){msg(p,"和平难度下不开启首领战");return true;}
        if(towers!=null&&(towers.find(p)!=null||towers.reserved(b.getLocation()))){msg(p,"附近正在守塔，请先结束本次活动。");return true;}
        if(fights.size()>=4||rest.getOrDefault(BlockPositions.pos(b),0L)>now||players.getOrDefault(p.getUniqueId(),0L)>now){
            tip(p,"首领还在休息，稍后再来");return true;
        }
        for(var f:fights.values())if(f.center.getWorld().equals(b.getWorld())&&f.center.distanceSquared(b.getLocation())<48*48){
            tip(p,"附近正在挑战，可以直接加入");return true;
        }
        Block spawn=null;
        if(b.getY()>=b.getWorld().getMinHeight()+2&&b.getY()<b.getWorld().getMaxHeight()-1)
        for(var side:BlockPositions.HORIZONTAL){
            if(!BlockPositions.loaded(b,side,5))continue;
            Block pos=b.getRelative(side,5).getRelative(0,-1,0);
            if(pos.getRelative(0,-1,0).getType().isSolid()&&pos.getType().isAir()&&pos.getRelative(0,1,0).getType().isAir()
                &&pos.getRelative(0,2,0).getType().isAir()){
                spawn=pos;break;
            }
        }
        if(spawn==null){msg(p,"请选一片平地，祭坛前后左右至少一边留出 5 格空地。");return true;}
        var boss=p.getWorld().spawn(spawn.getLocation().clone().add(.5,0,.5),kind.type,z->{
            if(z instanceof Zombie zombie)zombie.setAdult();
            if(z instanceof Raider raider)raider.setCanJoinRaid(false);
            z.setPersistent(false);
            z.getPersistentDataContainer().set(ENCOUNTER,PersistentDataType.BYTE,(byte)1);
            z.getEquipment().setHelmet(ItemStack.of(kind.hat));z.getEquipment().setHelmetDropChance(0);
            z.getEquipment().setItemInMainHand(null);z.getEquipment().setItemInOffHand(null);
            var hp=z.getAttribute(Attribute.MAX_HEALTH);if(hp!=null)hp.setBaseValue(plugin.cfg.health());
            var damage=z.getAttribute(Attribute.ATTACK_DAMAGE);if(damage!=null)damage.setBaseValue(plugin.cfg.damage());
            var scale=z.getAttribute(Attribute.SCALE);if(scale!=null)scale.setBaseValue(1.25);
            z.setHealth(plugin.cfg.health());
            z.customName(text(kind.title+" · "+kind.hint,GOLD));z.setCustomNameVisible(true);
        });
        if(!boss.isValid()){tip(p,"这里不允许生成首领，请换个位置");return true;}
        Fight fight;
        try{fight=new Fight(boss,b,now+plugin.cfg.timeout()*1000L,p.getUniqueId(),kind,now);}
        catch(RuntimeException ex){boss.remove();throw ex;}
        fights.put(boss.getUniqueId(),fight);
        players.put(p.getUniqueId(),now+plugin.cfg.rest()*1000L);
        if(p.getGameMode()==GameMode.SURVIVAL)boss.setTarget(p);
        fight.display(now,fight.nearby());
        spend(p,1);msg(p,kind.title+" · "+kind.hint+"，趁它停下的五秒反击。朋友直接出手加入。");
        return true;
    }
    @EventHandler(ignoreCancelled=true)
    public void pickup(EntityPickupItemEvent e){if(fights.containsKey(e.getEntity().getUniqueId()))e.setCancelled(true);}
    @EventHandler(ignoreCancelled=true)
    public void door(EntityBreakDoorEvent e){if(fights.containsKey(e.getEntity().getUniqueId()))e.setCancelled(true);}
    @EventHandler(ignoreCancelled=true)
    public void transform(EntityTransformEvent e){if(fights.containsKey(e.getEntity().getUniqueId()))e.setCancelled(true);}
    @EventHandler(ignoreCancelled=true)
    public void environment(EntityDamageEvent e){
        if(!(e instanceof EntityDamageByEntityEvent)&&fights.containsKey(e.getEntity().getUniqueId()))e.setCancelled(true);
    }
    @EventHandler(ignoreCancelled=true)
    public void ring(BellRingEvent e){
        if(!(e.getEntity() instanceof Player p)||!plugin.on("boss"))return;
        for(var f:fights.values())if(f.kind==Kind.TIDE&&f.near(p)&&BlockPositions.pos(e.getBlock()).equals(f.key)){
            long now=System.currentTimeMillis();
            if(!f.involved.contains(p.getUniqueId())){tip(p,"先攻击首领，加入战斗");return;}
            if(f.ready>now){tip(p,"钟声还在回荡，稍后再试");return;}
            if(!f.mob.getWorld().equals(p.getWorld())||f.center.distanceSquared(f.mob.getLocation())>25){
                tip(p,"等它靠近钟的五格内再敲");return;
            }
            f.expose(now);f.display(now,f.nearby());return;
        }
    }
    @EventHandler(priority=EventPriority.HIGH,ignoreCancelled=true)
    public void hit(EntityDamageByEntityEvent e){
        Fight f=fights.get(e.getEntity().getUniqueId());
        if(f!=null){
            Entity source=e.getDamager();
            if(source instanceof Projectile arrow&&arrow.getShooter() instanceof Entity who)source=who;
            if(!(source instanceof Player p)||!f.near(p)||towers!=null&&towers.find(p)!=null){e.setCancelled(true);return;}
            f.involved.add(p.getUniqueId());
            if(System.currentTimeMillis()>=f.stun){
                e.setDamage(e.getDamage()*.25);tip(p,"护甲很厚 · "+f.kind.hint);
            }
        }
        Fight attacker=fights.get(e.getDamager().getUniqueId());
        if(attacker!=null&&(!attacker.involved.contains(e.getEntity().getUniqueId())||
            attacker.stun>System.currentTimeMillis()||attacker.strike!=null))e.setCancelled(true);
    }
    @EventHandler(ignoreCancelled=true)
    public void target(EntityTargetLivingEntityEvent e){
        Fight f=fights.get(e.getEntity().getUniqueId());
        if(f!=null&&e.getTarget()!=null&&(!f.involved.contains(e.getTarget().getUniqueId())||
            f.stun>System.currentTimeMillis()||f.strike!=null))e.setCancelled(true);
    }
    @EventHandler(priority=EventPriority.HIGH,ignoreCancelled=true)
    public void death(EntityDeathEvent e){
        var f=fights.remove(e.getEntity().getUniqueId());if(f==null)return;
        f.bar.removeAll();
        rest.put(f.key,System.currentTimeMillis()+plugin.cfg.rest()*1000L);
        e.getDrops().clear();e.setDroppedExp(0);
        for(Player p:f.nearby()){
            var pd=p.getPersistentDataContainer();
            var first=key(f.kind==Kind.PUMPKIN?"first_win":"first_"+f.kind.id);
            plugin.achieve(p,f.kind.id);
            if(!pd.has(first)){
                give(p,make(f.kind.prize));pd.set(first,PersistentDataType.BYTE,(byte)1);
                msg(p,"首胜 · "+f.kind.title+" · 获得"+name(f.kind.prize)+"。");
            }else{
                give(p,ItemStack.of(f.kind.again,2));
                msg(p,"再次击败"+f.kind.title+"，获得"+name(f.kind.again.name())+" × 2。");
            }
        }
    }
    private void circle(Fight f,long now,List<Player> team){
        boolean shelter=f.kind==Kind.GROVE;
        if(f.strike==null&&now>=f.ready){
            Player target=team.stream().min(Comparator.comparingDouble(p->p.getLocation().distanceSquared(f.mob.getLocation()))).orElseThrow();
            f.strike=shelter?f.center.clone().add(0,-1,0):target.getLocation().clone();f.impact=now+3000;
            f.mob.setAI(false);for(var p:team)tip(p,shelter?"林风将至 · 3 秒内回到祭坛绿圈":"地面过热 · 3 秒内走出红圈");
        }
        if(f.strike==null)return;
        if(now>=f.impact){
            var spot=f.strike;f.strike=null;
            for(var p:team){
                var pos=p.getLocation();
                double dx=pos.getX()-spot.getX(),dz=pos.getZ()-spot.getZ();
                boolean inside=dx*dx+dz*dz<=9&&Math.abs(pos.getY()-spot.getY())<=3;
                if(inside!=shelter&&p.getGameMode()!=GameMode.CREATIVE)p.damage(plugin.cfg.damage()*1.5,f.mob);
                else if(shelter&&inside)tip(p,"树荫庇护 · 反击！");
            }
            spot.getWorld().spawnParticle(shelter?Particle.HAPPY_VILLAGER:Particle.FLAME,spot,40,1.5,.2,1.5,.02);
            f.expose(now);return;
        }
        for(int i=0;i<36;i++){
            double a=i*Math.PI/18;
            var pos=f.strike.clone().add(Math.cos(a)*3,.16,Math.sin(a)*3);
            pos.getWorld().spawnParticle(Particle.DUST,pos,3,.04,.05,.04,0,new Particle.DustOptions(shelter?Color.LIME:Color.RED,1.5f));
        }
    }
    void tick(){
        long now=System.currentTimeMillis();
        rest.values().removeIf(t->t<=now);players.values().removeIf(t->t<=now);
        for(var f:List.copyOf(fights.values())){
            Monster z=f.mob;
            var near=f.nearby();
            if(!z.isValid()||!plugin.on("boss")||!plugin.cfg.in(f.center.getWorld())||now>=f.end||
               !f.center.getWorld().equals(z.getWorld())||near.isEmpty()||f.center.distanceSquared(z.getLocation())>24*24||
               !f.center.getWorld().isChunkLoaded(f.center.getBlockX()>>4,f.center.getBlockZ()>>4)||
               Kind.at(f.center.getBlock())!=f.kind){
                for(var p:near)tip(p,now>=f.end?"挑战超时，准备好再试":"首领离场，挑战结束");
                fights.remove(z.getUniqueId());f.finish();continue;
            }
            if(f.stun>now){f.display(now,near);continue;}
            if(f.stun>0){
                f.stun=0;z.setAI(true);z.setGlowing(false);
                z.customName(text(f.kind.title+" · "+f.kind.hint,GOLD));
            }
            if(f.kind==Kind.PUMPKIN&&f.ready<=now&&f.center.distanceSquared(z.getLocation())<3.2*3.2)f.expose(now);
            if(f.kind==Kind.FORGE||f.kind==Kind.GROVE)circle(f,now,near);
            if(f.stun<=now&&f.strike==null&&(!(z.getTarget() instanceof Player target)||!f.near(target))){
                near.stream().filter(p->p.getGameMode()==GameMode.SURVIVAL||p.getGameMode()==GameMode.ADVENTURE)
                    .min(Comparator.comparingDouble(p->p.getLocation().distanceSquared(z.getLocation()))).ifPresent(z::setTarget);
            }
            f.display(now,near);
        }
    }
    void close(){fights.values().forEach(Fight::finish);fights.clear();}
}
