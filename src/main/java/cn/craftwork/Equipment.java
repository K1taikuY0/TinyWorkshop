package cn.craftwork;

import java.util.*;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.inventory.*;
import org.bukkit.persistence.PersistentDataType;
import static cn.craftwork.Items.*;

/** Installs upgrades on the actual tool. No replacement with a factory-fresh copy. */
public final class Equipment {
    public enum Mod {
        DRILL("连采镐","_PICKAXE","潜行挖矿 · 同矿脉最多连采 9 块","shaft"),
        AXE("伐木斧","_AXE","潜行砍树 · 向上最多 12 节原木","shaft"),
        SIGHT("守夜头盔","_HELMET","戴上后进入暗处自动夜视","sigil"),
        PACE("风行靴","_BOOTS","穿着疾跑，在陆地上获得速度 I","sigil");
        public final String title,suffix,hint,part;
        Mod(String title,String suffix,String hint,String part){
            this.title=title;this.suffix=suffix;this.hint=hint;this.part=part;
        }
        public boolean magic(){return part.equals("sigil");}
        public boolean fits(ItemStack i){return i!=null&&i.getType().name().endsWith(suffix)&&i.getAmount()==1&&id(i).isEmpty();}
        public NamespacedKey tag(){return key("mod_"+name().toLowerCase(Locale.ROOT));}
        public boolean installed(ItemStack i){return fits(i)&&i.getPersistentDataContainer().has(tag());}
        public String typeName(){return switch(this){case DRILL->"镐";case AXE->"斧";case SIGHT->"头盔";case PACE->"靴子";};}
    }
    public static ItemStack target(Player p,Mod mod){
        var bag=p.getInventory();
        if(mod.fits(bag.getItemInOffHand()))return bag.getItemInOffHand();
        return null;
    }
    public static boolean install(Workshop core,Player p,Mod mod,ItemStack expected){
        if(!p.isOnline()||p.isDead()||!core.cfg.in(p.getWorld())||!core.on(mod.magic()?"magic":"industry"))return false;
        if(p.getGameMode()!=GameMode.SURVIVAL){msg(p,"请在生存模式改装。");return false;}
        var item=target(p,mod);
        if(item==null||expected==null||!item.equals(expected)){
            msg(p,"请把要改装的"+mod.typeName()+"放在副手，重新打开改装页。");return false;
        }
        if(mod.installed(item)){msg(p,"这件装备已经改装过了。");return false;}
        var bag=p.getInventory();
        var copy=item.clone();var meta=copy.getItemMeta();
        var lore=new ArrayList<>(meta.hasLore()?Objects.requireNonNull(meta.lore()):List.<net.kyori.adventure.text.Component>of());
        lore.add(text(mod.title+" · "+mod.hint,net.kyori.adventure.text.format.NamedTextColor.AQUA));
        meta.lore(lore);
        meta.getPersistentDataContainer().set(mod.tag(),PersistentDataType.BYTE,(byte)1);
        if(!copy.setItemMeta(meta))return false;
        if(Backpack.trade(p,List.of(Backpack.tagged(mod.part,1)),List.of())!=Backpack.Result.OK){
            msg(p,"背包中缺少"+name(mod.part)+"。");return false;
        }
        bag.setItemInOffHand(copy);
        core.achieve(p,mod.magic()?"wear":"tool");
        msg(p,"已改装为"+mod.title+"。"+mod.hint);return true;
    }
    private Equipment(){}
}
