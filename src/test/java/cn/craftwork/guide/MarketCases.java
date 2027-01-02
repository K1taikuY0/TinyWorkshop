package cn.craftwork.guide;

import cn.craftwork.*;
import static cn.craftwork.OfflineTest.*;
import static cn.craftwork.Items.*;
import static org.junit.jupiter.api.Assertions.*;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import java.nio.file.*;
import java.time.*;
import java.util.*;

public final class MarketCases {
    private static Clock clock(int days){
        return Clock.fixed(Instant.parse("2027-01-03T16:00:00Z").plus(Duration.ofDays(days)),Guild.ZONE);
    }
    public static void calendar(){
        long monday=clock(0).millis();
        assertEquals(Guild.week(monday)-7,Guild.week(monday-1));
        assertEquals(Guild.week(monday),Guild.week(clock(6).millis()));
        assertEquals(Guild.week(monday)+7,Guild.week(clock(7).millis()));
        assertEquals(Guild.day(monday)-1,Guild.day(monday-1));
        var all=new HashSet<String>();
        for(int i=0;i<3;i++){
            var state=new Projects.State(Guild.week(clock(i*7).millis()),0,Map.of());
            all.add(state.plan().title());
            for(var parcel:state.plan().options())assertNotEquals(parcel.item().name(),name(parcel.item().name()));
        }
        assertEquals(3,all.size());
    }
    public static void project(Path dir)throws Exception{
        var first=server.addPlayer("Builder");var late=server.addPlayer("After");
        first.setGameMode(GameMode.SURVIVAL);late.setGameMode(GameMode.SURVIVAL);
        var path=dir.resolve("weekly.yml");var ledger=new Projects(w,path,clock(0));var s=ledger.state();
        var parcel=s.plan().options().getFirst();var bag=first.getInventory();bag.clear();
        int n=parcel.amount();long week=s.week();
        bag.setItemInOffHand(ItemStack.of(parcel.item(),n));
        ledger.contribute(first,week,parcel,1);assertEquals(0,ledger.state().total());
        bag.setItem(2,ItemStack.of(parcel.item(),n*2));ledger.contribute(first,week,parcel,3);
        assertEquals(n*2,parcel.cost(1).have(first));assertEquals(0,ledger.state().total());
        bag.clear();
        for(int i=0;i<3;i++){
            int left=4*n;
            while(left>0){int take=Math.min(64,left);bag.addItem(ItemStack.of(parcel.item(),take));left-=take;}
            ledger.contribute(first,week,parcel,4);
        }
        assertEquals(4,Guild.balance(first));assertEquals(12,ledger.state().total());
        var restored=new Projects(w,path,clock(6));assertEquals(12,restored.state().own(first));
        restored.claim(first,week);restored.claim(first,week);assertEquals(10,Guild.balance(first));
        late.getInventory().setItem(3,ItemStack.of(parcel.item(),n*2));
        restored.claim(late,week);assertEquals(0,Guild.balance(late));
        restored.contribute(late,week,parcel,2);assertEquals(12,restored.state().total());
        restored.contribute(late,week,parcel,1);restored.contribute(late,week,parcel,1);
        restored.claim(late,week);assertEquals(7,Guild.balance(late));assertEquals(n,parcel.cost(1).have(late));
        var stale=new Projects(w,path,clock(7));assertEquals(0,stale.state().total());
        stale.contribute(late,week,parcel,1);assertEquals(n,parcel.cost(1).have(late));
        assertNull(new Projects(w,path,clock(-1)).state());
    }
    public static void storageFailure(Path dir)throws Exception{
        var blocked=dir.resolve("not-a-folder");
        var ledger=new Projects(w,blocked.resolve("ledger.yml"),clock(0));
        Files.writeString(blocked,"keep");
        var player=server.addPlayer("Saver");player.setGameMode(GameMode.SURVIVAL);var slot=ledger.state().plan().options().getFirst();
        player.getInventory().setItem(5,ItemStack.of(slot.item(),slot.amount()));
        ledger.contribute(player,ledger.state().week(),slot,1);
        assertEquals(slot.amount(),slot.cost(1).have(player));assertEquals(0,ledger.state().total());assertEquals(0,Guild.balance(player));
        assertEquals("keep",Files.readString(blocked));
    }
    public static void redeem(){
        var who=server.addPlayer("Trader");ticks(2);who.setGameMode(GameMode.SURVIVAL);
        Guild.earn(w,who,20);var bag=who.getInventory();bag.clear();full(who);
        var market=guide.market;
        market.buy(who,Market.STOCK.getFirst());assertEquals(20,Guild.balance(who));
        bag.clear();who.performCommand("wf market");click(who,20);click(who,10);click(who,22);
        assertEquals(18,Guild.balance(who));assertEquals(32,Backpack.vanilla(Material.TORCH,1).have(who));
        who.performCommand("wf market");click(who,22);click(who,19);
        assertTrue(Guild.Skill.HARVEST.active(w,who));assertEquals(12,Guild.balance(who));
        market.train(who,Guild.Skill.SUPPLY,true);market.train(who,Guild.Skill.SUPPLY,true);
        assertFalse(Guild.Skill.HARVEST.active(w,who));assertTrue(Guild.Skill.SUPPLY.active(w,who));
        assertEquals(6,Guild.balance(who));
        market.train(who,Guild.Skill.HARVEST,false);assertEquals(6,Guild.balance(who));
        who.setGameMode(GameMode.CREATIVE);market.buy(who,Market.STOCK.getFirst());assertEquals(6,Guild.balance(who));
        who.setGameMode(GameMode.SURVIVAL);bag.clear();var order=guide.orders.today().getFirst();
        bag.addItem(ItemStack.of(order.material(),order.amount()));assertTrue(guide.orders.submit(who,order));
        assertFalse(guide.orders.submit(who,order));assertEquals(7,Guild.balance(who));
    }
}
