package com.example.utilitypack.client;

import com.example.utilitypack.UtilityPack;
import com.example.utilitypack.core.Colors;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceLocation;

/** The Big Shot font (assets/utilitypack/font/big_shot.json). */
public final class Fonts {
    public static final ResourceLocation BIG_SHOT = new ResourceLocation(UtilityPack.MODID, "big_shot");

    private Fonts() {}

    public static MutableComponent bigShot(String text, int rgb) {
        return Component.literal(text).withStyle(s -> s.withFont(BIG_SHOT).withColor(TextColor.fromRgb(rgb)));
    }

    /** Each letter a step further round the rainbow; offset scrolls it. */
    public static MutableComponent rainbow(String text, float offset) {
        MutableComponent out = Component.empty();
        for (int i = 0; i < text.length(); i++) {
            float[] c = Colors.hsv(offset + i * 0.06, 0.75, 1.0);
            int rgb = ((int) (c[0] * 255) << 16) | ((int) (c[1] * 255) << 8) | (int) (c[2] * 255);
            out.append(bigShot(String.valueOf(text.charAt(i)), rgb));
        }
        return out;
    }
}
