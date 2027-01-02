package cn.craftwork.magic;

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

final class Magic implements Listener {
    final Workshop plugin;
    final Map<UUID,Long> cooldowns=new HashMap<>();
    final Map<String,Block> lights=new LinkedHashMap<>();
    final Map<String,Long> wards=new HashMap<>();
    int ticks;
    Magic(Workshop plugin){this.plugin=plugin;}
    static boolean lantern(Block b){return b!=null&&(b.getType()==Material.LANTERN||b.getType()==Material.SOUL_LANTERN);}
    static void buff(Player p,PotionEffectType type,int seconds){
        p.addPotionEffect(new PotionEffect(type,seconds*20,0,true,false,true));
    }
    boolean portable(Player p){
        return plugin.on("magic")&&plugin.cfg.in(p.getWorld())&&plugin.done(p,"ward")&&p.isOnline()&&!p.isDead()&&
            p.getGameMode()==GameMode.SURVIVAL&&p.isSneaking()&&id(p.getInventory().getItemInMainHand()).equals("wand");
    }
    boolean click(Player p,Block block,ItemStack hand) {
        String id=id(hand);
        if(id.equals("wand")&&plugin.cfg.on("magic")){
            if(block==null&&portable(p)){
                MenuType.CRAFTING.builder().location(p.getLocation()).checkReachable(false)
                    .title(text("微光 · 随身工作台",net.kyori.adventure.text.format.NamedTextColor.DARK_AQUA))
                    .build(p).open();
                return true;
            }
            if(block!=null&&(block.getType()==Material.CAMPFIRE||block.getType()==Material.SOUL_CAMPFIRE)){
                ward(p,block);
            }else if(lantern(block)){
                var pd=block.getChunk().getPersistentDataContainer();
                var k=at("beacon",block);
                if(p.isSneaking()){
                    pd.remove(k);lights.remove(BlockPositions.pos(block));tip(p,"已解除引路标记");
                }else{
                    pd.set(k,PersistentDataType.BYTE,(byte)1);lights.put(BlockPositions.pos(block),block);
                    plugin.achieve(p,"mark");
                    tip(p,"已设为引路灯 · 走近或在旁边摇铃试试");
                }
            }else{
                var now=System.currentTimeMillis();
                if(cooldowns.getOrDefault(p.getUniqueId(),0L)>now){tip(p,"微光杖正在恢复");return true;}
                cooldowns.put(p.getUniqueId(),now+plugin.cfg.cooldown()*1000L);
                buff(p,PotionEffectType.NIGHT_VISION,plugin.cfg.light());plugin.achieve(p,"glow");tip(p,"微光 · "+plugin.cfg.light()+" 秒夜视");
            }
            return true;
        }
        return false;
    }
    void ward(Player p,Block fire){
        if(!(fire.getBlockData() instanceof Lightable burning)||!burning.isLit()){
            tip(p,"先点燃营火，再用微光杖激活");return;
        }
        var missing=new StringJoiner("、");
        List<Block> corners=new ArrayList<>();
        for(var side:BlockPositions.HORIZONTAL){
            String direction=switch(side){case NORTH->"北";case SOUTH->"南";case WEST->"西";default->"东";};
            if(!BlockPositions.loaded(fire,side,2)){missing.add(direction+"侧未加载");continue;}
            var b=fire.getRelative(side,2);
            if(!lantern(b))missing.add(direction+"侧缺灯笼");
            else if(!b.getChunk().getPersistentDataContainer().has(at("beacon",b)))missing.add(direction+"侧未标记");
            else corners.add(b);
        }
        if(corners.size()<4){msg(p,"同高，离中心两格 · "+missing);return;}
        long now=System.currentTimeMillis();
        String site=BlockPositions.pos(fire);
        long wait=wards.getOrDefault(site,0L)-now;
        if(wait>0){tip(p,"灯阵还需要 "+((wait+999)/1000)+" 秒");return;}
        wards.put(site,now+30000L);
        int n=0;
        var center=fire.getLocation().clone().add(.5,.5,.5);
        for(var friend:fire.getWorld().getPlayers()){
            if(friend.isDead()||friend.getGameMode()==GameMode.SPECTATOR||friend.getLocation().distanceSquared(center)>64)continue;
            buff(friend,PotionEffectType.NIGHT_VISION,30);
            buff(friend,PotionEffectType.REGENERATION,8);
            tip(friend,"守夜灯阵 · 30 秒夜视 · 8 秒恢复");n++;
        }
        for(var b:corners)flash(b,20);
        flash(fire,30);
        if(!plugin.done(p,"ward"))msg(p,"已解锁随身工作台。生存模式拿微光杖，潜行右键空气打开。");
        plugin.achieve(p,"ward");
        String garden=GardenWard.base(fire)?" · 催熟 "+GardenWard.bloom(plugin,p,fire)+" 株":"";
        tip(p,"灯阵生效 · 照亮 "+n+" 人"+garden+" · 30 秒后可再用");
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
        if(chain.size()>=3)plugin.achieve(p,"beacon");
        tip(p,"铃声传过 "+chain.size()+" 盏引路灯");
    }
    void tick(){
        ticks++;
        if(ticks%120==0)cooldowns.values().removeIf(t->t<=System.currentTimeMillis());
        if(ticks%60==0)wards.values().removeIf(t->t<=System.currentTimeMillis());
        if(ticks%2!=0||!plugin.cfg.on("magic"))return;
        lights.values().removeIf(b->!awake(b)||!lantern(b));
        for(Block b:lights.values())if(plugin.cfg.in(b.getWorld())&&!b.getWorld().getNearbyPlayers(b.getLocation(),4).isEmpty())flash(b,3);
    }
}
