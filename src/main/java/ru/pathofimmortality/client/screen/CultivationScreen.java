package ru.pathofimmortality.client.screen;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.audio.SimpleSound;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.Util;
import net.minecraft.util.text.StringTextComponent;
import ru.pathofimmortality.client.ClientSetup;
import ru.pathofimmortality.cultivation.CultivationPath;
import ru.pathofimmortality.cultivation.CultivationRealm;
import ru.pathofimmortality.cultivation.CultivatorData;
import ru.pathofimmortality.network.CultivationActionPacket;
import ru.pathofimmortality.network.CultivationNetwork;
import ru.pathofimmortality.network.CultivationSyncPacket;

import java.util.ArrayList;
import java.util.List;

/**
 * Древняя книга культивации: разворот с четырьмя вкладками
 * (Дао, Меридианы, Пути, Свиток). Текстуры создаёт tools/build_book.py.
 */
public class CultivationScreen extends Screen {
    private static volatile CultivationSyncPacket data = new CultivationSyncPacket(
            "Смертный", 1, 0, 100, 36500, 36500, 0,
            "Обычный духовный корень", 1, 0, false, false, 0, 0, "sword", "", "", 0, 0, "");

    private static final ResourceLocation BOOK = new ResourceLocation("pathofimmortality", "textures/gui/book.png");
    private static final ResourceLocation ICONS = new ResourceLocation("pathofimmortality", "textures/gui/book_icons.png");
    private static final ResourceLocation MEDITATOR = new ResourceLocation("pathofimmortality", "textures/gui/meditator.png");

    private static final int BOOK_W = 384, BOOK_H = 222, TAB_H = 16;
    private static final int LEFT = 20, RIGHT = 206, PAGE_W = 158;

    private static final int INK = 0xFF3B2A18, FADED = 0xFF7D6440, TITLE = 0xFF8A3B22,
            JADE = 0xFF1F6B55, BLUE = 0xFF1F5E82, RED = 0xFF9A362A, PURPLE = 0xFF67408F;

    private static final String[] TABS = {"Дао", "Меридианы", "Пути", "Свиток"};
    private static final String[] MERIDIANS = {
            "Лёгких", "Толстой кишки", "Желудка", "Селезёнки", "Сердца", "Тонкой кишки",
            "Мочевого пузыря", "Почек", "Перикарда", "Трёх обогревателей", "Желчного пузыря", "Печени"};
    /** Точки меридианов на силуэте, в порядке открытия: от даньтяня к конечностям. */
    private static final int[][] NODES = {
            {75, 103}, {75, 82}, {75, 62}, {75, 31}, {47, 67}, {103, 67},
            {34, 98}, {116, 98}, {53, 118}, {97, 118}, {28, 146}, {122, 146}};

    private static int tab = 0;

    /** Прямоугольник-кнопка, собранный при отрисовке; клик выполняет действие. */
    private static final class Hotspot {
        final int x, y, w, h;
        final Runnable action;

        Hotspot(int x, int y, int w, int h, Runnable action) {
            this.x = x; this.y = y; this.w = w; this.h = h;
            this.action = action;
        }

        boolean contains(double px, double py) {
            return px >= x && px < x + w && py >= y && py < y + h;
        }
    }

    private final List<Hotspot> hotspots = new ArrayList<>();
    /** Пересчитывается только после нового пакета с сервера, а не каждый кадр. */
    private CultivationSyncPacket snapshotSource;
    private CultivatorData snapshot;
    private CultivationPath selected;
    private CultivationPath confirming;
    private long turnStarted;
    private boolean turnForward = true;
    private String tooltip;

    // Положение книги и её масштаб на маленьких экранах.
    private float scale = 1.0F;
    private int originX, originY;

    public CultivationScreen() { super(new StringTextComponent("Древняя книга культивации")); }
    public static void updateData(CultivationSyncPacket packet) { data = packet; }

    @Override
    protected void init() {
        scale = Math.min(1.0F, Math.min((width - 4) / (float) BOOK_W, (height - 4) / (float) (BOOK_H + TAB_H)));
        originX = (int) ((width - BOOK_W * scale) / 2);
        originY = (int) ((height - (BOOK_H + TAB_H) * scale) / 2 + TAB_H * scale);
        if (selected == null) {
            selected = CultivationPath.byId(hasPrimary() ? data.primaryPath : data.pathAffinity);
            if (selected == null) selected = CultivationPath.SWORD;
        }
        play(0.9F);
    }

    private void play(float pitch) {
        minecraft.getSoundHandler().play(SimpleSound.master(SoundEvents.ITEM_BOOK_PAGE_TURN, pitch));
    }

