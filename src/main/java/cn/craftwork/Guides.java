package cn.craftwork;

import java.util.*;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BookMeta;
import org.bukkit.persistence.PersistentDataType;
import static cn.craftwork.Items.*;

/** Only touch our signed books. A bit per volume survives logout and partial deliveries. */
@SuppressWarnings("deprecation")
final class Guides implements Listener {
    private static final NamespacedKey ISSUED=key("starter_guides_v2"), KIND=key("guide_kind");
    private static final String[] TITLES={"工坊手册","观微笔记"};
    private final Workshop plugin;
    private final Set<UUID> waiting=new HashSet<>();
    private final ItemStack[] books=new ItemStack[TITLES.length];

    Guides(Workshop plugin){this.plugin=plugin;}

    private void prepare(int index,List<String> pages){
        var it=ItemStack.of(Material.WRITTEN_BOOK);
        var meta=(BookMeta)it.getItemMeta();
        meta.setTitle(TITLES[index]);meta.setAuthor("轻工坊");meta.setPages(pages);
        meta.getPersistentDataContainer().set(ID,PersistentDataType.STRING,"guide");
        meta.getPersistentDataContainer().set(KIND,PersistentDataType.INTEGER,index);
        it.setItemMeta(meta);
        books[index]=it;
    }
    private static int volume(ItemStack it){
        if(it==null||it.getType()!=Material.WRITTEN_BOOK||!"guide".equals(id(it)))return -1;
        var index=it.getPersistentDataContainer().get(KIND,PersistentDataType.INTEGER);
        if(index!=null)return index>=0&&index<TITLES.length?index:-1;
        // The two books in 0.1.0 shared a single item ID.
        if(it.getItemMeta() instanceof BookMeta meta)
            for(int i=0;i<TITLES.length;i++)if(TITLES[i].equals(meta.getTitle()))return i;
        return -1;
    }
    void online(){
        prepare(0,GuidePages.workshop(plugin.cfg));
        prepare(1,GuidePages.field(plugin.cfg));
        for(Player p:Bukkit.getOnlinePlayers())deliver(p,false);
    }
    void retry(){
        for(UUID uuid:List.copyOf(waiting)){
            var p=Bukkit.getPlayer(uuid);
            if(p==null||!plugin.cfg.in(p.getWorld()))waiting.remove(uuid);
            else if(!p.isDead()&&p.getInventory().firstEmpty()>=0)deliver(p,false);
        }
    }
    void deliver(Player p,boolean manual){
        UUID uuid=p.getUniqueId();
        if(!p.isOnline()||!plugin.cfg.in(p.getWorld())||p.isDead()){waiting.remove(uuid);return;}
        var pd=p.getPersistentDataContainer();
        int flags=manual?0:pd.getOrDefault(ISSUED,PersistentDataType.INTEGER,0);
        var inv=p.getInventory();
        int added=0,updated=0;
        // Include the off hand. A player's own book with an identical title stays intact.
        for(int slot=0;slot<inv.getSize();slot++){
            var old=inv.getItem(slot);int i=volume(old);
            if(i<0)continue;
            flags|=1<<i;
            var meta=(BookMeta)old.getItemMeta();
            if(!meta.getPersistentDataContainer().has(KIND)||!meta.getPages().equals(((BookMeta)books[i].getItemMeta()).getPages())){
                var replacement=books[i].clone();replacement.setAmount(old.getAmount());
                inv.setItem(slot,replacement);updated++;
            }
        }
        for(int i=0;i<books.length;i++){
            if((flags&(1<<i))!=0)continue;
            int slot=inv.firstEmpty();
            if(slot<0||slot>=inv.getStorageContents().length)break;
            inv.setItem(slot,books[i].clone());flags|=1<<i;added++;
        }
        pd.set(ISSUED,PersistentDataType.INTEGER,flags);
        boolean pending=flags!=(1<<books.length)-1;
        boolean newWait=pending&&waiting.add(uuid);
        if(!pending)waiting.remove(uuid);
        if(!manual&&!plugin.cfg.join())return;
        if(added>0||updated>0){
            if(pending)msg(p,"已收到一本指南，手持右键翻阅。");
            else if(manual)msg(p,"已补齐随身指南。手持书右键即可翻阅。");
            else if(added==0)msg(p,"随身指南已更新，手持右键翻阅。");
            else if(plugin.cfg.on("helpers")&&plugin.cfg.on("farm"))
                msg(p,"手持书右键翻阅。《工坊手册》学做小人，《观微笔记》学杂交。丢失可用 /wf books 补领。");
            else msg(p,"两本指南已放入背包。手持书右键翻阅，丢失可用 /wf books 补领。");
        }else if(manual&&!pending)msg(p,"两本指南都在身上，手持右键即可翻阅。");
        if(pending&&(newWait||manual))msg(p,"背包空间不足。腾出 "+(books.length-Integer.bitCount(flags))+" 格后会自动补发指南。");
    }
    private void later(Player p){
        Bukkit.getScheduler().runTask(plugin,()->deliver(p,false));
    }
    @EventHandler(priority=EventPriority.MONITOR)
    public void join(PlayerJoinEvent e){later(e.getPlayer());}
    @EventHandler(priority=EventPriority.MONITOR)
    public void world(PlayerChangedWorldEvent e){later(e.getPlayer());}
    @EventHandler(priority=EventPriority.MONITOR)
    public void respawn(PlayerRespawnEvent e){later(e.getPlayer());}
    @EventHandler public void quit(PlayerQuitEvent e){waiting.remove(e.getPlayer().getUniqueId());}
    @EventHandler(priority=EventPriority.HIGH,ignoreCancelled=true)
    public void death(PlayerDeathEvent e){
        if(e.getKeepInventory()||!plugin.cfg.in(e.getEntity().getWorld()))return;
        // Paper requires every retained stack to also be removed from death drops.
        for(var it=e.getDrops().iterator();it.hasNext();){
            var stack=it.next();
            if(volume(stack)>=0){it.remove();e.getItemsToKeep().add(stack);}
        }
    }
}
