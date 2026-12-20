package com.cryptolabs.feed.market;

/** Fixed-size ring buffer of price samples, oldest first on read. Thread-safe. */
public final class PriceHistory {

    private final double[] values;
    private int next;
    private int size;

    public PriceHistory(int capacity) {
        this.values = new double[capacity];
    }

    public synchronized void add(double value) {
        values[next] = value;
        next = (next + 1) % values.length;
        if (size < values.length) {
            size++;
        }
    }

    public synchronized double[] toArray() {
        double[] out = new double[size];
        int start = (next - size + values.length) % values.length;
        for (int i = 0; i < size; i++) {
            out[i] = values[(start + i) % values.length];
        }
        return out;
    }
}
