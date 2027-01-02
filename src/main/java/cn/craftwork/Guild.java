package cn.craftwork;

import java.time.*;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import static cn.craftwork.Items.key;

/** Currency and unlocked skills travel with each player's existing world save. */
public final class Guild {
    public static final ZoneId ZONE=ZoneId.of("Asia/Shanghai");
    private Guild(){}
    public enum Skill {
        HARVEST("harvest","丰收",Material.GOLDEN_HOE,"farm","每亲手采收五株新品种，多得一份收成"),
        SUPPLY("supply","远行",Material.BUNDLE,"supply","补给柜出行方案的携带目标提高一半"),
        LIGHT("light","守灯",Material.LANTERN,"tower","你接住灯火时，灯塔额外恢复 8 点");
        public final String id,title,feature,description;
        public final Material icon;
        Skill(String id,String title,Material icon,String feature,String description){
            this.id=id;this.title=title;this.icon=icon;this.feature=feature;this.description=description;
        }
        public boolean owned(Player p){return p.getPersistentDataContainer().has(key("skill_"+id));}
        public boolean active(Workshop w,Player p){
            return w.on("market")&&w.on(feature)&&owned(p)&&id.equals(p.getPersistentDataContainer().get(key("active_skill"),PersistentDataType.STRING));
        }
    }
    public static boolean allowed(Workshop w,Player p){
        return w.on("market")&&p.isOnline()&&!p.isDead()&&p.getGameMode()==GameMode.SURVIVAL&&w.cfg.in(p.getWorld());
    }
    public static long day(long now){return Instant.ofEpochMilli(now).atZone(ZONE).toLocalDate().toEpochDay();}
    /** Week id is the local date of the Monday, encoded as an epoch day. */
    public static long week(long now){long day=day(now);return day-Math.floorMod(day+3,7);}
    public static int balance(Player p){return Math.max(0,p.getPersistentDataContainer().getOrDefault(key("vouchers"),PersistentDataType.INTEGER,0));}
    public static String earn(Workshop w,Player p,int n){
        if(!w.on("market")||n<=0)return "";
        p.getPersistentDataContainer().set(key("vouchers"),PersistentDataType.INTEGER,(int)Math.min(Integer.MAX_VALUE,(long)balance(p)+n));
        return " · 工坊券 +"+n;
    }
    public static boolean spend(Workshop w,Player p,int n){
        if(n<1||!allowed(w,p)||balance(p)<n)return false;
        p.getPersistentDataContainer().set(key("vouchers"),PersistentDataType.INTEGER,balance(p)-n);return true;
    }
}
