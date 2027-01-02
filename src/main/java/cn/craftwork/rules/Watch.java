package cn.craftwork.rules;

/** No server API or mutable global state. Times are milliseconds from the same clock. */
public final class Watch {
    public enum Weather {
        CALM("晴夜","接灯可恢复 14 点灯火"),
        GALE("疾风","每次接灯只有 4 秒"),
        CROWD("长夜","每波多一名近卫"),
        ECLIPSE("月蚀","漏接一次损失 38 点灯火");
        public final String title,hint;
        Weather(String title,String hint){this.title=title;this.hint=hint;}
    }
    public enum State { PAUSE, WAVE, WIN, DARK, TIMEOUT }
    private final int seats,seed;
    private final long start,end;
    public final Weather weather;
    private int light=100,wave,side=-1,previous=-1,lit,misses,pulses;
    private long ready,signal,expires,weak,drain;
    private State state=State.PAUSE;
    private boolean passed;
    public static Weather weekly(long monday){
        return Weather.values()[1+Math.floorMod(Math.floorDiv(monday,7),3)];
    }
    public Watch(int players,Weather weather,int seconds,int seed,long now){
        if(players<1||players>4||seconds<1)throw new IllegalArgumentException();
        this.weather=java.util.Objects.requireNonNull(weather);
        seats=players;this.seed=seed;start=now;end=now+seconds*1000L;ready=now+4000;
    }
    public boolean heroic(){return weather!=Weather.CALM;}
    public int waves(){return heroic()?4:3;}
    public int wave(){return wave;}
    public int side(){return side;}
    public int light(){return light;}
    public int lit(){return lit;}
    public int misses(){return misses;}
    public State state(){return state;}
    public boolean passed(){return passed;}
    public int seconds(long now){return (int)Math.max(0,(end-now+999)/1000);}
    public int elapsed(long now){return (int)Math.max(1,(now-start+999)/1000);}
    public boolean weak(long now){return state==State.WAVE&&now<weak;}
    public int waitFor(long now){
        long goal=state==State.PAUSE?ready:side<0?signal:expires;
        return (int)Math.max(0,(goal-now+999)/1000);
    }
    public int count(){return Math.min(10,seats+1+Math.min(wave-1,2)+(heroic()?1:0)+(weather==Weather.CROWD?1:0));}
    public double health(boolean knight){
        return knight?(heroic()?82:52)+(seats-1)*(heroic()?36:23):
            (heroic()?20:12)+2*(wave-1)+2*(seats-1);
    }
    public int armorBreak(){return heroic()?4:6;}
    public boolean recover(int value){
        if(state!=State.WAVE||value<1||light>=100||light<=0)return false;
        light=(int)Math.min(100,(long)light+value);return true;
    }
    public boolean catchLight(long now,int at,boolean trained){
        if(state!=State.WAVE||side<0||at!=side||now>=expires||now>=end)return false;
        passed=true;lit++;side=-1;weak=now+armorBreak()*1000L;
        recover((heroic()?10:14)+(trained?8:0));
        signal=now+(heroic()?8500:11000);return true;
    }
    /** Returns true exactly once on entering each wave. Call the spawner before the next update. */
    public boolean tick(long now,int enemies,int nearBell){
        if(state!=State.PAUSE&&state!=State.WAVE)return false;
        if(now>=end){state=State.TIMEOUT;return false;}
        if(state==State.PAUSE){
            if(now<ready)return false;
            wave++;passed=false;state=State.WAVE;weak=0;drain=now+1000;signal=now+2500;return true;
        }
        if(now>=drain){
            long seconds=1+(now-drain)/1000;drain+=seconds*1000;
            light-=Math.max(0,Math.min(3,nearBell))*Math.min(3,seconds);
        }
        if(side>=0&&now>=expires){
            side=-1;misses++;light-=weather==Weather.ECLIPSE?38:heroic()?30:25;
            signal=now+5000;
        }
        if(light<=0){light=0;state=State.DARK;return false;}
        if(enemies==0&&passed){
            side=-1;ready=now+4000;
            state=wave==waves()?State.WIN:State.PAUSE;return false;
        }
        if(side<0&&now>=signal){
            int x=seed+0x9e3779b9*++pulses;
            x=(x^(x>>>16))*0x7feb352d;x^=x>>>15;
            side=previous<0?Math.floorMod(x,4):(previous+1+Math.floorMod(x,3))%4;
            previous=side;expires=now+(weather==Weather.GALE?4000:heroic()?5000:6500);
        }
        return false;
    }
}
