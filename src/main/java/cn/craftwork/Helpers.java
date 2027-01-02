package cn.craftwork;

import java.util.*;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import static cn.craftwork.Items.*;

/** Stable IDs are stored in stations.yml and on portable items. Families drive presentation only. */
public final class Helpers {
    public enum Family {
        CROP("农作物","种植",Material.WHEAT),ORE("矿物","采矿",Material.RAW_IRON),
        MONSTER("怪物材料","狩猎",Material.BONE),ANIMAL("动物产物","养殖",Material.LEATHER),
        WATER("水产","捕鱼",Material.COD);
        public final String label,action;
        public final Material icon;
        Family(String label,String action,Material icon){this.label=label;this.action=action;this.icon=icon;}
    }
    public enum Style {
        BASIC("基础","stick"), GEAR("机械","shaft"), RUNE("微光","sigil");
        public final String title,part;
        Style(String title,String part){this.title=title;this.part=part;}
        public String cost(){return this==BASIC?"木棍":Items.name(part);}
        public boolean open(Workshop w){return this==BASIC||w.on(this==GEAR?"industry":"magic");}
        public boolean accepts(ItemStack sample){
            return this==BASIC?plain(sample,Material.STICK):part.equals(id(sample));
        }
        public static Style parse(String name){return Style.valueOf(name.toUpperCase(Locale.ROOT));}
        public int capacity(Settings cfg){return this==RUNE?cfg.capacity()*2:cfg.capacity();}
    }
    public record Job(String id,String product,Family family,Material output,String label,boolean advanced,int percent){
        public String title(){return id.equals("miner")?"铁矿小人":label+"小人";}
        public int cost(){return advanced?4:8;}
        public int seconds(Settings c){
            int base=family==Family.ORE||family==Family.MONSTER||advanced&&family==Family.WATER?c.ironSeconds():c.wheatSeconds();
            return Math.max(1,base*percent/100);
        }
        public long period(Settings cfg,int level,Style style){
            long ms=cn.craftwork.rules.Production.period(seconds(cfg),level);
            return style==Style.GEAR?Math.max(1000L,ms*3/4):ms;
        }
    }
    private static final Map<String,Job> JOBS=new LinkedHashMap<>(),PRODUCTS=new HashMap<>();
    private static final Map<Material,Job> MATERIALS=new EnumMap<>(Material.class);
    private static void add(Family f,Material m,String label,int rate,boolean special){
        String suffix=m.name().toLowerCase(Locale.ROOT);
        String key=m==Material.WHEAT?"farmer":m==Material.RAW_IRON?"miner":"helper_"+suffix;
        String product=m==Material.RAW_IRON?"iron":suffix;
        var job=new Job(key,product,f,m,label,special,rate);
        if(JOBS.put(key,job)!=null||PRODUCTS.put(product,job)!=null||MATERIALS.put(m,job)!=null)
            throw new IllegalStateException("Duplicate helper "+key);
    }
    static {
        add(Family.CROP,Material.WHEAT,"小麦",100,false);
        add(Family.CROP,Material.CARROT,"胡萝卜",100,false);
        add(Family.CROP,Material.POTATO,"马铃薯",100,false);
        add(Family.CROP,Material.BEETROOT,"甜菜根",100,false);
        add(Family.CROP,Material.SUGAR_CANE,"甘蔗",90,false);
        add(Family.CROP,Material.BAMBOO,"竹子",60,false);
        add(Family.CROP,Material.CACTUS,"仙人掌",110,false);
        add(Family.CROP,Material.KELP,"海带",80,false);
        add(Family.CROP,Material.PUMPKIN,"南瓜",150,false);
        add(Family.CROP,Material.MELON_SLICE,"西瓜片",75,false);
        add(Family.CROP,Material.GLOW_BERRIES,"发光浆果",150,false);
        add(Family.CROP,Material.NETHER_WART,"下界疣",220,true);
        add(Family.CROP,Material.COCOA_BEANS,"可可豆",125,false);
        add(Family.CROP,Material.SWEET_BERRIES,"甜浆果",100,false);
        add(Family.CROP,Material.OAK_LOG,"橡木原木",110,false);
        add(Family.CROP,Material.SPRUCE_LOG,"云杉原木",110,false);
        add(Family.ORE,Material.RAW_IRON,"粗铁",100,false);
        add(Family.ORE,Material.COBBLESTONE,"圆石",12,false);
        add(Family.ORE,Material.COAL,"煤炭",55,false);
        add(Family.ORE,Material.RAW_COPPER,"粗铜",55,false);
        add(Family.ORE,Material.REDSTONE,"红石粉",60,false);
        add(Family.ORE,Material.LAPIS_LAZULI,"青金石",80,false);
        add(Family.ORE,Material.RAW_GOLD,"粗金",155,true);
        add(Family.ORE,Material.QUARTZ,"下界石英",90,true);
        add(Family.ORE,Material.AMETHYST_SHARD,"紫水晶碎片",125,true);
        add(Family.ORE,Material.GLOWSTONE_DUST,"荧石粉",100,true);
        add(Family.ORE,Material.SAND,"沙子",25,false);
        add(Family.ORE,Material.FLINT,"燧石",65,false);
        add(Family.ORE,Material.CLAY_BALL,"黏土球",35,false);
        add(Family.MONSTER,Material.ROTTEN_FLESH,"腐肉",35,false);
        add(Family.MONSTER,Material.BONE,"骨头",60,false);
        add(Family.MONSTER,Material.STRING,"线",60,false);
        add(Family.MONSTER,Material.ARROW,"箭",45,false);
        add(Family.MONSTER,Material.SPIDER_EYE,"蜘蛛眼",90,false);
        add(Family.MONSTER,Material.GUNPOWDER,"火药",100,true);
        add(Family.MONSTER,Material.SLIME_BALL,"黏液球",125,true);
        add(Family.MONSTER,Material.ENDER_PEARL,"末影珍珠",200,true);
        add(Family.MONSTER,Material.BLAZE_ROD,"烈焰棒",240,true);
        add(Family.MONSTER,Material.MAGMA_CREAM,"岩浆膏",180,true);
        add(Family.MONSTER,Material.PHANTOM_MEMBRANE,"幻翼膜",480,true);
        add(Family.MONSTER,Material.GHAST_TEAR,"恶魂之泪",640,true);
        add(Family.ANIMAL,Material.LEATHER,"皮革",180,false);
        add(Family.ANIMAL,Material.FEATHER,"羽毛",100,false);
        add(Family.ANIMAL,Material.EGG,"鸡蛋",90,false);
        add(Family.ANIMAL,Material.WHITE_WOOL,"白色羊毛",120,false);
        add(Family.ANIMAL,Material.BEEF,"生牛肉",120,false);
        add(Family.ANIMAL,Material.PORKCHOP,"生猪排",120,false);
        add(Family.ANIMAL,Material.CHICKEN,"生鸡肉",120,false);
        add(Family.ANIMAL,Material.MUTTON,"生羊肉",120,false);
        add(Family.ANIMAL,Material.INK_SAC,"墨囊",135,false);
        add(Family.ANIMAL,Material.HONEYCOMB,"蜜脾",180,true);
        add(Family.ANIMAL,Material.RABBIT_HIDE,"兔子皮",145,false);
        add(Family.ANIMAL,Material.RABBIT_FOOT,"兔子脚",840,true);
        add(Family.WATER,Material.COD,"生鳕鱼",100,false);
        add(Family.WATER,Material.SALMON,"生鲑鱼",120,false);
        add(Family.WATER,Material.TROPICAL_FISH,"热带鱼",180,false);
        add(Family.WATER,Material.PUFFERFISH,"河豚",220,false);
        add(Family.WATER,Material.PRISMARINE_SHARD,"海晶碎片",140,true);
        add(Family.WATER,Material.PRISMARINE_CRYSTALS,"海晶砂粒",175,true);
        add(Family.WATER,Material.GLOW_INK_SAC,"荧光墨囊",160,true);
    }
    public static List<Job> all(){return List.copyOf(JOBS.values());}
    public static List<Job> family(Family f){return JOBS.values().stream().filter(j->j.family==f).toList();}
    public static Job job(String id){return JOBS.get(id);}
    public static Job byProduct(String id){return PRODUCTS.get(id);}
    public static Job byMaterial(Material m){return MATERIALS.get(m);}
    public static boolean helper(String id){return JOBS.containsKey(id);}
    public static boolean station(String id){return id.equals("depot")||helper(id)||cn.craftwork.rules.Crafting.isStation(id);}
    public static String label(String product){var job=byProduct(product);return job==null?Items.name(product):job.label;}
    public static String duration(long ms){
        long sec=(ms+999)/1000;
        if(sec<60)return sec+" 秒";
        return sec/60+" 分"+(sec%60==0?"":sec%60+" 秒");
    }
    public static boolean valid(String kind,String product){
        var job=job(kind);
        if(job==null)return station(kind)&&product.equals("wheat");
        return job.product.equals(product)||(kind.equals("farmer")&&cn.craftwork.rules.Breeding.CROPS.contains(product));
    }
    public static Style style(ItemStack it){
        return Style.parse(it.getPersistentDataContainer().getOrDefault(key("helper_style"),
            org.bukkit.persistence.PersistentDataType.STRING,"basic"));
    }
    public static ItemStack item(Job job,Style style){
        var stack=tag(Material.BARREL,job.id,1,(style==Style.BASIC?"":style.title+" · ")+job.title(),
            List.of("放下自动积累"+job.label+" · 空手右键收货",
                switch(style){case BASIC->"指南针可查看强化和收回";case GEAR->"机械主轴 · 生产间隔缩短 25%";case RUNE->"微光印记 · 库存容量翻倍";}));
        if(style!=Style.BASIC)stack.editMeta(meta->meta.getPersistentDataContainer().set(key("helper_style"),
            org.bukkit.persistence.PersistentDataType.STRING,style.name().toLowerCase(Locale.ROOT)));
        return stack;
    }
    private Helpers(){}
}
