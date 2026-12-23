package ru.pathofimmortality.client.screen;

import com.mojang.blaze3d.matrix.MatrixStack;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.util.text.StringTextComponent;
import ru.pathofimmortality.network.CultivationActionPacket;
import ru.pathofimmortality.network.CultivationNetwork;
import ru.pathofimmortality.network.CultivationSyncPacket;

/** Клиентское окно статуса культиватора. Данные поступают с сервера через пакет синхронизации. */
public class CultivationScreen extends Screen {
    private static volatile CultivationSyncPacket data = new CultivationSyncPacket("Смертный", 1, 0, 100, 100, "Обычный духовный корень", 1, 0, false, false, 0, 0);
    private Button meditationButton;
    private Button breakthroughButton;
    public CultivationScreen() { super(new StringTextComponent("Путь Бессмертного")); }
    public static void updateData(CultivationSyncPacket packet) { data = packet; }

    @Override protected void init() {
        int left = (width - 250) / 2;
        int top = (height - 240) / 2;
        meditationButton = addButton(new Button(left + 8, top + 212, 112, 20,
                new StringTextComponent(data.meditating ? "Прервать медитацию" : "Медитировать"), b -> CultivationNetwork.sendAction(CultivationActionPacket.TOGGLE_MEDITATION)));
        breakthroughButton = addButton(new Button(left + 130, top + 212, 112, 20, new StringTextComponent("Прорыв"), b -> CultivationNetwork.sendAction(CultivationActionPacket.BREAKTHROUGH)));
    }

    @Override public void render(MatrixStack matrix, int mouseX, int mouseY, float partialTicks) {
        if (meditationButton != null) {
            meditationButton.setMessage(new StringTextComponent(data.meditating ? "Прервать медитацию" : "Медитировать"));
            meditationButton.active = !data.tribulationActive;
        }
        if (breakthroughButton != null) {
            breakthroughButton.active = !data.tribulationActive;
            breakthroughButton.setMessage(new StringTextComponent(data.tribulationActive ? "Испытание..." : "Прорыв"));
        }
        renderBackground(matrix);
        int left = (width - 250) / 2;
        int top = (height - 240) / 2;
        fill(matrix, left, top, left + 250, top + 240, 0xEE101923);
        fill(matrix, left + 1, top + 1, left + 249, top + 2, 0xFFB88A42);
        drawCenteredString(matrix, font, "ПУТЬ БЕССМЕРТНОГО", width / 2, top + 10, 0xFFE7C987);
        drawString(matrix, font, "Царство: " + data.realm, left + 12, top + 32, 0xFFE8E3D8);
        drawString(matrix, font, "Ступень: " + data.stage + " / 9", left + 12, top + 47, 0xFFE8E3D8);
        drawString(matrix, font, "Духовный корень: " + data.root, left + 12, top + 62, 0xFF9AD4E8);
        drawString(matrix, font, "Ци: " + data.qi + " / " + data.maxQi, left + 12, top + 80, 0xFFE8E3D8);
        fill(matrix, left + 12, top + 94, left + 238, top + 102, 0xFF303943);
        int bar = data.maxQi <= 0 ? 0 : (int)(226.0D * data.qi / data.maxQi);
        fill(matrix, left + 12, top + 94, left + 12 + bar, top + 102, 0xFF36A9C9);
        drawString(matrix, font, "Меридианы: " + data.openMeridians + "/12 открыто", left + 12, top + 111, 0xFFE8E3D8);
        drawString(matrix, font, "Повреждено: " + data.damagedMeridians, left + 12, top + 126, 0xFFE59B83);
        drawString(matrix, font, "Срок жизни: " + (data.lifetimeDays / 365) + " лет", left + 130, top + 126, 0xFFE8E3D8);
        drawString(matrix, font, data.meditating ? "Состояние: медитация" : "Состояние: покой", left + 12, top + 143, 0xFFB7D6B0);
        drawString(matrix, font, "Техники: Z — шаг, X — ладонь, C — щит", left + 12, top + 160, 0xFFD8C28D);
        if (data.tribulationActive) {
            drawString(matrix, font, "НЕБЕСНАЯ КАРА: " + data.tribulationStrikes + "/3", left + 12, top + 174, 0xFF75D9F0);
            fill(matrix, left + 12, top + 190, left + 238, top + 197, 0xFF303943);
            fill(matrix, left + 12, top + 190, left + 12 + (int)(226.0D * Math.min(200, data.tribulationTicks) / 200.0D), top + 197, 0xFFB88A42);
        }
        super.render(matrix, mouseX, mouseY, partialTicks);
    }

    @Override public boolean isPauseScreen() { return false; }
}