    private boolean hasPrimary() { return data.primaryPath != null && !data.primaryPath.isEmpty(); }
    private boolean hasSecondary() { return data.secondaryPath != null && !data.secondaryPath.isEmpty(); }

    private boolean isUnlocked(CultivationPath path) {
        return !path.isHidden() || ("," + data.unlockedPaths + ",").contains("," + path.getId() + ",");
    }

    /** Копия данных культиватора на клиенте, чтобы цены и бонусы считались той же логикой, что на сервере. */
    private CultivatorData snapshot() {
        if (snapshotSource == data) return snapshot;
        CompoundNBT tag = new CompoundNBT();
        tag.putString("PrimaryPath", data.primaryPath);
        tag.putString("SecondaryPath", data.secondaryPath);
        tag.putString("SpiritualRoot", data.root);
        tag.putInt("DamagedMeridians", data.damagedMeridians);
        CultivatorData copy = new CultivatorData();
        copy.deserializeNBT(tag);
        snapshotSource = data;
        snapshot = copy;
        return copy;
    }

    // ------------------------------------------------------------------ отрисовка

    @Override
    public void render(MatrixStack m, int mouseX, int mouseY, float partialTicks) {
        renderBackground(m);
        hotspots.clear();
        tooltip = null;
        int mx = (int) ((mouseX - originX) / scale);
        int my = (int) ((mouseY - originY) / scale);

        m.push();
        m.translate(originX, originY, 0.0D);
        m.scale(scale, scale, 1.0F);

        drawTabs(m, mx, my);
        texture(BOOK);
        blit(m, 0, 0, BOOK_W, BOOK_H, 0.0F, 0.0F, BOOK_W * 2, BOOK_H * 2, BOOK_W * 2, BOOK_H * 2);

        switch (tab) {
            case 1: drawMeridians(m, mx, my); break;
            case 2: drawPaths(m, mx, my); break;
            case 3: drawScroll(m); break;
            default: drawDao(m, mx, my); break;
        }
        drawPageTurn(m);
        if (tooltip != null) drawTooltip(m, tooltip, mx, my);
        m.pop();
        super.render(m, mouseX, mouseY, partialTicks);
    }

    private void drawTabs(MatrixStack m, int mx, int my) {
        for (int i = 0; i < TABS.length; i++) {
            int x = 24 + i * 86;
            int w = 80;
            boolean active = tab == i;
            boolean hover = mx >= x && mx < x + w && my >= -TAB_H && my < 0;
            int top = active ? -TAB_H : hover ? -TAB_H + 2 : -TAB_H + 4;
            fill(m, x, top, x + w, 5, 0xFF2A1410);
            fill(m, x + 1, top + 1, x + w - 1, 5, 0xFFC79B4C);
            fill(m, x + 2, top + 2, x + w - 2, 5, active ? 0xFF8E2F27 : hover ? 0xFF6E3326 : 0xFF512A20);
            icon(m, 16 + i, x + 5, top + 2, 11);
            text(m, TABS[i], x + 20, top + 4, active ? 0xFFFFF0C8 : 0xFFD9C29A);
            int index = i;
            hotspots.add(new Hotspot(x, -TAB_H, w, TAB_H, () -> openTab(index)));
        }
    }

    private void openTab(int index) {
        if (index == tab) return;
        turnForward = index > tab;
        tab = index;
        confirming = null;
        turnStarted = Util.milliTime();
        play(1.0F);
    }

    // ---- вкладка «Дао»

