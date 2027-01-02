package cn.craftwork.industry;

import cn.craftwork.BlockPositions;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.type.DaylightDetector;

/** A full hammer cycle uses two units. Adjacent collectors charge independently up to two units per cycle. */
record Solar(int mounted,int online,int strength){
    static final int CAP=16,COST=2;
    static Solar inspect(Block hammer){
        int count=0,power=0,max=0;
        if(hammer.getY()+1>=hammer.getWorld().getMaxHeight())return new Solar(0,0,0);
        for(var face:BlockPositions.HORIZONTAL){
            if(!BlockPositions.loaded(hammer,face,1))continue;
            var base=hammer.getRelative(face);
            if(!BlockPositions.copper(base.getType()))continue;
            var panel=base.getRelative(0,1,0);
            if(panel.getType()!=Material.DAYLIGHT_DETECTOR||!(panel.getBlockData() instanceof DaylightDetector data))continue;
            count++;
            if(data.isInverted())continue;
            max=Math.max(max,data.getPower());
            if(data.getPower()>=8)power++;
        }
        return new Solar(count,Math.min(COST,power),max);
    }
    String status(){
        if(mounted==0)return "锤侧放铜块，铜块上装阳光探测器";
        if(online==0)return "信号 "+strength+"/8 · 等待日照，检查是否反转";
        return "日照 "+strength+" · 每轮充 "+online+" 点，最多接两面";
    }
    static void collect(Stations sites,Stations.Node hammer,Block base){
        if(!hammer.kind.equals("hammer")||hammer.solar>=CAP||base.getType()!=Material.BARREL)return;
        int n=inspect(base).online;
        if(n==0)return;
        hammer.solar=Math.min(CAP,hammer.solar+n);sites.dirty=true;
    }
}
