package ru.pathofimmortality.client.screen;

import com.mojang.blaze3d.matrix.MatrixStack;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.util.text.StringTextComponent;
import ru.pathofimmortality.cultivation.CultivationPath;
import ru.pathofimmortality.network.CultivationActionPacket;
import ru.pathofimmortality.network.CultivationNetwork;
import ru.pathofimmortality.network.CultivationSyncPacket;

/** Раскрытая летопись культиватора: компактные страницы с читаемыми полями. */
public class CultivationScreen extends Screen {
    private static volatile CultivationSyncPacket data = new CultivationSyncPacket(
            "Смертный", 1, 0, 100, 36500, 36500, 0,
            "Обычный духовный корень", 1, 0, false, false, 0, 0, "sword", "", "", 0, 0, "");
    private Button meditationButton;
    private Button breakthroughButton;
    private Button nextPathButton;
    private Button choosePathButton;
    private int pathChoiceIndex;

    private static final int BOOK_WIDTH = 390;
    private static final int BOOK_HEIGHT = 266;

    public CultivationScreen() { super(new StringTextComponent("Древняя книга культивации")); }
    public static void updateData(CultivationSyncPacket packet) { data = packet; }

    @Override
    protected void init() {
        int left = (width - BOOK_WIDTH) / 2;
        int top = (height - BOOK_HEIGHT) / 2;
        nextPathButton = addButton(new Button(left + 18, top + 236, 66, 20,
                new StringTextComponent("Другой путь"), b -> pathChoiceIndex = (pathChoiceIndex + 1) % choiceCount()));
        choosePathButton = addButton(new Button(left + 88, top + 236, 68, 20,
                new StringTextComponent("Избрать"), b -> CultivationNetwork.sendAction(
                        (hasPrimaryPath() ? CultivationActionPacket.CHOOSE_SECONDARY_PATH_BASE
                                : CultivationActionPacket.CHOOSE_PATH_BASE) + pathChoiceIndex)));
        meditationButton = addButton(new Button(left + 162, top + 236, 104, 20,
                new StringTextComponent(data.meditating ? "Завершить" : "Медитировать"),
                b -> CultivationNetwork.sendAction(CultivationActionPacket.TOGGLE_MEDITATION)));
        breakthroughButton = addButton(new Button(left + 272, top + 236, 100, 20,
                new StringTextComponent("Начать прорыв"),
                b -> CultivationNetwork.sendAction(CultivationActionPacket.BREAKTHROUGH)));
        if (!hasPrimaryPath()) {
            for (int i = 0; i < CultivationPath.selectableCount(data.unlockedPaths); i++) {
                CultivationPath path = CultivationPath.selectable(i, data.unlockedPaths);
                if (path != null && path.getId().equals(data.pathAffinity)) {
                    pathChoiceIndex = i;
                    break;
                }
            }
        } else {
            pathChoiceIndex = 0;
        }
    }

    private boolean hasPrimaryPath() {
        return data.primaryPath != null && !data.primaryPath.isEmpty();
    }

    private boolean hasSecondaryPath() {
        return data.secondaryPath != null && !data.secondaryPath.isEmpty();
    }

    private int choiceCount() {
        return hasPrimaryPath()
                ? Math.max(1, CultivationPath.secondaryCount(data.primaryPath, data.unlockedPaths))
                : Math.max(1, CultivationPath.selectableCount(data.unlockedPaths));
    }

    private CultivationPath currentChoice() {
        return hasPrimaryPath()
                ? CultivationPath.selectableSecondary(pathChoiceIndex, data.primaryPath, data.unlockedPaths)
                : CultivationPath.selectable(pathChoiceIndex, data.unlockedPaths);
    }

    private void drawPage(MatrixStack m, int x1, int y1, int x2, int y2) {
        fill(m, x1, y1, x2, y2, 0xFFB88A4A);
        fill(m, x1 + 2, y1 + 2, x2 - 2, y2 - 2, 0xFFE9D5A8);
        fill(m, x1 + 5, y1 + 5, x2 - 5, y2 - 5, 0xFFF3E7C8);
        fill(m, x1 + 8, y1 + 8, x2 - 8, y1 + 9, 0xFFD0B47D);
        fill(m, x1 + 8, y2 - 9, x2 - 8, y2 - 8, 0xFFD0B47D);
        fill(m, x1 + 8, y1 + 8, x1 + 9, y2 - 8, 0xFFD0B47D);
        fill(m, x2 - 9, y1 + 8, x2 - 8, y2 - 8, 0xFFD0B47D);
    }

