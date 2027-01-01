package cn.craftwork;

import java.util.*;

final class Core {
    static final List<String> CROPS = List.of("wheat","honey","glow","tide","leaf","buoy","firefly");
    static final List<String> TRAITS = List.of("丰产","速生","巨大");
    record Crop(String kind,String traits) {
        Crop {
            if (!CROPS.contains(kind)) throw new IllegalArgumentException(kind);
            Objects.requireNonNull(traits);
        }
        String id(){return kind + (traits.isEmpty() ? "" : ":" + traits);}
        static Crop parse(String s) {
            String[] parts=s.split(":",2);
            return new Crop(parts[0],parts.length==1?"":parts[1]);
        }
        boolean has(String name){return Arrays.asList(traits.split(",")).contains(name);}
        Crop cross(String output,Crop other,int index) {
            LinkedHashSet<String> selected=new LinkedHashSet<>();
            if (other!=null && other.kind.equals(kind)) {
                if(!traits.isEmpty()) selected.add(traits.split(",")[0]);
                if(!other.traits.isEmpty()) selected.add(other.traits.split(",")[0]);
            }
            if(selected.size()<2) selected.add(TRAITS.get(Math.floorMod(index,TRAITS.size())));
            return new Crop(output,String.join(",",selected));
        }
    }

    // Work is measured in wall time. Time spent with a full store never becomes a backlog.
    record Stock(int count,long tick) {
        Stock advance(long now,long period,int capacity) {
            if(period<=0 || capacity<=0 || count<0) throw new IllegalArgumentException("Invalid production settings");
            if(now<=tick)return this;
            if(count>=capacity)return new Stock(count,now);
            long made=(now-tick)/period;
            if(made >= capacity-count) return new Stock(capacity,now);
            return new Stock(count+(int)made,tick+made*period);
        }
    }
    static int missing(int target,int owned,int available) {
        return Math.min(Math.max(0,target-owned),Math.max(0,available));
    }
    static long period(int secs,int level) {
        return Math.max(1000L,secs*1000L/Math.max(1,level));
    }
    static void validate(Map<String,String> cross) {
        Set<String> made=new HashSet<>(Set.of("wheat"));
        boolean changed;
        do {
            changed=false;
            for(var e:cross.entrySet()) {
                String[] pair=e.getKey().split("\\+",-1);
                if(pair.length!=2||!CROPS.contains(pair[0])||pair[1].isEmpty()||pair[0].equals(pair[1]))
                    throw new IllegalArgumentException("无效配对 "+e.getKey());
                if(made.contains(pair[0])&&(!CROPS.contains(pair[1])||made.contains(pair[1])))
                    changed |= made.add(e.getValue());
            }
        }while(changed);
        if(!made.containsAll(CROPS))throw new IllegalArgumentException("有品种无法从小麦育成");
    }
}

