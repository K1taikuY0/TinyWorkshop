package cn.craftwork;

import java.util.List;
import org.bukkit.Material;
import org.bukkit.entity.Player;

/** Optional contextual panels. Never carry a mutable machine or inventory across the UI boundary. */
public interface Panel {
    record Button(int slot,Material icon,String model,String title,List<String> notes,Runnable click) {
        public Button { notes=List.copyOf(notes); }
    }
    default void dismiss(Player player){}
    void show(Player player,String title,List<Button> buttons);
}
