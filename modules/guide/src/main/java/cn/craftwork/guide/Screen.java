package cn.craftwork.guide;

import cn.craftwork.Art;
import java.util.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.inventory.*;
import static cn.craftwork.Items.*;
import static net.kyori.adventure.text.format.NamedTextColor.*;

/** The holder owns the actions. Neither names nor lore received from the client authorize anything. */
public final class Screen implements InventoryHolder {
    final UUID owner;
    final String title;
    final Map<Integer,String> models=new HashMap<>();
    final GuidePlugin source;
    private final Inventory contents;
    private final Map<Integer,Runnable> actions=new HashMap<>();
    record Tile(int slot,Material icon,String model,String title,NamedTextColor color,List<String> notes,boolean clickable){}
    final SortedMap<Integer,Tile> tiles=new TreeMap<>();
    final List<String> intro=new ArrayList<>();
    int columns=2;
    boolean diagram,busy;
    Screen head(String... lines){intro.addAll(List.of(lines));return this;}
    Screen columns(int n){columns=n;return this;}
    Screen grid(){diagram=true;return this;}

    Screen(GuidePlugin source,Player p,String title){
        this.source=source;this.title=title;
        owner=p.getUniqueId();
        contents=Bukkit.createInventory(this,54,text("轻工坊  ›  "+title,DARK_GRAY));
        var glass=ItemStack.of(Material.CYAN_STAINED_GLASS_PANE);
        glass.editMeta(m->m.itemName(Component.empty()));
        for(int i:new int[]{0,1,7,8,45,46,52,53})contents.setItem(i,glass);
        button(53,Material.BARRIER,"close","关闭",RED,p::closeInventory,"也可以按 Esc");
    }
    @Override public Inventory getInventory(){return contents;}
    Runnable action(int index){return actions.get(index);}
    void button(int slot,Material icon,String model,String title,NamedTextColor color,Runnable click,String... notes){
        tiles.put(slot,new Tile(slot,icon,"menu_"+model,title,color,Arrays.stream(notes).filter(Objects::nonNull).toList(),click!=null));
        ItemStack stack=ItemStack.of(icon);
        var meta=stack.getItemMeta();
        models.put(slot,"menu_"+model);
        Art.apply(meta,models.get(slot));
        meta.itemName(text(title,color));
        List<Component> lore=new ArrayList<>();
        for(String line:notes){
            if(line==null)continue;
            var tint=line.startsWith("›")?YELLOW:line.startsWith("✓")?GREEN:
                line.startsWith("缺")||line.startsWith("！")?RED:GRAY;
            lore.add(text(line,tint));
        }
        meta.lore(lore);stack.setItemMeta(meta);
        contents.setItem(slot,stack);
        if(click==null)actions.remove(slot);else actions.put(slot,click);
    }
    void nav(int slot,Material icon,String model,String label,Runnable run,String... notes){
        button(slot,icon,model,label,AQUA,run,notes);
    }
    void open(Player p){
        if(p.isOnline()&&owner.equals(p.getUniqueId())&&!p.isDead())source.present(p,this);
    }
}