    private void drawDao(MatrixStack m, int mx, int my) {
        int lc = LEFT + PAGE_W / 2;
        centered(m, "ЦАРСТВО КУЛЬТИВАЦИИ", lc, 16, TITLE);
        bigCentered(m, data.realm, lc, 28, JADE, 1.35F);
        for (int i = 0; i < 9; i++) {
            diamond(m, lc - 48 + i * 12, 47, 4, i < data.stage ? 0xFF2E9B78 : 0xFFC9AE7C);
        }
        centered(m, "Ступень " + data.stage + " из 9", lc, 55, FADED);

        boolean ready = data.qi >= data.maxQi && !data.tribulationActive;
        drawDantian(m, lc, 105, 34, ready);
        centered(m, data.qi + " / " + data.maxQi + " Ци", lc, 147, BLUE);

        centered(m, "ДУХОВНЫЙ КОРЕНЬ", lc, 164, TITLE);
        String root = data.root;
        String element = "";
        int bracket = root.indexOf(" (");
        if (bracket > 0 && root.endsWith(")")) {
            element = root.substring(bracket + 2, root.length() - 1);
            root = root.substring(0, bracket);
        }
        centered(m, root, lc, 176, INK);
        if (!element.isEmpty()) centered(m, "Стихия: " + element, lc, 188, elementColor(element));

        int x = RIGHT;
        int rc = RIGHT + PAGE_W / 2;
        centered(m, "ЖИЗНЕННАЯ СУЩНОСТЬ", rc, 16, TITLE);
        int days = Math.max(0, data.lifetimeDays);
        centered(m, (days / 365) + " лет " + (days % 365) + " дней", rc, 28, INK);
        bar(m, x, 39, PAGE_W, days, data.maxLifetimeDays, days <= 365 ? 0xFFB0483A : 0xFF5E9460);
        centered(m, days <= 0 ? "Сущность истощена" : days <= 365 ? "Жизнь подходит к концу"
                : days <= 3650 ? "Поздний период жизни" : "Сущность устойчива", rc, 48, FADED);

        rule(m, x, 61, PAGE_W);
        CultivationPath main = CultivationPath.byId(data.primaryPath);
        icon(m, main == null ? 20 : main.ordinal(), x, 66, 22);
        text(m, "Основной путь", x + 27, 68, FADED);
        fit(m, main == null ? "Ещё не избран" : main.getDisplayName(), x + 27, 78, PAGE_W - 27, main == null ? RED : JADE);
        hotspots.add(new Hotspot(x, 64, PAGE_W, 26, () -> openTab(2)));

        CultivationPath second = CultivationPath.byId(data.secondaryPath);
        CultivationPath hidden = CultivationPath.firstUnlockedHidden(data.unlockedPaths);
        if (second != null) fit(m, "Второй: " + second.getDisplayName(), x, 93, PAGE_W, PURPLE);
        else if (hidden != null) fit(m, "Наследие: " + hidden.getDisplayName(), x, 93, PAGE_W, PURPLE);
        else text(m, "Второй путь не открыт", x, 93, FADED);

        text(m, "Мастерство пути", x, 108, INK);
        right(m, data.pathMastery + "/1000", x + PAGE_W, 108, FADED);
        bar(m, x, 118, PAGE_W, data.pathMastery, 1000, 0xFFB7832F);
        text(m, "Постижение Дао", x, 127, INK);
        right(m, data.daoInsight + "/1000", x + PAGE_W, 127, FADED);
        bar(m, x, 137, PAGE_W, data.daoInsight, 1000, 0xFF7A5AA8);

        if (data.tribulationActive) {
            boolean flash = (Util.milliTime() / 250) % 2 == 0;
            centered(m, "НЕБЕСНАЯ КАРА " + data.tribulationStrikes + " / 3", rc, 150, flash ? RED : PURPLE);
        } else {
            centered(m, data.meditating ? "Вы погружены в медитацию" : ready ? "Даньтянь полон!" : "Дух спокоен",
                    rc, 150, data.meditating ? BLUE : ready ? RED : FADED);
        }

        button(m, mx, my, x, 164, PAGE_W, data.meditating ? "Завершить медитацию" : "Медитировать",
                !data.tribulationActive, data.meditating,
                () -> CultivationNetwork.sendAction(CultivationActionPacket.TOGGLE_MEDITATION));
        button(m, mx, my, x, 184, PAGE_W, data.tribulationActive ? "Идёт испытание..." : "Начать прорыв",
                !data.tribulationActive, ready,
                () -> CultivationNetwork.sendAction(CultivationActionPacket.BREAKTHROUGH));
    }

