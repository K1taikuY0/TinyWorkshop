package cn.craftwork.guide;

import cn.craftwork.*;
import cn.craftwork.guide.Paths.Step;
import cn.craftwork.rules.Breeding;
import java.util.*;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.inventory.*;
import org.bukkit.persistence.PersistentDataType;
import static cn.craftwork.Items.*;
import static net.kyori.adventure.text.format.NamedTextColor.*;

final class Menus {
    private final GuidePlugin guide;
    private final Workshop core;
    private final Paths paths;
    private final Orders jobs;
    Menus(GuidePlugin guide,Workshop core,Paths paths,Orders jobs){
        this.guide=guide;this.core=core;this.paths=paths;this.jobs=jobs;
    }
    Screen page(Player p,String title,Runnable back){
        var s=new Screen(guide,p,title);
        s.nav(45,Material.ARROW,"back","返回",back);
        s.nav(49,Material.COMPASS,"home","工坊首页",()->home(p));
        return s;
    }
    private void next(Player p,Screen s,int slot){
        var n=paths.next(p);
        if(n==null){
            if(paths.steps().isEmpty()){s.nav(slot,Material.CLOCK,"waiting","玩法暂未开放",null,"请联系服主确认模块设置");return;}
            s.nav(slot,Material.NETHER_STAR,"complete","本期目标已完成",()->awards(p),"› 查看里程碑奖励");return;
        }
        s.button(slot,n.icon(),"next","下一步 · "+n.title(),GOLD,()->step(p,n),
            n.first(),n.second(),"› 详细做法与追踪");
    }
    private void stationLink(Player p,Screen s,int slot){
        if(core.sites().isPresent())s.nav(slot,Material.CHEST,"stations","我的工位",()->stations(p,0),
            "坐标、库存、生产状态","› 查看工位与附近收货");
    }
    void home(Player p){
        int total=paths.completed(p);
        var s=new Screen(guide,p,"今天做什么  "+total+"/"+paths.steps().size());
        if(!paths.steps().isEmpty()&&!jobs.started(p))s.button(2,Material.BUNDLE,"starter","领取开局材料",GREEN,()->starter(p),
            "小麦、木棍、种子和耕作材料","› 查看材料 · 每人一次");
        else s.nav(2,Material.CRAFTING_TABLE,"recipes","工作台配方",()->recipes(p),"› 查看九宫格和缺料");
        next(p,s,4);
        s.button(6,Material.EMERALD,"orders","每日委托 · 剩 "+jobs.remaining(p)+" 份",GREEN,()->orders(p),
            "交材料换绿宝石 · 每日零点刷新","› 先看需求，再确认交货");
        int i=0;
        for(var lane:Paths.LANES){
            var list=paths.lane(lane.id());
            int slot=11+i++;
            if(list.isEmpty())continue;
            long n=list.stream().filter(step->paths.done(p,step)).count();
            String preview=list.stream().filter(step->!paths.done(p,step)).findFirst().map(Step::title).orElse("✓ 已完成");
            s.nav(slot,lane.icon(),"lane_"+lane.id(),lane.title()+"  "+n+"/"+list.size(),()->lane(p,lane.id()),preview,"› 查看这条路线");
        }
        s.nav(22,Material.CRAFTING_TABLE,"recipes","合成与缺料",()->recipes(p),"下方七格是快捷配方","› 点击物品看摆法");
        products(p,s,28,()->home(p));
        stationLink(p,s,37);
        if(core.on("helpers"))s.nav(38,Material.HOPPER,"collect","收取附近产出",()->collect(p,0),
            "只收自己 48 格内的小人","背包满了，余货保留在原处");
        if(core.on("farm"))s.nav(39,Material.WHEAT_SEEDS,"crops","杂交与料理",()->crops(p),"› 田里的作物 × 手上的材料");
        var prizes=Orders.PRIZES.stream().filter(a->a.need()<=total&&!a.taken(p)).count();
        s.button(40,Material.EXPERIENCE_BOTTLE,"awards","里程碑奖励"+(prizes>0?" · 可领 "+prizes+" 份":""),prizes>0?GREEN:GOLD,
            ()->awards(p),"完成任意路线的目标都算","› 查看奖励");
        if(core.on("boss"))s.nav(41,Material.CARVED_PUMPKIN,"boss","首领与战利品",()->bosses(p),"› 召唤、反击、首胜奖励");
        if(core.on("gates"))s.nav(42,Material.LODESTONE,"gates","界门与返程",()->gates(p),"› 站上界门选择路线");
        s.nav(43,Material.SPYGLASS,"help","玩法说明与反馈",()->help(p),"› 版本、基础操作与反馈方法");
        s.nav(49,Material.CLOCK,"refresh","刷新",()->home(p));
        s.open(p);
    }
    void lane(Player p,String id){
        var lane=Paths.LANES.stream().filter(l->l.id().equals(id)).findFirst().orElseThrow();
        var list=paths.lane(id);
        if(list.isEmpty()){msg(p,"这条路线暂未开放。");home(p);return;}
        var s=page(p,lane.title(),()->home(p));
        s.nav(4,lane.icon(),"lane_"+id,lane.title(),null,"可以自由选择目标，完成后自动记下","› 点下面的图标查看做法");
        int i=0;
        for(var goal:list){
            boolean done=paths.done(p,goal);
            s.button(20+i++,goal.icon(),"goal_"+goal.id(),(done?"✓ ":"")+goal.title(),done?GREEN:GOLD,()->step(p,goal),
                goal.first(),goal.second(),goal.reward(),"› 打开详情");
        }
        switch(id){
            case "farm" -> s.nav(31,Material.WHEAT_SEEDS,"crops","杂交与料理",()->crops(p));
            case "magic" -> s.nav(31,Material.CAMPFIRE,"ward","守夜灯阵 · 俯视摆法",()->ward(p));
            case "industry" -> s.nav(31,Material.IRON_BARS,"line","生产线 · 多方块摆法",()->line(p));
            case "adventure" -> {
                if(core.on("wild"))s.nav(31,Material.SPIDER_EYE,"wild","野外怪物图鉴",()->core.dispatch(p,"wild"),"› 观察弱点与掉落");
                if(core.on("gates"))s.nav(30,Material.LODESTONE,"gates","界门与返程",()->gates(p));
                if(core.on("boss"))s.nav(32,Material.DRAGON_HEAD,"boss","首领与战利品",()->bosses(p));
            }
            case "helpers" -> stationLink(p,s,31);
        }
        s.nav(47,Material.CRAFTING_TABLE,"recipes","查配方",()->recipes(p));
        s.nav(51,Material.EXPERIENCE_BOTTLE,"awards","里程碑",()->awards(p));
        s.open(p);
    }
    void step(Player p,Step g){
        if(g==null){home(p);return;}
        boolean done=paths.done(p,g);
        var s=page(p,g.title(),()->lane(p,g.lane()));
        s.button(4,g.icon(),"goal_"+g.id(),g.title(),done?GREEN:GOLD,null,done?"✓ 已完成":"行动后自动记录");
        s.nav(20,Material.CHEST,"prepare","1  准备",null,g.first());
        s.nav(22,Material.IRON_PICKAXE,"action","2  操作",null,g.second());
        s.nav(24,Material.GOLD_NUGGET,"result","3  结果",null,g.reward());
        if(!done)s.button(31,Material.COMPASS,"pin","设为下一步",GOLD,()->{
            p.getPersistentDataContainer().set(key("tracked_goal"),PersistentDataType.STRING,g.id());
            tip(p,"正在追踪 · "+g.title());home(p);
        },"首页会一直显示这个目标","完成后自动推荐新目标");
        else next(p,s,31);
        if(core.recipeOn(g.recipe()))s.nav(29,make(g.recipe()).getType(),"recipe_"+g.recipe(),"合成 "+name(g.recipe()),
            ()->recipe(p,g.recipe(),()->step(p,g)),"› 查看九宫格");
        switch(g.lane()){
            case "industry" -> s.nav(33,Material.IRON_BARS,"line","查看生产线",()->line(p));
            case "farm" -> {if(core.on("farm"))s.nav(33,Material.WHEAT_SEEDS,"crops","查杂交",()->crops(p));}
            case "helpers" -> stationLink(p,s,33);
            case "magic" -> s.nav(33,Material.CAMPFIRE,"ward","灯阵摆法",()->ward(p));
            case "adventure" -> {if(g.feature().equals("boss"))s.nav(33,Material.IRON_SWORD,"boss","首领攻略",()->bosses(p));}
        }
        s.open(p);
    }
    private Map<Material,Integer> needs(String id){
        var shape=core.cfg.recipes().get(id);
        var totals=new LinkedHashMap<Material,Integer>();
        shape.keys().forEach((k,v)->totals.merge(Material.valueOf(v),shape.count(k),Integer::sum));
        return totals;
    }
    private int count(Player p,Material m){
        int total=0;
        for(var i:p.getInventory().getStorageContents())if(plain(i,m))total+=i.getAmount();
        return total;
    }
    private String material(Player p,Material m,int need){
        int have=count(p,m);
        return (need>have?"缺 "+(need-have)+" · ":"✓ ")+name(m.name())+"  "+have+"/"+need;
    }
    private Material icon(String id){
        return switch(id){
            case "farmer"->Material.WOODEN_HOE;
            case "miner"->Material.STONE_PICKAXE;
            case "hammer"->Material.ANVIL;
            case "assembler"->Material.PISTON;
            case "stall"->Material.EMERALD;
            default->make(id).getType();
        };
    }
    private void products(Player p,Screen s,int start,Runnable back){
        int i=0;
        for(var id:core.cfg.recipes().keySet()){
            if(!core.recipeOn(id))continue;
            var notes=new ArrayList<String>();
            needs(id).forEach((m,n)->notes.add(material(p,m,n)));
            notes.add("› 查看九宫格");
            s.nav(start+i++,icon(id),"recipe_"+id,name(id),()->recipe(p,id,back),notes.toArray(String[]::new));
        }
    }
    void recipes(Player p){
        var s=page(p,"工作台配方",()->home(p));
        s.nav(4,Material.CRAFTING_TABLE,"recipes","点下面的物品看摆法",null,
            "材料显示 背包已有 / 需要","只统计普通材料，保留特殊物品");
        products(p,s,19,()->recipes(p));
        s.nav(31,Material.CLOCK,"refresh","刷新背包数量",()->recipes(p));
        stationLink(p,s,40);
        s.open(p);
    }
    private void recipe(Player p,String id,Runnable back){
        if(!core.recipeOn(id)){recipes(p);return;}
        var s=page(p,"工作台 · "+name(id),back);
        var r=core.cfg.recipes().get(id);
        var totals=needs(id);
        var rows=r.rows();
        int x0=(3-rows.getFirst().length())/2,y0=(3-rows.size())/2;
        for(int y=0;y<3;y++)for(int x=0;x<3;x++){
            int slot=10+y*9+x;
            char symbol=(y<y0||y-y0>=rows.size()||x<x0||x-x0>=rows.getFirst().length())?' ':rows.get(y-y0).charAt(x-x0);
            if(symbol==' '){s.button(slot,Material.GRAY_STAINED_GLASS_PANE,"blank","留空",GRAY,null);continue;}
            var m=Material.valueOf(r.keys().get(symbol));
            s.nav(slot,m,"ingredient_"+m.name().toLowerCase(Locale.ROOT),name(m.name())+" × 1",null,material(p,m,totals.get(m)));
        }
        s.nav(23,Material.CRAFTING_TABLE,"recipes","在工作台照左图摆放",null,"灰色格子留空 · 每格只放一份");
        var notes=new ArrayList<String>();
        totals.forEach((m,n)->notes.add(material(p,m,n)));
        notes.add("› 点击刷新材料");
        s.button(25,make(id).getType(),"recipe_"+id,name(id),GOLD,()->recipe(p,id,back),notes.toArray(String[]::new));
        s.nav(40,Material.CRAFTING_TABLE,"recipes","所有配方",()->recipes(p));
        s.open(p);
    }
    private void line(Player p){
        var s=page(p,"生产线 · 水平直线",()->lane(p,"industry"));
        var c=core.cfg;
        s.nav(4,Material.COAL,"steam","由同一人放置 · 同一高度",null,
            "下方中间三件紧贴，横竖方向都行","先单独用锤做出主轴","每份煤或木炭提供 "+c.coal()+" 次蒸汽");
        s.nav(20,Material.ANVIL,"recipe_hammer","① 蒸汽锤",()->recipe(p,"hammer",()->line(p)),
            "放入燃料和"+inputs(c.processing().hammer()),"产出主轴后，移走锤内多余材料","› 查看合成");
        s.nav(21,Material.IRON_BARS,"shaft","② 机械主轴",null,"蒸汽锤产出 · 放在两台机器之间");
        s.nav(22,Material.PISTON,"recipe_assembler","③ 装配机",()->recipe(p,"assembler",()->line(p)),
            "放入"+inputs(c.processing().assembler()),"每 "+c.cycle()+" 秒装配一盏铜矿灯","› 查看合成");
        s.nav(23,Material.REDSTONE_BLOCK,"stock","④ 可选 · 红石块",null,
            "先拿铜矿灯右键装配机，再贴红石块","补到 "+c.stock()+" 盏时自动停产");
        stationLink(p,s,40);s.open(p);
    }
    void ward(Player p){
        var s=page(p,"守夜灯阵 · 俯视",()->lane(p,"magic"));
        for(int slot:new int[]{4,20,24,40})s.nav(slot,Material.LANTERN,"mark","灯笼",null,
            "与营火同一高度，中间留一格","四盏都要用微光杖标记");
        for(int slot:new int[]{13,21,23,31})s.button(slot,Material.GRAY_STAINED_GLASS_PANE,"blank","间隔一格",GRAY,null);
        s.button(22,Material.CAMPFIRE,"ward","点燃的营火",GOLD,null,"拿微光杖右键营火","八格内队友获得夜视和恢复");
        s.nav(47,Material.BLAZE_ROD,"recipe_wand","查看微光杖配方",()->recipe(p,"wand",()->ward(p)));s.open(p);
    }
    void crops(Player p){
        var s=page(p,"杂交与料理",()->lane(p,"farm"));
        s.nav(4,Material.WHEAT_SEEDS,"crops","先看田里，再看手里",null,
            "主手拿材料，潜行右键成熟作物","种在耕地，成熟后空手右键","收成右键空炼药锅做料理");
        int index=0;
        for(var cross:core.cfg.breeding().routes()){
            String kind=cross.result();
            boolean got=p.getPersistentDataContainer().has(key("grown_"+kind));
            int i=index++;
            s.button(11+i%3*2+i/3*18,produce(kind,1).getType(),"crop_"+kind,(got?"✓ ":"")+name(kind),got?GREEN:GOLD,
                ()->cross(p,cross),"田里 · "+name(cross.field()),"手上 · "+name(cross.hand()),
                "料理 · "+name("meal_"+kind),effect(kind),"› 查看步骤与亲本");
        }
        s.nav(40,Material.BONE_MEAL,"traits","同品种改良",null,"用同品种种子给成熟植株授粉","特性有丰产、速生、巨大，最多保留两项");
        s.open(p);
    }
    private void parent(Player p,Screen s,int slot,String kind,String title){
        var parent=core.cfg.breeding().routes().stream().filter(r->r.result().equals(kind)).findFirst();
        var icon=Breeding.CROPS.contains(kind)?produce(kind,1).getType():Material.valueOf(kind);
        s.nav(slot,icon,"parent_"+kind.toLowerCase(Locale.ROOT),title+name(kind),
            parent.isPresent()?()->cross(p,parent.orElseThrow()):null,parent.isPresent()?"› 查看来源":"原版材料");
    }
    private void cross(Player p,Breeding.Cross r){
        var s=page(p,"培育 · "+name(r.result()),()->crops(p));
        parent(p,s,19,r.field(),"田里 · 成熟");parent(p,s,21,r.hand(),"主手 · ");
        s.nav(20,Material.SUNFLOWER,"pollinate","潜行右键田里的作物",null,"交换顺序可能改变结果");
        s.nav(23,Material.WHEAT_SEEDS,"seed_"+r.result(),name(r.result())+"种子",null,"种在耕地 · 成熟后空手右键");
        s.nav(25,Material.BREAD,"meal_"+r.result(),name("meal_"+r.result()),null,
            "收成右键空炼药锅",effect(r.result()));
        s.open(p);
    }
    void stations(Player p,int requested){
        var view=core.sites().orElse(null);
        if(view==null){msg(p,"工位插件尚未开启。");home(p);return;}
        var list=view.entries(p);
        int pages=Math.max(1,(list.size()+27)/28),page=Math.max(0,Math.min(pages-1,requested));
        var s=page(p,"我的工位  "+(page+1)+"/"+pages,()->home(p));
        s.nav(4,Material.CLOCK,"refresh","刷新 · "+list.size()+" 处",()->stations(p,page),"拿指南针对着工位右键，打开现场操作");
        if(list.isEmpty())s.nav(22,Material.BARREL,"empty","还没有放下工位",()->recipes(p),"› 查看工作台配方");
        for(int i=0;i<28&&page*28+i<list.size();i++){
            var entry=list.get(page*28+i);
            s.nav(10+i/7*9+i%7,entry.icon(),"station_"+entry.icon().name().toLowerCase(Locale.ROOT),entry.title(),
                ()->stations(p,page),entry.position(),entry.state(),entry.hint(),"› 刷新状态");
        }
        if(page>0)s.nav(46,Material.ARROW,"prev","上一页",()->stations(p,page-1));
        if(page+1<pages)s.nav(52,Material.ARROW,"next_page","下一页",()->stations(p,page+1));
        if(core.on("helpers"))s.nav(48,Material.HOPPER,"collect","附近一键收货",()->collect(p,page),"范围 48 格 · 仅自己的小人","放不下的货物留在原处");
        if(core.on("industry"))s.nav(50,Material.IRON_BARS,"line","生产线摆法",()->line(p));
        s.open(p);
    }
    void collect(Player p,int page){
        int n=core.sites().map(v->v.collect(p)).orElse(0);
        msg(p,n>0?"已收取 "+n+" 份产出，余货留在小人仓库。":"没有收到货物。请检查距离、库存和背包。");
        stations(p,page);
    }
    void starter(Player p){
        var s=page(p,"开局材料 · 每人一次",()->home(p));int i=0;
        for(var item:Orders.starter())s.nav(19+i++,item.getType(),"starter_"+item.getType().name().toLowerCase(Locale.ROOT),
            name(item.getType().name())+" × "+item.getAmount(),null);
        if(!jobs.started(p))s.button(31,Material.LIME_DYE,"confirm","确认领取",GREEN,()->{
            if(jobs.start(p))home(p);else starter(p);
        },"生存模式 · 最多需要七个空格","空间不足时可以稍后再领");
        else s.nav(31,Material.COMPASS,"complete","✓ 已领取 · 看下一步",()->step(p,paths.next(p)));
        s.open(p);
    }
    void orders(Player p){
        var s=page(p,"每日委托",()->home(p));
        s.nav(4,Material.CLOCK,"orders","每天 00:00 更新 · 北京时间",null,
            "每人独立结算，生存模式可交付","只收主背包及快捷栏里的指定物品","› 点击查看，确认后才交货");
        for(var o:jobs.today()){
            boolean done=o.delivered(p);
            int missing=o.amount()-o.have(p);
            s.button(20+o.slot()*2,o.icon(),"order_"+o.slot(),o.title(),done?GRAY:missing>0?GOLD:GREEN,
                done?null:()->check(p,o),
                done?"✓ 今日已交付":missing>0?"缺 "+missing+" 份":"✓ 材料已齐",
                "报酬 · 绿宝石 × "+o.pay(),done?null:"› 查看交付明细");
        }
        if(core.on("farm"))s.nav(31,Material.WHEAT_SEEDS,"crops","查杂交",()->crops(p));
        s.open(p);
    }
    private void check(Player p,Orders.Order order){
        var s=page(p,"确认交付",()->orders(p));
        s.nav(20,order.icon(),"order_"+order.slot(),"交出 · "+order.title(),null,
            "背包数量 "+order.have(p),order.crop().isEmpty()?"只收普通原料":"只收原始收成");
        s.nav(24,Material.EMERALD,"orders","获得 · 绿宝石 × "+order.pay(),null,"收不下时不会扣料");
        s.nav(30,Material.RED_DYE,"cancel","取消",()->orders(p));
        s.button(32,Material.LIME_DYE,"confirm","确认交货",GREEN,()->{jobs.submit(p,order);orders(p);},
            "仅当日有效 · 每单一次");
        s.open(p);
    }
    void awards(Player p){
        int n=paths.completed(p);
        var s=page(p,"里程碑 · 已完成 "+n+" 项",()->home(p));
        int i=0;
        for(var a:Orders.PRIZES){
            if(a.need()>paths.steps().size())continue;
            boolean got=a.taken(p),ok=n>=a.need()&&!got;
            s.button(20+i++,a.material(),"prize_"+a.need(),a.title()+" × "+a.count(),got?GRAY:ok?GREEN:GOLD,
                ok?()->{jobs.award(p,a);awards(p);}:null,
                "累计完成 "+a.need()+" 项目标",got?"✓ 已领取":ok?"› 点击领取":"还差 "+(a.need()-n)+" 项");
        }
        next(p,s,31);s.open(p);
    }
    void bosses(Player p){
        var s=page(p,"首领与战利品",()->lane(p,"adventure"));
        s.nav(4,Material.IRON_SWORD,"boss","平地留出五格空地",null,
            "潜行右键召唤 · 朋友出手即可加入","每场 "+core.cfg.timeout()+" 秒 · 参战者各自结算","› 点头像追踪挑战");
        if(core.on("wild"))s.nav(40,Material.SPIDER_EYE,"wild","野外怪物图鉴",()->core.dispatch(p,"wild"));
        if(p.getPersistentDataContainer().has(TROPHY))
            s.nav(38,Material.CARVED_PUMPKIN,"take_crown","取下瓜王冠",()->{p.closeInventory();core.dispatch(p,"crown","crown");});
        int slot=20;
        for(var goal:paths.lane("adventure")){
            if(!goal.feature().equals("boss"))continue;
            var reward=switch(goal.id()){
                case "pumpkin"->"crown";
                case "forge_boss"->"ember";
                default->"shell";
            };
            s.button(slot,goal.icon(),"goal_"+goal.id(),goal.title(),GOLD,()->step(p,goal),
                goal.first(),goal.second(),paths.done(p,goal)?"✓ 已首胜":goal.reward());
            s.nav(slot+9,make(reward).getType(),"reward_"+reward,"首胜 · "+name(reward),null,
                switch(reward){
                    case "crown"->"潜行右键佩戴 · /wf crown 取下";
                    case "ember"->"右键给八格内队友急迫";
                    default->"右键给八格内队友水下呼吸与夜视";
                });
            slot+=2;
        }
        s.open(p);
    }
    void gates(Player p){
        var s=page(p,"界门与返程",()->home(p));
        s.nav(4,Material.LODESTONE,"gates","铜块上放磁石",null,
            "站在磁石上，选择已开放的落点","落点需由服主设置 · 返程前不能再次出发");
        var routes=List.of("sea","forest","sky");
        for(int i=0;i<3;i++){
            String route=routes.get(i);
            s.nav(20+i*2,List.of(Material.KELP,Material.OAK_SAPLING,Material.FEATHER).get(i),
                "gate_"+route,List.of("落钟海","迟影林","浮铁群岛").get(i),
                ()->{p.closeInventory();core.dispatch(p,"go","go",route);},"› 检查落点并传送");
        }
        s.nav(31,Material.RECOVERY_COMPASS,"return","返回出发地",()->{p.closeInventory();core.dispatch(p,"back","back");});
        s.open(p);
    }
    private void help(Player p){
        var s=page(p,"操作与反馈",()->home(p));
        s.nav(20,Material.COMPASS,"home","指南针",()->home(p),"主手右键打开 · /wf 直达","找不到时输入 /wf compass");
        s.nav(22,Material.BARREL,"stations","现场操作",()->home(p),"手持指南针对着目标右键",
            "工位 · 收货、升级、换种、收回","农田与空锅 · 查亲本、做料理","小猪 · 查看特长与配对方式",
            "灯阵与召唤台 · 检查结构、查打法");
        s.nav(24,Material.SPYGLASS,"help","轻工坊 "+core.getPluginMeta().getVersion(),null,
            "反馈时附上面板截图、手中物品","说明刚才点了什么、实际发生了什么","可用 /wf status 查看启用的插件");
        s.open(p);
    }
}
