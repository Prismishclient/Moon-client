package com.moon.client;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** Moon Client mod menu: category tabs, search and a grid of mod cards. */
public class MoonModsScreen extends Screen {
    private static final int TEXT = 0xff58364d;
    private static final int SOFT = 0xff9a7a8e;
    private static final int PANEL = 0xd82a1a26;
    private static final int CARD = 0xf2fdf2ff;
    private static final int CARD_HOVER = 0xffffffff;
    private static final int BORDER = 0xffe2b8d0;
    private static final int ON = 0xffe58bb5;
    private static final int ON_HOVER = 0xffef9fc4;
    private static final int OFF = 0xffc9b6c1;
    private static final int OFF_HOVER = 0xffd6c6cf;
    private static final int OPT = 0xfff6dde3;
    private static final int OPT_HOVER = 0xffffeaf1;

    enum Cat { ALL, HUD, MECHANIC }

    record Mod(String name, Cat cat, Identifier art, Supplier<Boolean> get, Consumer<Boolean> set, Runnable options) {}

    private final Screen prev;
    private final List<Mod> mods = new ArrayList<>();
    private Cat cat = Cat.ALL;
    private MoonField search;
    private String query = "";
    private double scroll;

    // Layout, worked out in init()
    private int px, py, pw, ph;
    private int gridTop;
    private int cols, cardW, cardH;

    public MoonModsScreen(Screen prev) {
        super(Component.literal("Moon Client Mods"));
        this.prev = prev;
        var c = MoonConfig.current;
        Identifier keyArt = Identifier.fromNamespaceAndPath("moon-client", "textures/gui/keys/key_w.png");
        mods.add(new Mod("Keystrokes", Cat.HUD, keyArt, () -> c.keystrokes, v -> c.keystrokes = v,
                () -> minecraft.gui.setScreen(new MoonKeysScreen(this))));
        mods.add(new Mod("CPS", Cat.HUD, item("golden_sword"), () -> c.mouseKeys, v -> c.mouseKeys = v,
                () -> minecraft.gui.setScreen(new MoonKeysScreen(this))));
        mods.add(new Mod("Space Bar", Cat.HUD, item("feather"), () -> c.spaceBar, v -> c.spaceBar = v,
                () -> minecraft.gui.setScreen(new MoonKeysScreen(this))));
        mods.add(new Mod("FPS", Cat.HUD, item("clock_00"), () -> c.fps, v -> c.fps = v, null));
        mods.add(new Mod("Coordinates", Cat.HUD, item("compass_00"), () -> c.coords, v -> c.coords = v, null));
        mods.add(new Mod("Toggle Sprint", Cat.MECHANIC, item("sugar"),
                () -> Minecraft.getInstance().options.toggleSprint().get(),
                v -> {
                    var o = Minecraft.getInstance().options;
                    o.toggleSprint().set(v);
                    o.save();
                }, null));
    }

    private static Identifier item(String n) {
        return Identifier.withDefaultNamespace("textures/item/" + n + ".png");
    }

    @Override
    protected void init() {
        pw = Math.min(width - 20, 440);
        ph = Math.min(height - 40, 280);
        px = (width - pw) / 2;
        py = Math.max(6, (height - 28 - ph) / 2);
        gridTop = py + 34;
        cols = Math.max(1, (pw - 16 + 8) / (100 + 8));
        cardW = (pw - 16 - (cols - 1) * 8) / cols;
        cardH = 86;

        int sw = Math.min(120, pw / 3);
        search = addRenderableWidget(new MoonField(font, px + pw - sw - 8, py + 8, sw, 18, "Search", null, false));
        search.setHint(Component.literal("Search..."));
        search.setValue(query);
        search.setMaxLength(32);
        addRenderableWidget(new MoonButton(width - 64, height - 24, 58, 19, "Done", null, this::onClose));
    }

    private List<Mod> visible() {
        String q = search == null ? "" : search.getValue().strip().toLowerCase(Locale.ROOT);
        var out = new ArrayList<Mod>();
        for (Mod m : mods) {
            if ((cat == Cat.ALL || m.cat() == cat) && m.name().toLowerCase(Locale.ROOT).contains(q)) {
                out.add(m);
            }
        }
        return out;
    }

    private int maxScroll() {
        int rows = (visible().size() + cols - 1) / cols;
        int content = rows * (cardH + 8) - 8;
        return Math.max(0, content - (py + ph - 8 - gridTop));
    }

    private int tabX(int i) {
        int x = px + 8;
        for (int j = 0; j < i; j++) {
            x += font.width(Cat.values()[j].name()) + 16 + 4;
        }
        return x;
    }