    /** Даньтянь: сфера, заполняющаяся Ци, с волной на поверхности. */
    private void drawDantian(MatrixStack m, int cx, int cy, int r, boolean ready) {
        double time = Util.milliTime() / 1000.0D;
        float filled = data.maxQi <= 0 ? 0.0F : Math.max(0.0F, Math.min(1.0F, data.qi / (float) data.maxQi));
        for (int i = 0; i < 12; i++) {
            double a = Math.PI * 2 * i / 12 + (data.meditating ? time * 0.6 : 0.0);
            diamond(m, cx + (int) Math.round(Math.cos(a) * (r + 7)), cy + (int) Math.round(Math.sin(a) * (r + 7)),
                    2, ready || i < Math.round(filled * 12) ? 0xFF3FA886 : 0xFFC9AE7C);
        }
        disc(m, cx, cy, r + 2, 0xFF6E4C24);
        disc(m, cx, cy, r + 1, 0xFFD8AE58);
        disc(m, cx, cy, r - 1, 0xFF1B2E35);
        int inner = r - 2;
        double level = cy + inner - filled * inner * 2.0D;
        for (int dx = -inner; dx <= inner; dx++) {
            int half = (int) Math.sqrt(inner * inner - dx * dx);
            double wave = filled > 0 && filled < 1 ? Math.sin(dx * 0.16 + time * 2.4) * 2.0 : 0.0;
            int top = Math.max(cy - half, (int) Math.round(level + wave));
            if (filled > 0 && top < cy + half) {
                fill(m, cx + dx, top, cx + dx + 1, cy + half, 0xFF2D8FA8);
                fill(m, cx + dx, top, cx + dx + 1, Math.min(top + 2, cy + half), 0xFF9BF0E4);
                if (cy + half - 9 > top) fill(m, cx + dx, cy + half - 9, cx + dx + 1, cy + half, 0x60103A5A);
            }
        }
        if (data.meditating) {
            for (int i = 0; i < 7; i++) {
                double p = (time * 0.35 + i / 7.0) % 1.0;
                int px = cx + (int) (Math.sin(i * 2.4 + time) * (r - 10) * (1 - p * 0.5));
                int py = cy + r - 8 - (int) (p * (r * 2 - 14));
                fill(m, px, py, px + 2, py + 2, 0xC0D8FFF4);
            }
        }
        // Блик на стекле.
        fill(m, cx - r / 2, cy - r * 2 / 3, cx - r / 2 + 9, cy - r * 2 / 3 + 2, 0x70FFFFFF);
        fill(m, cx - r * 2 / 3, cy - r / 2, cx - r * 2 / 3 + 2, cy - r / 2 + 8, 0x50FFFFFF);
        int percent = (int) (filled * 100);
        String label = percent + "%";
        font.drawStringWithShadow(m, label, cx - font.getStringWidth(label) / 2.0F, cy - 4, 0xFFF4FFF9);
    }

    // ---- вкладка «Меридианы»

    private void drawMeridians(MatrixStack m, int mx, int my) {
        centered(m, "ДВЕНАДЦАТЬ МЕРИДИАНОВ", LEFT + PAGE_W / 2, 16, TITLE);
        int fx = LEFT + 4, fy = 28;
        texture(MEDITATOR);
        blit(m, fx, fy, 150, 166, 0.0F, 0.0F, 300, 332, 300, 332);

        double time = Util.milliTime() / 1000.0D;
        int open = Math.max(0, Math.min(12, data.openMeridians));
        int damaged = Math.max(0, Math.min(12 - open, data.damagedMeridians));
        for (int i = 0; i < 12; i++) {
            if (i > 0 && i < open) {
                stream(m, fx + NODES[0][0], fy + NODES[0][1], fx + NODES[i][0], fy + NODES[i][1], time + i * 0.13);
            }
        }
        for (int i = 0; i < 12; i++) {
            boolean isOpen = i < open;
            boolean isDamaged = i >= 12 - damaged;
            int x = fx + NODES[i][0], y = fy + NODES[i][1];
            if (isOpen) {
                int glow = 5 + (int) Math.round(Math.sin(time * 3 + i) * 1.0);
                disc(m, x, y, glow, 0x5070FFD0);
                disc(m, x, y, 3, 0xFF45D9A8);
                disc(m, x, y, 1, 0xFFF2FFF9);
            } else if (isDamaged) {
                disc(m, x, y, 4, 0xFF5A1712);
                disc(m, x, y, 3, 0xFFD24A37);
                fill(m, x - 1, y - 4, x, y, 0xFF2A0806);
                fill(m, x, y, x + 1, y + 4, 0xFF2A0806);
            } else {
                disc(m, x, y, 3, 0xFFB08D54);
                disc(m, x, y, 2, 0xFF4A5A5C);
            }
            if (Math.abs(mx - x) <= 5 && Math.abs(my - y) <= 5) {
                tooltip = "Меридиан " + MERIDIANS[i] + ": " + (isOpen ? "открыт" : isDamaged ? "повреждён" : "закрыт");
            }
        }

        int x = RIGHT, rc = RIGHT + PAGE_W / 2;
        centered(m, "ТЕЧЕНИЕ ЦИ", rc, 16, TITLE);
        row(m, x, 32, "Открыто", open + " / 12", JADE);
        row(m, x, 44, "Повреждено", String.valueOf(data.damagedMeridians), data.damagedMeridians > 0 ? RED : INK);
        row(m, x, 56, "Ци за медитацию", "+" + snapshot().getMeditationGain(), BLUE);
        rule(m, x, 70, PAGE_W);
        int y = 78;
        y = paragraph(m, "Меридианы открываются один за другим с каждым прорывом.", x, y, PAGE_W, INK) + 5;
        y = paragraph(m, "Провал небесной кары ранит меридианы. Каждые три повреждения ослабляют медитацию.",
                x, y, PAGE_W, INK) + 5;
        paragraph(m, "Исцелить их помогает Пилюля восстановления меридианов.", x, y, PAGE_W, JADE);
        centered(m, "Наведите на точку силуэта", rc, 192, FADED);
    }

