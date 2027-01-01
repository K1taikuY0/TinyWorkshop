package cn.craftwork.rules;

import java.util.Optional;

/** Pure production arithmetic. All clocks are supplied by the caller, in milliseconds. */
public final class Production {
    private Production() {}

    public record Stock(int count, long tick) {
        public Stock {
            if (count < 0) throw new IllegalArgumentException("库存不能为负");
        }

        public Stock advance(long now, long period, int capacity) {
            if (period <= 0 || capacity <= 0) throw new IllegalArgumentException("无效的生产参数");
            if (now <= tick) return this;
            // Lowering the capacity never deletes goods. A full store cannot accrue a backlog.
            if (count >= capacity) return new Stock(count, now);
            long made = (now - tick) / period;
            if (made >= capacity - count) return new Stock(capacity, now);
            return new Stock(count + (int) made, tick + made * period);
        }

        /** Settle at the old rate first. Changing a preset preserves the fractional progress. */
        public Stock retime(long now, long oldPeriod, long nextPeriod) {
            if (oldPeriod <= 0 || nextPeriod <= 0) throw new IllegalArgumentException("周期必须为正");
            if (oldPeriod == nextPeriod || now <= tick) return this;
            long elapsed = Math.min(oldPeriod, now - tick);
            long fraction = Math.min(nextPeriod - 1, elapsed * nextPeriod / oldPeriod);
            return new Stock(count, now - fraction);
        }
    }

    public static long period(int seconds, int level) {
        if (seconds < 1 || level < 1) throw new IllegalArgumentException("等级和时间必须为正");
        return Math.max(1000L, seconds * 1000L / level);
    }

    public static int missing(int target, int owned, int available) {
        return Math.min(Math.max(0, target - owned), Math.max(0, available));
    }

    public static boolean needsOutput(int limit, int stock, boolean hasPower) {
        return limit == 0 || (hasPower && missing(limit, stock, 1) == 1);
    }

    /** A plan represents exactly one output. Commit it only with enough space and inputs. */
    public record Cycle(boolean consumeFuel, int remainingCharge) {}

    public static Optional<Cycle> planCycle(int charge, int usesPerFuel, boolean fuelAvailable) {
        if (usesPerFuel < 1 || charge < 0) throw new IllegalArgumentException("无效的燃料参数");
        if (charge > 0) return Optional.of(new Cycle(false, charge - 1));
        if (!fuelAvailable) return Optional.empty();
        return Optional.of(new Cycle(true, usesPerFuel - 1));
    }
}
