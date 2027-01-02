package cn.craftwork.guide;

import cn.craftwork.*;
import java.util.*;
import java.nio.file.*;
import java.io.IOException;
import java.time.Clock;
import java.util.logging.Level;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import static cn.craftwork.Items.*;

/** Only shared counts are in this file. Wallet and claim keys stay in the player's save. */
final class Projects {
    record Parcel(Material item,int amount){
        String label(){return name(item.name())+" × "+amount;}
        Backpack.Cost cost(int batches){return Backpack.vanilla(item,amount*batches);}
    }
    record Plan(String title,String purpose,List<Parcel> options){}
    static final List<Plan> PLANS=List.of(
        new Plan("远行驿站","为下一队旅人备好食物和火把",List.of(
            new Parcel(Material.WHEAT,16),new Parcel(Material.TORCH,16),new Parcel(Material.BREAD,5),new Parcel(Material.COOKED_COD,4))),
        new Plan("矿山铁路","让矿石和木料能运回营地",List.of(
            new Parcel(Material.COAL,6),new Parcel(Material.COPPER_INGOT,6),new Parcel(Material.IRON_INGOT,3),new Parcel(Material.STICK,24))),
        new Plan("林地巡防","为林边的守夜人制作箭与护具",List.of(
            new Parcel(Material.ARROW,12),new Parcel(Material.FEATHER,6),new Parcel(Material.LEATHER,4),new Parcel(Material.BONE,8))));
    record State(long week,int total,Map<UUID,Integer> amounts){
        State {amounts=Map.copyOf(amounts);}
        int own(Player p){return amounts.getOrDefault(p.getUniqueId(),0);}
        Plan plan(){return PLANS.get(Math.floorMod(Math.floorDiv(week,7),PLANS.size()));}
        boolean taken(Player p){return p.getPersistentDataContainer().getOrDefault(key("project_claim"),PersistentDataType.LONG,-1L)>=week;}
        State add(Player p,int n){
            var next=new HashMap<>(amounts);next.put(p.getUniqueId(),own(p)+n);return new State(week,total+n,next);
        }
    }
    private final Workshop w;
    private final Path file;
    private final Clock clock;
    private State saved;
    private boolean broken;
    Projects(Workshop w,Path file,Clock clock){
        this.w=w;this.file=file;this.clock=clock;
        if(Files.notExists(file))return;
        try{
            var y=new YamlConfiguration();y.load(file.toFile());
            if(!y.contains("monday")||!y.isConfigurationSection("contributions"))throw new IOException("工程记录不完整");
            long week=Long.parseLong(y.getString("monday",""));
            if(week<0||Math.floorMod(week+3,7)!=0)throw new IOException("周次无效");
            var list=y.getConfigurationSection("contributions");
            int total=0;var map=new HashMap<UUID,Integer>();
            for(String key:list.getKeys(false)){
                int n=Settings.n(y,"contributions."+key,1,10000);total=Math.addExact(total,n);
                map.put(UUID.fromString(key),n);
            }
            if(total!=y.getInt("total",-1))throw new IOException("工程总量不一致");
            saved=new State(week,total,map);
        }catch(Exception e){
            broken=true;w.getLogger().log(Level.SEVERE,"共建记录读取失败，已暂停交付并保留原文件。",e);
        }
    }
    State state(){
        long monday=Guild.week(clock.millis());
        if(broken||saved!=null&&saved.week>monday)return null;
        return saved==null||saved.week<monday?new State(monday,0,Map.of()):saved;
    }
    private void save(State state)throws IOException{
        var y=new YamlConfiguration();y.set("monday",state.week);y.set("total",state.total);
        var map=y.createSection("contributions");state.amounts.forEach((id,n)->map.set(id.toString(),n));
        Files.createDirectories(file.getParent());Path temp=Files.createTempFile(file.getParent(),"week-",".tmp");
        try{
            Files.writeString(temp,y.saveToString());
            try{Files.move(temp,file,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}
            catch(AtomicMoveNotSupportedException unsupported){Files.move(temp,file,StandardCopyOption.REPLACE_EXISTING);}
        }finally{Files.deleteIfExists(temp);}
    }
    int room(State s,Player p){
        int n=w.cfg.weeklyGoal()-s.total;
        return n>0?n:s.own(p)==0?1:0;
    }
    String contribute(Player p,long week,Parcel parcel,int batches){
        var s=state();
        if(!Guild.allowed(w,p))return "请在生存模式交付";
        if(s==null||week!=s.week||!s.plan().options.contains(parcel))return "工程已更新或暂停，请重新查看";
        if(batches<1||batches>4||batches>room(s,p))return "剩余需求已变化，未扣材料";
        var before=p.getInventory().getStorageContents();
        for(int i=0;i<before.length;i++)if(before[i]!=null)before[i]=before[i].clone();
        if(Backpack.trade(p,List.of(parcel.cost(batches)),List.of())!=Backpack.Result.OK)return "材料不足，未扣材料";
        var next=s.add(p,batches);
        try{save(next);saved=next;}
        catch(Exception ex){
            p.getInventory().setStorageContents(before);
            w.getLogger().log(Level.WARNING,"无法保存共建记录，材料已退回。",ex);
            return "记录写入失败，材料已退回";
        }
        int paid=Math.min(next.own(p),4)-Math.min(s.own(p),4);
        String result="交付 "+batches+" 批"+Guild.earn(w,p,paid);
        if(s.total<w.cfg.weeklyGoal()&&next.total>=w.cfg.weeklyGoal()){
            for(var online:w.getServer().getOnlinePlayers())if(w.cfg.in(online.getWorld()))
                msg(online,"全服共建「"+next.plan().title+"」完成 · /wf market 参与并领取奖励。");
        }
        return result;
    }
    String claim(Player p,long week){
        var s=state();
        if(!Guild.allowed(w,p))return "请在生存模式领取";
        if(s==null||week!=s.week||s.own(p)==0||s.taken(p)||s.total<w.cfg.weeklyGoal())return "奖励已领取或未达到条件";
        p.getPersistentDataContainer().set(key("project_claim"),PersistentDataType.LONG,s.week);
        return "收到共建谢礼"+Guild.earn(w,p,6);
    }
}
