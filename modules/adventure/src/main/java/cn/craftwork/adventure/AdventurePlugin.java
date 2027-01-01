package cn.craftwork.adventure;

import cn.craftwork.*;
import java.util.*;
import org.bukkit.block.Block;
import org.bukkit.GameMode;
import org.bukkit.potion.*;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.command.CommandSender;
import org.bukkit.persistence.PersistentDataType;

import static cn.craftwork.Items.*;

public class AdventurePlugin extends WorkshopModule implements Listener {
    public HarvestBoss boss;
    public Exploration explore;
    public Set<String> features(){return Set.of("boss","mining","gates");}
    protected void start() throws Exception {
        boss=new HarvestBoss(core);explore=new Exploration(core);
        listen(boss);listen(explore);listen(this);
    }
    protected void stop(){if(boss!=null)boss.close();}
    protected void pulse(long tick){if(tick%2==0)boss.tick();}
    protected void settingsChanged(Settings old){if(!core.cfg.on("boss"))boss.close();}
    @EventHandler public void quit(PlayerQuitEvent e){explore.cooldown.remove(e.getPlayer().getUniqueId());}
    protected boolean use(Player p,Block b,ItemStack item){
        String relic=id(item);
        if(relic.equals("ember")||relic.equals("shell")){
            if(!core.on("boss")){tip(p,"首领战利品暂时停用");return true;}
            long now=System.currentTimeMillis();
            var pd=p.getPersistentDataContainer();var tag=key("relic_"+relic);
            long wait=pd.getOrDefault(tag,PersistentDataType.LONG,0L)-now;
            if(wait>0){tip(p,name(relic)+"还要 "+((wait+999)/1000)+" 秒");return true;}
            pd.set(tag,PersistentDataType.LONG,now+120000L);
            int n=0;
            for(var near:p.getWorld().getPlayers()){
                if(near.isDead()||near.getGameMode()==GameMode.SPECTATOR||near.getLocation().distanceSquared(p.getLocation())>64)continue;
                var type=relic.equals("ember")?PotionEffectType.HASTE:PotionEffectType.WATER_BREATHING;
                near.addPotionEffect(new PotionEffect(type,1200,0,true,false,true));
                if(relic.equals("shell"))near.addPotionEffect(new PotionEffect(PotionEffectType.NIGHT_VISION,1200,0,true,false,true));
                tip(near,name(relic)+" · "+(relic.equals("shell")?"水下呼吸和夜视":"急迫")+" 60 秒");n++;
            }
            tip(p,name(relic)+" · 已分享给附近 "+n+" 人 · 冷却 120 秒");
            return true;
        }
        if(id(item).equals("crown")&&p.isSneaking()){
            var pd=p.getPersistentDataContainer();
            if(pd.has(TROPHY)){
                pd.remove(TROPHY);
                give(p,make("crown"));tip(p,"已取下瓜王冠，另一件仍在手中");
            }else{
                spend(p,1);pd.set(TROPHY,PersistentDataType.BYTE,(byte)1);
                msg(p,"已佩戴瓜王冠。采收时会飘出金色星光，/wf crown 可取下。");
            }
            return true;
        }
        return b!=null&&(boss.click(p,b,item)||explore.click(p,b,item));
    }
    protected boolean command(CommandSender sender,String action,String[] args){
        if(!Set.of("go","back","setgate","crown").contains(action))return false;
        if(!(sender instanceof Player p)){msg(sender,"请在游戏里使用该指令");return true;}
        if(action.equals("crown")){
            if(!core.cfg.in(p.getWorld())){msg(p,"这个世界未开启轻工坊");return true;}
            var pd=p.getPersistentDataContainer();
            if(pd.has(TROPHY)){pd.remove(TROPHY);give(p,make("crown"));msg(p,"已取下瓜王冠");}
            else msg(p,"还没佩戴瓜王冠");
        }else explore.gate(p,action,args.length>1?args[1].toLowerCase(Locale.ROOT):"");
        return true;
    }
}
