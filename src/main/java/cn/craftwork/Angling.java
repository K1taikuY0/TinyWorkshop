package cn.craftwork;

import java.util.*;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import static cn.craftwork.Items.*;

public final class Angling {
    public static final NamespacedKey ROD=key("tide_rod");
    public static final String COST="生鳕鱼 × 2、生鲑鱼 × 2、线 × 1";
    public static final String EFFECT="最长等待缩短 20% · 咬钩时提醒收竿";
    public static boolean fitted(ItemStack item){
        return item!=null&&item.getType()==Material.FISHING_ROD&&item.getPersistentDataContainer().has(ROD);
    }
    public static boolean install(Workshop w,Player p,ItemStack before){
        if(!w.on("farm")||!w.cfg.in(p.getWorld())||!p.isOnline()||p.isDead()||p.getGameMode()!=GameMode.SURVIVAL)return false;
        var bag=p.getInventory();var rod=bag.getItemInOffHand();
        if(!rod.equals(before)||rod.getType()!=Material.FISHING_ROD||rod.getAmount()!=1||!id(rod).isEmpty()||fitted(rod)){
            msg(p,"请将一把未改装的原版钓鱼竿放在副手，再打开面板。");return false;
        }
        var copy=rod.clone();var meta=copy.getItemMeta();
        var lore=new ArrayList<>(meta.hasLore()?Objects.requireNonNull(meta.lore()):List.<net.kyori.adventure.text.Component>of());
        lore.add(text("潮声钓竿 · "+EFFECT,net.kyori.adventure.text.format.NamedTextColor.AQUA));
        meta.lore(lore);meta.getPersistentDataContainer().set(ROD,PersistentDataType.BYTE,(byte)1);
        if(!copy.setItemMeta(meta))return false;
        if(Backpack.trade(p,List.of(Backpack.vanilla(Material.COD,2),Backpack.vanilla(Material.SALMON,2),
                Backpack.vanilla(Material.STRING,1)),List.of())!=Backpack.Result.OK){
            msg(p,"需要 "+COST+"。");return false;
        }
        bag.setItemInOffHand(copy);
        msg(p,"已改装潮声钓竿。"+EFFECT);return true;
    }
    private Angling(){}
}
