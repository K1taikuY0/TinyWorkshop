package cn.craftwork.guide;

import io.papermc.paper.connection.PlayerGameConnection;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.event.player.PlayerCustomClickEvent;
import io.papermc.paper.registry.data.dialog.*;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import java.util.*;
import net.kyori.adventure.text.Component;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import static cn.craftwork.Items.*;
import static net.kyori.adventure.text.format.NamedTextColor.*;

/** Plain-text buttons for navigation. Only diagrams and spatial inventories use a chest. */
final class DialogPages implements Listener {
    private final GuidePlugin guide;
    private final Map<UUID,Visit> visits=new HashMap<>();
    private final Set<UUID> useChest=new HashSet<>();
    private boolean available;
    record Visit(String code,Screen sheet,long until) {}
    DialogPages(GuidePlugin guide){this.guide=guide;}
    void prepare(){
        try{
            var heading=DialogBase.builder(text("轻工坊",GOLD)).pause(false).canCloseWithEscape(true)
                .body(List.of(DialogBody.plainMessage(text("选择玩法",WHITE),280))).build();
            var btn=ActionButton.builder(text("小人",AQUA)).width(140)
                .action(DialogAction.customClick(key("page/ready/1"),null)).build();
            var type=DialogType.multiAction(List.of(btn),ActionButton.builder(text("关闭",WHITE)).width(100).build(),1);
            Objects.requireNonNull(Dialog.create(factory->factory.empty().base(heading).type(type)));
            available=true;
            guide.getLogger().info("原版文字面板已就绪 · 五大分类 · 摆法图保留格子");
        }catch(RuntimeException|LinkageError error){
            available=false;
            guide.getLogger().warning("当前环境使用精简格子面板 · "+error.getClass().getSimpleName());
        }
    }
    boolean ready(){return available;}
    boolean toggle(Player p){
        if(!useChest.add(p.getUniqueId()))useChest.remove(p.getUniqueId());
        return useChest.contains(p.getUniqueId());
    }
    void leave(Player p,boolean clear){
        if(clear)useChest.remove(p.getUniqueId());
        var old=visits.remove(p.getUniqueId());
        if(available&&old!=null&&p.isOnline())p.closeDialog();
    }
    void expire(){
        long now=System.currentTimeMillis();
        visits.values().removeIf(v->v.until<now);
    }
    Visit remember(Player p,Screen sheet){
        var v=new Visit("page/"+UUID.randomUUID()+"/",sheet,System.currentTimeMillis()+300000);
        visits.put(p.getUniqueId(),v);return v;
    }
    Runnable resolve(Player p,String id){
        Visit v=visits.get(p.getUniqueId());
        if(v==null||!v.sheet.owner.equals(p.getUniqueId())||v.until<System.currentTimeMillis()||!id.startsWith(v.code))return null;
        int slot;
        try{slot=Integer.parseInt(id.substring(v.code.length()));}catch(NumberFormatException invalid){return null;}
        Runnable action=v.sheet.action(slot);
        if(action==null||!visits.remove(p.getUniqueId(),v))return null;
        return action;
    }
    @EventHandler public void press(PlayerCustomClickEvent event){
        var id=event.getIdentifier();
        if(!id.namespace().equals("tinyworkshop")||!id.value().startsWith("page/")||
            !(event.getCommonConnection() instanceof PlayerGameConnection conn))return;
        var p=conn.getPlayer();
        Bukkit.getScheduler().runTask(guide,()->{
            if(!guide.available(p))return;
            var action=resolve(p,id.value());
            if(action!=null)action.run();
        });
    }
    private static ActionButton action(Screen.Tile tile,Visit visit,int width){
        var button=ActionButton.builder(text(tile.title(),tile.color())).width(width);
        if(!tile.notes().isEmpty())button.tooltip(text(String.join("\n",tile.notes()),WHITE));
        if(tile.slot()!=53)button.action(DialogAction.customClick(key(visit.code+tile.slot()),null));
        return button.build();
    }
    static boolean summary(Screen.Tile tile){
        if(!tile.clickable())return true;
        if(tile.model().startsWith("menu_care_")||tile.model().equals("menu_inscribe")||tile.model().startsWith("menu_bind_")||tile.model().equals("menu_install"))return true;
        return switch(tile.model()){
            case "menu_connect","menu_stove","menu_machine_status","menu_collect_one","menu_offer","menu_upgrade","menu_buy","menu_summon_pumpkin",
                 "menu_summon_forge_boss","menu_summon_tide_boss","menu_summon_grove_boss","menu_station_wheat","menu_station_raw_iron"->true;
            default->tile.model().startsWith("menu_station_")
                ||tile.model().startsWith("menu_goal_")&&tile.slot()==4;
        };
    }
    static List<Component> lines(Screen page){
        List<Component> lines=new ArrayList<>();
        for(int i=0;i<page.intro.size();i++)lines.add(text(page.intro.get(i),i==0?YELLOW:WHITE));
        for(var tile:page.tiles.values()){
            if(!summary(tile)||tile.slot()>=45)continue;
            var line=text(tile.title(),tile.color());
            for(var note:tile.notes()){
                if(note.startsWith("›")||tile.title().contains(note))continue;
                if(tile.model().equals("menu_upgrade")&&note.startsWith("消耗 "))continue;
                line=line.append(text("  "+note,note.startsWith("缺")?RED:WHITE));
            }
            lines.add(line);
        }
        return lines;
    }
    private Dialog render(Visit v){
        var s=v.sheet;
        List<DialogBody> body=new ArrayList<>();
        for(var c:lines(s))body.add(DialogBody.plainMessage(c,310));
        var heading=DialogBase.builder(text(s.title,GOLD)).pause(false).canCloseWithEscape(true)
            .afterAction(DialogBase.DialogAfterAction.CLOSE).body(body).build();
        var choices=new ArrayList<ActionButton>();
        int width=s.columns==1?290:s.columns==3?95:143;
        for(var tile:s.tiles.values()){
            if(tile.slot()!=53&&tile.clickable())choices.add(action(tile,v,width));
        }
        var exit=action(s.tiles.get(53),v,125);
        var type=choices.isEmpty()?DialogType.notice(exit):DialogType.multiAction(choices,exit,s.columns);
        return Dialog.create(factory->factory.empty().base(heading).type(type));
    }
    void show(Player p,Screen sheet){
        visits.remove(p.getUniqueId());
        if(available&&!sheet.diagram&&!useChest.contains(p.getUniqueId())){
            try{
                var dialog=render(remember(p,sheet));
                var top=p.getOpenInventory().getTopInventory();
                if(top!=null&&top.getType()!=org.bukkit.event.inventory.InventoryType.CRAFTING)p.closeInventory();
                p.showDialog(dialog);return;
            }catch(RuntimeException|LinkageError error){
                visits.remove(p.getUniqueId());useChest.add(p.getUniqueId());
                guide.getLogger().warning("已切换为精简格子面板 · "+error.getClass().getSimpleName());
            }
        }
        p.openInventory(sheet.getInventory());
    }
}
