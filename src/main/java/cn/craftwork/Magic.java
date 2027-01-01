package cn.craftwork;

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

final class Magic implements Listener {
    final Workshop plugin;
    final Map<UUID,Long> cooldowns=new HashMap<>();
    final ArrayDeque<ArrowMark> marks=new ArrayDeque<>();
    final Map<String,Block> lights=new LinkedHashMap<>();
    int ticks;
    record ArrowMark(Location point,Vector forward,int expiry) {}
    Magic(Workshop plugin){this.plugin=plugin;}
    static boolean lantern(Block b){return b!=null&&(b.getType()==Material.LANTERN||b.getType()==Material.SOUL_LANTERN);}
    static void buff(Player p,PotionEffectType type,int seconds){
        p.addPotionEffect(new PotionEffect(type,seconds*20,0,true,false,true));
    }
    boolean click(Player p,Block block,ItemStack hand) {
        String id=id(hand);
        if(id.equals("crown")&&p.isSneaking()){
            if(p.getPersistentDataContainer().has(TROPHY)){
                p.getPersistentDataContainer().remove(TROPHY);
                give(p,make("crown"));tip(p,"已取下瓜王冠，另一件仍在手中");
            }else{
                spend(p,1);p.getPersistentDataContainer().set(TROPHY,PersistentDataType.BYTE,(byte)1);
                msg(p,"已佩戴瓜王冠。采收时会飘出金色星光，/wf crown 可取下。");
            }
            return true;
        }
        if(id.equals("wand")&&plugin.cfg.on("magic")){
            if(lantern(block)){
                var pd=block.getChunk().getPersistentDataContainer();
                var k=at("beacon",block);
                if(p.isSneaking()){
                    pd.remove(k);lights.remove(BlockPositions.pos(block));tip(p,"已解除引路标记");
                }else{
                    pd.set(k,PersistentDataType.BYTE,(byte)1);lights.put(BlockPositions.pos(block),block);
                    tip(p,"已设为引路灯 · 走近或在旁边摇铃试试");
                }
            }else{
                var now=System.currentTimeMillis();
                if(cooldowns.getOrDefault(p.getUniqueId(),0L)>now){tip(p,"微光杖正在恢复");return true;}
                cooldowns.put(p.getUniqueId(),now+plugin.cfg.cooldown()*1000L);
                buff(p,PotionEffectType.NIGHT_VISION,plugin.cfg.light());tip(p,"微光 · "+plugin.cfg.light()+" 秒夜视");
            }
            return true;
        }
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
            case "meal_tide"->buff(p,PotionEffectType.WATER_BREATHING,45);
            case "meal_leaf"->buff(p,PotionEffectType.DOLPHINS_GRACE,45);
            case "meal_firefly"->{buff(p,PotionEffectType.WATER_BREATHING,45);buff(p,PotionEffectType.NIGHT_VISION,45);}
        }
    }
    static boolean awake(Block b){return b.getWorld().isChunkLoaded(b.getX()>>4,b.getZ()>>4);}
    void restore(Chunk chunk){
        var pd=chunk.getPersistentDataContainer();
        for(var key:pd.getKeys()){
            if(!key.getNamespace().equals("tinyworkshop")||!key.getKey().startsWith("beacon_"))continue;
            String[] xyz=key.getKey().split("_");
            Block b=chunk.getBlock(Integer.parseInt(xyz[1]),Integer.parseInt(xyz[2]),Integer.parseInt(xyz[3]));
            if(lantern(b))lights.put(BlockPositions.pos(b),b);
        }
    }
    @EventHandler public void load(org.bukkit.event.world.ChunkLoadEvent e){if(!e.isNewChunk())restore(e.getChunk());}
    @EventHandler public void unload(org.bukkit.event.world.ChunkUnloadEvent e){
        Chunk c=e.getChunk();
        lights.values().removeIf(b->b.getWorld().equals(c.getWorld())&&(b.getX()>>4)==c.getX()&&(b.getZ()>>4)==c.getZ());
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void breakLight(BlockBreakEvent e){
        Block b=e.getBlock();
        if(lantern(b)){b.getChunk().getPersistentDataContainer().remove(at("beacon",b));lights.remove(BlockPositions.pos(b));}
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void newLight(BlockPlaceEvent e){
        if(lantern(e.getBlockPlaced())&&e.canBuild()){
            var b=e.getBlockPlaced();
            b.getChunk().getPersistentDataContainer().remove(at("beacon",b));lights.remove(BlockPositions.pos(b));
        }
    }
    static void flash(Block b,int n){
        b.getWorld().spawnParticle(Particle.END_ROD,b.getLocation().clone().add(.5,.4,.5),n,.22,.28,.22,.01);
    }
    @EventHandler(ignoreCancelled=true)
    public void ring(BellRingEvent e){
        var b=e.getBlock();
        if(!plugin.cfg.on("magic")||!plugin.cfg.in(b.getWorld())||!(e.getEntity() instanceof Player p))return;
        if(lights.values().stream().noneMatch(l->l.getWorld().equals(b.getWorld())&&l.getLocation().distanceSquared(b.getLocation())<=25))return;
        List<Block> chain=new ArrayList<>();
        Block current=b;
        for(int i=0;i<16;i++){
            final Block center=current;
            var next=lights.values().stream().filter(l->l.getWorld().equals(center.getWorld())&&!chain.contains(l)&&awake(l)&&lantern(l))
                .filter(l->l.getLocation().distanceSquared(center.getLocation())<=64)
                .min(java.util.Comparator.comparingDouble(l->l.getLocation().distanceSquared(center.getLocation())));
            if(next.isEmpty())break;
            current=next.get();chain.add(current);
        }
        for(int i=0;i<chain.size();i++){
            Block lamp=chain.get(i);
            Bukkit.getScheduler().runTaskLater(plugin,()->{
                if(awake(lamp)&&lantern(lamp)&&plugin.cfg.on("magic"))flash(lamp,22);
            },i*6L+1);
        }
        tip(p,"铃声传过 "+chain.size()+" 盏引路灯");
    }
    void tick(){
        ticks++;
        if(ticks%120==0)cooldowns.values().removeIf(t->t<=System.currentTimeMillis());
        marks.removeIf(m->m.expiry()<=ticks);
        if(plugin.cfg.on("farm"))for(ArrowMark m:marks){
            var l=m.point();var world=l.getWorld();
            if(world==null||!world.isChunkLoaded(l.getBlockX()>>4,l.getBlockZ()>>4)||!plugin.cfg.in(world))continue;
            var f=m.forward();Vector side=new Vector(-f.getZ(),0,f.getX());
            for(int j=-4;j<=4;j++)world.spawnParticle(Particle.END_ROD,l.clone().add(f.clone().multiply(.19*j)),1,0,0,0,0);
            for(int j=1;j<=3;j++)for(int dir:new int[]{1,-1})
                world.spawnParticle(Particle.END_ROD,l.clone().add(f.clone().multiply(.19*(4-j))).add(side.clone().multiply(dir*j*.12)),1,0,0,0,0);
        }
        if(ticks%2!=0||!plugin.cfg.on("magic"))return;
        lights.values().removeIf(b->!awake(b)||!lantern(b));
        for(Block b:lights.values())if(plugin.cfg.in(b.getWorld())&&!b.getWorld().getNearbyPlayers(b.getLocation(),4).isEmpty())flash(b,3);
    }
}
