package dev.donuthost;

import net.minecraft.client.gui.GuiGraphics;

public enum Theme {
    MIDNIGHT("Midnight", 0x14161C, 0xD4AF6A, 0),
    HALLOWEEN("Halloween", 0x1C1108, 0xFF7A1A, 0x8A4B1A),
    CHRISTMAS("Christmas", 0x0D1C16, 0xE0455A, 0xFFFFFF),
    THANKSGIVING("Thanksgiving", 0x1E130C, 0xD98B2B, 0xB5521F),
    EASTER("Easter", 0x1A1626, 0xC79BFF, 0xFFC1DE);

    public final String label;
    public final int panel, accent, flake;

    Theme(String label, int panel, int accent, int flake) {
        this.label = label; this.panel = panel; this.accent = accent; this.flake = flake;
    }

    public static Theme current() {
        return values()[Math.floorMod(State.save.theme, values().length)];
    }

    /** Falling snow, leaves or confetti inside the menu. */
    public void effects(GuiGraphics g, int x, int y, int w, int h) {
        if (flake == 0) return;
        long t = System.currentTimeMillis();
        for (int i = 0; i < 30; i++) {
            int fx = x + Math.floorMod(i * 67 + (int) (Math.sin(t / 700.0 + i) * 6), w - 2);
            int fy = y + (int) ((t / (25 + i % 5 * 8) + i * 41) % (h - 2));
            g.fill(fx, fy, fx + 2, fy + 2, 0xA0000000 | flake);
        }
    }
}
