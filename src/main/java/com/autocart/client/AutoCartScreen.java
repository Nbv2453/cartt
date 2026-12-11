package com.autocart.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Menü im Stil des Joru-Clients: Verlauf-Hintergrund, Seitenleiste, Tabs oben, Kacheln.
 * Alles wird selbst gezeichnet; Klicks laufen über eine Trefferliste (keine Widgets nötig).
 */
public class AutoCartScreen extends Screen {
    private static final String[] TABS = {"Einstellungen", "Design", "Info"};
    private static final String[] CATEGORIES = {"Alle Einstellungen", "Loren", "Nachfüllen"};
    private static final int[] TICK_STEPS = {1, 2, 3, 4, 5, 10, 15, 20, 30, 40, 60, 80, 100, 150, 200};

    private record Theme(String name, int left, int right, int accent) {}

    private static final Theme[] THEMES = {
            new Theme("Ozean", 0xFF0E3A5C, 0xFF5A1A78, 0x3BB5FF),
            new Theme("Wald", 0xFF0F4A32, 0xFF1B2F4F, 0x4CE08A),
            new Theme("Sonnenuntergang", 0xFF5C1A2E, 0xFF7A3F10, 0xFFA23B),
            new Theme("Nacht", 0xFF15151F, 0xFF2A2A44, 0xB0B8FF)
    };

