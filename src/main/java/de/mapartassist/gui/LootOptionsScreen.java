package de.mapartassist.gui;

import de.mapartassist.config.ModConfig;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

/** Weitere Einstellungen fuer Spawner-Loot (Skelett-Fokus, Pfeile, Entnahme). */
public class LootOptionsScreen extends Screen {
    private final Screen parent;
    private int x0, y0, w;

    public LootOptionsScreen(Screen parent) {
        super(Text.literal("Spawner-Loot: Mehr"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        ModConfig cfg = ModConfig.get();
        w = Math.min(width - 20, 300);
        x0 = (width - w) / 2;
        y0 = Math.max(8, (height - 170) / 2) + 20;
        int y = y0;

        addDrawableChild(ButtonWidget.builder(Text.literal(cfg.lootSkeletonOnly
                        ? "Nur Skelett-Spawner: AN (andere ignoriert)" : "Nur Skelett-Spawner: AUS (alle Typen)"),
                b -> { cfg.lootSkeletonOnly = !cfg.lootSkeletonOnly; ModConfig.save(); clearAndInit(); })
                .dimensions(x0, y, w, 20).build());
        y += 24;

        addDrawableChild(ButtonWidget.builder(Text.literal(cfg.lootSkeletonDropArrows
                        ? "Pfeile: Seite mit Pfeilen auch droppen" : "Pfeile: bei erster Pfeil-Seite aufhören"),
                b -> { cfg.lootSkeletonDropArrows = !cfg.lootSkeletonDropArrows; ModConfig.save(); clearAndInit(); })
                .dimensions(x0, y, w, 20).build());
        y += 24;

        addDrawableChild(ButtonWidget.builder(Text.literal(cfg.lootTakeMode == 0
                        ? "Entnahme: Seite droppen (schnell)" : "Entnahme: Shift-Klick (langsam)"),
                b -> { cfg.lootTakeMode = (cfg.lootTakeMode + 1) % 2; ModConfig.save(); clearAndInit(); })
                .dimensions(x0, y, w, 20).build());
        y += 28;

        addDrawableChild(ButtonWidget.builder(Text.literal("Einzelne Spawner …"),
                b -> client.setScreen(new SpawnerListScreen(this))).dimensions(x0, y, w / 2 - 2, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Fertig"), b -> close())
                .dimensions(x0 + w / 2 + 2, y, w / 2 - 2, 20).build());
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        ctx.drawTextWithShadow(textRenderer, "Spawner-Loot: weitere Einstellungen", x0, y0 - 16, 0xFFFFFFFF);
    }

    @Override
    public void close() {
        client.setScreen(parent);
    }

    @Override
    public void removed() {
        ModConfig.save();
    }
}
