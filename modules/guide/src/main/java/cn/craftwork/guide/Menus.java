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
    final HelperDesk desk;
    final CampPages camp;
    final JourneyPages journey;
    Menus(GuidePlugin guide,Workshop core,Paths paths,Orders jobs){
        this.guide=guide;this.core=core;this.paths=paths;this.jobs=jobs;this.desk=new HelperDesk(core,this);this.camp=new CampPages(core,this);
        journey=new JourneyPages(core,this,paths);
    }
    Screen page(Player p,String title,Runnable back){
        var s=new Screen(guide,p,title);
        s.nav(45,Material.ARROW,"back","上一级",back);
        s.nav(49,Material.COMPASS,"home","工坊首页",()->home(p));
        return s;
    }
    private void next(Player p,Screen s,int slot){
        var n=paths.next(p);
        if(journey.towerNext(p)){
            s.button(slot,Material.BELL,"tower","下一步 · 守住灯塔",GOLD,()->core.dispatch(p,"tower"),"先领讨伐奖励，再按图搭建");return;
        }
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
        String route=paths.route(p);
        String badge=route.isEmpty()?"已完成 "+total+" 项":(route.equals("industry")?"工业优先":"魔法优先");
        var s=new Screen(guide,p,"轻工坊  ·  "+badge).columns(2);
        var n=paths.next(p);
        boolean starter=!jobs.started(p)&&!paths.steps().isEmpty()&&route.isEmpty()&&
            !p.getPersistentDataContainer().has(key("tracked_goal"));
        if(starter){
            s.head("初次来到工坊？先领材料，再选一个小人。","拿指南针对准工位、农田或空锅，可直接操作。");
            s.button(4,Material.BUNDLE,"starter","领取开局材料",GREEN,()->starter(p),"每人一次 · 点击查看内容");
        }else{
            var chapters=Journey.chapters(core,p);
            if(!chapters.isEmpty()&&!p.getPersistentDataContainer().has(key("tracked_goal"))){
                s.head(journey.line(p),journey.towerNext(p)?"领讨伐奖励，按图放钟和四盏灯。":n==null?"查看任务面板，领取奖励或参与共建。":"下一步 · "+n.title()+"　"+n.first());
            }else if(n!=null)s.head("下一步 · "+n.title(),n.first()+"，"+n.second());
            else s.head(paths.steps().isEmpty()?"当前没有启用玩法":"所选路线已完成，可以自由探索。");
            long awards=Orders.PRIZES.stream().filter(a->a.need()<=total&&!a.taken(p)).count();
            awards+=chapters.stream().filter(c->c.available(p)).count();
            String label=awards==0?"任务 · 主线与委托":"任务 · 可领奖 "+awards+" 份";
            s.button(4,Material.COMPASS,"tasks",label,GOLD,()->tasks(p),n==null?"每日委托与奖励":"下一步 · "+n.title());
        }
        String[] tips={"制作 · 收货","种田 · 做饭","机器 · 工具","灯阵 · 装备","怪物 · 首领"};
        int i=0;
        for(var lane:Paths.LANES){
            boolean extra=lane.id().equals("adventure")&&(core.on("wild")||core.on("gates"));
            int slot=20+i;String hint=tips[i++];
            if(paths.lane(lane.id()).isEmpty()&&!extra)continue;
            s.nav(slot,lane.icon(),"lane_"+lane.id(),lane.title()+"  "+hint,()->lane(p,lane.id()),"› "+hint);
        }
        s.open(p);
    }
    void tasks(Player p){
        var s=page(p,"任务与委托",()->home(p));
        var n=paths.next(p);
        s.head(journey.towerNext(p)?"守塔已开放":n==null?"当前路线已全部完成":"推荐 · "+n.title(),
            journey.towerNext(p)?"领讨伐奖励，拿指南针点钟开战。":n==null?"试试收集其他种类的小人。":n.first()+"，"+n.second());
        if(!jobs.started(p)&&!paths.steps().isEmpty())s.nav(4,Material.BUNDLE,"starter","领取开局材料",()->starter(p));
        var chapters=Journey.chapters(core,p);
        long gifts=chapters.stream().filter(c->c.available(p)).count();
        if(!chapters.isEmpty())s.button(10,Material.MAP,"journey",gifts>0?"旅程 · 可领 "+gifts+" 份":"旅程 · 长明灯塔",GOLD,()->journey.show(p),journey.line(p));
        if(core.on("market"))s.nav(12,Material.EMERALD,"market","集市 · "+Guild.balance(p)+" 券",()->core.dispatch(p,"market"),"每周共建 · 补给 · 个人专长");
        next(p,s,20);
        s.nav(22,Material.EMERALD,"orders","每日委托 · "+jobs.remaining(p)+" 单",()->orders(p));
        s.nav(24,Material.EXPERIENCE_BOTTLE,"awards","里程碑奖励",()->awards(p));
        s.nav(30,Material.CRAFTING_TABLE,"recipes","工作台配方",()->recipes(p));
        s.nav(31,Material.CHEST,"pack","背包压块",()->pack(p));
        if(core.on("supply")&&core.on("helpers"))s.nav(38,Material.CAMPFIRE,"camp","营地扩建 · "+Camp.slots(core,p)+" 个",()->camp.progress(p));
        s.nav(32,Material.SPYGLASS,"help","操作与反馈",()->help(p));
        s.open(p);
    }
    void lane(Player p,String id){
        var lane=Paths.LANES.stream().filter(l->l.id().equals(id)).findFirst().orElseThrow();
        var list=paths.lane(id);
        if(list.isEmpty()&&!(id.equals("adventure")&&(core.on("wild")||core.on("gates")))){msg(p,"这条路线暂未开放。");home(p);return;}
        var s=page(p,lane.title(),()->home(p));
        var todo=list.stream().filter(g->!paths.done(p,g)).findFirst().orElse(null);
        if(todo!=null)s.head("下一步 · "+todo.title(),todo.first()+"，"+todo.second());
        else s.head("可以自由选择操作。");
        switch(id){
            case "helpers"->{
                if(core.on("helpers")){
                    s.nav(19,Material.BARREL,"minions","制作小人 · "+Helpers.all().size()+" 种",()->desk.catalog(p));
                    s.nav(21,Material.HOPPER,"collect","一键收货 · 48 格",()->collect(p,0));
                }
                stationLink(p,s,23);
                s.nav(25,Material.CHEST,"pack","背包压块",()->pack(p));
                if(core.on("supply")){
                    s.nav(29,Material.BARREL,"depot","补给柜 · 制作",()->camp.depot(p));
                    if(core.on("helpers"))s.nav(33,Material.CAMPFIRE,"camp","营地扩建",()->camp.progress(p));
                }
                if(core.on("trade"))s.nav(31,Material.EMERALD,"recipe_stall","小摊与交易",()->step(p,paths.byId("trade")));
            }
            case "farm"->{
                if(core.on("farm")){
                    s.nav(19,Material.SUNFLOWER,"crops","杂交 · 六种收成",()->crops(p));
                    s.nav(21,Material.CAULDRON,"cook","料理与效果",()->food(p));
                    s.nav(29,Material.FISHING_ROD,"fish","钓鱼与水产",()->camp.fishing(p));
                    s.nav(33,Material.GOLDEN_HOE,"reaper","垄作锄 · 九格收割",()->armory(p));
                    s.nav(23,Material.IRON_HOE,"hoe","原版作物补种",()->replant(p));
                }
                if(core.on("animals"))s.nav(25,Material.CARROT,"pasture","牧场 · 四种动物",()->ranch(p));
            }
            case "industry"->{
                s.nav(19,Material.IRON_BARS,"line","生产线摆法",()->line(p));
                s.nav(21,Material.CRAFTING_TABLE,"recipes","工业配方",()->industrialRecipes(p));
                s.nav(23,Material.IRON_PICKAXE,"gear","机械工具",()->equipment(p,false));
                stationLink(p,s,25);
                s.nav(33,Material.DAYLIGHT_DETECTOR,"solar","日光发电",()->solar(p));
                if(core.on("supply"))s.nav(29,Material.BARREL,"supply_line","接入补给柜",()->camp.line(p));
            }
            case "magic"->{
                s.nav(19,Material.BLAZE_ROD,"recipe_wand","微光杖配方",()->recipe(p,"wand",()->lane(p,"magic")));
                s.nav(21,Material.AMETHYST_SHARD,"sigil","制作微光印记",()->sigil(p));
                s.nav(23,Material.CAMPFIRE,"ward","守夜灯阵摆法",()->ward(p));
                s.nav(25,Material.IRON_HELMET,"magic_gear","微光装备",()->equipment(p,true));
                if(core.on("supply"))s.nav(33,Material.CAMPFIRE,"stove_guide","萤火灶摆法",()->camp.stove(p));
                if(core.done(p,"ward"))s.nav(29,Material.CRAFTING_TABLE,"portable","已解锁随身工作台",null,
                    "生存模式，微光杖潜行右键空气。");
            }
            case "adventure"->{
                if(core.on("mining"))s.nav(19,Material.IRON_PICKAXE,"prospect","寻脉镐",()->step(p,paths.byId("prospect")));
                if(core.on("wild"))s.nav(21,Material.SPIDER_EYE,"wild","野外怪物",()->core.dispatch(p,"wild"));
                if(core.on("boss"))s.nav(23,Material.CARVED_PUMPKIN,"boss","首领与战利品",()->bosses(p));
                if(core.on("tower")||core.on("wild"))s.nav(33,Material.ANVIL,"armory","远征装备",()->armory(p));
                if(core.on("tower"))s.nav(29,Material.BELL,"tower","灯塔 · 组队守卫",()->core.dispatch(p,"tower"));
                if(core.on("gates"))s.nav(25,Material.LODESTONE,"gates","界门与返程",()->gates(p));
            }
        }
        if(id.equals("magic")||id.equals("industry")){
            boolean chosen=paths.route(p).equals(id);
            s.nav(31,Material.COMPASS,"focus_"+id,chosen?"✓ 已优先 · 取消":"优先发展"+lane.title(),
                ()->{paths.select(p,id);home(p);},
                "首页优先推荐本路线，完成后只推荐通用目标","可随时更改，两条路线都能继续玩");
        }
        if(!list.isEmpty())s.nav(40,Material.MAP,"steps",lane.title()+"目标  "+list.stream().filter(t->paths.done(p,t)).count()+"/"+list.size(),()->goals(p,id));
        s.open(p);
    }
    void goals(Player p,String id){
        var s=page(p,"选择目标",()->lane(p,id)).head("完成后自动记录，选择任意目标可以追踪。").columns(1);
        int i=0;
        for(var goal:paths.lane(id)){
            boolean done=paths.done(p,goal);
            s.button(20+i++,goal.icon(),"goal_"+goal.id(),(done?"✓ ":"")+goal.title(),done?GREEN:GOLD,
                ()->step(p,goal),goal.first(),goal.second(),goal.reward());
        }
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
        switch(g.id()){
            case "helper","enhance"->s.nav(33,Material.BARREL,"minions","进入小人制作",()->desk.catalog(p));
            case "depot_delivery","ready"->s.nav(33,Material.BARREL,"depot","制作补给柜",()->camp.depot(p));
            case "solar"->s.nav(33,Material.DAYLIGHT_DETECTOR,"solar","日光发电",()->solar(p));
            case "linked_batch"->s.nav(33,Material.PISTON,"supply_line","查看接线",()->camp.line(p));
            case "stove"->s.nav(33,Material.CAMPFIRE,"stove_guide","萤火灶摆法",()->camp.stove(p));
            case "field_meal"->s.nav(33,Material.COOKED_COD,"field_meals","查看远行食谱",()->camp.meals(p));
            case "fishing"->s.nav(33,Material.FISHING_ROD,"fish","钓鱼与水产",()->camp.fishing(p));
            case "supplies"->s.nav(33,Material.PAPER,"products","查看装配产品",()->products(p));
            case "compact"->s.nav(33,Material.CHEST,"pack","背包压块",()->pack(p));
            case "replant"->s.nav(33,Material.IRON_HOE,"hoe","补种说明",()->replant(p));
            case "tool","wear"->s.nav(33,g.icon(),"gear","进入装备改装",()->equipment(p,g.id().equals("wear")));
            case "bloom"->s.nav(33,Material.AMETHYST_BLOCK,"ward","查看守夜灯阵",()->ward(p));
            case "inscribe"->s.nav(33,g.icon(),"sigil","印记做法",()->sigil(p));
            default->addLaneLink(p,s,g);
        }
        s.open(p);
    }
    private void addLaneLink(Player p,Screen s,Step g){
        switch(g.lane()){
            case "industry" -> s.nav(33,Material.IRON_BARS,"line","查看生产线",()->line(p));
            case "farm" -> {if(core.on("farm"))s.nav(33,Material.WHEAT_SEEDS,"crops","查杂交",()->crops(p));}
            case "helpers" -> stationLink(p,s,33);
            case "magic" -> s.nav(33,Material.CAMPFIRE,"ward","灯阵摆法",()->ward(p));
            case "adventure" -> {if(g.feature().equals("boss"))s.nav(33,Material.IRON_SWORD,"boss","首领攻略",()->bosses(p));}
        }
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
    void industrialRecipes(Player p){
        var s=page(p,"工业配方",()->lane(p,"industry")).columns(1);
        s.head("用蒸汽锤即可锻主轴，铜矿灯可以稍后再做。");
        int slot=19;
        for(String id:List.of("hammer","assembler","lamp"))if(core.recipeOn(id)){
            s.nav(slot++,icon(id),"recipe_"+id,name(id),()->recipe(p,id,()->industrialRecipes(p)));
        }
        s.nav(31,Material.PAPER,"products","装配机产品",()->products(p));
        s.open(p);
    }
    void recipes(Player p){
        var s=page(p,"工作台配方",()->home(p));
        s.nav(4,Material.CRAFTING_TABLE,"recipes","选择物品看九宫格摆法",null,
            "材料显示 背包已有 / 需要","只统计普通材料，保留特殊物品");
        products(p,s,19,()->recipes(p));
        s.nav(31,Material.CLOCK,"refresh","刷新背包数量",()->recipes(p));
        stationLink(p,s,40);
        s.open(p);
    }
    void recipe(Player p,String id,Runnable back){
        if(!core.recipeOn(id)){recipes(p);return;}
        var s=page(p,"工作台 · "+name(id),back).grid();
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
    void line(Player p){
        var s=page(p,"生产线 · 水平直线",()->lane(p,"industry")).grid();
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
        s.nav(31,Material.PAPER,"products","可装配的产品",()->products(p));
        stationLink(p,s,40);s.open(p);
    }
    void products(Player p){
        var s=page(p,"装配机产品",()->line(p)).head("指南针对装配机右键，选择产品后放入原料。",
            "每 "+core.cfg.cycle()+" 秒用 2 点电或 1 次蒸汽，成品回到原料桶。",
            "日用品可设 24、48、96 上限，整批装不下就停。");
        int slot=19;
        for(var plan:Assembly.values())
            s.nav(slot++,plan.icon,"plan_"+plan.key(),plan.detail(core.cfg),null);
        s.nav(31,Material.IRON_BARS,"line","查看生产线",()->line(p));s.open(p);
    }
    void ward(Player p){
        var s=page(p,"守夜灯阵 · 俯视",()->lane(p,"magic")).grid();
        for(int slot:new int[]{4,20,24,40})s.nav(slot,Material.LANTERN,"mark","灯笼",null,
            "与营火同一高度，中间留一格","四盏都要用微光杖标记");
        for(int slot:new int[]{13,21,23,31})s.button(slot,Material.GRAY_STAINED_GLASS_PANE,"blank","间隔一格",GRAY,null);
        s.button(22,Material.CAMPFIRE,"ward","点燃的营火",GOLD,null,"拿微光杖右键营火","八格内队友获得夜视和恢复");
        s.nav(17,Material.AMETHYST_BLOCK,"garden","丰壤 · 营火下放紫水晶块",null,
            "激活时九格见方内任选最多十二株生长","小麦、新品种、胡萝卜、马铃薯、甜菜、瓜茎和甜浆果");
        s.nav(35,Material.CRAFTING_TABLE,"portable","首次激活 · 随身工作台",null,"生存模式，微光杖潜行右键空气。");
        s.nav(47,Material.BLAZE_ROD,"recipe_wand","查看微光杖配方",()->recipe(p,"wand",()->ward(p)));s.open(p);
    }
    void crops(Player p){
        var s=page(p,"杂交与料理",()->lane(p,"farm"));
        s.nav(4,Material.WHEAT_SEEDS,"crops","点品种查亲本",null,
            "主手拿材料，潜行右键成熟作物。","种在耕地，成熟后空手右键。");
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
        var s=page(p,"我的工位  "+(page+1)+"/"+pages,()->lane(p,"helpers")).grid();
        s.nav(4,Material.CLOCK,"refresh","刷新 · "+list.size()+" 处",()->stations(p,page),"拿指南针对着工位右键，打开现场操作");
        if(list.isEmpty())s.nav(22,Material.BARREL,"empty","还没有放下工位",core.on("helpers")?()->desk.catalog(p):()->recipes(p),
            core.on("helpers")?"› 选择第一个小人":"› 查看工作台配方");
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
        var s=page(p,"开局材料 · 每人一次",()->home(p)).head("确认后直接送到背包，可在小人页制作第一个小麦小人。");int i=0;
        for(var item:Orders.starter())s.nav(19+i++,item.getType(),"starter_"+item.getType().name().toLowerCase(Locale.ROOT),
            name(item.getType().name())+" × "+item.getAmount(),null);
        if(!jobs.started(p))s.button(31,Material.LIME_DYE,"confirm","确认领取",GREEN,()->{
            if(jobs.start(p)&&core.on("helpers"))desk.detail(p,Helpers.job("farmer"));else home(p);
        },"生存模式 · 最多需要七个空格","空间不足时可以稍后再领");
        else s.nav(31,Material.COMPASS,"complete","✓ 已领取 · 看下一步",()->step(p,paths.next(p)));
        s.nav(40,Material.MAP,"tasks","查看任务与委托",()->tasks(p));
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
                "报酬 · 绿宝石 × "+o.pay()+(core.on("market")?" · 工坊券 × "+(o.slot()+1):""),done?null:"› 查看交付明细");
        }
        if(core.on("farm"))s.nav(31,Material.WHEAT_SEEDS,"crops","查杂交",()->crops(p));
        if(core.on("market"))s.nav(33,Material.GOLD_NUGGET,"market","集市 · "+Guild.balance(p)+" 券",()->core.dispatch(p,"market"));
        s.open(p);
    }
    private void check(Player p,Orders.Order order){
        var s=page(p,"确认交付",()->orders(p));
        s.nav(20,order.icon(),"order_"+order.slot(),"交出 · "+order.title(),null,
            "背包数量 "+order.have(p),order.crop().isEmpty()?"只收普通原料":"只收原始收成");
        s.nav(24,Material.EMERALD,"orders","获得 · 绿宝石 × "+order.pay()+(core.on("market")?" · 工坊券 × "+(order.slot()+1):""),null,"收不下时不会扣料");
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
        s.nav(4,Material.IRON_SWORD,"boss","首胜 "+Journey.seals(core,p)+"/4 · 平地留出五格空地",null,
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
                case "grove_boss"->"plume";
                default->"shell";
            };
            s.button(slot,goal.icon(),"goal_"+goal.id(),(paths.done(p,goal)?"✓ ":"")+goal.title(),paths.done(p,goal)?GREEN:GOLD,()->step(p,goal),
                goal.first(),goal.second(),paths.done(p,goal)?"✓ 已首胜":goal.reward());
            s.nav(slot+9,make(reward).getType(),"reward_"+reward,"首胜 · "+name(reward),null,
                switch(reward){
                    case "crown"->"潜行右键佩戴 · /wf crown 取下";
                    case "ember"->"右键给八格内队友急迫";
                    case "plume"->"右键给八格内队友缓降";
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
        s.nav(20,Material.COMPASS,"home","指南针",null,"主手右键打开 · /wf 直达","找不到时输入 /wf compass");
        s.nav(22,Material.BARREL,"stations","现场操作",null,"手持指南针对着目标右键",
            "工位 · 收货、升级、换种、收回","农田与空锅 · 查亲本、做料理","小猪 · 查看特长与配对方式",
            "灯阵与召唤台 · 检查结构、查打法");
        s.nav(31,Material.ITEM_FRAME,"layout","切换文字或格子面板",()->core.dispatch(p,"layout"),"本次登录有效");
        s.nav(24,Material.SPYGLASS,"help","轻工坊 "+core.getPluginMeta().getVersion(),null,
            "反馈时附上面板截图、手中物品","说明刚才点了什么、实际发生了什么","可用 /wf status 查看启用的插件");
        s.open(p);
    }

    void pack(Player p){
        var s=page(p,"背包压块",()->home(p));
        s.head("九份合一块，余数原样保留。","只处理未改名的普通材料。副手、装备和工坊物品不参与。");
        int slot=10;
        int possible=0;
        List<String> preview=new ArrayList<>();
        for(var pair:Packing.PAIRS){
            int n=Backpack.vanilla(pair.single(),1).have(p)/9;
            int blocks=Backpack.vanilla(pair.block(),1).have(p);
            possible+=n;
            if(n==0&&blocks==0)continue;
            if(n>0)preview.add(name(pair.single().name())+" × "+(n*9));
            s.nav(slot++,pair.block(),"compact_"+pair.single().name().toLowerCase(Locale.ROOT),
                name(pair.single().name())+" · "+n+" 组 / "+blocks+" 块",()->convert(p,pair),
                "可压 "+n+" 块 · 可拆 "+blocks+" 块","› 选择只压这种或拆一块");
        }
        if(slot==10)s.nav(22,Material.CHEST,"pack","暂时没有可转换材料",null,
            "可压煤、金属、红石、青金石、钻石、绿宝石","也可压小麦、黏液球和骨粉。");
        if(possible>0)s.button(40,Material.HOPPER,"pack_all","全部压块 · 最多 "+possible+" 块",GOLD,()->{
            int total=Packing.all(p);if(total>0&&core.on("helpers"))core.achieve(p,"compact");msg(p,total==0?"没有可压缩的整组，或背包空间不足。":"已压成 "+total+" 块。");pack(p);
        },preview.toArray(String[]::new));
        s.open(p);
    }
    private void convert(Player p,Packing.Pair pair){
        int n=Backpack.vanilla(pair.single(),1).have(p),m=Backpack.vanilla(pair.block(),1).have(p);
        var s=page(p,"压块 · "+name(pair.single().name()),()->pack(p))
            .head(name(pair.single().name())+" × "+n+"    "+name(pair.block().name())+" × "+m,"九份换一块，可按需拆回。");
        for(boolean unpack:new boolean[]{false,true}){
            boolean enough=unpack?m>0:n>=9;
            s.button(unpack?24:20,unpack?pair.single():pair.block(),unpack?"unpack":"compact",
                unpack?"拆 1 块 → 9 份":"压 "+(n/9*9)+" 份 → "+n/9+" 块",enough?GREEN:GRAY,
                enough?()->{int count=Packing.change(p,pair,unpack);
                    if(count>0&&!unpack&&core.on("helpers"))core.achieve(p,"compact");
                    if(count==0)msg(p,"请检查生存模式、材料和背包空间。");
                    convert(p,pair);}:null);
        }
        s.open(p);
    }
    void equipment(Player p,boolean magic){
        String feature=magic?"magic":"industry";
        if(!core.on(feature)){msg(p,"这条路线暂未开启。");home(p);return;}
        var s=page(p,magic?"微光装备":"机械工具",()->lane(p,feature)).columns(1);
        s.head("把要改装的原版装备放在副手。","每件消耗一"+(magic?"枚微光印记":"根机械主轴")+"，保留耐久、附魔和名字。");
        int i=0;
        for(var mod:Equipment.Mod.values()){
            if(mod.magic()!=magic)continue;
            var target=Equipment.target(p,mod);
            String state=target==null?"副手放"+mod.typeName():mod.installed(target)?"已改装":"查看改装";
            var icon=switch(mod){case DRILL->Material.IRON_PICKAXE;case AXE->Material.IRON_AXE;
                case SIGHT->Material.IRON_HELMET;case PACE->Material.IRON_BOOTS;};
            s.nav(20+i++*4,icon,"equip_"+mod.name().toLowerCase(Locale.ROOT),mod.title+" · "+state,
                ()->upgrade(p,mod,icon),mod.hint);
        }
        s.nav(31,magic?Material.AMETHYST_SHARD:Material.IRON_BARS,magic?"sigil":"line",
            magic?"怎么制作印记":"怎么锻造主轴",magic?()->sigil(p):()->line(p));
        s.open(p);
    }
    private void upgrade(Player p,Equipment.Mod mod,Material icon){
        var s=page(p,mod.title,()->equipment(p,mod.magic())).columns(1);
        var actual=Equipment.target(p,mod);
        var expected=actual==null?null:actual.clone();
        int owned=Backpack.tagged(mod.part,1).have(p);
        String state=actual==null?"副手没有"+mod.typeName():mod.installed(actual)?"已经改装":
            "当前"+mod.typeName()+" · "+(actual.getEnchantments().isEmpty()?"无附魔":"附魔 "+actual.getEnchantments().size()+" 项");
        s.head(mod.hint,state+"    "+name(mod.part)+" × "+owned);
        if(actual!=null&&!mod.installed(actual)&&owned>0)
            s.button(22,icon,"install","确认改装 · 消耗"+name(mod.part)+" × 1",GREEN,()->{
                if(Equipment.install(core,p,mod,expected))p.closeInventory();else equipment(p,mod.magic());
            },"请确认副手是要改装的那件装备。");
        else s.nav(22,icon,"equipment_hint",actual==null?"先把"+mod.typeName()+"放入副手":mod.installed(actual)?"✓ 已经改装":"缺 "+name(mod.part),null,
            "按 Esc 关闭，准备好材料后重新打开");
        s.open(p);
    }
    void sigil(Player p){
        var s=page(p,"微光印记",()->lane(p,"magic")).columns(1);
        s.head("一枚印记可强化小人或改装一件装备。",
            "制作消耗紫水晶碎片和发光浆果各 1 份。");
        s.nav(20,Material.LANTERN,"mark","① 用微光杖标记普通灯笼",null);
        s.nav(24,Material.AMETHYST_SHARD,"sigil","② 指南针点灯，制作印记",null,
            material(p,Material.AMETHYST_SHARD,1),material(p,Material.GLOW_BERRIES,1));
        s.nav(31,Material.BLAZE_ROD,"recipe_wand","查看微光杖配方",()->recipe(p,"wand",()->sigil(p)));
        s.open(p);
    }
    void food(Player p){
        var s=page(p,"料理与效果",()->lane(p,"farm")).head("指南针对空炼药锅右键，可直接选择制作。");
        int i=0;for(var pair:core.cfg.breeding().routes()){
            String kind=pair.result();s.nav(19+i++,Material.BREAD,"meal_"+kind,name(kind)+" → "+name("meal_"+kind),null,effect(kind));
        }
        s.nav(29,Material.COOKED_COD,"field_meals","远行料理 · 三种",()->camp.meals(p));
        s.nav(31,Material.WHEAT_SEEDS,"crops","查杂交来源",()->crops(p));s.open(p);
    }
    void replant(Player p){
        var s=page(p,"原版作物补种",()->lane(p,"farm"));
        s.nav(20,Material.IRON_HOE,"hoe","用任意锄头打掉成熟作物",null,"自动从掉落物中留下 1 份种子原地补种","小麦、胡萝卜、马铃薯、甜菜根、下界疣");
        s.nav(24,Material.WHEAT_SEEDS,"clear","潜行收获可清空田地",null,"新品种仍然空手右键采收。");s.open(p);
    }
    void solar(Player p){
        var s=page(p,"日光发电 · 侧视",()->lane(p,"industry")).grid();
        s.head("正向信号至少 8，铜块与蒸汽锤水平相邻。","每 "+core.cfg.cycle()+" 秒每面充 1 点，最多两面。");
        s.nav(12,Material.DAYLIGHT_DETECTOR,"solar_top","阳光探测器",null,"朝天放置，保持普通模式");
        s.nav(21,Material.COPPER_BLOCK,"solar_base","铜块",null,"完整铜块，氧化或涂蜡都可用");
        s.nav(22,Material.BARREL,"recipe_hammer","蒸汽锤",()->recipe(p,"hammer",()->solar(p)),"› 点击看配方");
        s.nav(23,Material.IRON_BARS,"shaft","机械主轴",null,"装配机接在主轴另一端");
        s.nav(24,Material.BARREL,"recipe_assembler","装配机",()->recipe(p,"assembler",()->solar(p)));
        s.nav(31,Material.REDSTONE,"battery","储能上限 16 点",null,"每次消耗 2 点，锤与相连装配机共用","缺电自动烧煤或木炭，区块卸载时暂停");
        s.nav(40,Material.PISTON,"line","查看基础生产线",()->line(p));
        s.open(p);
    }
    void ranch(Player p){
        var s=page(p,"牧场 · 特长遗传",()->lane(p,"farm")).columns(1);
        s.head("按原版方式繁殖，幼崽保留父母双方的特长。","工坊指南针点动物查看或照料。随铃可用钟领路。");
        s.nav(19,Material.CARROT,"pig","猪 · 寻菌",null,"拿钟右键可提示七格内的蘑菇位置");
        s.nav(21,Material.MILK_BUCKET,"care_dairy","牛 · 奶香",null,"一份小麦和空桶换牛奶桶与四块饼干");
        s.nav(23,Material.WHITE_WOOL,"care_wool","羊 · 厚绒",null,"一份小麦换两块同色羊毛");
        s.nav(25,Material.FEATHER,"care_hen","鸡 · 拾羽",null,"小麦种子换一枚鸡蛋与两根羽毛");
        s.nav(29,Material.CLOCK,"care_time","牛羊鸡成年后，每只每十分钟可照料一次",null);
        s.nav(31,Material.CARROT,"goal_pig","查看养猪目标",()->step(p,paths.byId("pig")));
        s.open(p);
    }
    void armory(Player p){
        var s=page(p,"远征装备",()->home(p)).columns(1);
        s.head("把要改装的装备放在副手，保留耐久、名字与附魔。","学会图纸后任选一种现有材料改装。");
        int slot=19;
        for(var item:ExpeditionGear.values())if(core.on(item.feature)){
            String state=item.installed(p.getInventory().getItemInOffHand())?"已改装":item.unlocked(core,p)?"已解锁":"查看条件";
            s.nav(slot++,item.icon,"armory_"+item.code(),item.title+"  ·  "+state,()->blueprint(p,item),item.first,item.second);
        }
        if(slot==19)s.head("装备玩法暂未开放。");
        s.open(p);
    }
    void blueprint(Player p,ExpeditionGear item){
        var s=page(p,item.title,()->armory(p)).columns(1);
        var hand=p.getInventory().getItemInOffHand().clone();
        s.head(item.first,item.second);
        if(!item.unlocked(core,p)){
            s.nav(20,item.icon,"require_"+item.code(),"解锁 · "+item.requirement,()->{
                switch(item){
                    case REAPER->replant(p);
                    case HUNTER->core.dispatch(p,"wild");
                    case HEART->core.dispatch(p,"tower");
                }
            });
        }else if(!item.fits(hand)||item.installed(hand)){
            s.nav(20,item.icon,"preview_"+item.code(),item.installed(hand)?"这件装备已经改装":"请把"+item.target+"放在副手",null);
        }else{
            int i=0;
            for(String part:List.of("shaft","sigil","IRON_INGOT"))if(ExpeditionGear.choice(core,part)){
                var cost=ExpeditionGear.cost(part);int held=cost.have(p);
                var icon=part.equals("IRON_INGOT")?Material.IRON_INGOT:make(part).getType();
                String message=name(part)+" × "+cost.count()+" · 已有 "+held;
                s.nav(20+i++*4,icon,"upgrade_"+part.toLowerCase(Locale.ROOT),held>=cost.count()?"确认改装 · "+message:message,
                    held<cost.count()?null:()->{msg(p,item.install(core,p,part,hand));blueprint(p,item);});
            }
        }
        s.open(p);
    }
}