    private void fit(MatrixStack m, String value, int x, int y, int maxWidth, int color) {
        String safe = value == null ? "" : value;
        drawString(m, font, font.trimStringToWidth(safe, maxWidth), x, y, color);
    }

    private void heading(MatrixStack m, String value, int x, int y, int width) {
        drawCenteredString(m, font, value, x + width / 2, y, 0xFF59401F);
        fill(m, x + 7, y + 12, x + width - 7, y + 13, 0xFFC5A36B);
    }

    private void bar(MatrixStack m, int x, int y, int width, int value, int max, int color) {
        fill(m, x, y, x + width, y + 6, 0xFFB9A47D);
        int amount = max <= 0 ? 0 : Math.max(0, Math.min(width, (int) (width * (double) value / max)));
        if (amount > 0) fill(m, x, y, x + amount, y + 6, color);
        fill(m, x, y, x + width, y + 1, 0xFF8C754F);
    }

    private String yearsAndDays(int days) {
        int safe = Math.max(0, days);
        return (safe / 365) + " лет, " + (safe % 365) + " дней";
    }

    private String ageingDescription() {
        if (data.lifetimeDays <= 0) return "Жизненная сущность истощена";
        if (data.lifetimeDays <= 365) return "Жизнь подходит к концу";
        if (data.lifetimeDays <= 3650) return "Поздний период жизни";
        return "Жизненная сущность устойчива";
    }

