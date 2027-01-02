package cn.craftwork.guide;

import cn.craftwork.Workshop;
import java.util.*;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import static cn.craftwork.Items.*;

/** A goal observes a real action. Order only controls recommendations, never unlocks interactions. */
public final class Paths {
    public record Lane(String id, String title, Material icon) {}
    public record Step(String id, String lane, String feature, Material icon, String title,
                       String recipe, String first, String second, String reward) {}
    public static final List<Lane> LANES=List.of(
        new Lane("helpers","小人",Material.BARREL),new Lane("farm","农牧",Material.WHEAT),
        new Lane("industry","工业",Material.PISTON),new Lane("magic","魔法",Material.GLOW_BERRIES),
        new Lane("adventure","冒险",Material.IRON_SWORD));
    private final Workshop core;
    public Paths(Workshop core){this.core=core;}

    public List<Step> steps(){
        var c=core.cfg;
        var one=c.breeding().first();
        var all=List.of(
          new Step("helper","helpers","helpers",Material.BARREL,"让小人开工","farmer",
            "小人页选小麦，用 8 小麦和 1 木棍制作","放到地上，桶上方留一格","放下任一小人就完成"),
          new Step("collect","helpers","helpers",Material.CHEST,"收第一批货","",
            "空手右键自己的小人木桶","或在工位面板点附近收货","离线也会生产，满仓暂停"),
          new Step("switch","helpers","farm",Material.WHEAT_SEEDS,"让小人学新品种","",
            "亲手收获一茬新品种，收空木桶","拿对应种子右键小麦小人","换种后自动生产对应收成"),
          new Step("upgrade","helpers","helpers",Material.ANVIL,"升级一名小人","",
            "主手拿 "+c.upgrade()+" 份对应基础材料","潜行右键对应小人","升级会缩短生产间隔"),
          new Step("enhance","helpers","helpers",Material.IRON_BARS,"强化一名小人","",
            "在小人页选择机械主轴或微光印记","直接制作，或用指南针给已有小人安装","主轴缩短间隔，印记翻倍仓库，一件就够"),
          new Step("compact","helpers","helpers",Material.HAY_BLOCK,"把材料压成块","",
            "在背包放 9 份普通小麦或煤炭","小人页打开背包压块，选材料确认","每 9 份压成一块，随时可拆"),
          new Step("depot_delivery","helpers","supply",Material.BARREL,"柜里自动收货","",
            "木桶配主轴或印记，制成补给柜","放在自己的小人八格以内，等它产出","柜内收到第一份货，开启营地扩建进度"),
          new Step("ready","helpers","supply",Material.TORCH,"出门前补给","",
            "把火把、箭、火箭或普通熟食放入补给柜","拿指南针右键补给柜，点出行方案","取到一件补给即完成，只补背包差额"),
          new Step("cross","farm","farm",Material.SUNFLOWER,"培育第一粒种子","",
            "田里留一株成熟小麦","手拿"+name(one.hand())+"，潜行右键小麦","得到"+name(one.result())+"种子"),
          new Step("harvest","farm","farm",Material.WHEAT,"首收新品种","",
            "将新品种种子种在耕地","成熟后空手右键，不用打掉","首次收获额外留一粒种子"),
          new Step("cook","farm","farm",Material.CAULDRON,"做一份料理","",
            "摆一个空炼药锅，无需水和火","手拿新品种收成右键空锅","不同收成有各自的料理效果"),
          new Step("replant","farm","farm",Material.IRON_HOE,"让作物自动补种","",
            "拿一把锄头，不要潜行","打掉一株成熟的胡萝卜或马铃薯","留一份原地补种，潜行可清田"),
          new Step("fishing","farm","farm",Material.FISHING_ROD,"钓起一条鱼","",
            "带上钓竿，在水边抛竿","浮标下沉时收竿，钓到任一种原版鱼","鱼可制作水产小人，也能推进营地扩建"),
          new Step("field_meal","farm","farm",Material.COOKED_COD,"带一份远行料理","",
            "收成一份潮米，再烤熟一条鳕鱼","指南针点空炼药锅，选远行料理","制作任一种便当即完成"),
          new Step("rare","farm","farm",Material.GLOW_INK_SAC,"收获稀有品种","",
            "杂交图鉴中找到浮标麦或萤叶稻","种下其中一种并亲手收获","交换田间和手中亲本，结果会不同"),
          new Step("lamp","industry","industry",Material.LANTERN,"手作第一盏灯","lamp",
            "用工作台做一盏铜矿灯","把成品挂起来或放在地上","这盏灯还能设定常备量"),
          new Step("forge","industry","industry",Material.ANVIL,"锻出机械主轴","hammer",
            "锤内放煤或木炭，再放"+inputs(c.processing().hammer()),"留出一格，等 "+c.cycle()+" 秒","产出机械主轴时完成"),
          new Step("tool","industry","industry",Material.IRON_PICKAXE,"改装一把工具","hammer",
            "准备机械主轴，把镐或斧放在副手","打开工业页的机械工具，选中改装","潜行连采同类矿石或砍倒树干"),
          new Step("assemble","industry","industry",Material.PISTON,"让装配机工作","assembler",
            "同一人水平紧贴放置 锤、轴、机","锤供煤，装配机放"+inputs(c.processing().assembler()),"自动产出铜矿灯时完成"),
          new Step("restock","industry","industry",Material.REDSTONE_BLOCK,"实现自动补灯","lamp",
            "拿铜矿灯右键装配机，贴红石块","让库存低于 "+c.stock()+" 盏，备好原料","自动补出一盏就完成"),
          new Step("supplies","industry","industry",Material.PAPER,"批量制作物资","assembler",
            "用指南针打开接好动力的装配机","选择纸张并放入 3 根甘蔗，或选其他物资","装配任意一批日常物资就完成"),
          new Step("linked_batch","industry","industry",Material.CHEST,"接入补给柜","assembler",
            "放好生产线，把补给柜放在装配机八格内","指南针点装配机接入柜子，柜里放原料","自动完成一批，成品回到柜中"),
          new Step("solar","industry","industry",Material.DAYLIGHT_DETECTOR,"用日光发电","hammer",
            "锤侧放铜块，铜块上装阳光探测器","正向信号达 8，每轮每面充 1 点，最多两面","锻造或装配消耗两点电后完成"),
          new Step("glow","magic","magic",Material.BLAZE_ROD,"点亮矿洞","wand",
            "主手拿微光杖","对着空气右键","获得 "+c.light()+" 秒夜视"),
          new Step("mark","magic","magic",Material.SOUL_LANTERN,"标记一盏路灯","wand",
            "放一盏灯笼，拿微光杖右键它","潜行右键可取消标记","路过时出现引路微光"),
          new Step("inscribe","magic","magic",Material.AMETHYST_SHARD,"刻一枚微光印记","wand",
            "紫水晶碎片和发光浆果各一份","指南针右键标记过的灯笼，点制作","可强化小人或改装装备"),
          new Step("wear","magic","magic",Material.IRON_BOOTS,"改装一件装备","wand",
            "带上微光印记，副手放头盔或靴子","打开魔法页的微光装备，选中改装","暗处夜视或陆地疾跑加速"),
          new Step("beacon","magic","magic",Material.BELL,"让钟声传过灯路","wand",
            "三盏灯笼相隔至多八格，逐盏标记","在第一盏五格内放钟并敲响","铃声传过至少三盏时完成"),
          new Step("ward","magic","magic",Material.AMETHYST_SHARD,"搭起守夜灯阵","wand",
            "营火东南西北各隔一格放灯笼","逐盏用杖标记，再拿杖右键营火","范围夜视和恢复，并解锁随身工作台"),
          new Step("stove","magic","magic",Material.CAMPFIRE,"点起萤火灶","wand",
            "柜顶灯笼用杖标记，柜旁点燃营火","放入生鳕鱼，指南针点柜子开启萤火灶","烤出第一份食物，自动补到每种 16 份"),
          new Step("bloom","magic","magic",Material.AMETHYST_BLOCK,"让灯阵催生作物","wand",
            "在守夜灯阵的营火下放一块紫水晶块","九格见方内种好未成熟作物，拿杖点营火","最多十二株生长，半分钟后可再施放"),
          new Step("prospect","adventure","mining",Material.IRON_PICKAXE,"改装寻脉镐","",
            "Y="+c.minY()+" 至 "+c.maxY()+" 挖铁找磁铁矿","主手拿镐，副手放矿，潜行点工作台","再潜行右键石头探矿"),
          new Step("pumpkin","adventure","boss",Material.CARVED_PUMPKIN,"南瓜大王","",
            "干草捆上放雕刻南瓜","拿小麦潜行右键南瓜，引回稻草人","绊住五秒可反击 · 首胜瓜王冠"),
          new Step("forge_boss","adventure","boss",Material.BLAST_FURNACE,"熔炉守卫","",
            "铜块上放高炉，拿煤潜行右键高炉","蓄力时离开红圈，等它过热再打","首胜炉心火种 · 范围急迫"),
          new Step("tide_boss","adventure","boss",Material.NAUTILUS_SHELL,"回声潜王","",
            "海晶石上放钟，拿海带潜行右键钟","等它靠近钟，空手敲钟震晕它","首胜回声螺 · 范围水下呼吸"),
          new Step("grove_boss","adventure","boss",Material.FLOWERING_AZALEA,"林冠守卫","",
            "苔藓块上种盛开的杜鹃花丛","拿甜浆果潜行右键花丛，倒计时回到树荫里","首胜林风羽 · 范围缓降"),
          new Step("pig","farm","animals",Material.CARROT,"培育小猪","",
            "用胡萝卜给两只成年猪配对","幼崽出生后拿钟右键查看特长","寻菌与随铃有机会同时保留"),
          new Step("trade","helpers","trade",Material.EMERALD,"和朋友做一笔交易","stall",
            "让朋友把商品放在小摊左上角","你手持绿宝石潜行右键他的摊位","每颗绿宝石换一件，买家完成"));
        return all.stream().filter(s->core.on(s.feature))
          .filter(s->!s.id.equals("depot_delivery")||core.on("helpers"))
          .filter(s->!s.id.equals("linked_batch")&&!s.id.equals("stove")||core.on("supply"))
          .filter(s->!s.feature.equals("supply")||core.on("industry")||core.on("magic"))
          .filter(s->!s.id.equals("switch")||core.on("helpers"))
          .filter(s->!s.id.equals("enhance")||core.on("industry")||core.on("magic"))
          .filter(s->!s.id.equals("upgrade")||c.maxLevel()>1)
          .filter(s->!s.id.equals("prospect")||c.mineralChance()>0).toList();
    }
    public boolean done(Player p,Step s){
        if(core.done(p,s.id))return true;
        var pd=p.getPersistentDataContainer();
        return switch(s.id){
            case "pumpkin" -> pd.has(key("first_win"));
            case "harvest" -> core.cfg.breeding().routes().stream().anyMatch(r->pd.has(key("grown_"+r.result())));
            case "rare" -> pd.has(key("grown_firefly"))||pd.has(key("grown_buoy"));
            default -> false;
        };
    }
    public List<Step> lane(String lane){return steps().stream().filter(s->s.lane.equals(lane)).toList();}
    public int completed(Player p){return (int)steps().stream().filter(s->done(p,s)).count();}
    public Step byId(String id){return steps().stream().filter(s->s.id.equals(id)).findFirst().orElse(null);}
    public String route(Player p){
        String lane=p.getPersistentDataContainer().getOrDefault(key("preferred_lane"),PersistentDataType.STRING,"");
        return (lane.equals("industry")||lane.equals("magic"))&&core.on(lane)?lane:"";
    }
    void select(Player p,String lane){
        if(!List.of("industry","magic").contains(lane)||!core.on(lane))return;
        var data=p.getPersistentDataContainer();
        if(lane.equals(route(p)))data.remove(key("preferred_lane"));
        else data.set(key("preferred_lane"),PersistentDataType.STRING,lane);
        data.remove(key("tracked_goal"));
    }
    public Step next(Player p){
        var list=steps().stream().filter(s->!done(p,s)).toList();
        String focus=p.getPersistentDataContainer().getOrDefault(key("tracked_goal"),PersistentDataType.STRING,"");
        for(var step:list)if(step.id.equals(focus))return step;
        String route=route(p);
        if(!route.isEmpty()){
            var chapter=cn.craftwork.Journey.current(core,p);
            if(chapter!=null&&chapter.id().equals("ready")){
                String target=chapter.next().target();
                for(var step:list)if(step.id.equals(target))return step;
            }
            if(chapter==null||!chapter.id().equals("hunt"))
                for(var step:list)if(step.lane.equals(route))return step;
            list=list.stream().filter(s->!s.lane.equals("magic")&&!s.lane.equals("industry")).toList();
        }
        {
            var ch=cn.craftwork.Journey.current(core,p);
            if(ch!=null){
                String target=ch.next().target();
                if(target.equals("harvest")&&!core.done(p,"cross"))target="cross";
                if(target.equals("inscribe")&&!core.done(p,"mark"))target="mark";
                if(target.equals("bosses"))for(String boss:cn.craftwork.Journey.BOSSES)
                    if(!cn.craftwork.Journey.won(core,p,boss)){target=boss;break;}
                for(var step:list)if(step.id.equals(target))return step;
            }
        }
        // Open parallel tracks before asking someone to wait for a helper or find another player.
        for(var id:List.of("helper","cross","harvest","cook","collect","glow","lamp","forge","assemble","mark","pumpkin"))
            for(var step:list)if(step.id.equals(id))return step;
        return list.isEmpty()?null:list.getFirst();
    }
}
