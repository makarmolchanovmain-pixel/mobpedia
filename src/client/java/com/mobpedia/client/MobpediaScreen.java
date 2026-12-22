package com.mobpedia.client;

import java.util.ArrayList;
import java.util.List;

import com.mobpedia.Mobpedia;
import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.util.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Меню «Мобопедия».
 *
 * Весь интерфейс рисуется в собственных координатах 364x226 («панель»). Экран сам уменьшает панель,
 * если окно маленькое, и плавно «выезжает» при открытии. Шрифт - стандартный майнкрафтовский.
 *
 * Управление:  мышь - вкладки и портрет (клик по портрету - голос моба), колесо / стрелки вверх-вниз - прокрутка,
 * 1-3 - выбор моба, стрелки влево-вправо - раздел, K или Esc - закрыть.
 */
public class MobpediaScreen extends Screen {
    // ---------------------------------------------------------------- размеры
    static final int W = 364, H = 226;

    private static final int SIDE_X = 8, SIDE_W = 76, TAB_Y = 36, TAB_H = 48, TAB_GAP = 3;
    private static final int HINT_Y = 192, HINT_H = 26;
    private static final int PORT_X = 92, PORT_Y = 36, PORT_S = 102;
    private static final int INFO_X = 202, INFO_W = 154;
    private static final int SEC_Y = 64, SEC_H = 16;
    private static final int BOX_Y = 84, BOX_H = 134;
    private static final int CLOSE_X = W - 22, CLOSE_Y = 7, CLOSE_S = 14;
    private static final int STATS_Y = 160, STAT_STEP = 19;

    // ----------------------------------------------------------------- цвета
    private static final int BLACK = 0xFF000000;
    private static final int PANEL = 0xFF2B2B33, PANEL_HI = 0xFF4C4C58, PANEL_LO = 0xFF15151A;
    private static final int INSET = 0xFF1B1B21, INSET_HI = 0xFF0C0C10, INSET_LO = 0xFF40404C;
    private static final int BTN = 0xFF363640, BTN_HOVER = 0xFF464654;
    private static final int WHITE = 0xFFFFFFFF, TEXT = 0xFFE8E8F0, GRAY = 0xFFA8A8B4, DIM = 0xFF6E6E7C;

    private static final Identifier STAT_HEALTH = Mobpedia.id("textures/gui/stat_health.png");
    private static final Identifier STAT_ATTACK = Mobpedia.id("textures/gui/stat_attack.png");
    private static final Identifier STAT_SPEED = Mobpedia.id("textures/gui/stat_speed.png");

    // -------------------------------------------------------------- состояние
    private final List<MobInfo> mobs = MobInfo.all();
    private int mobIndex = 0;
    private int section = 0;      // 0 обзор, 1 нрав, 2 добыча/торговля, 3 факты
    private int scroll = 0;       // индекс первой видимой строки
    private final List<Row> rows = new ArrayList<>();

    private final long openTime = Util.getMillis();
    private long bounceStart = -10_000L;

    // преобразование «панель -> экран»
    private float sc = 1f;
    private int ox = 0, oy = 0;

    // подсказки, которые рисуются после панели
    private Component tipText = null;
    private ItemStack tipStack = ItemStack.EMPTY;

    // -------------------------------------------------------- строки контента
    private interface Row {
        int h();
    }

    private record TextRow(List<FormattedCharSequence> lines, int h) implements Row {
    }

    private record ItemRow(ItemStack stack, Component name, List<FormattedCharSequence> desc, int h) implements Row {
    }

    public MobpediaScreen() {
        super(Component.translatable("mobpedia.title"));
    }

    private MobInfo mob() {
        return mobs.get(mobIndex);
    }

    // =============================================================== жизненный цикл
    @Override
    protected void init() {
        layout();
        rebuildRows();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        g.fillGradient(0, 0, width, height, 0xD0080810, 0xE0101020);
    }

    private void layout() {
        float fit = Math.min((width - 6f) / W, (height - 6f) / H);
        float base = Math.min(1f, fit);
        float t = Math.min(1f, (Util.getMillis() - openTime) / 180f);
        float ease = 1f - (1f - t) * (1f - t);
        sc = t >= 1f ? base : base * (0.9f + 0.1f * ease);
        ox = Math.round((width - W * sc) / 2f);
        oy = Math.round((height - H * sc) / 2f);
    }

    private int lx(double mouseX) {
        return (int) Math.floor((mouseX - ox) / sc);
    }

