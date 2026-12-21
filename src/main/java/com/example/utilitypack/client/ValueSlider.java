package com.example.utilitypack.client;

import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.network.chat.Component;

import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;

/** A slider over [min, max] with a label made from the current value. */
public class ValueSlider extends AbstractSliderButton {
    private final double min, max, step;
    private final DoubleFunction<String> label;
    private final DoubleConsumer set;

    public ValueSlider(int x, int y, int w, double min, double max, double step, double value,
                       DoubleFunction<String> label, DoubleConsumer set) {
        super(x, y, w, 20, Component.empty(), (value - min) / (max - min));
        this.min = min;
        this.max = max;
        this.step = step;
        this.label = label;
        this.set = set;
        updateMessage();
    }

    public double real() {
        double v = min + (max - min) * value;
        return step > 0 ? Math.round(v / step) * step : v;
    }

    @Override
    protected void updateMessage() {
        setMessage(Component.literal(label.apply(real())));
    }

    @Override
    protected void applyValue() {
        set.accept(real());
    }
}
