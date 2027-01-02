package cn.craftwork;

import java.util.*;
import org.bukkit.block.Block;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

/** A leaf depends only on TinyWorkshop. Never call a sibling plugin's implementation. */
public abstract class WorkshopModule extends JavaPlugin {
    protected Workshop core;
    public abstract Set<String> features();
    protected abstract void start() throws Exception;
    protected String diagnostic(){return "";}
    protected void stop() {}
    protected void pulse(long halfSeconds) {}
    protected void settingsChanged(Settings previous) {}
    protected boolean markedLight(Block block) { return false; }
    protected boolean inspect(Player player, Block block) { return false; }
    protected boolean use(Player player, Block block, ItemStack mainHand) { return false; }
    protected boolean command(CommandSender who, String action, String[] args) { return false; }
    protected void achieved(Player player, String event) {}
    protected void listen(Listener listener) {
        getServer().getPluginManager().registerEvents(listener,this);
    }

    @Override public final void onEnable() {
        if (!(getServer().getPluginManager().getPlugin("TinyWorkshop") instanceof Workshop parent) || !parent.isEnabled())
            throw new IllegalStateException("请先加载 TinyWorkshop 核心");
        core=parent;
        try {
            start();
            core.attach(this);
        } catch (Exception ex) {
            throw new IllegalStateException(getName()+" 初始化失败",ex);
        }
    }
    @Override public final void onDisable() {
        if(core==null)return;
        core.detach(this);
        stop();
    }
}