    @Override
    public void render(MatrixStack m, int mouseX, int mouseY, float partialTicks) {
        boolean pathChosen = hasPrimaryPath();
        boolean canChooseSecondary = pathChosen && !hasSecondaryPath()
                && CultivationPath.firstUnlockedHidden(data.unlockedPaths) != null
                && CultivationPath.secondaryCount(data.primaryPath, data.unlockedPaths) > 0;
        pathChoiceIndex = Math.floorMod(pathChoiceIndex, choiceCount());
        if (meditationButton != null) {
            meditationButton.setMessage(new StringTextComponent(data.meditating ? "Завершить медитацию" : "Медитировать"));
            meditationButton.active = !data.tribulationActive;
        }
        if (breakthroughButton != null) {
            breakthroughButton.active = !data.tribulationActive;
            breakthroughButton.setMessage(new StringTextComponent(
                    data.tribulationActive ? "Идёт испытание..." : "Начать прорыв"));
        }
        if (nextPathButton != null && choosePathButton != null) {
            boolean showChoice = !pathChosen || canChooseSecondary;
            nextPathButton.visible = showChoice;
            choosePathButton.visible = showChoice;
            nextPathButton.active = showChoice;
            choosePathButton.active = showChoice;
            nextPathButton.setMessage(new StringTextComponent("Другой путь"));
            choosePathButton.setMessage(new StringTextComponent(pathChosen ? "Второй путь" : "Избрать"));
        }

        renderBackground(m);
        int x = (width - BOOK_WIDTH) / 2;
        int y = (height - BOOK_HEIGHT) / 2;

        // Тёмная обложка, золотая окантовка и выраженный корешок.
        fill(m, x, y, x + BOOK_WIDTH, y + BOOK_HEIGHT, 0xFF241A13);
        fill(m, x + 2, y + 2, x + BOOK_WIDTH - 2, y + BOOK_HEIGHT - 2, 0xFF75502A);
        fill(m, x + 5, y + 5, x + BOOK_WIDTH - 5, y + BOOK_HEIGHT - 5, 0xFF392719);
        fill(m, x + 9, y + 9, x + BOOK_WIDTH - 9, y + 229, 0xFF9A713B);
        drawPage(m, x + 13, y + 13, x + 190, y + 225);
        drawPage(m, x + 200, y + 13, x + 377, y + 225);
        fill(m, x + 191, y + 14, x + 199, y + 224, 0xFF5B3D21);
        fill(m, x + 193, y + 14, x + 197, y + 224, 0xFFB18445);

        // Закладки и металлические уголки.
        fill(m, x + 4, y + 70, x + 11, y + 111, 0xFF2F756D);
        fill(m, x + BOOK_WIDTH - 11, y + 124, x + BOOK_WIDTH - 4, y + 165, 0xFF8E4035);
        fill(m, x + 14, y + 14, x + 34, y + 17, 0xFFD5B16E);
        fill(m, x + BOOK_WIDTH - 34, y + 14, x + BOOK_WIDTH - 14, y + 17, 0xFFD5B16E);

        heading(m, "ЛЕТОПИСЬ КУЛЬТИВАТОРА", x + 18, y + 22, 169);
        heading(m, "ПУТЬ БЕССМЕРТНОГО", x + 203, y + 22, 169);

        // Левая страница: развитие тела и запас духовной силы.
        int lx = x + 25;
        fit(m, "ЦАРСТВО", lx, y + 43, 150, 0xFF8A6536);
        fit(m, data.realm, lx, y + 56, 150, 0xFF28564E);
        fit(m, "Ступень развития", lx, y + 77, 150, 0xFF76552D);
        fit(m, data.stage + " / 9", lx, y + 90, 150, 0xFF3D3020);
        fit(m, "ДУХОВНЫЙ КОРЕНЬ", lx, y + 111, 150, 0xFF8A6536);
        fit(m, data.root, lx, y + 124, 150, 0xFF28564E);
        fit(m, "Запас Ци", lx, y + 146, 150, 0xFF76552D);
        fit(m, data.qi + " / " + data.maxQi, lx + 108, y + 146, 42, 0xFF3D3020);
        bar(m, lx, y + 160, 150, data.qi, data.maxQi, 0xFF438B9A);
        fit(m, "Меридианы", lx, y + 177, 150, 0xFF76552D);
        fit(m, data.openMeridians + " открыто из 12", lx, y + 190, 150, 0xFF3D3020);
        fit(m, "Повреждения: " + data.damagedMeridians, lx, y + 207, 150, 0xFF8A4134);

        // Правая страница: долголетие, путь и состояние.
        int rx = x + 212;
        fit(m, "ЖИЗНЕННАЯ СУЩНОСТЬ", rx, y + 43, 150, 0xFF8A6536);
        fit(m, yearsAndDays(data.lifetimeDays), rx, y + 56, 150, 0xFF28564E);
        int maxLife = Math.max(1, data.maxLifetimeDays);
        bar(m, rx, y + 73, 150, data.lifetimeDays, maxLife,
                data.lifetimeDays <= 365 ? 0xFF9C493C : 0xFF668A62);
        fit(m, ageingDescription(), rx, y + 87, 150, 0xFF76552D);
        fit(m, "Состояние", rx, y + 108, 150, 0xFF8A6536);
        fit(m, data.meditating ? "Медитация" : "Покой", rx, y + 121, 150, 0xFF28564E);
        fit(m, "ОСНОВНОЙ ПУТЬ", rx, y + 143, 150, 0xFF8A6536);
        String mainPath = pathChosen ? CultivationPath.displayName(data.primaryPath) : "Ещё не избран";
        fit(m, mainPath, rx, y + 156, 150, 0xFF28564E);
        String secondary = data.secondaryPath == null || data.secondaryPath.isEmpty()
                ? "Не открыт" : CultivationPath.displayName(data.secondaryPath);
        CultivationPath hiddenPath = CultivationPath.firstUnlockedHidden(data.unlockedPaths);
        if (hiddenPath != null) {
            fit(m, "Скрытый путь: " + hiddenPath.getDisplayName(), rx, y + 174, 150, 0xFF7652A0);
        } else {
            fit(m, "Второй путь: " + secondary, rx, y + 174, 150, 0xFF3D3020);
        }
        fit(m, "Мастерство: " + data.pathMastery + " / 1000", rx, y + 190, 150, 0xFF3D3020);

        // Нижняя строка страницы остаётся свободной: выбор пути и испытание
        // показываются вместо второстепенной статистики, а не поверх рамки и кнопок.
        if (!pathChosen) {
            fit(m, "Выбираемый путь:", rx, y + 190, 150, 0xFF76552D);
            CultivationPath choice = currentChoice();
            fit(m, choice == null ? "Нет доступных путей" : choice.getDisplayName(),
                    rx, y + 205, 150, 0xFF286D83);
        } else if (canChooseSecondary) {
            fit(m, "Выбираемый второй путь:", rx, y + 190, 150, 0xFF76552D);
            CultivationPath choice = currentChoice();
            fit(m, choice == null ? "Нет совместимого пути" : choice.getDisplayName(),
                    rx, y + 205, 150, 0xFF286D83);
        } else if (data.tribulationActive) {
            fit(m, "НЕБЕСНАЯ КАРА: " + data.tribulationStrikes + " / 3",
                    rx, y + 205, 150, 0xFF8A4134);
        } else {
            fit(m, "Постижение Дао: " + data.daoInsight + " / 1000",
                    rx, y + 205, 150, 0xFF3D3020);
        }

        super.render(m, mouseX, mouseY, partialTicks);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}