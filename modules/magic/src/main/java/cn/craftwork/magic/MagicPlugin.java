package cn.craftwork.magic;

import cn.craftwork.*;
import java.util.*;
import org.bukkit.Bukkit;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;

public class MagicPlugin extends WorkshopModule implements Listener {
    public Magic magic;
    Spellcraft spells;
    public Set<String> features(){return Set.of("magic");}
    protected void start(){
        spells=new Spellcraft(core);magic=new Magic(core);listen(magic);listen(this);
        for(var world:Bukkit.getWorlds())for(var c:world.getLoadedChunks())magic.restore(c);
    }
    protected void pulse(long tick){magic.tick();if(tick%4==0)spells.pulse();}
    @Override protected boolean markedLight(Block b){return spells.marked(b);}
    @Override protected boolean inspect(Player p,Block b){
        if(!core.on("magic"))return false;
        var panel=core.panel().orElse(null);if(panel==null)return false;
        if(Magic.lantern(b)){
            boolean lit=b.getChunk().getPersistentDataContainer().has(Items.at("beacon",b));
            var options=new ArrayList<>(List.of(
                new Panel.Button(20,b.getType(),"mark",lit?"已标记":"还未标记",
                    List.of("用微光杖右键标记，潜行右键解除","标记三盏相邻不超过八格的灯","在第一盏五格内敲钟，可传递微光"),null),
                new Panel.Button(24,org.bukkit.Material.CAMPFIRE,"ward","搭建守夜灯阵",List.of("› 查看俯视图"),
                    ()->core.dispatch(p,"ward"))));
            if(lit)options.add(new Panel.Button(31,org.bukkit.Material.AMETHYST_SHARD,"inscribe","制作 1 枚微光印记",
                List.of("消耗紫水晶碎片、发光浆果各一份","只需要这盏标记过的灯笼"),()->{
                    if(spells.inscribe(p,b))p.closeInventory();
                }));
            panel.show(p,"引路灯",options);return true;
        }
        if(b.getType()!=org.bukkit.Material.CAMPFIRE&&b.getType()!=org.bukkit.Material.SOUL_CAMPFIRE)return false;
        var actions=new ArrayList<Panel.Button>();
        for(var side:BlockPositions.HORIZONTAL){
            int slot=switch(side){case NORTH->4;case SOUTH->40;case WEST->20;default->24;};
            var lamp=BlockPositions.loaded(b,side,2)?b.getRelative(side,2):null;
            boolean placed=Magic.lantern(lamp);
            boolean marked=placed&&lamp.getChunk().getPersistentDataContainer().has(Items.at("beacon",lamp));
            String direction=switch(side){case NORTH->"北";case SOUTH->"南";case WEST->"西";default->"东";};
            actions.add(new Panel.Button(slot,placed?lamp.getType():org.bukkit.Material.RED_STAINED_GLASS_PANE,
                placed?"mark":"missing",direction+" · "+(marked?"已标记":placed?"需要标记":"缺灯笼"),
                List.of("同一高度，距营火两格","坐标 "+(b.getX()+side.getModX()*2)+" "+b.getY()+" "+(b.getZ()+side.getModZ()*2)),null));
        }
        actions.add(new Panel.Button(22,b.getType(),"ward","守夜灯阵 · 现场检查",
            List.of("用杖标记四盏灯笼，点燃营火","拿微光杖右键营火激活","› 点击查看完整摆法"),()->core.dispatch(p,"ward")));
        actions.add(new Panel.Button(31,org.bukkit.Material.AMETHYST_BLOCK,"garden",
            GardenWard.base(b)?"丰壤已就绪":"丰壤 · 营火下放紫水晶块",
            List.of("激活灯阵时，九格见方内最多十二株作物生长","› 查看摆法和作物"),()->core.dispatch(p,"ward")));
        panel.show(p,"灯阵 · 北朝上",actions);return true;
    }
    protected boolean use(Player p,Block b,ItemStack item){
        if(b!=null&&p.isSneaking()&&Items.plain(item,org.bukkit.Material.AMETHYST_SHARD)&&core.on("magic")&&spells.marked(b)){
            spells.inscribe(p,b);return true;
        }
        return magic.click(p,b,item);
    }
    @EventHandler public void quit(PlayerQuitEvent e){magic.cooldowns.remove(e.getPlayer().getUniqueId());}
}
