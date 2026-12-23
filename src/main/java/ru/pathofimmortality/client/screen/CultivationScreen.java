package ru.pathofimmortality.client.screen;

import com.mojang.blaze3d.matrix.MatrixStack;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.util.text.StringTextComponent;
import ru.pathofimmortality.network.CultivationActionPacket;
import ru.pathofimmortality.network.CultivationNetwork;
import ru.pathofimmortality.network.CultivationSyncPacket;
import ru.pathofimmortality.cultivation.CultivationPath;

/** Окно культивации, оформленное как раскрытая древняя книга. */
public class CultivationScreen extends Screen {
    private static volatile CultivationSyncPacket data = new CultivationSyncPacket(
            "Смертный", 1, 0, 100, 36500, 36500, 0,
            "Обычный духовный корень", 1, 0, false, false, 0, 0, "sword", "", "", 0, 0);
    private Button meditationButton;
    private Button breakthroughButton;
    private Button nextPathButton;
    private Button choosePathButton;
    private int pathChoiceIndex = 0;

    public CultivationScreen() { super(new StringTextComponent("Древняя книга культивации")); }
    public static void updateData(CultivationSyncPacket packet) { data = packet; }

    @Override
    protected void init() {
        int left = (width - 360) / 2;
        int top = (height - 238) / 2;
        nextPathButton = addButton(new Button(left + 14, top + 207, 70, 20,
                new StringTextComponent("Далее"), b -> pathChoiceIndex = (pathChoiceIndex + 1) % 8));
        choosePathButton = addButton(new Button(left + 87, top + 207, 75, 20,
                new StringTextComponent("Выбрать"),
                b -> CultivationNetwork.sendAction(CultivationActionPacket.CHOOSE_PATH_BASE + pathChoiceIndex)));
        meditationButton = addButton(new Button(left + 168, top + 207, 91, 20,
                new StringTextComponent(data.meditating ? "Стоп" : "Медитация"),
                b -> CultivationNetwork.sendAction(CultivationActionPacket.TOGGLE_MEDITATION)));
        breakthroughButton = addButton(new Button(left + 265, top + 207, 82, 20,
                new StringTextComponent("Прорыв"),
                b -> CultivationNetwork.sendAction(CultivationActionPacket.BREAKTHROUGH)));
        for (int i = 0; i < 8; i++) {
            if (CultivationPath.selectable(i).getId().equals(data.pathAffinity)) { pathChoiceIndex = i; break; }
        }
    }

    private void drawPage(MatrixStack matrix, int x1, int y1, int x2, int y2) {
        fill(matrix, x1, y1, x2, y2, 0xFFF0DDB0);
        fill(matrix, x1 + 3, y1 + 3, x2 - 3, y2 - 3, 0xFFF5E8C9);
        fill(matrix, x1 + 5, y1 + 5, x2 - 5, y1 + 6, 0xFFB88A42);
        fill(matrix, x1 + 5, y2 - 6, x2 - 5, y2 - 5, 0xFFB88A42);
        fill(matrix, x1 + 5, y1 + 5, x1 + 6, y2 - 5, 0xFFB88A42);
        fill(matrix, x2 - 6, y1 + 5, x2 - 5, y2 - 5, 0xFFB88A42);
    }

    private String yearsAndDays(int days) {
        int safe = Math.max(0, days);
        return (safe / 365) + " лет, " + (safe % 365) + " дн.";
    }

    private String ageingDescription() {
        if (data.lifetimeDays <= 0) return "Истощение жизненной сущности";
        if (data.lifetimeDays <= 365) return "Жизнь на исходе";
        if (data.lifetimeDays <= 3650) return "Поздний период жизни";
        return "Жизненная сущность стабильна";
    }