    private record Hit(int x, int y, int w, int h, Runnable action) {
        boolean contains(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    private final List<Hit> hits = new ArrayList<>();
    private final ItemStack iconLever = new ItemStack(Items.LEVER);
    private final ItemStack iconCart = new ItemStack(Items.MINECART);
    private final ItemStack iconRail = new ItemStack(Items.RAIL);
    private final ItemStack iconHopper = new ItemStack(Items.HOPPER_MINECART);
    private final ItemStack iconClock = new ItemStack(Items.CLOCK);

    private int tab = 0;
    private int category = 0;

    public AutoCartScreen() {
        super(Component.literal("Auto Cart"));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ------------------------------------------------------------------ Eingabe

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0) {
            double mx = event.x();
            double my = event.y();
            for (int i = hits.size() - 1; i >= 0; i--) {
                Hit h = hits.get(i);
                if (h.contains(mx, my)) {
                    h.action().run();
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    private void changed() {
        ClientConfig.save();
    }

    // ------------------------------------------------------------------ Zeichnen

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        hits.clear();
        ClientConfig cfg = ClientConfig.get();
        Theme t = THEMES[Math.floorMod(cfg.theme, THEMES.length)];
        int accent = 0xFF000000 | t.accent();

        int pw = Math.min(540, this.width - 16);
        int ph = Math.min(320, this.height - 16);
        int x0 = (this.width - pw) / 2;
        int y0 = (this.height - ph) / 2;
        int sw = 118;

        // Hintergrund
        g.fill(0, 0, this.width, this.height, 0x99000000);
        hGradient(g, x0, y0, x0 + pw, y0 + ph, t.left(), t.right());
        g.fill(x0, y0, x0 + sw, y0 + ph, 0x66000000);
        g.fill(x0 + sw, y0 + 38, x0 + pw, y0 + 39, 0x33FFFFFF);
        g.fill(x0 + sw, y0 + ph - 24, x0 + pw, y0 + ph - 23, 0x33FFFFFF);
        outline(g, x0, y0, pw, ph, accent & 0x99FFFFFF);

        // Logo
        Component auto = bold("AUTO");
        g.drawString(this.font, auto, x0 + 14, y0 + 14, accent);
        g.drawString(this.font, bold("CART"), x0 + 14 + this.font.width(auto) + 4, y0 + 14, 0xFFFFFFFF);
        g.drawString(this.font, "Schienen per Pfeil", x0 + 14, y0 + 27, 0xFF9AA4C0);

        // Seitenleiste
        for (int i = 0; i < CATEGORIES.length; i++) {
            int ry = y0 + 52 + i * 24;
            boolean active = tab == 0 && category == i;
            boolean hover = inside(mx, my, x0 + 6, ry, sw - 12, 20);
            if (active) {
                g.fill(x0 + 6, ry, x0 + sw - 6, ry + 20, 0x44FFFFFF);
                g.fill(x0 + 4, ry + 2, x0 + 6, ry + 18, accent);
            } else if (hover) {
                g.fill(x0 + 6, ry, x0 + sw - 6, ry + 20, 0x22FFFFFF);
            }
            g.drawString(this.font, CATEGORIES[i], x0 + 16, ry + 6, active ? 0xFFFFFFFF : 0xFFC0C6DC);
            final int idx = i;
            hits.add(new Hit(x0 + 6, ry, sw - 12, 20, () -> {
                tab = 0;
                category = idx;
            }));
        }
        g.drawString(this.font, "v1.0.0 · MC 1.21.11", x0 + 12, y0 + ph - 16, 0xFF8088A8);

        // Tabs
        int tx = x0 + sw + 16;
        for (int i = 0; i < TABS.length; i++) {
            int tw = this.font.width(TABS[i]) + 20;
            boolean active = tab == i;
            boolean hover = inside(mx, my, tx, y0 + 8, tw, 30);
            g.drawString(this.font, TABS[i], tx + 10, y0 + 18, active ? 0xFFFFFFFF : hover ? 0xFFE0E4F4 : 0xFFB0B8D0);
            if (active) g.fill(tx, y0 + 36, tx + tw, y0 + 38, accent);
            final int idx = i;
            hits.add(new Hit(tx, y0 + 8, tw, 30, () -> tab = idx));
            tx += tw + 4;
        }

        // Schließen
        boolean closeHover = inside(mx, my, x0 + pw - 28, y0 + 10, 18, 18);
        g.drawString(this.font, bold("X"), x0 + pw - 23, y0 + 15, closeHover ? 0xFFFFFFFF : 0xFFB0B8D0);
        hits.add(new Hit(x0 + pw - 28, y0 + 10, 18, 18, this::onClose));

        // Inhalt
        int cx = x0 + sw + 16;
        int cy = y0 + 52;
        int cw = pw - sw - 32;
        switch (tab) {
            case 0 -> renderSettings(g, mx, my, cx, cy, cw, accent);
            case 1 -> renderDesign(g, mx, my, cx, cy, cw, accent);
            default -> renderInfo(g, cx, cy, accent);
        }

        // Status
        g.drawString(this.font, "Reine Client-Mod: läuft auf jedem Server", cx, y0 + ph - 16, 0xFF6FE08A);
    }

    private void renderSettings(GuiGraphics g, int mx, int my, int x1, int y1, int cw, int accent) {
        ClientConfig c = ClientConfig.get();
        int[] ids = category == 1 ? new int[] {0, 1}
                : category == 2 ? new int[] {3, 4}
                : new int[] {0, 1, 3, 4};
        int colW = (cw - 10) / 2;
        int h = 44;
        for (int n = 0; n < ids.length; n++) {
            int x = x1 + (n % 2) * (colW + 10);
            int y = y1 + (n / 2) * 54;
            switch (ids[n]) {
                case 0 -> toggleTile(g, mx, my, x, y, colW, h, iconLever, "Mod aktiv", "Bogenschuss löst aus",
                        c.enabled, accent, () -> {
                            c.enabled = !c.enabled;
                            changed();
                        });
                case 1 -> stepperTile(g, mx, my, x, y, colW, h, iconCart, "Cart-Anzahl",
                        c.carts == 1 ? "Einzel-Cart" : c.carts == 2 ? "Doppel-Cart" : "Dreifach-Cart", accent,
                        () -> {
                            c.carts = Math.max(1, c.carts - 1);
                            changed();
                        }, () -> {
                            c.carts = Math.min(3, c.carts + 1);
                            changed();
                        });
                case 3 -> toggleTile(g, mx, my, x, y, colW, h, iconHopper, "Auto-Nachfüllen", "Neue Lore bei Lücke",
                        c.refill, accent, () -> {
                            c.refill = !c.refill;
                            changed();
                        });
                default -> stepperTile(g, mx, my, x, y, colW, h, iconClock, "Tick-Speed",
                        String.format(Locale.GERMANY, "alle %d Ticks (%.2f s)", c.refillTicks, c.refillTicks / 20.0),
                        accent, () -> {
                            c.refillTicks = stepTicks(c.refillTicks, -1);
                            changed();
                        }, () -> {
                            c.refillTicks = stepTicks(c.refillTicks, 1);
                            changed();
                        });
            }
        }
    }

    private void renderDesign(GuiGraphics g, int mx, int my, int x1, int y1, int cw, int accent) {
        ClientConfig c = ClientConfig.get();
        int colW = (cw - 10) / 2;
        for (int i = 0; i < THEMES.length; i++) {
            Theme th = THEMES[i];
            int x = x1 + (i % 2) * (colW + 10);
            int y = y1 + (i / 2) * 54;
            boolean selected = c.theme == i;
            boolean hover = inside(mx, my, x, y, colW, 44);
            box(g, x, y, colW, 44, hover ? 0x992B3F7A : 0x80101028, selected ? accent : 0x33FFFFFF);
            hGradient(g, x + 10, y + 8, x + 38, y + 36, th.left(), th.right());
            outline(g, x + 10, y + 8, 28, 28, 0x88FFFFFF);
            g.drawString(this.font, th.name(), x + 48, y + 10, 0xFFFFFFFF);
            g.drawString(this.font, selected ? "Aktiv" : "Klicken zum Wählen", x + 48, y + 24,
                    selected ? 0xFF000000 | th.accent() : 0xFFAAB0C8);
            final int idx = i;
            hits.add(new Hit(x, y, colW, 44, () -> {
                c.theme = idx;
                ClientConfig.save();
            }));
        }
    }

    private void renderInfo(GuiGraphics g, int x, int y, int accent) {
        String[] lines = {
                "So funktioniert's",
                "",
                "1. Schienen + Loren in die Hotbar legen.",
                "2. Mit Bogen oder Armbrust schießen.",
                "3. Die Mod berechnet, wo der Pfeil landet",
                "    und setzt dort Schiene + Lore.",
                "",
                "Das Ziel muss in Reichweite sein (ca. 4,5 Blöcke),",
                "sonst wartet die Mod, bis du nah genug bist.",
                "Auto-Nachfüllen: leere Schiene bekommt neue Lore.",
                "",
                "Menü öffnen: Rechts-Shift (änderbar unter Steuerung)."
        };
        for (int i = 0; i < lines.length; i++) {
            if (i == 0) {
                g.drawString(this.font, bold(lines[i]), x, y + i * 12, accent);
            } else {
                g.drawString(this.font, lines[i], x, y + i * 12, 0xFFD6DAEC);
            }
        }
    }

    // ------------------------------------------------------------------ Kacheln

    private void toggleTile(GuiGraphics g, int mx, int my, int x, int y, int w, int h, ItemStack icon,
                            String title, String sub, boolean on, int accent, Runnable click) {
        boolean hover = inside(mx, my, x, y, w, h);
        box(g, x, y, w, h, hover ? 0x992B3F7A : 0x80101028, on ? accent : 0x33FFFFFF);
        g.renderItem(icon, x + 10, y + (h - 16) / 2);
        g.drawString(this.font, title, x + 36, y + 9, 0xFFFFFFFF);
        g.drawString(this.font, sub, x + 36, y + 24, 0xFFAAB0C8);
        int px = x + w - 42;
        g.fill(px, y + 6, px + 34, y + 22, on ? accent : 0xFF3A3A4A);
        g.drawCenteredString(this.font, Component.literal(on ? "AN" : "AUS"), px + 17, y + 10,
                on ? 0xFF001018 : 0xFFFFFFFF);
        hits.add(new Hit(x, y, w, h, click));
    }

    private void stepperTile(GuiGraphics g, int mx, int my, int x, int y, int w, int h, ItemStack icon,
                             String title, String sub, int accent, Runnable minus, Runnable plus) {
        box(g, x, y, w, h, 0x80101028, 0x33FFFFFF);
        g.renderItem(icon, x + 10, y + (h - 16) / 2);
        g.drawString(this.font, title, x + 36, y + 9, 0xFFFFFFFF);
        g.drawString(this.font, sub, x + 36, y + 24, 0xFFAAB0C8);
        smallButton(g, mx, my, x + w - 46, y + 6, "-", accent, minus);
        smallButton(g, mx, my, x + w - 24, y + 6, "+", accent, plus);
    }

    private void smallButton(GuiGraphics g, int mx, int my, int x, int y, String label, int accent, Runnable click) {
        boolean hover = inside(mx, my, x, y, 18, 16);
        g.fill(x, y, x + 18, y + 16, hover ? accent : 0xFF3A3A4A);
        g.drawCenteredString(this.font, Component.literal(label), x + 9, y + 4, hover ? 0xFF001018 : 0xFFFFFFFF);
        hits.add(new Hit(x, y, 18, 16, click));
    }

    // ------------------------------------------------------------------ Helfer

    private static int stepTicks(int current, int direction) {
        int best = 0;
        for (int i = 0; i < TICK_STEPS.length; i++) {
            if (Math.abs(TICK_STEPS[i] - current) < Math.abs(TICK_STEPS[best] - current)) best = i;
        }
        int idx = Math.max(0, Math.min(TICK_STEPS.length - 1, best + direction));
        return TICK_STEPS[idx];
    }

    private static Component bold(String s) {
        return Component.literal(s).withStyle(ChatFormatting.BOLD);
    }

    private static boolean inside(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private static void box(GuiGraphics g, int x, int y, int w, int h, int fill, int border) {
        g.fill(x, y, x + w, y + h, fill);
        outline(g, x, y, w, h, border);
    }

    private static void outline(GuiGraphics g, int x, int y, int w, int h, int color) {
        g.fill(x, y, x + w, y + 1, color);
        g.fill(x, y + h - 1, x + w, y + h, color);
        g.fill(x, y, x + 1, y + h, color);
        g.fill(x + w - 1, y, x + w, y + h, color);
    }

    /** Horizontaler Farbverlauf aus schmalen Streifen. */
    private static void hGradient(GuiGraphics g, int x1, int y1, int x2, int y2, int left, int right) {
        int width = x2 - x1;
        for (int xs = 0; xs < width; xs += 4) {
            float f = width <= 1 ? 0f : (float) xs / (width - 1);
            g.fill(x1 + xs, y1, Math.min(x1 + xs + 4, x2), y2, lerp(left, right, f));
        }
    }

    private static int lerp(int a, int b, float t) {
        int r = (int) (((a >> 16) & 0xFF) + ((((b >> 16) & 0xFF) - ((a >> 16) & 0xFF)) * t));
        int gr = (int) (((a >> 8) & 0xFF) + ((((b >> 8) & 0xFF) - ((a >> 8) & 0xFF)) * t));
        int bl = (int) ((a & 0xFF) + (((b & 0xFF) - (a & 0xFF)) * t));
        return 0xFF000000 | (r << 16) | (gr << 8) | bl;
    }
}
