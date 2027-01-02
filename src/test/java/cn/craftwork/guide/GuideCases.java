package cn.craftwork.guide;

import cn.craftwork.*;
import cn.craftwork.Helpers.Style;
import java.util.*;
import org.bukkit.*;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.Damageable;
import net.kyori.adventure.text.Component;
import static cn.craftwork.Items.*;
import static cn.craftwork.OfflineTest.*;
import static org.junit.jupiter.api.Assertions.*;

public final class GuideCases {
    public static void everyHelper(){
        var who=server.addPlayer("Collector");ticks(2);who.setGameMode(GameMode.SURVIVAL);
        int count=0,special=0;
        for(var family:Helpers.Family.values()){
            int k=0;
            for(var job:Helpers.family(family)){
                int slot=10+k%6+k/6*9;k++;
                var bag=who.getInventory();bag.clear();
                var style=job.advanced()?Style.RUNE:Style.BASIC;
                bag.addItem(ItemStack.of(job.output(),job.cost()),job.advanced()?make("sigil"):ItemStack.of(Material.STICK));
                assertTrue(who.performCommand("wf minions"));click(who,family==Helpers.Family.WATER?29:19+family.ordinal()*2);
                assertTrue(label(top(who).getItem(slot)).contains(job.label()));
                click(who,slot);assertEquals(job.advanced(),top(who).getItem(20)==null);
                assertEquals(job.title(),((Screen)top(who).getHolder()).title);
                click(who,20+style.ordinal()*2);
                var result=find(who,job.id());assertEquals(style,Helpers.style(result));
                assertEquals(1,result.getAmount());assertEquals(Material.BARREL,result.getType());
                assertEquals(0,Backpack.vanilla(job.output(),1).have(who));
                if(job.advanced())special++;count++;
            }
        }
        assertEquals(48,count);assertEquals(13,special);
    }
    public static void materials(){
        var who=server.addPlayer("FullStorage");ticks(2);
        var desk=new HelperDesk(w,null);
        var bag=who.getInventory();who.setGameMode(GameMode.SURVIVAL);
        full(who);var grain=Helpers.job("farmer");var powder=Helpers.job("helper_gunpowder");
        bag.setItem(4,ItemStack.of(Material.WHEAT,10));bag.setItem(5,ItemStack.of(Material.STICK,4));
        assertFalse(desk.create(who,grain,Style.BASIC));
        assertEquals(10,bag.getItem(4).getAmount());assertEquals(4,bag.getItem(5).getAmount());
        bag.setItem(6,null);bag.setItem(4,produce("honey",10));
        assertFalse(desk.create(who,grain,Style.BASIC));assertEquals(10,bag.getItem(4).getAmount());
        bag.setItem(4,ItemStack.of(Material.GUNPOWDER,4));assertFalse(desk.create(who,powder,Style.BASIC));
        bag.setItem(6,ItemStack.of(Material.IRON_BARS));assertFalse(desk.create(who,powder,Style.GEAR));
        assertEquals(4,bag.getItem(4).getAmount());bag.setItem(6,make("shaft"));
        assertTrue(desk.create(who,powder,Style.GEAR));assertEquals(0,Backpack.tagged("shaft",1).have(who));
    }
    public static void packing(){
        var who=server.addPlayer("Compact");ticks(2);who.setGameMode(GameMode.SURVIVAL);
        var bag=who.getInventory();bag.clear();
        assertEquals(14,Packing.PAIRS.size());
        for(var pair:Packing.PAIRS)bag.addItem(ItemStack.of(pair.single(),19));
        bag.addItem(produce("honey",12));
        var renamed=ItemStack.of(Material.COAL,9);renamed.editMeta(m->m.displayName(Component.text("keep")));
        bag.addItem(renamed);bag.setItemInOffHand(ItemStack.of(Material.GOLD_INGOT,18));
        assertEquals(28,Packing.all(who));assertEquals(0,Packing.all(who));
        for(var pair:Packing.PAIRS){
            assertEquals(1,Backpack.vanilla(pair.single(),1).have(who));assertEquals(2,Backpack.vanilla(pair.block(),1).have(who));
            for(int n=0;n<2;n++)assertEquals(1,Packing.change(who,pair,true));
            assertEquals(19,Backpack.vanilla(pair.single(),1).have(who));
            assertEquals(0,Packing.change(who,pair,true));
        }
        assertEquals(18,bag.getItemInOffHand().getAmount());assertTrue(bag.containsAtLeast(renamed,9));
        assertEquals(12,Backpack.tagged("crop_honey",1).have(who));
        who.performCommand("wf pack");click(who,40);assertTrue(w.done(who,"compact"));
        who.setGameMode(GameMode.CREATIVE);assertEquals(0,Packing.change(who,Packing.PAIRS.getFirst(),true));
        who.setGameMode(GameMode.SURVIVAL);full(who);bag.setItem(0,ItemStack.of(Material.COAL_BLOCK,2));
        assertEquals(0,Packing.change(who,Packing.PAIRS.getFirst(),true));assertEquals(2,bag.getItem(0).getAmount());
    }
    public static void equipment(){
        var who=server.addPlayer("Tinkerer");ticks(2);who.setGameMode(GameMode.SURVIVAL);
        var bag=who.getInventory();
        for(var mod:Equipment.Mod.values()){
            bag.clear();
            var tool=ItemStack.of(Material.valueOf("DIAMOND"+mod.suffix));
            tool.editMeta(m->{m.displayName(Component.text("old"));((Damageable)m).setDamage(19);
                m.addEnchant(org.bukkit.enchantments.Enchantment.UNBREAKING,2,true);});
            bag.setItemInMainHand(tool);bag.addItem(make(mod.part),make(mod.part));
            assertFalse(Equipment.install(w,who,mod,tool));assertEquals(2,Backpack.tagged(mod.part,1).have(who));
            bag.setItemInOffHand(ItemStack.of(Material.valueOf("IRON"+mod.suffix)));
            assertFalse(Equipment.install(w,who,mod,tool));
            bag.setItemInOffHand(tool.clone());assertTrue(Equipment.install(w,who,mod,tool));
            var changed=bag.getItemInOffHand();
            assertTrue(mod.installed(changed));assertFalse(mod.installed(bag.getItemInMainHand()));
            assertEquals(tool.getEnchantments(),changed.getEnchantments());assertEquals(19,((Damageable)changed.getItemMeta()).getDamage());
            assertEquals(tool.getItemMeta().displayName(),changed.getItemMeta().displayName());
            assertFalse(Equipment.install(w,who,mod,changed));assertEquals(1,Backpack.tagged(mod.part,1).have(who));
        }
    }
    public static void pages(){
        var who=server.addPlayer("Navigator");ticks(2);who.performCommand("wf");
        var home=(Screen)top(who).getHolder();
        assertEquals(2,home.columns);assertFalse(home.diagram);
        assertEquals(2,DialogPages.lines(home).size());assertEquals(7,home.tiles.size());
        var visit=guide.pages.remember(who,home);
        assertNull(guide.pages.resolve(friend,visit.code()+"21"));
        assertNull(guide.pages.resolve(who,visit.code()+"not-a-slot"));
        assertNull(guide.pages.resolve(who,visit.code()+"54"));
        var next=guide.pages.resolve(who,visit.code()+"20");assertNotNull(next);
        assertNull(guide.pages.resolve(who,visit.code()+"20"));next.run();
        assertTrue(displayed(who).contains("制作小人"));
        var again=guide.pages.remember(who,home);guide.pages.leave(who,true);
        assertNull(guide.pages.resolve(who,again.code()+"4"));
        var prior=guide.pages.remember(who,home);guide.pages.remember(who,home);
        assertNull(guide.pages.resolve(who,prior.code()+"4"));guide.pages.leave(who,true);
        who.performCommand("wf industry");click(who,19);
        assertTrue(((Screen)top(who).getHolder()).diagram);
    }
    public static void startHere(){
        var who=server.addPlayer("FirstTimer");ticks(2);who.setGameMode(GameMode.SURVIVAL);
        use(who,null,guides(who).getFirst(),false);click(who,4);click(who,31);
        assertTrue(label(top(who).getItem(20)).contains("木棍"));click(who,20);
        assertEquals("farmer",id(find(who,"farmer")));assertEquals(1,Backpack.vanilla(Material.STICK,1).have(who));
        assertEquals(0,Backpack.vanilla(Material.WHEAT,1).have(who));
        assertFalse(guide.orders.start(who));assertTrue(who.performCommand("wf"));
        assertTrue(label(top(who).getItem(4)).contains("任务"));
    }
}