    private int ly(double mouseY) {
        return (int) Math.floor((mouseY - oy) / sc);
    }

    // ===================================================================== тексты
    private void rebuildRows() {
        rows.clear();
        scroll = 0;
        MobInfo m = mob();
        int textW = INFO_W - 5 - 9;
        switch (section) {
            case 0 -> paragraphs(m, "overview", m.overview, textW);
            case 1 -> paragraphs(m, "behavior", m.behavior, textW);
            case 2 -> {
                for (int i = 0; i < m.items.size(); i++) {
                    ItemStack stack = m.items.get(i);
                    List<FormattedCharSequence> desc = font.split(
                            Component.translatable(m.itemKey(i)), (int) ((textW - 26) / 0.85f));
                    rows.add(new ItemRow(stack, stack.getHoverName(), desc, Math.max(24, 11 + desc.size() * 8 + 5)));
                }
            }
            default -> paragraphs(m, "facts", m.facts, textW);
        }
    }

    private void paragraphs(MobInfo m, String sectionName, int count, int textW) {
        for (int n = 1; n <= count; n++) {
            List<FormattedCharSequence> lines = font.split(Component.translatable(m.key(sectionName, n)), textW - 7);
            rows.add(new TextRow(lines, lines.size() * 10 + 5));
        }
    }

    private int maxScroll() {
        int viewH = BOX_H - 10;
        int sum = 0;
        int i = rows.size();
        while (i > 0 && sum + rows.get(i - 1).h() <= viewH) {
            i--;
            sum += rows.get(i).h();
        }
        return i;
    }

    private void scrollBy(int delta) {
        scroll = Math.max(0, Math.min(maxScroll(), scroll + delta));
    }

    private Component sectionLabel(int s) {
        return switch (s) {
            case 0 -> Component.translatable("mobpedia.section.overview");
            case 1 -> Component.translatable("mobpedia.section.behavior");
            case 2 -> Component.translatable("mobpedia.section." + mob().itemsSection);
            default -> Component.translatable("mobpedia.section.facts");
        };
    }

    private static String num(float v) {
        String s = (v == (int) v) ? Integer.toString((int) v) : Float.toString(v);
        return s.replace(".", Component.translatable("mobpedia.decimal").getString());
    }

    // ====================================================================== рисование
    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        layout();
        super.extractRenderState(g, mouseX, mouseY, partialTick);   // фон
        long now = Util.getMillis();
        drawBackdrop(g, now);

        tipText = null;
        tipStack = ItemStack.EMPTY;
        int mx = lx(mouseX), my = ly(mouseY);

        g.pose().pushMatrix();
        g.pose().translate((float) ox, (float) oy);
        g.pose().scale(sc, sc);

        bevel(g, 0, 0, W, H, PANEL, PANEL_HI, PANEL_LO);
        drawTitleBar(g, mx, my);
        drawSidebar(g, mx, my);
        drawPortrait(g, mx, my, now);
        drawBadgeAndStats(g, mx, my);
        drawHeader(g, mx, my);
        drawContent(g, mx, my);

        g.pose().popMatrix();