    /** Пунктир духовной энергии, бегущий от даньтяня к меридиану. */
    private void stream(MatrixStack m, int x1, int y1, int x2, int y2, double time) {
        int steps = Math.max(1, (int) (Math.hypot(x2 - x1, y2 - y1) / 3));
        for (int i = 1; i < steps; i++) {
            float t = i / (float) steps;
            int x = Math.round(x1 + (x2 - x1) * t);
            int y = Math.round(y1 + (y2 - y1) * t);
            boolean pulse = Math.floorMod(i - (int) (time * 9), 6) < 2;
            fill(m, x, y, x + 1, y + 1, pulse ? 0xFFB8FFE4 : 0x8050C8A0);
        }
    }

    // ---- вкладка «Пути»

    private void drawPaths(MatrixStack m, int mx, int my) {
        CultivationPath[] paths = CultivationPath.values();
        centered(m, "ОТКРЫТЫЕ ПУТИ", LEFT + PAGE_W / 2, 16, TITLE);
        centered(m, "СКРЫТЫЕ НАСЛЕДИЯ", LEFT + PAGE_W / 2, 112, PURPLE);
        for (int i = 0; i < paths.length; i++) {
            CultivationPath path = paths[i];
            int x = LEFT + 3 + (i % 4) * 39;
            int y = (i < 8 ? 29 : 125) + ((i % 8) / 4) * 39;
            boolean hover = mx >= x && mx < x + 34 && my >= y && my < y + 34;
            boolean unlocked = isUnlocked(path);
            int frame = path.getId().equals(data.primaryPath) ? 0xFFD09A24
                    : path.getId().equals(data.secondaryPath) ? 0xFF8A55C0
                    : path == selected ? 0xFF8A3B22 : hover ? 0xFFA88A58 : 0;
            if (frame != 0) {
                fill(m, x - 1, y - 1, x + 35, y + 35, frame);
                fill(m, x + 1, y + 1, x + 33, y + 33, 0xFFEBD9AE);
            }
            icon(m, unlocked ? path.ordinal() : 20, x + 3, y + 3, 28);
            if (!hasPrimary() && path.getId().equals(data.pathAffinity)) diamond(m, x + 29, y + 5, 4, 0xFF2E9B78);
            if (hover) tooltip = unlocked ? path.getDisplayName() : "Запечатанное наследие";
            hotspots.add(new Hotspot(x, y, 34, 34, () -> {
                selected = path;
                confirming = null;
                play(1.2F);
            }));
        }
        drawPathDetails(m, mx, my);
    }

    private void drawPathDetails(MatrixStack m, int mx, int my) {
        int x = RIGHT, rc = RIGHT + PAGE_W / 2;
        CultivationPath path = selected;
        boolean unlocked = isUnlocked(path);
        icon(m, unlocked ? path.ordinal() : 20, rc - 17, 15, 34);
        int y = 53;
        for (String line : wrap(unlocked ? path.getDisplayName() : "Запечатанное наследие", PAGE_W)) {
            centered(m, line, rc, y, unlocked ? TITLE : PURPLE);
            y += 10;
        }
        rule(m, x, y + 1, PAGE_W);
        y += 7;
        if (!unlocked) {
            paragraph(m, "Это знание утрачено вместе с древней сектой. Ищите наследия в руинах.", x, y, PAGE_W, INK);
            return;
        }
        y = paragraph(m, description(path), x, y, PAGE_W, INK) + 3;
        y = paragraph(m, bonus(path), x, y, PAGE_W, JADE) + 3;

        String status = null;
        int color = FADED;
        if (path.getId().equals(data.primaryPath)) {
            status = "Ваш основной путь";
            color = JADE;
        } else if (path.getId().equals(data.secondaryPath)) {
            status = "Ваш второй путь";
            color = PURPLE;
        } else if (!hasPrimary()) {
            if (path.getId().equals(data.pathAffinity)) centered(m, "Близок вашему корню", rc, 172, JADE);
            boolean sure = confirming == path;
            if (sure) centered(m, "Выбор навсегда!", rc, 172, RED);
            button(m, mx, my, x, 184, PAGE_W, sure ? "Подтвердить выбор" : "Избрать этот путь", true, sure,
                    () -> choose(path, false));
            return;
        } else if (hasSecondary()) {
            status = "Оба пути уже избраны";
        } else if (CultivationPath.compatibility(data.primaryPath, path.getId()) < 0) {
            status = "Конфликт с основным путём";
            color = RED;
        } else if (CultivationPath.firstUnlockedHidden(data.unlockedPaths) == null) {
            status = "Нужно наследие из руин";
        } else {
            boolean sure = confirming == path;
            if (sure) centered(m, "Выбор навсегда!", rc, 172, RED);
            else if (CultivationPath.compatibility(data.primaryPath, path.getId()) == 2) {
                centered(m, "Удачное сочетание", rc, 172, JADE);
            }
            button(m, mx, my, x, 184, PAGE_W, sure ? "Подтвердить выбор" : "Сделать вторым путём", true, sure,
                    () -> choose(path, true));
            return;
        }
        centered(m, status, rc, 188, color);
    }

