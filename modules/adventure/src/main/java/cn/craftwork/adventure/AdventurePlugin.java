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
    private WildEncounters wild;
    TowerService towers;
    public Set<String> features(){return Set.of("boss","mining","gates","wild","tower");}
    protected void start() throws Exception {
        boss=new HarvestBoss(core);explore=new Exploration(core);
        towers=new TowerService(core,boss);boss.towers=towers;
        listen(towers);listen(new TowerGuards(towers));listen(new RelicGear(core));
        wild=new WildEncounters(core);listen(wild);
        listen(boss);listen(explore);listen(this);
    }
    protected void stop(){if(towers!=null)towers.close();if(boss!=null)boss.close();}
    protected void pulse(long tick){if(tick%2==0)boss.tick();towers.pulse(System.currentTimeMillis());}
    protected void settingsChanged(Settings old){if(!core.cfg.on("boss"))boss.close();
        if(!core.on("tower")||!old.tower().equals(core.cfg.tower())||!old.worlds().equals(core.cfg.worlds()))towers.close();}
    @EventHandler public void quit(PlayerQuitEvent e){explore.cooldown.remove(e.getPlayer().getUniqueId());}
    @Override protected boolean inspect(Player p,Block b){
        if(core.on("gates")&&b.getType()==org.bukkit.Material.LODESTONE)return core.dispatch(p,"gates");
        var k=core.on("boss")?HarvestBoss.Kind.at(b):null;
        if(k==null&&core.on("tower")&&b.getType()==org.bukkit.Material.BELL){
            towers.pages.inspect(p,new TowerSite(b));return true;
        }
        if(k==null)return false;
        var panel=core.panel().orElse(null);if(panel==null)return false;
        long until=Math.max(boss.players.getOrDefault(p.getUniqueId(),0L),boss.rest.getOrDefault(BlockPositions.pos(b),0L));
        long wait=Math.max(0,(until-System.currentTimeMillis()+999)/1000);
        String state=wait>0?"还在休息 · "+wait+" 秒":
            p.getWorld().getDifficulty()==org.bukkit.Difficulty.PEACEFUL?"和平难度不能召唤":"结构完整 · 一侧留五格空地";
        panel.show(p,"召唤台 · "+k.title,List.of(
            new Panel.Button(20,k.cost,"summon_"+k.id,"主手拿"+name(k.cost.name()),
                List.of(state,"潜行右键召唤台顶端，消耗一份"),null),
            new Panel.Button(22,k.top,"goal_"+k.id,k.hint,List.of(k.weak+"时有五秒反击时间","队友攻击首领即可参战"),null),
            new Panel.Button(24,make(k.prize).getType(),"reward_"+k.prize,"首胜 · "+name(k.prize),
                List.of("再次获胜 · "+name(k.again.name())+" × 2","› 查看全部首领"),()->core.dispatch(p,"bosses"))));
        return true;
    }
    protected boolean use(Player p,Block b,ItemStack item){
        if(core.on("tower")&&b!=null&&b.getType()==org.bukkit.Material.BELL&&plain(item,org.bukkit.Material.BREAD)){
            var group=towers.parties.get(BlockPositions.pos(b));
            if(group!=null&&group.running()&&group.contains(p)){group.battle.refuel(p);return true;}
        }
        String relic=id(item);
        if(relic.equals("ember")||relic.equals("shell")||relic.equals("plume")){
            if(!core.on("boss")){tip(p,"首领战利品暂时停用");return true;}
            long now=System.currentTimeMillis();
            var pd=p.getPersistentDataContainer();var tag=key("relic_"+relic);
            long wait=pd.getOrDefault(tag,PersistentDataType.LONG,0L)-now;
            if(wait>0){tip(p,name(relic)+"还要 "+((wait+999)/1000)+" 秒");return true;}
            pd.set(tag,PersistentDataType.LONG,now+120000L);
            int n=0;
            for(var near:p.getWorld().getPlayers()){
                if(near.isDead()||near.getGameMode()==GameMode.SPECTATOR||near.getLocation().distanceSquared(p.getLocation())>64)continue;
                var type=switch(relic){
                    case "ember"->PotionEffectType.HASTE;
                    case "plume"->PotionEffectType.SLOW_FALLING;
                    default->PotionEffectType.WATER_BREATHING;
                };
                near.addPotionEffect(new PotionEffect(type,1200,0,true,false,true));
                if(relic.equals("shell"))near.addPotionEffect(new PotionEffect(PotionEffectType.NIGHT_VISION,1200,0,true,false,true));
                tip(near,name(relic)+" · "+(relic.equals("shell")?"水下呼吸和夜视":relic.equals("plume")?"缓降":"急迫")+" 60 秒");n++;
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
        if(action.equals("tower")){
            if(sender instanceof Player player&&towers.enabled(player))towers.pages.guide(player);
            else msg(sender,core.on("tower")?"长明灯塔 · 指南针右键铜块上的钟，最多 "+core.cfg.tower().team()+" 人，限时 "+core.cfg.tower().seconds()+" 秒。":"这里无法开启守塔。");
            return true;
        }
        if(action.equals("wild")&&sender instanceof Player p){
            if(core.on("wild")&&core.cfg.in(p.getWorld()))wild.panel(p);else msg(p,"野外变体暂未开启。");
            return true;
        }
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
