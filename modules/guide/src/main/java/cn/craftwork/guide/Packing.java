package cn.craftwork.guide;

import cn.craftwork.*;
import java.util.*;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.inventory.*;
import static cn.craftwork.Items.*;

final class Packing {
    record Pair(Material single,Material block){}
    static final List<Pair> PAIRS=List.of(
        new Pair(Material.COAL,Material.COAL_BLOCK),new Pair(Material.RAW_IRON,Material.RAW_IRON_BLOCK),
        new Pair(Material.RAW_COPPER,Material.RAW_COPPER_BLOCK),new Pair(Material.RAW_GOLD,Material.RAW_GOLD_BLOCK),
        new Pair(Material.IRON_INGOT,Material.IRON_BLOCK),new Pair(Material.GOLD_INGOT,Material.GOLD_BLOCK),
        new Pair(Material.COPPER_INGOT,Material.COPPER_BLOCK),new Pair(Material.REDSTONE,Material.REDSTONE_BLOCK),
        new Pair(Material.LAPIS_LAZULI,Material.LAPIS_BLOCK),new Pair(Material.DIAMOND,Material.DIAMOND_BLOCK),
        new Pair(Material.EMERALD,Material.EMERALD_BLOCK),new Pair(Material.WHEAT,Material.HAY_BLOCK),
        new Pair(Material.SLIME_BALL,Material.SLIME_BLOCK),new Pair(Material.BONE_MEAL,Material.BONE_BLOCK));
    static int change(Player p,Pair pair,boolean unpack){
        if(p.getGameMode()!=GameMode.SURVIVAL||p.isDead()||!p.isOnline()||!PAIRS.contains(pair))return 0;
        Material from=unpack?pair.block:pair.single;
        int have=Backpack.vanilla(from,1).have(p);
        int groups=unpack?Math.min(1,have):have/9;
        if(groups==0)return 0;
        List<ItemStack> gains=new ArrayList<>();
        Material to=unpack?pair.single:pair.block;
        for(int n=unpack?9:groups;n>0;n-=64)gains.add(ItemStack.of(to,Math.min(64,n)));
        var result=Backpack.trade(p,List.of(Backpack.vanilla(from,unpack?1:groups*9)),gains);
        return result==Backpack.Result.OK?groups:0;
    }
    static int all(Player p){
        int total=0;for(var pair:PAIRS)total+=change(p,pair,false);return total;
    }
    private Packing(){}
}
