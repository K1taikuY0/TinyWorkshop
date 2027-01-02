package cn.craftwork.guide;

import cn.craftwork.*;
import java.util.*;
import java.time.Clock;
import java.nio.file.Path;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import static cn.craftwork.Items.*;

/** Small fixed catalogue. Prices are re-read server side and only physical rewards require bag space. */
final class Market {
    static final int TRAIN=6;
    record Pack(String label,Material icon,int price,List<ItemStack> goods){
        String content(){return String.join("、",goods.stream().map(i->name(i.getType().name())+"×"+i.getAmount()).toList());}
    }
    static final List<Pack> STOCK=List.of(
        new Pack("洞穴补给",Material.TORCH,2,List.of(ItemStack.of(Material.TORCH,32),ItemStack.of(Material.BREAD,8))),
        new Pack("远行箭袋",Material.ARROW,2,List.of(ItemStack.of(Material.ARROW,32),ItemStack.of(Material.COOKED_BEEF,4))),
        new Pack("菜园种源",Material.SUNFLOWER,3,List.of(ItemStack.of(Material.SUNFLOWER,2),ItemStack.of(Material.GLOW_BERRIES,4),
            ItemStack.of(Material.KELP,2),ItemStack.of(Material.LILY_PAD,2),ItemStack.of(Material.BONE_MEAL,12))),
        new Pack("牧场用具",Material.NAME_TAG,5,List.of(ItemStack.of(Material.NAME_TAG),ItemStack.of(Material.LEAD,2))),
        new Pack("海岸遗迹",Material.PRISMARINE,4,List.of(ItemStack.of(Material.PRISMARINE),ItemStack.of(Material.KELP,3),ItemStack.of(Material.BELL))),
        new Pack("林地遗迹",Material.FLOWERING_AZALEA,4,List.of(ItemStack.of(Material.MOSS_BLOCK),ItemStack.of(Material.FLOWERING_AZALEA),
            ItemStack.of(Material.SWEET_BERRIES,3))),
        new Pack("守塔物资",Material.GOLDEN_APPLE,4,List.of(ItemStack.of(Material.GOLDEN_APPLE),ItemStack.of(Material.COOKED_BEEF,8))),
        new Pack("修补经验",Material.EXPERIENCE_BOTTLE,5,List.of(ItemStack.of(Material.EXPERIENCE_BOTTLE,12))));
    final Projects projects;
    private final Menus ui;
    private final Workshop w;
    Market(Workshop w,Menus ui,Path folder){
        this.w=w;this.ui=ui;projects=new Projects(w,folder.resolve("projects.yml"),Clock.system(Guild.ZONE));
    }
    String buy(Player p,Pack pack){
        if(!Guild.allowed(w,p)||!STOCK.contains(pack))return "请在生存模式兑换";
        if(Guild.balance(p)<pack.price)return "工坊券不足，进阶任务与委托都可获得";
        if(Backpack.trade(p,List.of(),pack.goods)!=Backpack.Result.OK)return "背包空间不足，未扣券";
        Guild.spend(w,p,pack.price);
        return "兑换成功 · "+pack.label+" · 余额 "+Guild.balance(p)+" 券";
    }
    String train(Player p,Guild.Skill skill,boolean learn){
        if(!Guild.allowed(w,p)||!w.on(skill.feature))return "专长暂不可用";
        var data=p.getPersistentDataContainer();
        if(!skill.owned(p)){
            if(!learn||!Guild.spend(w,p,TRAIN))return "需要 "+TRAIN+" 券";
            data.set(key("skill_"+skill.id),PersistentDataType.BYTE,(byte)1);
        }
        data.set(key("active_skill"),PersistentDataType.STRING,skill.id);
        return "当前专长 · "+skill.title;
    }
    void page(Player p){
        if(!w.on("market")){msg(p,"工坊集市未开启");return;}
        var s=ui.page(p,"工坊集市 · "+Guild.balance(p)+" 券",()->ui.tasks(p));
        s.head("完成章节、每日委托、每周共建或守塔首胜得券。","专长永久学会，一次启用一种，随时免费切换。");
        var state=projects.state();int goal=w.cfg.weeklyGoal();
        if(state==null)s.nav(4,Material.BARRIER,"project","共建暂停，请联系服主",null);
        else s.nav(4,Material.CAMPFIRE,"project",state.plan().title()+" "+Math.min(state.total(),goal)+"/"+goal,
            ()->project(p),"本周已交 "+state.own(p)+" 批","› 查看全服共建");
        s.nav(20,Material.EMERALD,"shop","兑换物资",()->shop(p));
        s.nav(22,Material.EXPERIENCE_BOTTLE,"skills","选择专长",()->skills(p));
        s.nav(24,Material.PAPER,"orders","今日委托",()->ui.orders(p));
        if(w.on("tower"))s.nav(31,Material.BELL,"tower","今日守塔",()->w.dispatch(p,"tower"));
        s.open(p);
    }
    void project(Player p){
        var state=projects.state();
        if(state==null||!w.on("market")){page(p);return;}
        int goal=w.cfg.weeklyGoal(),room=projects.room(state,p);
        var s=ui.page(p,"共建 · "+state.plan().title(),()->page(p)).columns(1);
        String progress="全服 "+Math.min(goal,state.total())+"/"+goal+" 批 · 你交了 "+state.own(p)+" 批";
        s.head(progress,state.plan().purpose()+"，任选一项。","每周一零时更新，前四批各 1 券。");
        int slot=19;
        if(room>0){
            if(state.total()>=goal)s.head("工程已完成，补交一批也能领奖。");
            for(var opt:state.plan().options()){
                int n=opt.cost(1).have(p);
                s.nav(slot++,opt.item(),"project_"+opt.item().name().toLowerCase(Locale.ROOT),opt.label()+"  ·  持有 "+n,
                    ()->parcel(p,state.week(),opt),"› 选择交付数量");
            }
        }
        boolean taken=state.taken(p),can=!taken&&state.total()>=goal&&state.own(p)>0;
        s.nav(31,Material.GOLD_NUGGET,"project_claim",taken?"已领本周奖励":can?"领取共建谢礼 · 6 券":"交过一批且全服达标可领 6 券",
            can?()->{msg(p,projects.claim(p,state.week()));project(p);}:null,progress);
        s.open(p);
    }
    void parcel(Player p,long week,Projects.Parcel opt){
        var current=projects.state();
        if(current==null||current.week()!=week||!current.plan().options().contains(opt)){project(p);return;}
        int n=opt.cost(1).have(p);
        int room=projects.room(current,p);
        var s=ui.page(p,"交付 · "+name(opt.item().name()),()->project(p)).columns(1);
        s.head("每批用 "+opt.amount()+" 份 · 背包有 "+n+" 份","只收普通材料，不动装备、副手及改名物品。");
        int max=Math.min(4,Math.min(room,n/opt.amount()));
        if(max==0)s.nav(22,opt.item(),"missing_stock",room==0?"已达标":"还缺 "+(opt.amount()-n)+" 份",null);
        for(int batch:new int[]{1,max}){
            if(batch<=0||batch>max)continue;
            s.nav(batch==1?20:24,opt.item(),"deliver_"+batch,"交 "+batch+" 批 · 共 "+opt.amount()*batch+" 份",
                ()->{msg(p,projects.contribute(p,week,opt,batch));project(p);});
            if(max==1)break;
        }
        s.open(p);
    }
    void shop(Player p){
        var s=ui.page(p,"物资 · "+Guild.balance(p)+" 券",()->page(p));
        s.head("选一份查看内容，再确认兑换。");
        int i=0;
        for(var pack:STOCK){
            s.nav(10+i%4*2+i/4*9,pack.icon,"pack_"+i,pack.label+" · "+pack.price+" 券",()->confirm(p,pack),pack.content());i++;
        }
        s.open(p);
    }
    void confirm(Player p,Pack pack){
        var s=ui.page(p,"兑换 · "+pack.label,()->shop(p)).columns(1);
        s.head(pack.content(),"余额 "+Guild.balance(p)+" 券，背包不足时保留工坊券。");
        s.nav(22,pack.icon,"redeem","确认花费 "+pack.price+" 券",()->{msg(p,buy(p,pack));shop(p);},pack.content());
        s.open(p);
    }
    void skills(Player p){
        var s=ui.page(p,"个人专长 · "+Guild.balance(p)+" 券",()->page(p)).columns(1);
        s.head("学会一种花 "+TRAIN+" 券，已学会的可随时切换。");
        int i=0;
        for(var skill:Guild.Skill.values()){
            if(!w.on(skill.feature))continue;
            boolean own=skill.owned(p),active=skill.active(w,p);
            s.head(skill.title+" · "+skill.description);
            s.nav(19+i++,skill.icon,"skill_"+skill.id,(active?"✓ 当前":own?"免费切换":"学习 · "+TRAIN+" 券")+"  "+skill.title,
                active?null:()->{msg(p,train(p,skill,!own));skills(p);},skill.description);
        }
        if(i==0)s.head("服主未开启相关玩法。");
        s.open(p);
    }
}
