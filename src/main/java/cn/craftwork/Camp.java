package cn.craftwork;

import org.bukkit.entity.Player;

/** Read the same persistent milestones for the guide and the placement limit. No second player database. */
public final class Camp {
    private Camp(){}
    public static boolean growing(Workshop w,Player p){return w.done(p,"harvest")||w.done(p,"fishing")||w.cfg.breeding().routes().stream()
        .anyMatch(r->p.getPersistentDataContainer().has(Items.key("grown_"+r.result())));}
    public static boolean processing(Workshop w,Player p){return w.done(p,"linked_batch")||w.done(p,"stove");}
    public static boolean champion(Workshop w,Player p){
        return p.getPersistentDataContainer().has(Items.key("first_win"))||w.done(p,"pumpkin")||w.done(p,"forge_boss")||w.done(p,"tide_boss")||w.done(p,"grove_boss");
    }
    public static boolean settled(Workshop w,Player p){return w.done(p,"depot_delivery")&&growing(w,p);}
    public static boolean expedition(Workshop w,Player p){return processing(w,p)&&champion(w,p);}
    public static int slots(Workshop w,Player p){
        int earned=(settled(w,p)?1:0)+(expedition(w,p)?1:0);
        return w.cfg.limit()+Math.min(earned,w.cfg.campBonus());
    }
}