    /** Первое нажатие просит подтверждения, второе отправляет выбор на сервер. */
    private void choose(CultivationPath path, boolean secondary) {
        if (confirming != path) {
            confirming = path;
            play(1.2F);
            return;
        }
        confirming = null;
        // Сервер ждёт номер пути в списке доступных, а не порядковый номер enum.
        for (int i = 0; i < CultivationPath.values().length; i++) {
            CultivationPath candidate = secondary
                    ? CultivationPath.selectableSecondary(i, data.primaryPath, data.unlockedPaths)
                    : CultivationPath.selectable(i, data.unlockedPaths);
            if (candidate == path) {
                CultivationNetwork.sendAction((secondary ? CultivationActionPacket.CHOOSE_SECONDARY_PATH_BASE
                        : CultivationActionPacket.CHOOSE_PATH_BASE) + i);
                play(0.7F);
                return;
            }
        }
    }

    private static String description(CultivationPath path) {
        switch (path) {
            case SWORD: return "Клинок и воля едины.";
            case BODY: return "Плоть, что крепче стали.";
            case ELEMENTAL: return "Власть над пятью стихиями.";
            case ALCHEMY: return "Пилюли и пламя котла.";
            case FORMATION: return "Печати и защитные массивы.";
            case SPIRIT: return "Сила сознания и души.";
            case SPACE_TIME: return "Шаг сквозь складки мира.";
            case DEMONIC: return "Сила любой ценой.";
            case BLOOD: return "Запретные искусства крови.";
            case KARMA: return "Нити причин и воздаяния.";
            case LIFE_DEATH: return "Граница двух начал.";
            case HEAVENLY_THUNDER: return "Гнев небес в ладонях.";
            case VOID: return "Пустота между мирами.";
            case BEAST: return "Кровь древних зверей.";
            case CAUSALITY: return "Ничто не случайно.";
            default: return "То, что было до порядка.";
        }
    }

    private static String bonus(CultivationPath path) {
        switch (path) {
            case SWORD: return "Облачный шаг дальше и дешевле. Ладонь бьёт сильнее.";
            case BODY: return "Щит Ци дольше и дешевле.";
            case ELEMENTAL: return "Духовная ладонь: самый сильный удар.";
            case ALCHEMY: return "Техники дешевле. Медитация даёт больше Ци.";
            case FORMATION: return "Щит Ци держится намного дольше.";
            case SPIRIT: return "Медитация даёт больше Ци. Щит дольше.";
            case SPACE_TIME: return "Облачный шаг дальше и чаще.";
            case DEMONIC: return "Ладонь сильнее, дешевле и лечит вас.";
            default: return "Особые боевые дары пока не раскрыты.";
        }
    }

    // ---- вкладка «Свиток»

    private void drawScroll(MatrixStack m) {
        centered(m, "ЛЕСТНИЦА ЦАРСТВ", LEFT + PAGE_W / 2, 14, TITLE);
        CultivationRealm[] realms = CultivationRealm.values();
        int current = 0;
        for (CultivationRealm realm : realms) {
            if (realm.getDisplayName().equals(data.realm)) current = realm.ordinal();
        }
        for (int i = 0; i < realms.length; i++) {
            // Высшее царство сверху, как на настоящей лестнице.
            int y = 27 + (realms.length - 1 - i) * 11;
            if (i == current) fill(m, LEFT, y - 2, LEFT + PAGE_W, y + 9, 0x50309A78);
            if (i < realms.length - 1) fill(m, LEFT + 3, y - 5, LEFT + 4, y + 1, i < current ? 0xFF2E9B78 : 0xFFB99C68);
            diamond(m, LEFT + 3, y + 3, i == current ? 4 : 3, i <= current ? 0xFF2E9B78 : 0xFFB99C68);
            fit(m, realms[i].getDisplayName(), LEFT + 11, y, PAGE_W - 7,
                    i == current ? JADE : i < current ? INK : FADED);
        }

        int x = RIGHT, rc = RIGHT + PAGE_W / 2;
        CultivatorData me = snapshot();
        centered(m, "ТЕХНИКИ", rc, 14, TITLE);
        technique(m, x, 27, ClientSetup.CLOUD_STEP, "Облачный шаг",
                me.getTechniqueQiCost(20, "cloud_step") + " Ци, рывок вперёд");
        technique(m, x, 52, ClientSetup.SPIRITUAL_PALM, "Духовная ладонь",
                me.getTechniqueQiCost(25, "spiritual_palm") + " Ци, удар "
                        + number(7.0F + me.getSpiritualPalmDamageBonus()));
        technique(m, x, 77, ClientSetup.QI_SHIELD, "Щит Ци",
                me.getTechniqueQiCost(30, "qi_shield") + " Ци, " + (me.getQiShieldDurationTicks() / 20) + " сек.");
        technique(m, x, 102, ClientSetup.DODGE, "Уклонение", "даром, отскок");
        rule(m, x, 129, PAGE_W);
        centered(m, "НЕБЕСНАЯ КАРА", rc, 136, PURPLE);
        paragraph(m, "Наполните даньтянь и начните прорыв. Небо пошлёт три молнии: уходите из отмеченных мест.",
                x, 149, PAGE_W, INK);
    }

