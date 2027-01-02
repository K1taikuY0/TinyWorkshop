package cn.craftwork.farm;

import cn.craftwork.*;
import cn.craftwork.rules.Breeding;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.data.Ageable;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.*;
import org.bukkit.persistence.*;
import static cn.craftwork.Items.*;

final class Farm implements Listener {
    final Workshop plugin;
    Farm(Workshop w){plugin=w;}
    boolean on(Block b){return plugin.cfg.on("farm")&&plugin.cfg.in(b.getWorld());}
    static Breeding.Crop read(Block b){
        var s=b.getChunk().getPersistentDataContainer().get(at("plant",b),PersistentDataType.STRING);
        return s==null?new Breeding.Crop("wheat",""):Breeding.Crop.parse(s);
    }
    static void set(Block b,Breeding.Crop crop){
        var store=b.getChunk().getPersistentDataContainer();
        if(crop==null)store.remove(at("plant",b));
        else store.set(at("plant",b),PersistentDataType.STRING,crop.id());
    }
    static boolean ripe(Block b){return b.getBlockData() instanceof Ageable a&&a.getAge()==a.getMaximumAge();}
    static void reset(Block b){
        Ageable a=(Ageable)b.getBlockData();
        a.setAge(0);b.setBlockData(a,false);
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void plant(BlockPlaceEvent e){
        Block b=e.getBlockPlaced();
        if(!e.canBuild()||b.getType()!=Material.WHEAT)return;
        String id=id(e.getItemInHand());
        set(b,id.startsWith("seed_")?Breeding.Crop.parse(id.substring(5)):null);
    }
    @EventHandler(ignoreCancelled=true)
    public void grow(BlockGrowEvent e){
        Block b=e.getBlock();
        if(b.getType()!=Material.WHEAT||!on(b)||!read(b).has("速生"))return;
        if(e.getNewState().getBlockData() instanceof Ageable a){
            a.setAge(Math.min(a.getMaximumAge(),a.getAge()+1));e.getNewState().setBlockData(a);
        }
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void harvest(BlockBreakEvent e){
        var b=e.getBlock();
        if(b.getType()!=Material.WHEAT)return;
        var crop=read(b);
        if(crop.id().equals("wheat"))return;
        boolean mature=ripe(b);
        e.setDropItems(false);
        var p=e.getPlayer();
        // Confirm that the break actually took place before paying out.
        Bukkit.getScheduler().runTask(plugin,()->{
            if(!b.getWorld().isChunkLoaded(b.getX()>>4,b.getZ()>>4)||b.getType()==Material.WHEAT)return;
            set(b,null);
            if(p.getGameMode()==GameMode.CREATIVE)return;
            List<ItemStack> drops=new ArrayList<>();
            drops.add(seed(crop,1));
            if(mature){drops.addAll(rewards(p,crop));recordCrop(p,crop);}
            for(var item:drops)b.getWorld().dropItemNaturally(b.getLocation().clone().add(.5,.2,.5),item);
        });
    }
    private void recordCrop(Player p,Breeding.Crop crop){
        plugin.achieve(p,"harvest");
        if(crop.kind().equals("firefly")||crop.kind().equals("buoy"))plugin.achieve(p,"rare");
    }
    List<ItemStack> rewards(Player p,Breeding.Crop crop) {
        List<ItemStack> result=new ArrayList<>();
        int count=crop.has("丰产")?2:1;
        if(crop.has("巨大")&&ThreadLocalRandom.current().nextInt(4)==0)count+=2;
        var data=p.getPersistentDataContainer();
        if(p.getGameMode()==GameMode.SURVIVAL&&Guild.Skill.HARVEST.active(plugin,p)&&plugin.cfg.in(p.getWorld())){
            var meter=key("harvest_meter");
            int next=(data.getOrDefault(meter,PersistentDataType.INTEGER,0)+1)%5;
            data.set(meter,PersistentDataType.INTEGER,next);
            if(next==0){count++;Workshop.sparkle(p);}
        }
        result.add(produce(crop.kind(),count));
        var key=key("grown_"+crop.kind());
        if(!data.has(key)){
            data.set(key,PersistentDataType.BYTE,(byte)1);
            result.add(seed(crop,1));
            msg(p,"第一次收获"+name(crop.kind())+"，多留一粒给朋友。");
        }
        return result;
    }
    boolean click(Player p,Block b,ItemStack hand){
        if(!on(b))return false;
        String id=id(hand);
        if(b.getType()==Material.CAULDRON && id.startsWith("crop_")){
            String kind=id.substring(5);
            spend(p,1);give(p,meal(kind));plugin.achieve(p,"cook");tip(p,name("meal_"+kind)+" · "+effect(kind));return true;
        }
        if(b.getType()!=Material.WHEAT)return false;
        Breeding.Crop base=read(b);
        boolean special=!base.id().equals("wheat");
        if(hand.getType().isAir()&&special){
            if(!ripe(b)){tip(p,name(base.kind())+" · "+base.traits()+" · 还在生长");return true;}
            reset(b);
            for(var item:rewards(p,base)) give(p,item);
            recordCrop(p,base);
            if(p.getPersistentDataContainer().has(TROPHY))Workshop.sparkle(p);
            tip(p,"已收获 "+name(base.kind())+" · 自动留种");
            return true;
        }
        if(!p.isSneaking()||hand.getType().isAir())return false;
        Breeding.Crop pollen=null;
        if(id.startsWith("seed_"))pollen=Breeding.Crop.parse(id.substring(5));
        else if(plain(hand,Material.WHEAT_SEEDS))pollen=new Breeding.Crop("wheat","");
        String ingredient=id.startsWith("crop_")?id.substring(5):hand.getType().name();
        boolean same=pollen!=null&&pollen.kind().equals(base.kind());
        boolean candidate=pollen!=null||id.startsWith("crop_")||plugin.cfg.breeding().accepts(ingredient);
        if(!candidate)return false;
        if(!ripe(b)){tip(p,"等"+name(base.kind())+"成熟再试 · 材料保留");return true;}
        String result=same?base.kind():plugin.cfg.breeding().result(base.kind(),ingredient).orElse(null);
        if(result==null || (!same&&!id.startsWith("crop_")&&!plain(hand,hand.getType()))){
            String hint=plugin.cfg.breeding().hint(base.kind()).map(Items::name).orElse("同品种的种子");
            tip(p,"没有配成 · 不消耗材料 · 可以试试"+hint);return true;
        }
        var child=base.cross(result,pollen,ThreadLocalRandom.current().nextInt(Breeding.TRAITS.size()));
        reset(b);spend(p,1);give(p,seed(child,1));
        if(!same)plugin.achieve(p,"cross");
        msg(p,name(base.kind())+" → "+name(result)+"种子 · "+child.traits()+"。种到耕地，成熟后空手右键采收。");
        return true;
    }

    static String talent(LivingEntity a) {
        return a.getPersistentDataContainer().getOrDefault(TRAIT,PersistentDataType.STRING,
            (a.getUniqueId().hashCode()&1)==0?"寻菌":"随铃");
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void breed(EntityBreedEvent e){
        if(!plugin.cfg.on("animals")||!plugin.cfg.in(e.getEntity().getWorld())||!(e.getEntity() instanceof Pig pig))return;
        String both=talent(e.getMother())+talent(e.getFather());
        String skills=both.contains("寻菌")&&both.contains("随铃")?"寻菌、随铃":talent(e.getMother());
        pig.getPersistentDataContainer().set(TRAIT,PersistentDataType.STRING,skills);
        if(e.getBreeder() instanceof Player p){plugin.achieve(p,"pig");msg(p,"小猪继承了"+skills+"，拿钟右键它试试。");}
    }
    @EventHandler(priority=EventPriority.HIGH,ignoreCancelled=true)
    public void pig(PlayerInteractEntityEvent e) {
        Player p=e.getPlayer();
        if(!plugin.cfg.on("animals")||!plugin.cfg.in(p.getWorld())||!(e.getRightClicked() instanceof Pig pig)
            ||e.getHand()!=EquipmentSlot.HAND||p.getGameMode()==GameMode.SPECTATOR)return;
        var main=p.getInventory().getItemInMainHand();
        if(id(main).equals("compass")&&plugin.panel().isPresent()){
            e.setCancelled(true);
            var notes=new ArrayList<String>();String traits=talent(pig);
            if(traits.contains("寻菌"))notes.add("寻菌 · 用钟查看附近七格内的蘑菇");
            if(traits.contains("随铃"))notes.add("随铃 · 用钟引它靠近你");
            plugin.panel().orElseThrow().show(p,"牧场 · "+(pig.isAdult()?"成年猪":"小猪"),List.of(
                new Panel.Button(20,Material.BELL,"pig",traits,notes,null),
                new Panel.Button(24,Material.CARROT,"breed","培育下一代",
                    List.of("用胡萝卜给两只成年猪配对","特长不同的亲本可以得到双特长小猪"),null)));
            return;
        }
        if(main.getType()!=Material.BELL)return;
        e.setCancelled(true);
        String t=talent(pig);
        String hint="";
        if(t.contains("寻菌")){
            Block pos=pig.getLocation().getBlock();
            outer:for(int r=0;r<=7;r++)for(int x=-r;x<=r;x++)for(int z=-r;z<=r;z++){
                if(Math.max(Math.abs(x),Math.abs(z))!=r||!pos.getWorld().isChunkLoaded((pos.getX()+x)>>4,(pos.getZ()+z)>>4))continue;
                for(int y=-2;y<=2;y++){
                    Block b=pos.getRelative(x,y,z);
                    if(b.getType()==Material.RED_MUSHROOM||b.getType()==Material.BROWN_MUSHROOM){
                        hint=" · 蘑菇在 "+b.getX()+" "+b.getY()+" "+b.getZ();break outer;
                    }
                }
            }
            if(hint.isEmpty())hint=" · 附近没找到蘑菇";
        }
        if(t.contains("随铃"))pig.getPathfinder().moveTo(p,1.1);
        tip(p,"小猪 · "+t+hint);
    }
}
