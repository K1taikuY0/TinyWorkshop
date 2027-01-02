package cn.craftwork.rules;

import java.util.*;

/** Small contract tests that run on a plain JDK without Minecraft, Paper or a testing library. */
public final class RulesCheck {
    private static void verify(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }
    private static void rejects(Runnable operation) {
        try { operation.run(); }
        catch (IllegalArgumentException expected) { return; }
        throw new AssertionError("Invalid inputs must be rejected");
    }
    public static void main(String[] args) {
        clocks();
        fuel();
        materials();
        recipes();
        breeding();
        watch();
        System.out.println("6 standalone rule checks passed");
    }
    private static void clocks() {
        var stock = new Production.Stock(1, 0);
        long period = Production.period(300, 2);
        verify(period == 150000, "production speed");
        var partial = stock.advance(75000, period, 64).retime(75000, period, 10000);
        verify(partial.tick() == 70000, "halfway through the new cycle");
        verify(partial.advance(79999, 10000, 64).count() == 1, "too early to pay");
        verify(partial.advance(80000, 10000, 64).count() == 2, "one payment");
        var full = stock.advance(500000, 1000, 64);
        verify(full.count() == 64 && full.tick() == 500000, "full stores do not bank time");
        verify(full.advance(500001, 1000, 8).count() == 64, "reconfiguration preserves goods");
        verify(full.advance(400000, 1000, 64).equals(full), "clock moved backwards");
        rejects(() -> Production.period(1,0));
    }
    private static void fuel() {
        for (int uses : List.of(1, 8, 256)) {
            int charge = 0;
            for (int i=0; i<uses; i++) {
                var step = Production.planCycle(charge, uses, i==0).orElseThrow();
                verify(step.consumeFuel() == (i==0), "consume exactly one fuel item");
                charge = step.remainingCharge();
            }
            verify(charge == 0 && Production.planCycle(charge, uses, false).isEmpty(), "fuel exhausted");
        }
        verify(Production.needsOutput(0, 50, false), "normal mode");
        verify(!Production.needsOutput(8, 2, false), "redstone missing");
        verify(Production.needsOutput(8, 7, true), "one short");
        verify(!Production.needsOutput(8, 8, true), "already stocked");
    }
    private static void materials() {
        var rules = Processing.load(List.of("GOLD","GOLD"),List.of("WIRE","TORCH"),s->!s.isBlank());
        var input = List.of(new Processing.Slot(3,"GOLD",1),new Processing.Slot(9,"GOLD",4));
        verify(rules.hammer().reserve(input).orElseThrow().equals(Map.of(3,1,9,1)), "split stacks");
        verify(rules.hammer().reserve(input.subList(0,1)).isEmpty(), "partial cost");
        verify(rules.assembler().reserve(input).isEmpty(), "different materials");
        verify(rules.assembler().usesShaft() && !rules.hammer().usesShaft(), "link requirement");
        rejects(() -> Processing.load(List.of("COAL"), List.of("WIRE"),s->true));
        rejects(() -> Processing.load(List.of("IRON"), List.of(),s->true));
    }
    private static void recipes() {
        var builder = new Crafting.Builder(Set.of("A","B")::contains);
        var rows = new ArrayList<>(List.of("XY"," X"));
        builder.add("demo",rows,Map.of('X',"A",'Y',"B"));
        rows.clear();
        var shape = builder.build().get("demo");
        verify(shape.count('X') == 2 && shape.diagram().equals("XY / ·X"), "stable shape and separators");
        rejects(() -> builder.add("duplicate",List.of("AB"," A"),Map.of('A',"A",'B',"B")));
        rejects(() -> builder.add("missing",List.of("AB"),Map.of('A',"A")));
        verify(Crafting.PRODUCTS.stream().map(Crafting.Product::id).distinct().count()==Crafting.PRODUCTS.size(),
            "one owner for each workbench item");
    }
    private static void breeding() {
        var routes = new LinkedHashMap<>(Map.of("honey","wheat+SUN","glow","honey+BERRY",
            "tide","wheat+KELP","leaf","tide+LILY","buoy","glow+leaf","firefly","leaf+glow"));
        var catalog = new Breeding(routes,s->s.equals(s.toUpperCase(Locale.ROOT)));
        verify(catalog.first().result().equals("honey"), "starter path");
        verify(catalog.result("glow","leaf").orElseThrow().equals("buoy"), "forward pair");
        verify(catalog.result("leaf","glow").orElseThrow().equals("firefly"), "reverse pair");
        verify(catalog.result("leaf","SUN").isEmpty(), "unknown pair");
        var crop=Breeding.Crop.parse("glow:丰产,速生");
        verify(crop.id().equals("glow:丰产,速生"), "old seed identity");
        routes.put("honey","glow+LILY");
        rejects(() -> new Breeding(routes,s->true));
    }
    private static void watch(){
        rejects(()->new Watch(5,Watch.Weather.CALM,400,0,0));
        for(var weather:Watch.Weather.values())for(int people=1;people<=4;people++){
            for(int seed=0;seed<64;seed++){
                var fight=new Watch(people,weather,300,seed,0);
                int waves=0,last=-1,lit=0;
                for(long now=0;now<300000&&fight.state()!=Watch.State.WIN;now+=500){
                    if(fight.tick(now,0,0)){
                        verify(!fight.passed()&&fight.count()>=2&&fight.count()<=10,"wave limits");waves++;
                    }
                    int side=fight.side();
                    if(side>=0){
                        verify(side<4&&side!=last&&!fight.catchLight(now,(side+1)%4,false),"must change lamp");
                        verify(fight.catchLight(now,side,false)&&!fight.catchLight(now,side,true),"one catch");
                        verify(fight.weak(now)&&!fight.weak(now+fight.armorBreak()*1000L),"weakness window");
                        lit++;last=side;
                    }
                }
                verify(waves==fight.waves()&&lit==waves&&fight.state()==Watch.State.WIN,"must catch on each wave");
                verify(!fight.tick(400000,1,1)&&fight.state()==Watch.State.WIN,"terminal win");
            }
        }
        var loss=new Watch(1,Watch.Weather.CALM,300,2,0);
        for(long now=0;now<120000;now+=500)loss.tick(now,0,0);
        verify(loss.state()==Watch.State.DARK&&loss.misses()==4&&!loss.recover(10),"no AFK wins");
        var timeout=new Watch(1,Watch.Weather.GALE,60,2,0);timeout.tick(60000,0,0);
        verify(timeout.state()==Watch.State.TIMEOUT,"strict deadline");
        var pressure=new Watch(1,Watch.Weather.CALM,60,2,0);
        pressure.tick(4000,0,0);pressure.tick(7000,2,20);
        verify(pressure.light()==91&&pressure.recover(25)&&!pressure.recover(1),"capped drain and food");
        verify(Watch.weekly(4)!=Watch.weekly(11)&&Watch.weekly(4)==Watch.weekly(25),"weekly rotation");
    }
}