    private static boolean in(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    @Override
    public void tick() {
        super.tick();
        if (search != null && !search.getValue().equals(query)) {
            query = search.getValue();
            scroll = 0;
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float a) {
        if (minecraft.level == null) {
            extractPanorama(g, a);
        }
        g.fill(0, 0, width, height, 0x66000000);
        // Panel with a soft pink edge
        g.fill(px - 1, py - 1, px + pw + 1, py + ph + 1, 0x99e2b8d0);
        g.fill(px, py, px + pw, py + ph, PANEL);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float a) {
        // Category tabs
        Cat[] cats = Cat.values();
        for (int i = 0; i < cats.length; i++) {
            String n = cats[i].name();
            int x = tabX(i);
            int w = font.width(n) + 16;
            boolean sel = cats[i] == cat;
            boolean hov = in(mx, my, x, py + 8, w, 18);
            g.fill(x, py + 8, x + w, py + 26, sel ? ON : hov ? OPT_HOVER : OPT);
            g.text(font, n, x + 8, py + 13, sel ? 0xffffffff : TEXT, false);
        }

        // Cards
        var list = visible();
        int bottom = py + ph - 8;
        g.enableScissor(px, gridTop, px + pw, bottom);
        for (int i = 0; i < list.size(); i++) {
            Mod m = list.get(i);
            int cx = px + 8 + (i % cols) * (cardW + 8);
            int cy = gridTop + (i / cols) * (cardH + 8) - (int) scroll;
            if (cy + cardH < gridTop || cy > bottom) {
                continue;
            }
            boolean hovCard = in(mx, my, cx, cy, cardW, cardH) && my >= gridTop && my < bottom;
            g.fill(cx - 1, cy - 1, cx + cardW + 1, cy + cardH + 1, BORDER);
            g.fill(cx, cy, cx + cardW, cy + cardH, hovCard ? CARD_HOVER : CARD);

            // Icon
            int icx = cx + cardW / 2;
            if (m.art().getNamespace().equals("moon-client")) {
                g.blit(m.art(), icx - 11, cy + 8, icx + 11, cy + 32, 0f, 1f, 0f, 1f);
            } else {
                g.blit(m.art(), icx - 12, cy + 8, icx + 12, cy + 32, 0f, 1f, 0f, 1f);
            }
            g.centeredText(font, m.name(), icx, cy + 38, TEXT);

            // Options row
            int oy = cy + cardH - 34;
            boolean hasOpt = m.options() != null;
            boolean hovOpt = hasOpt && hovCard && in(mx, my, cx, oy, cardW, 16);
            g.fill(cx, oy, cx + cardW, oy + 16, hovOpt ? OPT_HOVER : OPT);
            g.centeredText(font, hasOpt ? "OPTIONS" : "NO OPTIONS", icx, oy + 4, hasOpt ? TEXT : SOFT);

            // Enabled bar
            boolean on = m.get().get();
            int ey = cy + cardH - 17;
            boolean hovEn = hovCard && in(mx, my, cx, ey, cardW, 17);
            g.fill(cx, ey, cx + cardW, cy + cardH, on ? (hovEn ? ON_HOVER : ON) : (hovEn ? OFF_HOVER : OFF));
            g.centeredText(font, on ? "ENABLED" : "DISABLED", icx, ey + 5, 0xffffffff);
        }
        g.disableScissor();
        if (list.isEmpty()) {
            g.centeredText(font, "No mods found", px + pw / 2, gridTop + 30, 0xfffff2fc);
        }

        // Scroll bar
        int max = maxScroll();
        if (max > 0) {
            int track = bottom - gridTop;
            int bar = Math.max(16, track * track / (track + max));
            int by = gridTop + (int) ((track - bar) * (scroll / max));
            g.fill(px + pw - 4, by, px + pw - 2, by + bar, 0xaae2b8d0);
        }

        super.extractRenderState(g, mx, my, a);
        g.centeredText(font, "Right Shift opens this menu", width / 2, height - 14, 0xaafff2fc);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent ev, boolean doubleClick) {
        if (super.mouseClicked(ev, doubleClick)) {
            return true;
        }
        if (ev.button() != InputConstants.MOUSE_BUTTON_LEFT) {
            return false;
        }
        double mx = ev.x();
        double my = ev.y();
        Cat[] cats = Cat.values();
        for (int i = 0; i < cats.length; i++) {
            if (in(mx, my, tabX(i), py + 8, font.width(cats[i].name()) + 16, 18)) {
                cat = cats[i];
                scroll = 0;
                return true;
            }
        }
        if (my < gridTop || my >= py + ph - 8) {
            return false;
        }
        var list = visible();
        for (int i = 0; i < list.size(); i++) {
            Mod m = list.get(i);
            int cx = px + 8 + (i % cols) * (cardW + 8);
            int cy = gridTop + (i / cols) * (cardH + 8) - (int) scroll;
            if (in(mx, my, cx, cy + cardH - 17, cardW, 17)) {
                m.set().accept(!m.get().get());
                MoonConfig.save();
                return true;
            }
            if (m.options() != null && in(mx, my, cx, cy + cardH - 34, cardW, 16)) {
                MoonConfig.save();
                m.options().run();
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double sx, double sy) {
        scroll = Math.max(0, Math.min(maxScroll(), scroll - sy * 20));
        return true;
    }

    @Override
    public void onClose() {
        MoonConfig.save();
        minecraft.gui.setScreen(prev);
    }
}
