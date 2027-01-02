package cn.craftwork;
import cn.craftwork.rules.Crafting;
import cn.craftwork.rules.Breeding;

import java.util.*;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.inventory.*;
import org.bukkit.persistence.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.*;

import static net.kyori.adventure.text.format.NamedTextColor.*;

public final class Items {
    public static final NamespacedKey ID=key("item"), NODE=key("station"), TRAIT=key("animal"), TROPHY=key("trophy");
    public static NamespacedKey key(String s){return new NamespacedKey("tinyworkshop",s);}
    public static NamespacedKey at(String group,org.bukkit.block.Block b) {
        return key(group+"_"+(b.getX()&15)+"_"+b.getY()+"_"+(b.getZ()&15));
    }
    public static Component text(String s,NamedTextColor c){return Component.text(s,c).decoration(TextDecoration.ITALIC,false);}
    public static void msg(org.bukkit.command.CommandSender p,String s){p.sendMessage(text("轻工坊 · ",GOLD).append(text(s,YELLOW)));}
    public static void tip(Player p,String s){p.sendActionBar(text(s,AQUA));}
    public static String id(ItemStack it) {
        if(it==null||it.getType().isAir())return "";
        return it.getPersistentDataContainer().getOrDefault(ID,PersistentDataType.STRING,"");
    }
    public static boolean plain(ItemStack i,Material m){
        return i!=null&&i.getType()==m&&(!i.hasItemMeta()||i.isSimilar(ItemStack.of(m)));
    }
    public static String name(String id){
        var job=Helpers.job(id);
        if(job!=null)return job.title();
        try{
            if(id.length()>0&&Character.isUpperCase(id.charAt(0))){
                var vanilla=Helpers.byMaterial(Material.valueOf(id));
                if(vanilla!=null)return vanilla.label();
            }
        }catch(IllegalArgumentException ignored){}
        return switch(id){
            case "sigil"->"微光印记";case "depot"->"补给柜";case "plume"->"林风羽";
            case "COOKED_COD"->"熟鳕鱼";case "COOKED_SALMON"->"熟鲑鱼";case "COOKED_BEEF"->"牛排";
            case "COOKED_PORKCHOP"->"熟猪排";case "COOKED_MUTTON"->"熟羊肉";case "COOKED_CHICKEN"->"熟鸡肉";
            case "BAKED_POTATO"->"烤马铃薯";case "BREAD"->"面包";case "SWEET_BERRIES"->"甜浆果";
            case "DIAMOND"->"钻石";case "HAY_BLOCK"->"干草捆";case "COAL_BLOCK"->"煤炭块";
            case "IRON_BLOCK"->"铁块";case "GOLD_BLOCK"->"金块";case "RAW_IRON_BLOCK"->"粗铁块";
            case "RAW_COPPER_BLOCK"->"粗铜块";case "RAW_GOLD_BLOCK"->"粗金块";case "COPPER_BLOCK"->"铜块";
            case "LAPIS_BLOCK"->"青金石块";case "EMERALD_BLOCK"->"绿宝石块";case "DIAMOND_BLOCK"->"钻石块";
            case "BONE_BLOCK"->"骨块";case "SLIME_BLOCK"->"黏液块";case "HONEYCOMB_BLOCK"->"蜜脾块";
            case "FLINT"->"燧石";case "PAPER"->"纸";case "FIREWORK_ROCKET"->"烟花火箭";case "CHEST"->"箱子";case "GLASS_BOTTLE"->"玻璃瓶";
            case "LANTERN"->"灯笼";case "CAMPFIRE"->"营火";case "BELL"->"钟";case "PRISMARINE"->"海晶石";
            case "AMETHYST_SHARD"->"紫水晶碎片";case "STONE_BRICKS"->"石砖";case "CARVED_PUMPKIN"->"雕刻南瓜";
            case "BLAST_FURNACE"->"高炉";case "GOLDEN_APPLE"->"金苹果";case "NAME_TAG"->"命名牌";
            case "EXPERIENCE_BOTTLE"->"附魔之瓶";case "ENDER_PEARL"->"末影珍珠";case "LEAD"->"拴绳";
            case "MOSS_BLOCK"->"苔藓块";case "FLOWERING_AZALEA"->"盛开的杜鹃花丛";case "SPYGLASS"->"望远镜";
            case "AMETHYST_BLOCK"->"紫水晶块";
            case "farmer"->"小麦小人"; case "miner"->"铁矿小人";case "hammer"->"蒸汽锤";
            case "assembler"->"装配机";case "shaft"->"机械主轴";case "lamp"->"铜矿灯";
            case "wand"->"微光杖";case "stall"->"小摊";case "crown"->"瓜王冠";case "magnet"->"磁铁矿";
            case "ember"->"炉心火种";case "shell"->"回声螺";case "compass"->"工坊指南针";
            case "WHEAT_SEEDS"->"小麦种子";case "BONE_MEAL"->"骨粉";case "WOODEN_HOE"->"木锄";
            case "PUMPKIN_PIE"->"南瓜派";case "PRISMARINE_SHARD"->"海晶碎片";
            case "wheat","WHEAT"->"小麦";case "honey"->"蜜香麦";case "glow"->"灯穗麦";
            case "tide"->"潮米";case "leaf"->"浮叶稻";case "buoy"->"浮标麦";case "firefly"->"萤叶稻";
            case "SUNFLOWER"->"向日葵";case "GLOW_BERRIES"->"发光浆果";case "KELP"->"海带";case "LILY_PAD"->"睡莲";
            case "RAW_IRON"->"粗铁";case "STICK"->"木棍";case "TORCH"->"火把";case "COPPER_INGOT"->"铜锭";
            case "GOLD_INGOT"->"金锭";case "REDSTONE"->"红石粉";case "COAL"->"煤炭";case "CHARCOAL"->"木炭";
            case "IRON_INGOT"->"铁锭";case "BARREL"->"木桶";case "EMERALD"->"绿宝石";case "REDSTONE_BLOCK"->"红石块";
            case "meal_honey"->"蜜香餐包";case "meal_glow"->"路标餐包";case "meal_tide"->"潮米饭团";
            case "meal_leaf"->"浮叶米糕";case "meal_buoy"->"浮标餐包";case "meal_firefly"->"萤叶米糕";
            default->id;
        };
    }
    public static String effect(String base){
        return switch(base){
            case "honey"->"一份做两块，适合分食";
            case "glow"->"右键路面留下临时方向箭头";
            case "buoy"->"面向水面使用，漂浮箭头指路";
            case "tide"->"吃下获得 45 秒水下呼吸";
            case "leaf"->"吃下获得 45 秒海豚的恩惠";
            case "firefly"->"吃下获得 45 秒水下呼吸和夜视";
            default->"";
        };
    }
    public static String inputs(cn.craftwork.rules.Processing.Recipe recipe) {
        var names=new StringJoiner("、");
        recipe.ingredients().forEach((id,n)->names.add(name(id)+(n==1?"":"×"+n)));
        return names.toString();
    }
    public static ItemStack make(String id){return make(id,1);}
    public static ItemStack make(String id,int amount){
        if(Helpers.helper(id)){
            var it=Helpers.item(Helpers.job(id),Helpers.Style.BASIC);
            it.setAmount(amount);return it;
        }
        Material m=Helpers.station(id)?Material.BARREL:switch(id){
            case "sigil"->Material.AMETHYST_SHARD;case "plume"->Material.FEATHER;
            case "lamp"->Material.LANTERN;case "wand"->Material.BLAZE_ROD;case "magnet"->Material.FLINT;
            case "ember"->Material.BLAZE_POWDER;case "shell"->Material.NAUTILUS_SHELL;
            case "shaft"->Material.IRON_BARS;case "crown"->Material.CARVED_PUMPKIN;
            default->throw new IllegalArgumentException("未知物品 "+id);
        };
        String hint=switch(id){
            case "farmer"->"放下开始产麦 · 空手收货 · 潜行空手收回";
            case "miner"->"放下开始产粗铁 · 空手收货 · 潜行空手收回";
            case "hammer"->"煤或木炭供汽 · /wf industry 查当前加工原料";
            case "assembler"->"蒸汽锤—主轴—装配机 · /wf industry 查原料";
            case "depot"->"收取八格内自己的小人产物 · 指南针右键补给";
            case "plume"->"右键让八格内的伙伴缓降 60 秒 · 冷却 120 秒";
            case "sigil"->"微光路线 · 可做进阶小人、守夜头盔和风行靴";
            case "lamp"->"可直接挂起，微光杖能点亮归途";
            case "shaft"->"水平直线连接蒸汽锤与装配机";
            case "wand"->"右键方块获得夜视 · 点灯笼标记归途";
            case "stall"->"放入商品 · 默认一颗绿宝石换一件";
            case "ember"->"右键让八格内队友获得急迫 60 秒 · 冷却 120 秒";
            case "shell"->"右键分享水下呼吸和夜视 60 秒 · 冷却 120 秒";
            case "crown"->"手持潜行右键佩戴 · /wf crown 取回";
            case "magnet"->"放在副手，主手持镐潜行右键工作台改装";
            default->"";
        };
        return tag(m,id,amount,name(id),List.of(hint));
    }
    public static ItemStack seed(Breeding.Crop crop,int n){
        if(crop.kind().equals("wheat")&&crop.traits().isEmpty())return ItemStack.of(Material.WHEAT_SEEDS,n);
        var lore=new ArrayList<String>();
        if(!crop.traits().isEmpty())lore.add("特性 · "+crop.traits().replace(",","、"));
        lore.add("种在耕地上 · 成熟后采收留种");
        return tag(Material.WHEAT_SEEDS,"seed_"+crop.id(),n,name(crop.kind())+"种子",lore);
    }
    public static ItemStack produce(String kind,int n){
        var job=Helpers.byProduct(kind);
        if(job!=null)return ItemStack.of(job.output(),n);
        if(kind.equals("wheat"))return ItemStack.of(Material.WHEAT,n);
        Material type=switch(kind){
            case "tide","leaf","firefly"->Material.DRIED_KELP;
            default->Material.WHEAT;
        };
        return tag(type,"crop_"+kind,n,name(kind),List.of("右键空炼药锅做料理 · 潜行可授粉",effect(kind)));
    }
    public static ItemStack meal(String kind){
        return tag(Material.BREAD,"meal_"+kind,kind.equals("honey")?2:1,name("meal_"+kind),List.of(effect(kind)));
    }
    public static ItemStack tag(Material type,String id,int n,String name,List<String> lines){
        ItemStack it=ItemStack.of(type,n);
        var meta=it.getItemMeta();
        meta.getPersistentDataContainer().set(ID,PersistentDataType.STRING,id);
        Art.apply(meta,id);
        meta.itemName(text(name,GOLD));
        meta.lore(lines.stream().map(s->text(s,GRAY)).toList());
        meta.setEnchantmentGlintOverride(true);
        it.setItemMeta(meta);
        return it;
    }
    public static void give(Player p,ItemStack it) {
        if(it==null||it.getAmount()<=0)return;
        p.getInventory().addItem(it).values().forEach(left->{
            var drop=p.getWorld().dropItemNaturally(p.getLocation(),left);
            drop.setOwner(p.getUniqueId());
        });
    }
    public static void spend(Player p,int amount){
        ItemStack item=p.getInventory().getItemInMainHand();
        if(amount<1||item.getAmount()<amount)throw new IllegalArgumentException("材料不足");
        if(item.getAmount()==amount)p.getInventory().setItemInMainHand(null);
        else {item.setAmount(item.getAmount()-amount);p.getInventory().setItemInMainHand(item);}
    }
    public static int room(Inventory inv,ItemStack it){
        int space=0;
        for(var item:inv.getStorageContents()){
            if(item==null||item.getType().isAir())space+=Math.min(inv.getMaxStackSize(),it.getMaxStackSize());
            else if(item.isSimilar(it))space+=Math.max(0,Math.min(inv.getMaxStackSize(),it.getMaxStackSize())-item.getAmount());
        }
        return space;
    }
    public static void put(Inventory inv,ItemStack sample,int n){
        while(n>0){
            int k=Math.min(n,sample.getMaxStackSize());
            var stack=sample.clone();
            stack.setAmount(k);
            if(!inv.addItem(stack).isEmpty())throw new IllegalStateException("Inventory capacity changed");
            n-=k;
        }
    }
}