        if (!tipStack.isEmpty()) {
            g.setTooltipForNextFrame(font, tipStack, mouseX, mouseY);
        } else if (tipText != null) {
            g.setTooltipForNextFrame(font, tipText, mouseX, mouseY);
        }
    }

    /** Медленно плывущие вверх пиксели цвета выбранного моба по всему экрану. */
    private void drawBackdrop(GuiGraphicsExtractor g, long now) {
        int rgb = mob().accent & 0xFFFFFF;
        for (int i = 0; i < 28; i++) {
            float speed = 0.012f + 0.02f * hash(i + 200);
            float t = ((now * speed + hash(i) * height) % height) / height;
            int px = (int) (hash(i + 100) * width);
            int py = height - (int) (t * height);
            int a = (int) (70 * Math.sin(t * Math.PI));
            if (a < 6) {
                continue;
            }
            int size = (i % 4 == 0) ? 3 : 2;
            g.fill(px, py, px + size, py + size, (a << 24) | rgb);
        }
    }

    private void drawTitleBar(GuiGraphicsExtractor g, int mx, int my) {
        int accent = argb(mob().accent);
        g.fill(4, 4, W - 4, 27, 0xFF1F1F26);
        g.fill(4, 4, W - 4, 5, 0xFF0C0C10);
        g.fill(4, 25, W - 4, 27, accent);
        g.item(new ItemStack(Items.BOOK), 9, 7);
        Component title = Component.translatable("mobpedia.title");
        drawScaled(g, title.getVisualOrderText(), 30, 8, 1.5f, WHITE, true);
        int tw = (int) (font.width(title) * 1.5f);
        drawScaled(g, Component.translatable("mobpedia.subtitle").getVisualOrderText(), 30 + tw + 12, 12, 0.8f, GRAY, false);

        boolean hov = in(mx, my, CLOSE_X, CLOSE_Y, CLOSE_S, CLOSE_S);
        bevel(g, CLOSE_X, CLOSE_Y, CLOSE_S, CLOSE_S, hov ? 0xFF9C2A2A : BTN, hov ? 0xFFD95A5A : PANEL_HI, PANEL_LO);
        g.text(font, "x", CLOSE_X + 5, CLOSE_Y + 3, WHITE, true);
        if (hov) {
            tipText = Component.translatable("mobpedia.close");
        }
    }

    private void drawSidebar(GuiGraphicsExtractor g, int mx, int my) {
        for (int i = 0; i < mobs.size(); i++) {
            MobInfo m = mobs.get(i);
            int x = SIDE_X, y = TAB_Y + i * (TAB_H + TAB_GAP);
            boolean sel = i == mobIndex;
            boolean hov = in(mx, my, x, y, SIDE_W, TAB_H);
            int accent = argb(m.accent);
            if (sel) {
                bevel(g, x, y, SIDE_W, TAB_H, mix(PANEL, accent, 0.30f), mix(PANEL_HI, accent, 0.7f), mix(PANEL_LO, accent, 0.2f));
                g.fill(x + 1, y + 1, x + 3, y + TAB_H - 1, accent);
            } else {
                bevel(g, x, y, SIDE_W, TAB_H, hov ? BTN_HOVER : BTN, PANEL_HI, PANEL_LO);
            }
            g.blit(RenderPipelines.GUI_TEXTURED, m.icon, x + (SIDE_W - 32) / 2, y + 3, 0f, 0f, 32, 32, 16, 16, 16, 16);
            Component name = Component.translatable(m.nameKey());
            drawFit(g, name, x + SIDE_W / 2, y + 37, SIDE_W - 8, sel ? WHITE : GRAY);
            drawScaled(g, Component.literal(Integer.toString(i + 1)).getVisualOrderText(), x + 6, y + 5, 0.75f, sel ? WHITE : DIM, false);
        }

        // подсказка по управлению
        inset(g, SIDE_X, HINT_Y, SIDE_W, HINT_H);
        Component hint = Component.translatable("mobpedia.hint", MobpediaClient.OPEN.getTranslatedKeyMessage());
        List<FormattedCharSequence> lines = font.split(hint, (int) ((SIDE_W - 8) / 0.75f));
        for (int i = 0; i < Math.min(3, lines.size()); i++) {
            drawScaled(g, lines.get(i), SIDE_X + 4, HINT_Y + 4 + i * 7.3f, 0.75f, GRAY, false);
        }
    }

    private void drawPortrait(GuiGraphicsExtractor g, int mx, int my, long now) {
        MobInfo m = mob();
        int accent = argb(m.accent);
        inset(g, PORT_X, PORT_Y, PORT_S, PORT_S);
        frame(g, PORT_X + 1, PORT_Y + 1, PORT_S - 2, PORT_S - 2, accent);

        float since = (now - bounceStart) / 260f;
        float pulse = (since >= 0f && since < 1f) ? (float) Math.sin(since * Math.PI) : 0f;
        int size = 96 + Math.round(4 * pulse);
        int ix = PORT_X + (PORT_S - size) / 2, iy = PORT_Y + (PORT_S - size) / 2;
        g.blit(RenderPipelines.GUI_TEXTURED, m.portrait, ix, iy, 0f, 0f, size, size, 192, 192, 192, 192);
        drawSparkles(g, PORT_X + 3, PORT_Y + 3, PORT_S - 6, PORT_S - 6, m, now);

        if (in(mx, my, PORT_X, PORT_Y, PORT_S, PORT_S)) {
            tipText = Component.translatable("mobpedia.portrait.tip");
        }
    }

    private void drawSparkles(GuiGraphicsExtractor g, int x, int y, int w, int h, MobInfo m, long now) {
        int rgb = mix(argb(m.accent), WHITE, 0.45f) & 0xFFFFFF;
        for (int i = 0; i < 14; i++) {
            float period = 2200f + (i * 173) % 1800;
            float t = ((now + (long) (hash(i) * period)) % (long) period) / period;
            int px = x + (int) (hash(i + 50) * (w - 3));
            int size = (i % 3 == 0) ? 3 : 2;
            int py;
            float alpha;
            if (m.rising) {
                py = y + h - 4 - (int) (t * (h - 8));
                alpha = (float) Math.sin(t * Math.PI);
            } else {
                py = y + (int) (hash(i + 90) * (h - 3));
                alpha = 0.5f + 0.5f * (float) Math.sin(t * Math.PI * 2);
                alpha *= alpha;
            }
            int a = (int) (alpha * 210);
            if (a < 8) {
                continue;
            }
            g.fill(px, py, px + size, py + size, (a << 24) | rgb);
        }
    }

    private void drawBadgeAndStats(GuiGraphicsExtractor g, int mx, int my) {
        MobInfo m = mob();
        // бейдж «Мирный / Нейтральный»
        int by = 144;
        g.fill(PORT_X, by, PORT_X + PORT_S, by + 12, 0xFF1F1F26);
        g.fill(PORT_X, by, PORT_X + PORT_S, by + 1, 0xFF0C0C10);
        int kc = 0xFF000000 | m.kind.color;
        g.fill(PORT_X + 4, by + 4, PORT_X + 8, by + 8, kc);
        g.text(font, Component.translatable(m.kind.key), PORT_X + 12, by + 2, kc, true);

        int x = PORT_X;
        drawStat(g, mx, my, x, STATS_Y, STAT_HEALTH, "mobpedia.stat.health", num(m.health), m.health / 40f, 0xFFE5242B,
                Component.translatable("mobpedia.stat.health.tip", num(m.health), num(m.health / 2f)));
        Component attackTip = m.attack <= 0f
                ? Component.translatable("mobpedia.stat.attack.none")
                : Component.translatable("mobpedia.stat.attack.tip", num(m.attack), num(m.attack / 2f));
        drawStat(g, mx, my, x, STATS_Y + STAT_STEP, STAT_ATTACK, "mobpedia.stat.attack",
                m.attack <= 0f ? "-" : num(m.attack), m.attack / 10f, 0xFFFFA03C, attackTip);
        drawStat(g, mx, my, x, STATS_Y + 2 * STAT_STEP, STAT_SPEED, "mobpedia.stat.speed", num(m.speed), m.speed / 0.5f, 0xFF4DD2FF,
                Component.translatable("mobpedia.stat.speed.tip", num(m.speed)));
    }

    private void drawStat(GuiGraphicsExtractor g, int mx, int my, int x, int y, Identifier icon, String labelKey,
                          String value, float frac, int color, Component tip) {
        boolean hov = in(mx, my, x - 1, y - 2, PORT_S + 2, 18);
        if (hov) {
            g.fill(x - 1, y - 2, x + PORT_S + 1, y + 16, 0x22FFFFFF);
            tipText = tip;
        }
        g.blit(RenderPipelines.GUI_TEXTURED, icon, x, y, 0f, 0f, 9, 9, 9, 9);
        g.text(font, Component.translatable(labelKey), x + 12, y + 1, GRAY, false);
        g.text(font, value, x + PORT_S - font.width(value), y + 1, WHITE, true);

        int by = y + 11;
        for (int i = 0; i < 10; i++) {
            int sx = x + i * 10;
            float f = Math.max(0f, Math.min(1f, frac * 10f - i));
            g.fill(sx, by, sx + 9, by + 4, 0xFF0C0C10);
            int fw = Math.round(9 * f);
            if (fw > 0) {
                g.fill(sx, by, sx + fw, by + 4, color);
                g.fill(sx, by, sx + fw, by + 1, mix(color, WHITE, 0.4f));
            }
        }
    }

    private void drawHeader(GuiGraphicsExtractor g, int mx, int my) {
        MobInfo m = mob();
        int accent = argb(m.accent);
        Component name = Component.translatable(m.nameKey());
        drawScaled(g, name.getVisualOrderText(), INFO_X, 36, 1.5f, WHITE, true);
        drawScaled(g, Component.literal(m.registryId).getVisualOrderText(), INFO_X, 52, 0.8f, DIM, false);

        for (int s = 0; s < 4; s++) {
            int x0 = INFO_X + INFO_W * s / 4;
            int x1 = INFO_X + INFO_W * (s + 1) / 4;
            int w = x1 - x0;
            boolean sel = s == section;
            boolean hov = in(mx, my, x0, SEC_Y, w, SEC_H);
            if (sel) {
                bevel(g, x0, SEC_Y, w, SEC_H, mix(PANEL, accent, 0.35f), mix(PANEL_HI, accent, 0.7f), mix(PANEL_LO, accent, 0.2f));
            } else {
                bevel(g, x0, SEC_Y, w, SEC_H, hov ? BTN_HOVER : BTN, PANEL_HI, PANEL_LO);
            }
            drawFit(g, sectionLabel(s), x0 + w / 2, SEC_Y + 4, w - 4, sel ? WHITE : GRAY);
        }
    }

    private void drawContent(GuiGraphicsExtractor g, int mx, int my) {
        MobInfo m = mob();
        int accent = argb(m.accent);
        inset(g, INFO_X, BOX_Y, INFO_W, BOX_H);

        int x = INFO_X + 5, y = BOX_Y + 5;
        int viewH = BOX_H - 10;
        int used = 0;
        for (int i = scroll; i < rows.size(); i++) {
            Row r = rows.get(i);
            if (used + r.h() > viewH && i > scroll) {
                break;
            }
            int ry = y + used;
            if (r instanceof TextRow t) {
                int ty = ry + 2;
                g.fill(x, ty + 3, x + 3, ty + 6, accent);
                for (FormattedCharSequence line : t.lines()) {
                    g.text(font, line, x + 7, ty, TEXT, true);
                    ty += 10;
                }
            } else if (r instanceof ItemRow it) {
                inset(g, x, ry, 20, 20);
                g.item(it.stack(), x + 2, ry + 2);
                if (in(mx, my, x, ry, 20, 20) || in(mx, my, x, ry, INFO_W - 16, it.h() - 3)) {
                    tipStack = it.stack();
                }
                g.text(font, it.name(), x + 26, ry + 1, accent, true);
                float dy = ry + 11;
                for (FormattedCharSequence line : it.desc()) {
                    drawScaled(g, line, x + 26, dy, 0.85f, GRAY, false);
                    dy += 8;
                }
            }
            used += r.h();
        }

        // полоса прокрутки
        if (maxScroll() > 0) {
            int total = 0, before = 0;
            for (int i = 0; i < rows.size(); i++) {
                total += rows.get(i).h();
                if (i < scroll) {
                    before += rows.get(i).h();
                }
            }
            int trackX = INFO_X + INFO_W - 7, trackY = BOX_Y + 4, trackH = BOX_H - 8;
            g.fill(trackX, trackY, trackX + 4, trackY + trackH, 0xFF0C0C10);
            int thumbH = Math.max(10, trackH * viewH / Math.max(total, 1));
            float ratio = total > viewH ? Math.min(1f, before / (float) (total - viewH)) : 0f;
            int thumbY = trackY + Math.round((trackH - thumbH) * ratio);
            g.fill(trackX, thumbY, trackX + 4, thumbY + thumbH, accent);
            g.fill(trackX, thumbY, trackX + 4, thumbY + 1, mix(accent, WHITE, 0.4f));
        }
    }

    // ================================================================== ввод
    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            int x = lx(event.x()), y = ly(event.y());
            if (in(x, y, CLOSE_X, CLOSE_Y, CLOSE_S, CLOSE_S)) {
                clickSound();
                onClose();
                return true;
            }
            for (int i = 0; i < mobs.size(); i++) {
                if (in(x, y, SIDE_X, TAB_Y + i * (TAB_H + TAB_GAP), SIDE_W, TAB_H)) {
                    selectMob(i);
                    return true;
                }
            }
            for (int s = 0; s < 4; s++) {
                int x0 = INFO_X + INFO_W * s / 4;
                int x1 = INFO_X + INFO_W * (s + 1) / 4;
                if (in(x, y, x0, SEC_Y, x1 - x0, SEC_H)) {
                    selectSection(s);
                    return true;
                }
            }
            if (in(x, y, PORT_X, PORT_Y, PORT_S, PORT_S)) {
                bounceStart = Util.getMillis();
                playMobSound(mob());
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY != 0) {
            scrollBy(scrollY > 0 ? -1 : 1);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (MobpediaClient.OPEN.matches(event)) {
            onClose();
            return true;
        }
        int k = event.key();
        if (k == InputConstants.KEY_1) {
            selectMob(0);
        } else if (k == InputConstants.KEY_2) {
            selectMob(1);
        } else if (k == InputConstants.KEY_3) {
            selectMob(2);
        } else if (k == InputConstants.KEY_LEFT) {
            selectSection((section + 3) % 4);
        } else if (k == InputConstants.KEY_RIGHT) {
            selectSection((section + 1) % 4);
        } else if (k == InputConstants.KEY_UP) {
            scrollBy(-1);
        } else if (k == InputConstants.KEY_DOWN) {
            scrollBy(1);
        } else {
            return super.keyPressed(event);
        }
        return true;
    }

    private void selectMob(int i) {
        if (i < 0 || i >= mobs.size() || i == mobIndex) {
            return;
        }
        mobIndex = i;
        section = 0;
        rebuildRows();
        bounceStart = Util.getMillis();
        playMobSound(mob());
    }

    private void selectSection(int s) {
        if (s == section) {
            return;
        }
        section = s;
        rebuildRows();
        clickSound();
    }

    // =================================================================== звуки
    private static SoundEvent sound(String path) {
        return SoundEvent.createVariableRangeEvent(Identifier.withDefaultNamespace(path));
    }

    private void clickSound() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound("ui.button.click"), 1.0f, 1.0f));
    }

    private void playMobSound(MobInfo m) {
        float pitch = 0.9f + (float) Math.random() * 0.2f;
        String path = switch (m.id) {
            case "villager" -> "entity.villager.ambient";
            case "cow" -> "entity.cow.ambient";
            case "enderman" -> "entity.enderman.ambient";
            default -> null;
        };
        if (path == null) {
            clickSound();
        } else {
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound(path), pitch, 1.0f));
        }
    }

    // ================================================================ помощники
    private static boolean in(int px, int py, int x, int y, int w, int h) {
        return px >= x && px < x + w && py >= y && py < y + h;
    }

    private static int argb(int rgb) {
        return 0xFF000000 | (rgb & 0xFFFFFF);
    }

    private static int mix(int a, int b, float t) {
        int r = Math.round(((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int gr = Math.round(((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bl = Math.round((a & 255) * (1 - t) + (b & 255) * t);
        return 0xFF000000 | (r << 16) | (gr << 8) | bl;
    }

    /** Псевдослучайное число 0..1 по номеру - для частиц. */
    private static float hash(int n) {
        int x = n * 0x9E3779B1;
        x ^= x >>> 15;
        x *= 0x85EBCA6B;
        x ^= x >>> 13;
        return (x & 0xFFFF) / 65535f;
    }

    /** Панель в стиле майнкрафта: чёрная обводка со срезанными углами и фаски. */
    private static void bevel(GuiGraphicsExtractor g, int x, int y, int w, int h, int fill, int hi, int lo) {
        g.fill(x + 1, y, x + w - 1, y + 1, BLACK);
        g.fill(x + 1, y + h - 1, x + w - 1, y + h, BLACK);
        g.fill(x, y + 1, x + 1, y + h - 1, BLACK);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, BLACK);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, fill);
        g.fill(x + 1, y + 1, x + w - 1, y + 2, hi);
        g.fill(x + 1, y + 2, x + 2, y + h - 1, hi);
        g.fill(x + 2, y + h - 2, x + w - 1, y + h - 1, lo);
        g.fill(x + w - 2, y + 2, x + w - 1, y + h - 2, lo);
    }

    private static void inset(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        bevel(g, x, y, w, h, INSET, INSET_HI, INSET_LO);
    }

    private static void frame(GuiGraphicsExtractor g, int x, int y, int w, int h, int color) {
        g.fill(x, y, x + w, y + 1, color);
        g.fill(x, y + h - 1, x + w, y + h, color);
        g.fill(x, y + 1, x + 1, y + h - 1, color);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, color);
    }

    private void drawScaled(GuiGraphicsExtractor g, FormattedCharSequence text, float x, float y, float scale, int color, boolean shadow) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);
        g.text(font, text, 0, 0, color, shadow);
        g.pose().popMatrix();
    }

    /** Текст по центру; если не влезает в maxW - сжимается. */
    private void drawFit(GuiGraphicsExtractor g, Component text, int centerX, int y, int maxW, int color) {
        int w = font.width(text);
        float s = w > maxW ? (float) maxW / w : 1f;
        drawScaled(g, text.getVisualOrderText(), centerX - w * s / 2f, y + (9 - 9 * s) / 2f, s, color, true);
    }
}
