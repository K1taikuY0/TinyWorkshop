package cn.craftwork.adventure;

import cn.craftwork.*;

import java.io.*;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.*;
import org.bukkit.persistence.PersistentDataType;

import static cn.craftwork.Items.*;

final class Exploration implements Listener {
    static final NamespacedKey PROBE=key("prospecting"), HOME=key("return_to_gate");
    static final List<String> GATES=List.of("sea","forest","sky");
    static final List<String> NAMES=List.of("落钟海","迟影林","浮铁群岛");
    final Map<UUID,Long> cooldown=new HashMap<>();
    final YamlConfiguration gates=new YamlConfiguration();
    final Workshop plugin;
    final File db;
    Exploration(Workshop plugin) throws Exception {
        this.plugin=plugin;db=new File(plugin.getDataFolder(),"gates.yml");
        if(db.exists())gates.load(db);
    }
    static boolean iron(Material base){return base==Material.IRON_ORE||base==Material.DEEPSLATE_IRON_ORE;}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void mined(BlockDropItemEvent e){
        var b=e.getBlock();var cfg=plugin.cfg;
        if(!cfg.on("mining")||!cfg.in(b.getWorld())||!iron(e.getBlockState().getType())||
            b.getY()<cfg.minY()||b.getY()>cfg.maxY()||e.getPlayer().getGameMode()!=GameMode.SURVIVAL||
            ThreadLocalRandom.current().nextInt(100)>=cfg.mineralChance())return;
        if(e.getItems().stream().noneMatch(drop->drop.getItemStack().getType()==Material.RAW_IRON))return;
        give(e.getPlayer(),make("magnet"));
        tip(e.getPlayer(),"找到了磁铁矿 · /wf mine 查看改装方法");
    }
    boolean click(Player p,Block b,ItemStack hand){
        if(!plugin.cfg.on("mining")||!p.isSneaking()||!hand.getType().name().endsWith("_PICKAXE"))return false;
        var off=p.getInventory().getItemInOffHand();
        if(!hand.getPersistentDataContainer().has(PROBE)){
            if(!id(off).equals("magnet")||b.getType()!=Material.CRAFTING_TABLE)return false;
            var meta=hand.getItemMeta();
            var lore=new ArrayList<>(meta.hasLore()?Objects.requireNonNull(meta.lore()):List.<net.kyori.adventure.text.Component>of());
            lore.add(text("寻脉 · 潜行右键石头，寻找附近的铁矿",net.kyori.adventure.text.format.NamedTextColor.AQUA));
            meta.lore(lore);
            meta.getPersistentDataContainer().set(PROBE,PersistentDataType.BYTE,(byte)1);
            hand.setItemMeta(meta);
            p.getInventory().setItemInMainHand(hand);
            if(off.getAmount()==1)p.getInventory().setItemInOffHand(null);
            else{off.setAmount(off.getAmount()-1);p.getInventory().setItemInOffHand(off);}
            plugin.achieve(p,"prospect");msg(p,"已装上磁铁矿，保留原镐和附魔。潜行右键石头或深板岩探矿。");
            return true;
        }
        if(!Set.of(Material.STONE,Material.DEEPSLATE,Material.TUFF,Material.DIORITE,Material.GRANITE,Material.ANDESITE).contains(b.getType()))return false;
        long now=System.currentTimeMillis();
        if(cooldown.getOrDefault(p.getUniqueId(),0L)>now){tip(p,"寻脉镐正在恢复");return true;}
        cooldown.put(p.getUniqueId(),now+3500);
        String route=scan(b);
        tip(p,route==null?"附近五格内没有铁矿":"铁矿方向 · "+route);
        return true;
    }
    static String scan(Block b){
        int near=26;
        String dir=null;
        World world=b.getWorld();
        for(int x=-5;x<=5;x++)for(int z=-5;z<=5;z++) {
            if(!world.isChunkLoaded((b.getX()+x)>>4,(b.getZ()+z)>>4))continue;
            for(int y=-5;y<=5;y++){
                int dist=x*x+y*y+z*z;
                if(dist>=near||b.getY()+y<world.getMinHeight()||b.getY()+y>=world.getMaxHeight()||!iron(b.getRelative(x,y,z).getType()))continue;
                near=dist;
                if(Math.abs(y)>=Math.max(Math.abs(x),Math.abs(z)))dir=y>0?"上方":"下方";
                else if(Math.abs(x)>Math.abs(z))dir=x>0?"东":"西";
                else dir=z>0?"南":"北";
            }
        }
        return dir;
    }
    static String encode(Location loc){
        return loc.getWorld().getUID()+";"+loc.getBlockX()+";"+loc.getBlockY()+";"+loc.getBlockZ()+";"+loc.getYaw();
    }
    static Location decode(String saved){
        if(saved==null)return null;
        String[] parts=saved.split(";");
        if(parts.length!=5)return null;
        try{
            World w=Bukkit.getWorld(UUID.fromString(parts[0]));
            if(w==null)return null;
            int x=Integer.parseInt(parts[1]),y=Integer.parseInt(parts[2]),z=Integer.parseInt(parts[3]);
            return new Location(w,x+.5,y,z+.5,Float.parseFloat(parts[4]),0);
        }catch(IllegalArgumentException ex){return null;}
    }
    static boolean safe(Location pos){
        if(pos==null||pos.getWorld()==null)return false;
        World w=pos.getWorld();
        if(pos.getBlockY()<=w.getMinHeight()||pos.getBlockY()+1>=w.getMaxHeight()||!w.getWorldBorder().isInside(pos))return false;
        if(!w.isChunkLoaded(pos.getBlockX()>>4,pos.getBlockZ()>>4)&&!w.isChunkGenerated(pos.getBlockX()>>4,pos.getBlockZ()>>4))return false;
        var b=pos.getBlock();
        return b.getType().isAir()&&b.getRelative(0,1,0).getType().isAir()&&(b.getRelative(0,-1,0).getType().isOccluding()||b.getRelative(0,-1,0).getType()==Material.LODESTONE)
            &&!Set.of(Material.MAGMA_BLOCK,Material.CAMPFIRE,Material.SOUL_CAMPFIRE).contains(b.getRelative(0,-1,0).getType());
    }
    static boolean onGate(Player p){
        var below=p.getLocation().getBlock().getRelative(0,-1,0);
        return below.getType()==Material.LODESTONE&&below.getRelative(0,-1,0).getType()==Material.COPPER_BLOCK;
    }
    void gate(Player p,String action,String where){
        boolean back=action.equals("back");
        if(!back&&(!plugin.cfg.on("gates")||!plugin.cfg.in(p.getWorld()))){msg(p,"这里没有开放界门");return;}
        if(!back&&!GATES.contains(where)){
            msg(p,"铜块上放磁石，站上去使用 /wf go sea、/wf go forest 或 /wf go sky。/wf back 返回。");
            return;
        }
        if(action.equals("setgate")){
            if(!p.hasPermission("tinyworkshop.manage")){msg(p,"仅管理可设落点");return;}
            if(!safe(p.getLocation())){msg(p,"请站在坚实地面上，留出两格空气");return;}
            String old=gates.getString(where);
            gates.set(where,encode(p.getLocation()));
            try{gates.save(db);msg(p,"已设置 "+NAMES.get(GATES.indexOf(where))+" 的落点。");}
            catch(IOException ex){gates.set(where,old);msg(p,"保存失败，请检查目录权限");}
            return;
        }
        var data=p.getPersistentDataContainer();
        if(back&&where.equals("clear")){
            data.remove(HOME);msg(p,"已放弃本次返程记录。");return;
        }
        if(!back&&data.has(HOME)){msg(p,"先 /wf back 返回，或 /wf back clear 放弃旧返程点。");return;}
        if(!back&&!onGate(p)){msg(p,"请站在铜块上方的磁石上。");return;}
        if(!back&&!gates.contains(where)){msg(p,"这条路线还未开放，服主可以用 /wf setgate "+where+" 设置。");return;}
        Location dest=decode(back?data.get(HOME,PersistentDataType.STRING):gates.getString(where));
        if(dest==null||(!back&&!plugin.cfg.in(dest.getWorld()))||!safe(dest)){
            msg(p,back?"返程点不可用。可用 /wf back clear 放弃本次记录。":"目的地没有可用落点，请联系服主检查。");return;
        }
        Location from=p.getLocation();
        if(!back&&!safe(from)){msg(p,"界门上方需要两格空气。");return;}
        if(p.teleport(dest,PlayerTeleportEvent.TeleportCause.PLUGIN)){
            if(back)data.remove(HOME);
            else data.set(HOME,PersistentDataType.STRING,encode(from));
            msg(p,back?"回到出发地。":"到达 "+NAMES.get(GATES.indexOf(where))+"。用 /wf back 返程。");
        }
    }
}