    private void technique(MatrixStack m, int x, int y, KeyBinding key, String name, String note) {
        String label = key.func_238171_j_().getString().toUpperCase();
        label = font.trimStringToWidth(label, 52);
        int w = Math.max(16, font.getStringWidth(label) + 8);
        fill(m, x, y + 2, x + w, y + 19, 0xFF5A3D20);
        fill(m, x + 1, y + 3, x + w - 1, y + 16, 0xFFF6E9C6);
        text(m, label, x + (w - font.getStringWidth(label)) / 2, y + 6, INK);
        fit(m, name, x + w + 5, y + 2, PAGE_W - w - 5, JADE);
        fit(m, note, x + w + 5, y + 12, PAGE_W - w - 5, FADED);
    }

    // ---- общие элементы

    private void drawPageTurn(MatrixStack m) {
        float t = (Util.milliTime() - turnStarted) / 260.0F;
        if (turnStarted == 0 || t >= 1.0F) return;
        float eased = t * t * (3.0F - 2.0F * t);
        float side = (turnForward ? 1.0F : -1.0F) * (float) Math.cos(eased * Math.PI);
        int spine = BOOK_W / 2;
        int edge = spine + Math.round(side * (BOOK_W / 2 - 8));
        int x1 = Math.min(spine, edge), x2 = Math.max(spine, edge);
        int lift = Math.round((float) Math.sin(eased * Math.PI) * 6);
        fill(m, x1, 8 - lift, x2, BOOK_H - 9 - lift, 0xFFE7D3A6);
        fill(m, edge - 2, 8 - lift, edge + 1, BOOK_H - 9 - lift, 0xFFFFF4D4);
        fill(m, x1, BOOK_H - 9 - lift, x2, BOOK_H - 6 - lift, 0x60301C08);
    }

    private void button(MatrixStack m, int mx, int my, int x, int y, int w, String label,
                        boolean enabled, boolean highlighted, Runnable action) {
        boolean hover = enabled && mx >= x && mx < x + w && my >= y && my < y + 17;
        int border = highlighted && (Util.milliTime() / 400) % 2 == 0 ? 0xFFFFD76A : 0xFFC79B4C;
        fill(m, x, y, x + w, y + 17, 0xFF2A1410);
        fill(m, x + 1, y + 1, x + w - 1, y + 16, enabled ? border : 0xFF8F7C5C);
        fill(m, x + 2, y + 2, x + w - 2, y + 15, !enabled ? 0xFF6E6050
                : highlighted ? (hover ? 0xFFB23F33 : 0xFF8E2F27) : (hover ? 0xFF2E7A62 : 0xFF22584A));
        diamond(m, x + 7, y + 8, 2, border);
        diamond(m, x + w - 8, y + 8, 2, border);
        String safe = font.trimStringToWidth(label, w - 22);
        font.drawStringWithShadow(m, safe, x + (w - font.getStringWidth(safe)) / 2.0F, y + 5,
                enabled ? 0xFFFFF0C8 : 0xFFCBBFA8);
        if (enabled) hotspots.add(new Hotspot(x, y, w, 17, action));
    }

    private void drawTooltip(MatrixStack m, String value, int mx, int my) {
        int w = font.getStringWidth(value) + 10;
        int x = Math.max(2, Math.min(BOOK_W - w - 2, mx + 8));
        int y = Math.max(2, my - 14);
        fill(m, x - 1, y - 1, x + w + 1, y + 15, 0xFFC79B4C);
        fill(m, x, y, x + w, y + 14, 0xF0201410);
        text(m, value, x + 5, y + 3, 0xFFFFF0C8);
    }

