package cn.craftwork.guide;

import cn.craftwork.*;
import java.util.List;
import org.bukkit.*;
import org.bukkit.entity.Player;
import static cn.craftwork.Items.*;
import static net.kyori.adventure.text.format.NamedTextColor.*;

/** Two optional production routes converge on the same cabinet and progression bonuses. */
final class CampPages {
    private final Workshop core;
    private final Menus menus;
    CampPages(Workshop core,Menus menus){this.core=core;this.menus=menus;}
    private String mark(boolean met){return met?"✓ ":"○ ";}
    void progress(Player p){
        var s=menus.page(p,"营地扩建",()->menus.lane(p,"helpers"));
        int cap=core.cfg.limit()+core.cfg.campBonus();
        int placed=Camp.slots(core,p);
        s.head("可放置小人  "+placed+" / "+cap+"  ·  基础 "+core.cfg.limit()+" 个",
            core.cfg.campBonus()==0?"本服未开放额外名额。":"每组两项都完成就自动增加 1 个名额。顺序不限。");
        s.button(11,Material.WHEAT,"settled",mark(Camp.settled(core,p))+"安家",Camp.settled(core,p)?GREEN:GOLD,null,
            mark(core.done(p,"depot_delivery"))+"补给柜收到小人产物",mark(Camp.growing(core,p))+"收获新品种或钓到鱼");
        s.button(15,Material.IRON_SWORD,"journey",mark(Camp.expedition(core,p))+"远行",Camp.expedition(core,p)?GREEN:GOLD,null,
            mark(Camp.processing(core,p))+"装配机连柜出货或萤火灶烤熟食物",mark(Camp.champion(core,p))+"击败任一首领");
        s.nav(20,Material.BARREL,"depot","制作补给柜",()->depot(p));
        if(core.on("farm"))s.nav(24,Material.FISHING_ROD,"fish","钓鱼与水产",()->fishing(p));
        if(core.on("industry"))s.nav(29,Material.PISTON,"supply_line","工业 · 连柜加工",()->line(p));
        if(core.on("magic"))s.nav(31,Material.CAMPFIRE,"stove_guide","魔法 · 萤火灶",()->stove(p));
        if(core.on("boss"))s.nav(33,Material.IRON_SWORD,"boss","首领与战利品",()->menus.bosses(p));
        s.open(p);
    }
    void depot(Player p){
        var s=menus.page(p,"补给柜",()->menus.lane(p,"helpers"));
        var barrel=Backpack.vanilla(Material.BARREL,1);
        s.head("普通木桶 "+barrel.have(p)+" / 1  ·  任选一件组件",
            "放在小人八格内自动收货，不占小人名额。",
            "空手打开。拿指南针右键补给、收纳或调整预留。");
        for(var style:List.of(Helpers.Style.GEAR,Helpers.Style.RUNE)){
            if(!style.open(core))continue;
            var part=Backpack.tagged(style.part,1);
            boolean owned=part.have(p)>0,can=owned&&barrel.have(p)>0;
            String label=!owned?"查做法":can?"制作":"缺木桶";
            s.button(style==Helpers.Style.GEAR?20:24,make(style.part).getType(),"depot_"+style.part,
                style.cost()+" · "+label,can?GREEN:GOLD,()->{
                    if(!owned){if(style==Helpers.Style.GEAR)menus.line(p);else menus.sigil(p);return;}
                    if(!core.on("supply")||!style.open(core)||!core.cfg.in(p.getWorld())||
                        p.getGameMode()!=GameMode.SURVIVAL){msg(p,"请在启用补给的世界以生存模式制作。");return;}
                    var result=Backpack.trade(p,List.of(barrel,part),List.of(make("depot")));
                    switch(result){
                        case OK->{msg(p,"获得补给柜。放在小人八格内，用指南针管理。");p.closeInventory();}
                        case NEED->{msg(p,"还需要普通木桶和"+style.cost()+"各 1 份。");depot(p);}
                        case SPACE->msg(p,"请留出一格，材料已保留。");
                    }
                },"木桶 × 1  +  "+style.cost()+" × 1","两种配方产出的柜子完全相同");
        }
        if(core.on("industry"))s.nav(29,Material.PISTON,"supply_line","工业 · 接装配机",()->line(p));
        if(core.on("magic"))s.nav(33,Material.CAMPFIRE,"stove_guide","魔法 · 萤火灶",()->stove(p));
        if(core.on("helpers"))s.nav(31,Material.OAK_SIGN,"camp","营地扩建",()->progress(p));
        s.nav(40,Material.BUNDLE,"kits","三种出行方案",()->kits(p));
        s.open(p);
    }
    private void kits(Player p){
        var s=menus.page(p,"出行补给",()->depot(p));
        s.head("指南针右键自己的补给柜，直接选方案。",
            "点击方案查看需要的小人。每套另补到 8 份食物。");
        int i=0;
        for(var kit:Supplies.Kit.values())
            s.nav(20+2*i++,kit.supply.icon,"kit_"+kit.supply.key(),kit.title(),()->example(p,kit),
                kit==Supplies.Kit.FLY?"飞行时间 1，无烟火之星":"普通原版物品");
        s.nav(31,Material.BREAD,"rations","食物",null,"面包、熟鳕鱼、熟鲑鱼、四种熟肉、烤马铃薯");
        s.nav(40,Material.CHEST,"tidy","存入同类材料",null,
            "只存柜里已有的普通可堆叠物品","跳过快捷栏、副手、装备和改名物品");
        s.open(p);
    }
    private void example(Player p,Supplies.Kit kit){
        var s=menus.page(p,kit.title(),()->kits(p));
        var materials=switch(kit){
            case MINE->List.of(Material.BAMBOO,Material.COAL);
            case HUNT->List.of(Material.ARROW);
            case FLY->List.of(Material.SUGAR_CANE,Material.GUNPOWDER);
        };
        s.head("把小人放到补给柜八格内，点下方材料直接查看做法。",
            switch(kit){
                case MINE->"2 根竹子做 1 根木棍。木棍配煤炭做 4 根火把。";
                case HUNT->"箭小人直接出货。拿已有的普通箭放进柜子也行。";
                case FLY->"3 根甘蔗做 3 张纸。纸配火药做 3 枚普通火箭。";
            },kit==Supplies.Kit.HUNT?"不需要机器，带上弓就可以出发。":"用工作台就能做。自动生产时可让两台装配机共用一柜。");
        int i=0;
        if(core.on("helpers"))for(var material:materials){
            var job=Helpers.byMaterial(material);
            s.nav(20+2*i++,material,"make_"+job.product(),job.title(),()->menus.desk.detail(p,job));
        }
        if(core.on("helpers"))s.nav(24,Material.WHEAT,"make_wheat","小麦小人 · 面包",()->menus.desk.detail(p,Helpers.job("farmer")));
        if(core.on("industry"))s.nav(29,Material.PISTON,"supply_line","共用补给柜",()->line(p));
        if(core.on("magic"))s.nav(33,Material.CAMPFIRE,"stove_guide","自动烤熟食",()->stove(p));
        s.nav(31,Material.BARREL,"depot","制作补给柜",()->depot(p));
        s.open(p);
    }
    void line(Player p){
        var s=menus.page(p,"连柜生产 · 俯视",()->menus.lane(p,"industry")).grid();
        s.nav(4,Material.COMPASS,"line_hint","同高排成直线，柜子距装配机八格内",null,
            "指南针右键装配机，点接入补给柜","连接后成品和原料都在柜里，机内原物不动");
        s.nav(20,Material.PISTON,"assembler","装配机 · 选纸",null,"每 3 根甘蔗制 3 张纸");
        s.nav(21,Material.IRON_BARS,"shaft","机械主轴",null,"连接锤和装配机");
        s.nav(22,Material.ANVIL,"hammer","蒸汽锤",null,"放煤炭或木炭供汽，可同时带两台装配机");
        s.nav(23,Material.IRON_BARS,"shaft","第二根主轴 · 可选",null,"只接一台装配机时不用放");
        s.nav(24,Material.PISTON,"assembler","第二台装配机 · 可选",null,"选烟花火箭，接入同一柜子");
        s.nav(31,Material.BARREL,"depot","共用补给柜 · 做法",()->depot(p),"两台装配机可连同一柜，纸和火药自动做成火箭");
        s.nav(38,Material.CRAFTING_TABLE,"line","基础生产线",()->menus.line(p));
        s.nav(42,Material.FIREWORK_ROCKET,"products","选择产品",()->menus.products(p));
        s.open(p);
    }
    void stove(Player p){
        var s=menus.page(p,"萤火灶 · 正面",()->menus.lane(p,"magic")).grid();
        s.nav(4,Material.COMPASS,"stove_hint","指南针点柜子 → 开启萤火灶",null,
            "生鱼、肉、马铃薯放进柜中","缺灯或熄火自动暂停，修复后继续");
        s.nav(13,Material.LANTERN,"mark","灯笼放在柜子顶上",null,"用微光杖右键灯笼留下标记");
        s.nav(22,Material.BARREL,"depot","补给柜 · 做法",()->depot(p),"每 "+core.cfg.cycle()+" 秒烤一份，每种最多备 16 份");
        s.nav(23,Material.CAMPFIRE,"fire","点燃的营火",null,"与柜子同一高度，任意一侧紧挨即可");
        s.nav(38,Material.BLAZE_ROD,"recipe_wand","微光杖配方",()->menus.recipe(p,"wand",()->stove(p)));
        s.nav(42,Material.COOKED_COD,"dishes","查看七种食材",()->dishes(p));
        s.open(p);
    }
    private void dishes(Player p){
        var s=menus.page(p,"萤火灶食谱",()->stove(p)).head("每批烤一份，按顺序轮换。只用普通食材。");
        int i=0;
        for(var dish:Supplies.DISHES)
            s.nav(19+i++,dish.cooked(),"dish_"+dish.cooked().name().toLowerCase(java.util.Locale.ROOT),
                name(dish.raw().name())+" → "+name(dish.cooked().name()),null);
        s.open(p);
    }
    void fishing(Player p){
        var s=menus.page(p,"钓鱼与水产",()->menus.lane(p,"farm"));
        s.head("浮标下沉时收竿。钓到四种鱼中的任一种就完成目标。",
            "8 条同种鱼配一根木棍，可以做好第一名水产小人。");
        s.nav(13,Material.FISHING_ROD,"catch",mark(core.done(p,"fishing"))+"钓起一条鱼",null,
            "生鳕鱼、生鲑鱼、热带鱼、河豚均可");
        s.nav(29,Material.FISHING_ROD,"tide_rod","改装潮声钓竿",()->rod(p));
        s.nav(33,Material.COOKED_COD,"field_meals","远行料理",()->meals(p));
        if(core.on("helpers"))s.nav(20,Material.COD,"family_water","制作水产小人",()->menus.desk.family(p,Helpers.Family.WATER));
        if(core.on("supply")&&core.on("magic"))s.nav(24,Material.CAMPFIRE,"stove_guide","萤火灶烤鱼",()->stove(p));
        s.open(p);
    }
    private void rod(Player p){
        var s=menus.page(p,"潮声钓竿",()->fishing(p));
        var rod=p.getInventory().getItemInOffHand().clone();
        s.head("副手放原版钓鱼竿，保留原名、耐久和附魔。",Angling.EFFECT);
        s.nav(13,Material.COD,"rod_cost","改装消耗",null,Angling.COST);
        boolean can=rod.getType()==Material.FISHING_ROD&&!Angling.fitted(rod)&&id(rod).isEmpty();
        s.nav(22,Material.FISHING_ROD,"fit_rod",can?"确认改装":Angling.fitted(rod)?"已改装":"请在副手放钓竿",can?()->{
            if(Angling.install(core,p,rod))p.closeInventory();else rod(p);
        }:null,"消耗 "+Angling.COST);
        s.open(p);
    }
    void meals(Player p){
        var s=menus.page(p,"远行料理",()->menus.food(p));
        s.head("拿指南针点空炼药锅，再点远行料理。","每种食材各一份。用熔炉或营火烤熟鱼和肉即可。");
        int i=0;
        for(var meal:FieldMeal.values())
            s.nav(20+2*i++,meal.side,meal.key(),meal.title,null,meal.recipe(),meal.hint);
        s.nav(31,Material.WHEAT_SEEDS,"crops","查看食材来源",()->menus.crops(p));
        s.open(p);
    }

}