    @Override
    public void render(MatrixStack matrix, int mouseX, int mouseY, float partialTicks) {
        if (meditationButton != null) {
            meditationButton.setMessage(new StringTextComponent(
                    data.meditating ? "Завершить медитацию" : "Медитировать"));
            meditationButton.active = !data.tribulationActive;
        }
        if (breakthroughButton != null) {
            breakthroughButton.active = !data.tribulationActive;
        }
        if (nextPathButton != null && choosePathButton != null) {
            boolean pathChosen = data.primaryPath != null && !data.primaryPath.isEmpty();
            nextPathButton.visible = !pathChosen;
            choosePathButton.visible = !pathChosen;
            nextPathButton.active = !pathChosen;
            choosePathButton.active = !pathChosen;
            breakthroughButton.setMessage(new StringTextComponent(
                    data.tribulationActive ? "Небесное испытание..." : "Начать прорыв"));
        }

        renderBackground(matrix);
        int left = (width - 360) / 2;
        int top = (height - 238) / 2;

        // Обложка, корешок и две страницы раскрытой книги.
        fill(matrix, left, top, left + 360, top + 238, 0xFF392719);
        fill(matrix, left + 3, top + 3, left + 357, top + 235, 0xFF9A713B);
        fill(matrix, left + 7, top + 7, left + 353, top + 231, 0xFF4A3420);
        drawPage(matrix, left + 12, top + 12, left + 174, top + 226);
        drawPage(matrix, left + 186, top + 12, left + 348, top + 226);
        fill(matrix, left + 176, top + 13, left + 184, top + 225, 0xFF8B6334);
        fill(matrix, left + 178, top + 13, left + 182, top + 225, 0xFF5C4025);

        // Декоративные уголки и закладки.
        fill(matrix, left + 12, top + 12, left + 29, top + 15, 0xFF8B642F);
        fill(matrix, left + 331, top + 12, left + 348, top + 15, 0xFF8B642F);
        fill(matrix, left + 12, top + 223, left + 29, top + 226, 0xFF8B642F);
        fill(matrix, left + 331, top + 223, left + 348, top + 226, 0xFF8B642F);
        fill(matrix, left + 4, top + 72, left + 11, top + 111, 0xFF376A62);
        fill(matrix, left + 349, top + 126, left + 356, top + 165, 0xFF8B3E35);

        drawCenteredString(matrix, font, "ЛЕТОПИСЬ КУЛЬТИВАТОРА",
                left + 93, top + 22, 0xFF593B1D);
        drawCenteredString(matrix, font, "ПУТЬ БЕССМЕРТНОГО",
                left + 267, top + 22, 0xFF593B1D);

        // Левая страница — личность и развитие.
        drawString(matrix, font, "Царство:", left + 22, top + 45, 0xFF624321);
        drawString(matrix, font, data.realm, left + 22, top + 57, 0xFF2F514A);
        drawString(matrix, font, "Ступень: " + data.stage + " / 9",
                left + 22, top + 76, 0xFF49351F);
        drawString(matrix, font, "Духовный корень:", left + 22, top + 95, 0xFF624321);
        drawString(matrix, font, data.root, left + 22, top + 107, 0xFF2F514A);
        drawString(matrix, font, "Запас Ци: " + data.qi + " / " + data.maxQi,
                left + 22, top + 128, 0xFF49351F);
        fill(matrix, left + 22, top + 142, left + 164, top + 149, 0xFFB9A47D);
        int qiBar = data.maxQi <= 0 ? 0
                : Math.max(0, Math.min(142, (int) (142.0D * data.qi / data.maxQi)));
        fill(matrix, left + 22, top + 142, left + 22 + qiBar, top + 149, 0xFF438B9A);
        drawString(matrix, font, "Меридианы: " + data.openMeridians + " / 12",
                left + 22, top + 160, 0xFF49351F);
        drawString(matrix, font, "Повреждено: " + data.damagedMeridians,
                left + 22, top + 175, 0xFF8A4134);
        drawString(matrix, font, "Предрасположенность:", left + 22, top + 190, 0xFF624321);
        drawString(matrix, font, CultivationPath.displayName(data.pathAffinity), left + 22, top + 202, 0xFF2F514A);

        // Правая страница — долголетие и состояние.
        drawString(matrix, font, "Продолжительность жизни",
                left + 196, top + 45, 0xFF624321);
        drawString(matrix, font, yearsAndDays(data.lifetimeDays),
                left + 196, top + 60, 0xFF2F514A);
        int maxLife = Math.max(1, data.maxLifetimeDays);
        int lifeBar = Math.max(0, Math.min(138,
                (int) (138.0D * Math.max(0, data.lifetimeDays) / maxLife)));
        fill(matrix, left + 196, top + 76, left + 334, top + 83, 0xFFB9A47D);
        fill(matrix, left + 196, top + 76, left + 196 + lifeBar, top + 83,
                data.lifetimeDays <= 365 ? 0xFF9C493C : 0xFF668A62);
        drawString(matrix, font, ageingDescription(),
                left + 196, top + 94, data.lifetimeDays <= 3650 ? 0xFF8A4134 : 0xFF49351F);
        drawString(matrix, font, "Состояние: " + (data.meditating ? "медитация" : "покой"),
                left + 196, top + 106, 0xFF49351F);
        drawString(matrix, font, "Основной путь:", left + 196, top + 120, 0xFF624321);
        String mainPath = data.primaryPath == null || data.primaryPath.isEmpty()
                ? "Ещё не избран" : CultivationPath.displayName(data.primaryPath);
        drawString(matrix, font, mainPath, left + 196, top + 132, 0xFF2F514A);
        drawString(matrix, font, "Доп. путь: " + (data.secondaryPath == null || data.secondaryPath.isEmpty()
                ? "нет" : CultivationPath.displayName(data.secondaryPath)), left + 196, top + 148, 0xFF49351F);
        drawString(matrix, font, "Мастерство: " + data.pathMastery + " / 1000", left + 196, top + 164, 0xFF49351F);
        drawString(matrix, font, "Постижение Дао: " + data.daoInsight + " / 1000", left + 196, top + 178, 0xFF49351F);
        if (data.primaryPath == null || data.primaryPath.isEmpty()) {
            drawString(matrix, font, "Выбор: " + CultivationPath.selectable(pathChoiceIndex).getDisplayName(),
                    left + 196, top + 190, 0xFF286D83);
        } else if (!data.tribulationActive) {
            drawString(matrix, font, "Z / X / C — боевые техники",
                    left + 196, top + 190, 0xFF49351F);
        }
        drawString(matrix, font, "Техники:",
                left + 196, top + 137, 0xFF624321);
        drawString(matrix, font, "Z — шаг облака",
                left + 196, top + 151, 0xFF49351F);
        drawString(matrix, font, "X — духовная ладонь",
                left + 196, top + 164, 0xFF49351F);
        drawString(matrix, font, "C — щит Ци",
                left + 196, top + 177, 0xFF49351F);

        if (data.tribulationActive) {
            drawString(matrix, font, "НЕБЕСНАЯ КАРА: " + data.tribulationStrikes + " / 3",
                    left + 196, top + 190, 0xFF286D83);
            fill(matrix, left + 196, top + 202, left + 334, top + 207, 0xFFB9A47D);
            int progress = Math.max(0, Math.min(138, (int) (138.0D
                    * Math.min(200, data.tribulationTicks) / 200.0D)));
            fill(matrix, left + 196, top + 202, left + 196 + progress, top + 207, 0xFFB88A42);
        }

        super.render(matrix, mouseX, mouseY, partialTicks);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
