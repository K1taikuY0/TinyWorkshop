package cn.craftwork.industry;

import cn.craftwork.*;
import java.util.*;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public class IndustryPlugin extends WorkshopModule implements WorkshopView {
    public Stations stations;
    public Set<String> features() { return Set.of("helpers","industry","trade","supply"); }
    protected void start() throws Exception {
        stations=new Stations(core);
        listen(stations);listen(new PoweredTools(this,core));
    }
    protected void stop(){if(stations!=null)stations.close();}
    protected boolean use(Player p,Block b,ItemStack item){return b!=null&&stations.click(p,b,item);}
    protected void pulse(long tick){if(tick%2==0)stations.tick();}
    protected void settingsChanged(Settings previous){
        long now=System.currentTimeMillis();
        for(var a:stations.all.values()){
            stations.removeModel(a);
            if(!Stations.helper(a.kind)||a.position.isEmpty())continue;
            a.settle(now,previous);
            a.store=a.store.retime(now,a.period(previous),a.period(core.cfg));
            stations.dirty=true;
        }
        stations.save();
    }
    public List<Entry> entries(Player p){return stations.entries(p);}
    public boolean inspect(Player p,Block b){return new StationPanels(stations).show(p,b);}
    public int collect(Player p){return stations.collect(p);}
}
