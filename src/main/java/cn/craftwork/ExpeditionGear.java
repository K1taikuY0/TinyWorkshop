package cn.craftwork;

import java.util.*;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import static cn.craftwork.Items.*;

/** An earned blueprint can be applied with either production route. */
public enum ExpeditionGear {
    REAPER("垄作锄","锄","_HOE",Material.IRON_HOE,"farm","replant","用锄头收一次成熟作物并自动补种",
        "正常收割会顺带收同种成熟作物，最多九格","只收原版农作物，潜行清田时停用"),
    HUNTER("巡猎弓","弓","BOW",Material.BOW,"wild","hunter","击败四种野外变体",
        "满弓射中十格以外的怪物，伤害提高两成","命中的怪物发光四秒，便于继续瞄准"),
    HEART("守心胸甲","胸甲","_CHESTPLATE",Material.IRON_CHESTPLATE,"tower","tower","守住长明灯塔",
        "受伤后剩余生命不超过三成时触发","恢复 II 与抗性 I 持续五秒，冷却两分钟");
    public final String title,target,suffix,feature,event,requirement,first,second;
    public final Material icon;
    ExpeditionGear(String title,String target,String suffix,Material icon,String feature,String event,String need,String first,String second){
        this.title=title;this.target=target;this.suffix=suffix;this.icon=icon;this.feature=feature;this.event=event;
        requirement=need;this.first=first;this.second=second;
    }
    public String code(){return name().toLowerCase(Locale.ROOT);}
    private NamespacedKey mark(){return key("expedition_"+code());}
    public boolean fits(ItemStack item){
        if(item==null||item.getAmount()!=1||!id(item).isEmpty())return false;
        return this==HUNTER?item.getType()==Material.BOW:item.getType().name().endsWith(suffix);
    }
    public boolean installed(ItemStack item){return fits(item)&&item.getPersistentDataContainer().has(mark());}
    public boolean unlocked(Workshop w,Player p){return w.on(feature)&&w.done(p,event);}
    public static boolean choice(Workshop w,String part){
        return switch(part){
            case "shaft"->w.on("industry");
            case "sigil"->w.on("magic");
            case "IRON_INGOT"->!w.on("industry")&&!w.on("magic");
            default->false;
        };
    }
    public static Backpack.Cost cost(String part){
        return part.equals("IRON_INGOT")?Backpack.vanilla(Material.IRON_INGOT,4):Backpack.tagged(part,1);
    }
    public String install(Workshop w,Player p,String part,ItemStack expected){
        if(!p.isOnline()||!w.cfg.in(p.getWorld())||p.isDead()||p.getGameMode()!=GameMode.SURVIVAL||!unlocked(w,p)
            ||!choice(w,part))return "前置条件未满足或玩法已暂停";
        var bag=p.getInventory();var hand=bag.getItemInOffHand();
        if(!fits(hand)||installed(hand)||!hand.equals(expected))return "副手装备已变化或已经改装，请重新查看";
        var copy=hand.clone();var meta=copy.getItemMeta();
        var lore=new ArrayList<>(meta.hasLore()?Objects.requireNonNull(meta.lore()):List.<net.kyori.adventure.text.Component>of());
        lore.add(text(title+" · "+first,net.kyori.adventure.text.format.NamedTextColor.AQUA));
        lore.add(text(second,net.kyori.adventure.text.format.NamedTextColor.GRAY));
        meta.lore(lore);meta.getPersistentDataContainer().set(mark(),PersistentDataType.BYTE,(byte)1);
        if(!copy.setItemMeta(meta)||Backpack.trade(p,List.of(cost(part)),List.of())!=Backpack.Result.OK)return "材料不足，装备未改动";
        bag.setItemInOffHand(copy);
        w.achieve(p,"equip_"+code());return "改装完成 · "+title;
    }
}