    private void texture(ResourceLocation location) {
        minecraft.getTextureManager().bindTexture(location);
        RenderSystem.color4f(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
    }

    private void icon(MatrixStack m, int index, int x, int y, int size) {
        texture(ICONS);
        blit(m, x, y, size, size, (index % 8) * 48.0F, (index / 8) * 48.0F, 48, 48, 384, 144);
    }

    private void text(MatrixStack m, String value, int x, int y, int color) {
        font.drawString(m, value, x, y, color);
    }

    private void fit(MatrixStack m, String value, int x, int y, int maxWidth, int color) {
        text(m, font.trimStringToWidth(value == null ? "" : value, maxWidth), x, y, color);
    }

    private void centered(MatrixStack m, String value, int cx, int y, int color) {
        String safe = font.trimStringToWidth(value == null ? "" : value, PAGE_W);
        text(m, safe, cx - font.getStringWidth(safe) / 2, y, color);
    }

    private void right(MatrixStack m, String value, int x, int y, int color) {
        text(m, value, x - font.getStringWidth(value), y, color);
    }

    private void bigCentered(MatrixStack m, String value, int cx, int y, int color, float size) {
        float fitted = Math.min(size, PAGE_W / (float) Math.max(1, font.getStringWidth(value)));
        m.push();
        m.translate(cx, y, 0.0D);
        m.scale(fitted, fitted, 1.0F);
        text(m, value, -font.getStringWidth(value) / 2, 0, color);
        m.pop();
    }

    private void row(MatrixStack m, int x, int y, String name, String value, int color) {
        text(m, name, x, y, FADED);
        right(m, value, x + PAGE_W, y, color);
    }

    private List<String> wrap(String value, int maxWidth) {
        List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : value.split(" ")) {
            String candidate = line.length() == 0 ? word : line + " " + word;
            if (line.length() > 0 && font.getStringWidth(candidate) > maxWidth) {
                lines.add(line.toString());
                line = new StringBuilder(word);
            } else {
                line = new StringBuilder(candidate);
            }
        }
        if (line.length() > 0) lines.add(line.toString());
        return lines;
    }

    private int paragraph(MatrixStack m, String value, int x, int y, int maxWidth, int color) {
        for (String line : wrap(value, maxWidth)) {
            text(m, line, x, y, color);
            y += 10;
        }
        return y;
    }

    private void bar(MatrixStack m, int x, int y, int w, int value, int max, int color) {
        fill(m, x, y, x + w, y + 6, 0xFF7A5C34);
        fill(m, x + 1, y + 1, x + w - 1, y + 5, 0xFFCDB583);
        int amount = max <= 0 ? 0 : Math.max(0, Math.min(w - 2, (int) ((w - 2) * (double) value / max)));
        if (amount > 0) {
            fill(m, x + 1, y + 1, x + 1 + amount, y + 5, color);
            fill(m, x + 1, y + 1, x + 1 + amount, y + 2, 0x60FFFFFF);
        }
    }

    private void rule(MatrixStack m, int x, int y, int w) {
        fill(m, x + 8, y, x + w - 8, y + 1, 0xFFC0A06A);
        diamond(m, x + w / 2, y, 2, 0xFF9A7436);
    }

    private void diamond(MatrixStack m, int cx, int cy, int r, int color) {
        for (int dy = -r; dy <= r; dy++) {
            int half = r - Math.abs(dy);
            fill(m, cx - half, cy + dy, cx + half + 1, cy + dy + 1, color);
        }
    }

    private void disc(MatrixStack m, int cx, int cy, int r, int color) {
        for (int dy = -r; dy <= r; dy++) {
            int half = (int) Math.sqrt(r * r + r * 0.8 - dy * dy);
            fill(m, cx - half, cy + dy, cx + half + 1, cy + dy + 1, color);
        }
    }

    private static int elementColor(String element) {
        switch (element) {
            case "Огонь": return 0xFFB0431F;
            case "Вода": return BLUE;
            case "Дерево": return 0xFF3E7A2E;
            case "Металл": return 0xFF6B7078;
            default: return 0xFF8A6520;
        }
    }

    private static String number(float value) {
        return value == Math.floor(value) ? String.valueOf((int) value) : String.valueOf(value);
    }

    // ------------------------------------------------------------------ ввод

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            double x = (mouseX - originX) / scale;
            double y = (mouseY - originY) / scale;
            for (Hotspot spot : hotspots) {
                if (spot.contains(x, y)) {
                    spot.action.run();
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        // Та же клавиша, что открывает книгу, закрывает её.
        if (ClientSetup.OPEN_CULTIVATION.matchesKey(keyCode, scanCode)) {
            closeScreen();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
