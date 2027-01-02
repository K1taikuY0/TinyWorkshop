package cn.craftwork;

import java.util.*;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import static cn.craftwork.Items.*;

/** The quest board and the admission check read the same old and new milestones. */
public final class Journey {
    private Journey(){}
    public record Task(String label, boolean met, String target){}
    public record Chapter(String id,Material icon,String title,List<Task> tasks,int tickets,List<ItemStack> gifts){
        public Chapter {tasks=List.copyOf(tasks);gifts=List.copyOf(gifts);}
        public boolean complete(){return tasks.stream().allMatch(Task::met);}
        public boolean claimed(Player p){return p.getPersistentDataContainer().has(key("chapter_"+id));}
        public Task next(){return tasks.stream().filter(t->!t.met()).findFirst().orElse(null);}
        public boolean available(Player p){return complete()&&!claimed(p);}
    }
    public static final List<String> BOSSES=List.of("pumpkin","forge_boss","tide_boss","grove_boss");
    public static boolean won(Workshop w,Player p,String id){
        return w.done(p,id)||id.equals("pumpkin")&&p.getPersistentDataContainer().has(key("first_win"));
    }
    public static int seals(Workshop w,Player p){return (int)BOSSES.stream().filter(id->won(w,p,id)).count();}
    public static boolean viaMagic(Workshop w,Player p){
        if(!w.on("industry"))return true;
        if(!w.on("magic"))return false;
        String lane=p.getPersistentDataContainer().getOrDefault(key("preferred_lane"),PersistentDataType.STRING,"");
        if(!lane.isEmpty())return lane.equals("magic");
        return w.done(p,"inscribe")&&(!w.done(p,"forge")||w.done(p,"wear")&&!w.done(p,"tool"))
            ||w.done(p,"mark")&&!w.done(p,"forge");
    }
    public static List<Chapter> chapters(Workshop w,Player p){
        var all=new ArrayList<Chapter>();
        var home=new ArrayList<Task>();
        if(w.on("helpers"))home.add(new Task("放下一名小人",w.done(p,"helper"),"helper"));
        if(w.on("farm"))home.add(new Task("收新品种或钓到鱼",Camp.growing(w,p),"harvest"));
        if(!home.isEmpty())all.add(new Chapter("home",Material.OAK_SAPLING,"安家",home,2,List.of(
            ItemStack.of(Material.IRON_INGOT,4),ItemStack.of(Material.AMETHYST_SHARD,4),
            ItemStack.of(Material.GLOW_BERRIES,4),ItemStack.of(Material.LANTERN))));
        boolean gear=w.done(p,"forge")&&w.done(p,"tool");
        boolean light=w.done(p,"inscribe")&&w.done(p,"wear");
        boolean magic=viaMagic(w,p);
        boolean routes=w.on("industry")||w.on("magic");
        if(routes){
            boolean used=(gear==light)?magic:light;
            var tasks=List.of(
                new Task(used?"刻一枚微光印记":"锻一根机械主轴",gear||light||w.done(p,used?"inscribe":"forge"),used?"inscribe":"forge"),
                new Task(used?"改装头盔或靴子":"改装镐或斧",gear||light||w.done(p,used?"wear":"tool"),used?"wear":"tool"));
            all.add(new Chapter("craft",Material.ANVIL,"立业",tasks,3,List.of(
                ItemStack.of(Material.BARREL),ItemStack.of(Material.TORCH,12),ItemStack.of(Material.COD,4),
                ItemStack.of(Material.SUGAR_CANE,6),ItemStack.of(Material.CAMPFIRE))));
        }
        if(w.on("supply")&&routes){
            var ready=new ArrayList<Task>();
            if(w.on("helpers"))ready.add(new Task("小人送货入柜",w.done(p,"depot_delivery"),"depot_delivery"));
            boolean stove=w.done(p,"stove")==w.done(p,"linked_batch")?magic:w.done(p,"stove");
            ready.add(new Task(stove?"用萤火灶烤熟一批":"让装配机交货入柜",Camp.processing(w,p),stove?"stove":"linked_batch"));
            ready.add(new Task("从柜里补给一次",w.done(p,"ready"),"ready"));
            all.add(new Chapter("ready",Material.CHEST,"备战",ready,4,List.of(ItemStack.of(Material.HAY_BLOCK),
                ItemStack.of(Material.CARVED_PUMPKIN),ItemStack.of(Material.COPPER_BLOCK),ItemStack.of(Material.BLAST_FURNACE),
                ItemStack.of(Material.WHEAT),ItemStack.of(Material.COAL,4))));
        }
        if(w.on("boss")){
            int need=w.cfg.tower().seals(),count=seals(w,p);
            all.add(new Chapter("hunt",Material.IRON_SWORD,"讨伐",
                List.of(new Task("击败不同首领 "+count+" / "+need,count>=need,"bosses")),5,
                List.of(ItemStack.of(Material.BELL),ItemStack.of(Material.COPPER_BLOCK),ItemStack.of(Material.STONE_BRICKS,4),
                    ItemStack.of(Material.LANTERN,4),ItemStack.of(Material.BREAD,8))));
        }
        if(w.on("tower"))all.add(new Chapter("tower",Material.BELL,"长明",
            List.of(new Task("守住长明灯塔",w.done(p,"tower"),"tower")),8,
            List.of(ItemStack.of(Material.GOLDEN_APPLE,3),ItemStack.of(Material.DIAMOND,2))));
        return List.copyOf(all);
    }
    public static Chapter current(Workshop w,Player p){
        var list=chapters(w,p);
        return list.stream().filter(ch->!ch.complete()).findFirst().orElse(null);
    }
    public static String gate(Workshop w,Player p,boolean heroic){
        if(!w.on("tower"))return "守塔暂未启用";
        var first=current(w,p);
        if(first!=null&&!first.id().equals("tower"))return first.title()+" · "+first.next().label();
        if(heroic&&!w.done(p,"tower"))return "先守住一次普通灯塔";
        if(heroic&&seals(w,p)<4)return "累计战胜四位首领";
        return "";
    }
    public static String claim(Workshop w,Player p,String id){
        if(p.getGameMode()!=org.bukkit.GameMode.SURVIVAL||!p.isOnline()||p.isDead()||!w.cfg.in(p.getWorld()))return "当前位置不可领取";
        var ch=chapters(w,p).stream().filter(c->c.id.equals(id)).findFirst().orElse(null);
        if(ch==null||!ch.available(p))return "本章未完成或已经领取";
        if(Backpack.trade(p,List.of(),ch.gifts)!=Backpack.Result.OK)return "背包空间不足，奖励已保留";
        p.getPersistentDataContainer().set(key("chapter_"+id),PersistentDataType.BYTE,(byte)1);
        return "已领取「"+ch.title+"」物资"+Guild.earn(w,p,ch.tickets);
    }
}
