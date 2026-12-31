package com.tetviet.client.screen;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * Reusable 60 FPS GUI animation toolkit: confetti bursts, floating score/callout popups, impact rings & easings.
 */
public class TetGuiFx {
    private static final int[] TET_COLORS = {
            0xFFFFD83B, // Bright Gold
            0xFFFF333A, // Festive Crimson
            0xFFFF8826, // Tangerine
            0xFF45E86A, // Jade Green
            0xFFFF7EB8, // Peach Pink
            0xFF55DDFF  // Diamond Cyan
    };

    private static class Confetti {
        float x, y, vx, vy, size;
        int color, age, maxAge;

        Confetti(float x, float y, float vx, float vy, float size, int color, int maxAge) {
            this.x = x; this.y = y; this.vx = vx; this.vy = vy;
            this.size = size; this.color = color; this.maxAge = maxAge;
        }
    }

    private static class FloatingText {
        String text;
        float x, y, vy;
        int color, age, maxAge;
        boolean big;

        FloatingText(String text, float x, float y, float vy, int color, int maxAge, boolean big) {
            this.text = text; this.x = x; this.y = y; this.vy = vy;
            this.color = color; this.maxAge = maxAge; this.big = big;
        }
    }

    private static class ImpactRing {
        float x, y, maxRadius;
        int color, age, maxAge;

        ImpactRing(float x, float y, float maxRadius, int color, int maxAge) {
            this.x = x; this.y = y; this.maxRadius = maxRadius;
            this.color = color; this.maxAge = maxAge;
        }
    }

    private final List<Confetti> confetti = new ArrayList<>();
    private final List<FloatingText> popups = new ArrayList<>();
    private final List<ImpactRing> rings = new ArrayList<>();
    private final Random rng = new Random();

    public void spawnConfetti(float cx, float cy, int count) {
        for (int i = 0; i < count; i++) {
            float angle = (float) (rng.nextDouble() * Math.PI * 2.0);
            float speed = 1.6F + rng.nextFloat() * 4.2F;
            float vx = (float) Math.cos(angle) * speed;
            float vy = (float) Math.sin(angle) * speed - 2.4F;
            int col = TET_COLORS[rng.nextInt(TET_COLORS.length)];
            confetti.add(new Confetti(cx, cy, vx, vy, 2.5F + rng.nextFloat() * 2.5F, col, 28 + rng.nextInt(26)));
        }
    }

    public void spawnSparks(float cx, float cy, int count, int color) {
        for (int i = 0; i < count; i++) {
            float angle = (float) (rng.nextDouble() * Math.PI * 2.0);
            float speed = 1.2F + rng.nextFloat() * 2.5F;
            confetti.add(new Confetti(cx, cy, (float) Math.cos(angle) * speed, (float) Math.sin(angle) * speed - 0.8F,
                    2.0F + rng.nextFloat() * 1.5F, color, 14 + rng.nextInt(12)));
        }
    }

    public void spawnPopup(String text, float x, float y, int color, boolean big) {
        popups.add(new FloatingText(text, x, y, big ? -0.55F : -0.85F, color, big ? 44 : 26, big));
    }

    public void spawnRing(float x, float y, float maxRadius, int color) {
        rings.add(new ImpactRing(x, y, maxRadius, color, 14));
    }

    public void tick() {
        Iterator<Confetti> ci = confetti.iterator();
        while (ci.hasNext()) {
            Confetti c = ci.next();
            c.x += c.vx;
            c.y += c.vy;
            c.vy += 0.16F;
            c.vx *= 0.96F;
            if (++c.age >= c.maxAge) ci.remove();
        }
        Iterator<FloatingText> pi = popups.iterator();
        while (pi.hasNext()) {
            FloatingText p = pi.next();
            p.y += p.vy;
            p.vy *= 0.95F;
            if (++p.age >= p.maxAge) pi.remove();
        }
        Iterator<ImpactRing> ri = rings.iterator();
        while (ri.hasNext()) {
            ImpactRing r = ri.next();
            if (++r.age >= r.maxAge) ri.remove();
        }
    }

    public void render(GuiGraphics g, Font font, float partialTick) {
        // 1. Impact rings (card slap / bowl slam)
        for (ImpactRing r : rings) {
            float t = Math.min(1.0F, (r.age + partialTick) / r.maxAge);
            float rad = 6.0F + easeOutCubic(t) * r.maxRadius;
            int alpha = (int) ((1.0F - t) * 210);
            int argb = (alpha << 24) | (r.color & 0x00FFFFFF);
            int ix = (int) (r.x - rad);
            int iy = (int) (r.y - rad * 0.75F);
            int iw = Math.max(2, (int) (rad * 2.0F));
            int ih = Math.max(2, (int) (rad * 1.5F));
            g.renderOutline(ix, iy, iw, ih, argb);
        }

        // 2. Confetti & golden sparks
        for (Confetti c : confetti) {
            float t = Math.min(1.0F, (c.age + partialTick) / c.maxAge);
            float px = c.x + c.vx * partialTick;
            float py = c.y + c.vy * partialTick;
            int alpha = (int) (Math.min(1.0F, (1.0F - t) * 1.6F) * 255);
            int argb = (alpha << 24) | (c.color & 0x00FFFFFF);
            int sz = Math.max(2, (int) c.size);
            int w = ((c.age / 2) % 2 == 0) ? sz : Math.max(1, sz - 1);
            g.fill((int) px, (int) py, (int) px + w, (int) py + sz, argb);
        }

        // 3. Floating popups
        for (FloatingText p : popups) {
            float t = Math.min(1.0F, (p.age + partialTick) / p.maxAge);
            float py = p.y + p.vy * partialTick;
            float alphaF = t < 0.7F ? 1.0F : (1.0F - (t - 0.7F) / 0.3F);
            int alpha = Math.max(10, (int) (alphaF * 255));
            int argb = (alpha << 24) | (p.color & 0x00FFFFFF);

            g.pose().pushPose();
            float scale = p.big ? (t < 0.18F ? 0.6F + easeOutBack(t / 0.18F) * 0.65F : 1.25F) : 1.0F;
            g.pose().translate(p.x, py, 200);
            g.pose().scale(scale, scale, 1.0F);
            int tw = font.width(p.text);
            if (p.big) {
                int bgAlpha = Math.max(10, (int) (alphaF * 185));
                g.fill(-tw / 2 - 6, -5, tw / 2 + 6, 12, (bgAlpha << 24) | 0x4E0B0B);
                g.renderOutline(-tw / 2 - 6, -5, tw + 12, 17, (alpha << 24) | 0xFFD944);
            }
            g.drawCenteredString(font, p.text, 0, 0, argb);
            g.pose().popPose();
        }
    }

    public static float easeOutCubic(float t) {
        float u = 1.0F - Math.max(0.0F, Math.min(1.0F, t));
        return 1.0F - u * u * u;
    }

    public static float easeOutBack(float t) {
        t = Math.max(0.0F, Math.min(1.0F, t));
        float c1 = 1.70158F;
        float c3 = c1 + 1.0F;
        return 1.0F + c3 * (float) Math.pow(t - 1.0F, 3) + c1 * (float) Math.pow(t - 1.0F, 2);
    }

    public static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }
}
