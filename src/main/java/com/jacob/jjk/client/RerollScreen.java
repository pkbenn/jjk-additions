package com.jacob.jjk.client;

import com.jacob.jjk.network.RerollPayload;
import com.jacob.jjk.network.ToolPayload;
import com.jacob.jjk.sorcery.Grades;
import com.jacob.jjk.sorcery.Innate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.sounds.SoundEvents;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/** The Rebirth Seal's choice: three techniques side by side, what taking one costs, and a confirm button. */
public class RerollScreen extends Screen {
    static final int CARD_W = 124, CARD_H = 132, GAP = 10;

    private final RerollPayload offer;
    private final List<Innate> choices = new ArrayList<>();
    private int selected = -1;
    private Button take;

    public RerollScreen(RerollPayload offer) {
        super(Component.literal("Rebirth Seal"));
        this.offer = offer;
        for (int i : offer.choices()) choices.add(Innate.byId(i));
    }

    public static void open(RerollPayload p) {
        Minecraft.getInstance().setScreen(new RerollScreen(p));
    }

    int cardsLeft() {
        return (width - (choices.size() * CARD_W + (choices.size() - 1) * GAP)) / 2;
    }

    int cardsTop() {
        return Math.max(34, height / 2 - CARD_H / 2 - 30);
    }

    @Override
    protected void init() {
        int y = cardsTop() + CARD_H + 58;
        take = addRenderableWidget(Button.builder(Component.literal("Choose a technique"), b -> confirm())
                .bounds(width / 2 - 154, y, 150, 20).build());
        take.active = false;
        addRenderableWidget(Button.builder(Component.literal("Not now"), b -> onClose())
                .bounds(width / 2 + 4, y, 150, 20).build());
    }

    void confirm() {
        if (selected < 0) return;
        PacketDistributor.sendToServer(new ToolPayload(ToolPayload.REROLL, 0, choices.get(selected).ordinal()));
        onClose();
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int left = cardsLeft(), top = cardsTop();
        for (int i = 0; i < choices.size(); i++) {
            int x = left + i * (CARD_W + GAP);
            if (mx >= x && mx < x + CARD_W && my >= top && my < top + CARD_H) {
                selected = i;
                take.active = true;
                take.setMessage(Component.literal("Become: " + choices.get(i).displayName));
                if (minecraft != null && minecraft.player != null) minecraft.player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.5f, 1.2f);
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    static int rarityColor(Innate i) {
        return switch (i.rarity()) {
            case "Rare" -> 0xFFD27BFF;
            case "Uncommon" -> 0xFF6FB8FF;
            default -> 0xFFB8B8B8;
        };
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        g.drawCenteredString(font, Component.literal("Rebirth Seal").withStyle(s -> s.withBold(true)), width / 2, cardsTop() - 24, 0xFFE9D2FF);
        g.drawCenteredString(font, "Your technique now: " + Innate.byId(offer.current()).displayName, width / 2, cardsTop() - 12, 0xFFA0A0A0);

        int left = cardsLeft(), top = cardsTop();
        for (int i = 0; i < choices.size(); i++) {
            Innate t = choices.get(i);
            int x = left + i * (CARD_W + GAP);
            boolean hover = mx >= x && mx < x + CARD_W && my >= top && my < top + CARD_H;
            int edge = i == selected ? 0xFFE9D2FF : hover ? 0xFF8A6BB0 : 0xFF4A3A5E;
            g.fill(x - 1, top - 1, x + CARD_W + 1, top + CARD_H + 1, edge);
            g.fill(x, top, x + CARD_W, top + CARD_H, i == selected ? 0xEE2A1B3A : 0xE0140E1C);
            g.drawCenteredString(font, Component.literal(t.displayName).withStyle(s -> s.withBold(true)), x + CARD_W / 2, top + 8, 0xFFFFFFFF);
            g.drawCenteredString(font, t.rarity(), x + CARD_W / 2, top + 20, rarityColor(t));
            int ly = top + 36;
            for (var line : font.split(FormattedText.of(t.keys()), CARD_W - 12)) {
                if (ly > top + CARD_H - 10) break;
                g.drawString(font, line, x + 6, ly, 0xFFCFC6DA, false);
                ly += 10;
            }
        }

        // the price
        int y = top + CARD_H + 10;
        int grade = offer.grade(), to = Math.max(0, grade - 1);
        String gradeLine = grade == to ? "You lose your progress toward Grade 3" : Grades.NAMES[grade] + " -> " + Grades.NAMES[to];
        List<String> cost = new ArrayList<>();
        cost.add(gradeLine);
        Innate cur = Innate.byId(offer.current());
        StringBuilder lost = new StringBuilder();
        if (offer.mastery() > 0) lost.append("domain mastery");
        if (cur == Innate.TEN_SHADOWS) lost.append(lost.isEmpty() ? "" : ", ").append("your tamed shikigami");
        if (cur == Innate.CURSED_SPIRIT_MANIPULATION) lost.append(lost.isEmpty() ? "" : ", ").append("your absorbed curses");
        if (!lost.isEmpty()) cost.add("You also lose " + lost);
        for (String c : cost) {
            g.drawCenteredString(font, c, width / 2, y, 0xFFFF8A8A);
            y += 11;
        }
        g.drawCenteredString(font, "These three stay the same until you take one.", width / 2, y + 2, 0xFF808080);
    }
}
