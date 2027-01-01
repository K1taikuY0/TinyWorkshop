package cn.craftwork;

import java.util.*;
import org.bukkit.Material;
import static cn.craftwork.Items.*;

/** Generate the pages once per config change. The vanilla book has 114 by 128 text pixels. */
final class GuidePages {
    private final List<String> pages=new ArrayList<>();
    private final Settings c;
    private GuidePages(Settings c){this.c=c;}

    static List<String> workshop(Settings c){
        var b=new GuidePages(c);
        if(c.on("helpers"))b.helpers();
        if(c.on("mining")&&c.mineralChance()>0)b.mine();
        if(c.on("industry"))b.industry();
        if(c.on("trade"))b.recipe("stall","开一家小摊",
            "放好小摊，右键打开。","左上格放货，留空格收款。","顾客拿一颗绿宝石，","潜行右键买一件。","","清空后挖掉可搬家。");
        b.help("工坊手册","观微笔记");return List.copyOf(b.pages);
    }
    static List<String> field(Settings c){
        var b=new GuidePages(c);
        if(c.on("farm"))b.farm();
        if(c.on("magic"))b.magic();
        if(c.on("animals"))b.page("小猪有什么本领",
            "拿钟右键一只猪。","","寻菌","告诉你附近蘑菇的坐标。","","随铃","听见钟声会走向你。","",
            "找两只本领不同的猪，","用胡萝卜让它们繁殖。","小猪能学会两种本领。");
        if(c.on("boss"))b.boss();
        if(c.on("gates"))b.page("从界门出发",
            "铜块上放磁石。","站到磁石上，输入","/wf go sea","前往落钟海。","",
            "其他路线","/wf go forest","/wf go sky","","用 /wf back 返程。","目的地由服主开放。");
        b.help("观微笔记","工坊手册");return List.copyOf(b.pages);
    }
    private void helpers(){
        recipe("farmer","先做一个小麦小人",
            "放到地上就会开工。","等 "+time(c.wheatSeconds())+"，空手右键","木桶，收第一份小麦。","",c.maxLevel()>1?"下一页学升级和搬家。":"下一页学怎么搬家。");
        var lines=new ArrayList<>(List.of("每人最多放 "+c.limit()+" 个。","离线也能生产，","存满 "+c.capacity()+" 份就停。",""));
        if(c.maxLevel()>1)lines.addAll(List.of("升级能加快生产","主手拿 "+c.upgrade()+" 份小麦，","潜行右键小麦小人。","最高 "+c.maxLevel()+" 级。",""));
        lines.addAll(List.of("搬家","空手潜行右键收回。","潜行键默认是 Shift。"));
        page("照看你的小人",lines);
        recipe("miner","再做一个铁矿小人",
            "放下后每 "+time(c.ironSeconds())+" 产","一份粗铁。空手右键收。",c.maxLevel()>1?"拿粗铁可同样升级。":"",
            c.on("industry")?"把粗铁烧成铁锭，":"",c.on("industry")?"留给后面的蒸汽锤。":"");
    }
    private void mine(){
        page("改装一把寻脉镐",
            "去 Y="+c.minY()+" 至 "+c.maxY()+"。","挖铁矿掉落粗铁时，","有 "+c.mineralChance()+"% 的机会","多得一块磁铁矿。","",
            "主手拿镐，副手放矿。","潜行右键工作台改装。","","再潜行右键石头，","找五格内的铁矿。","","/wf mine 查用法");
    }
    private void industry(){
        recipe("lamp","手工做一盏铜矿灯",
            "先试着做一盏灯。","挂在家门口，记住归途。","",
            "想让工坊自己补灯？","先要一台蒸汽锤。");
        recipe("hammer","蒸汽锤做出主轴",
            "放好后右键打开木桶。","放入煤和一块铁锭。","每 "+c.cycle()+" 秒加工一次。","取出机械主轴，留下煤。");
        recipe("assembler","接上装配机",
            "同一人把三件水平摆成","一条直线，中间不留空。","","蒸汽锤－主轴－装配机");
        page("让工坊自己补灯",
            "一块煤能供汽 "+c.coal()+" 次。","装配机放铜锭和火把，","留一格给成品。",
            "每 "+c.cycle()+" 秒做一盏灯。","","拿铜矿灯右键装配机，","再给它贴一个红石块。","存到 "+c.stock()+" 盏就暂停，","取走一盏试试。","",
            "再拿灯右键取消常备。","区块加载时机器才运转。");
    }
    private void farm(){
        var first=c.cross().entrySet().stream().filter(e->e.getKey().startsWith("wheat+")&&
            !Core.CROPS.contains(e.getKey().substring(6))).findFirst().orElseThrow();
        String mat=first.getKey().substring(6),kind=first.getValue();
        page("第一次杂交",
            "1  留一株成熟的小麦。","","2  主手拿"+name(mat)+"，","按住潜行键（Shift），","右键这株小麦。","",
            "3  得到"+name(kind)+"种子。","种到另一块耕地上。","","成熟后空手右键收获。","下一页学做"+name("meal_"+kind)+"。");
        var steps=new ArrayList<>(List.of("放一个空炼药锅。","拿刚收的"+name(kind)+"，","右键锅，做出"+name("meal_"+kind)+"。",effect(kind)+"。","",
            "第一次收获会多给种子。"));
        if(c.on("helpers"))steps.addAll(List.of("把小麦小人的库存收空，","再拿新种子右键它，","以后就能帮你种。",""));
        steps.add("翻页看看其他组合。");page("把收成做成料理",steps);
        var pairs=new ArrayList<>(c.cross().entrySet());
        for(int i=0;i<pairs.size();i+=3){
            var lines=new ArrayList<>(List.of("左边留在田里等成熟。","手拿右边的材料，","潜行右键左边的作物。",""));
            for(var e:pairs.subList(i,Math.min(i+3,pairs.size()))){
                String[] pair=e.getKey().split("\\+");
                lines.add(name(pair[0])+" ＋ "+name(pair[1]));
                lines.add("   得到"+name(e.getValue())+"种子");
            }
            lines.add("");lines.add("/wf farm 查全部");
            page(i==0?"杂交配对 · 上":"杂交配对 · 下",lines);
        }
        page("料理带上路",
            "蜜香麦能做两块餐包。","灯穗麦做的路标餐包，","右键路面留下箭头。","浮标麦能给水面指路。","",
            "下水前吃一份料理","潮米让你水下呼吸。","浮叶稻让你游得更快。","萤叶稻还兼顾水下","呼吸和夜视。","","水下效果持续 45 秒。");
        page("保留好特性",
            "同品种也能杂交。","一株留在田里等成熟，","拿同品种的种子，","潜行右键那株作物。","",
            "看看新种子的说明。","丰产会多收一份。","速生让它长得更快。","巨大偶尔多收两份。","","最多能带两种特性。");
    }
    private void magic(){
        recipe("wand","微光杖照亮归途",
            "右键获得 "+c.light()+" 秒夜视。","等 "+c.cooldown()+" 秒可再用。","","拿杖右键灯笼做标记。","潜行右键取消标记。","下一页试着连成灯路。");
        page("让钟声沿灯路传开",
            "沿路每隔八格以内，","挂一盏灯笼。","用微光杖逐盏标记。","",
            "第一盏灯五格内放钟。","敲一下钟，沿路的灯","会依次闪光。","","断了就检查间隔，","再确认每盏都已标记。");
    }
    private void boss(){
        page("挑战南瓜大王",
            "非和平难度找一块平地。","干草捆上叠雕刻南瓜，","一侧留出五格空地。","",
            "拿小麦潜行右键南瓜。","朋友直接攻击就能加入。","把它引回稻草人身边，","趁它绊住的五秒反击。","",
            "首胜得到瓜王冠。","拿着潜行右键戴上。","/wf crown 取下");
    }
    private void help(String title,String other){
        var lines=new ArrayList<String>();
        if(pages.isEmpty())lines.addAll(List.of("本卷的玩法暂未开放。",""));
        lines.addAll(List.of("手持指南右键翻阅。","另一本是《"+other+"》。","","/wf 查看帮助","/wf books 补领缺卷"));
        if(c.recipes().keySet().stream().anyMatch(k->c.on(Settings.GROUPS.get(k))))lines.add("/wf recipes 查配方");
        lines.addAll(List.of("","服务器调整配方后，","随身指南也会更新。"));
        page(title+" · 备忘",lines);
    }
    private static String time(int seconds){
        return seconds%60==0?seconds/60+" 分钟":seconds+" 秒";
    }
    private static String symbol(Material m,char fallback){
        return switch(m){
            case WHEAT->"麦";case STICK->"棍";case RAW_IRON->"粗";case IRON_INGOT->"铁";
            case COPPER_INGOT->"铜";case BARREL->"桶";case TORCH->"火";case EMERALD->"绿";
            case GLOW_BERRIES->"果";default->String.valueOf(fallback);
        };
    }
    private void recipe(String id,String title,String... steps){
        var r=c.recipes().get(id);
        var lines=new ArrayList<String>();
        String flat=String.join("",r.rows());
        lines.add(flat.contains(" ")?"工作台中「空」不放材料":"工作台里这样摆");
        for(String row:r.rows()){
            var icons=new StringJoiner("   ");
            for(char ch:row.toCharArray())icons.add(ch==' '?"空":symbol(r.keys().get(ch),ch));
            lines.add(" ".repeat(5+(3-row.length())*3)+icons);
        }
        r.keys().forEach((ch,m)->lines.add(symbol(m,ch)+"＝"+name(m.name())+" × "+flat.chars().filter(x->x==ch).count()));
        lines.add("");lines.addAll(List.of(steps));
        page(title,lines);
    }
    private void page(String title,String... lines){page(title,List.of(lines));}
    private void page(String title,List<String> lines){
        // Leave headroom for vanilla Unicode glyphs and long custom material IDs.
        var out=new ArrayList<String>();
        for(String line:lines){
            int start=0,width=0;
            for(int i=0;i<line.length();i++){
                char ch=line.charAt(i);
                int advance=ch==' '?4:ch<128?7:9;
                if(width+advance>110){out.add(line.substring(start,i));start=i;width=0;}
                width+=advance;
            }
            out.add(line.substring(start));
        }
        while(!out.isEmpty()&&out.getLast().isEmpty())out.removeLast();
        for(int i=0;i<out.size();i+=12){
            pages.add("§3"+(i==0?title:"接上页")+"§0\n"+String.join("\n",out.subList(i,Math.min(i+12,out.size()))));
        }
    }
}
