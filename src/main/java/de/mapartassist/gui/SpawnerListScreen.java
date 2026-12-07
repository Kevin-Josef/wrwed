package de.mapartassist.gui;

import de.mapartassist.config.ModConfig;
import de.mapartassist.guard.SpawnerLoot;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Liste aller bekannten Spawner. Ein Klick oeffnet fuer genau diesen Spawner ein eigenes Einstellungs-Fenster
 * ({@link SpawnerSettingsScreen}). Spawner kommen in die Liste, sobald sie einmal geoeffnet wurden oder ueber
 * "Spawner in der Naehe suchen".
 */
public class SpawnerListScreen extends Screen {
    private static final int ROWS = 7;

    private final Screen parent;
    private int page;
    private final List<String> keys = new ArrayList<>();
    private int x0, y0, listW;

    public SpawnerListScreen(Screen parent) {
        super(Text.literal("Spawner einzeln einstellen"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        keys.clear();
        keys.addAll(ModConfig.get().lootSpawners.keySet());
        int pages = Math.max(1, (keys.size() + ROWS - 1) / ROWS);
        page = Math.max(0, Math.min(pages - 1, page));

        listW = Math.min(width - 20, 380);
        x0 = (width - listW) / 2;
        y0 = Math.max(10, (height - (ROWS * 24 + 80)) / 2) + 28;

        for (int r = 0; r < ROWS; r++) {
            int i = page * ROWS + r;
            if (i >= keys.size()) break;
            final String key = keys.get(i);
            ModConfig.SpawnerCfg c = ModConfig.get().lootSpawners.get(key);
            SpawnerLoot.Type t = SpawnerLoot.typeOf(c);
            String label = (t == null ? "? (noch nicht geöffnet)" : t.label) + "  [" + key.replace(",", ", ") + "]"
                    + (c != null && c.own ? "  ●" : "");
            addDrawableChild(ButtonWidget.builder(Text.literal(label),
                            b -> client.setScreen(new SpawnerSettingsScreen(this, key)))
                    .dimensions(x0, y0 + r * 24, Math.min(230, listW - 70), 20).build());
        }

        int by = y0 + ROWS * 24 + 6;
        addDrawableChild(ButtonWidget.builder(Text.literal("<"), b -> { page--; clearAndInit(); })
                .dimensions(x0, by, 24, 20).build()).active = page > 0;
        addDrawableChild(ButtonWidget.builder(Text.literal(">"), b -> { page++; clearAndInit(); })
                .dimensions(x0 + 28, by, 24, 20).build()).active = page < pages - 1;
        addDrawableChild(ButtonWidget.builder(Text.literal("Spawner in der Nähe suchen"), b -> {
            SpawnerLoot.scanNearby(client);
            clearAndInit();
        }).dimensions(x0 + 58, by, listW - 58 - 76, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Zurück"), b -> close())
                .dimensions(x0 + listW - 70, by, 70, 20).build());
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        ctx.drawTextWithShadow(textRenderer, "Spawner einzeln einstellen", x0, y0 - 24, 0xFFFFFFFF);
        ctx.drawTextWithShadow(textRenderer, "● = eigene Einstellungen aktiv, sonst gilt der Standard des Typs",
                x0, y0 - 12, 0xFF8A8A96);
        if (keys.isEmpty()) {
            ctx.drawTextWithShadow(textRenderer, "Noch keine Spawner bekannt. Stell dich auf deine Spawner und",
                    x0, y0 + 4, 0xFFFFD866);
            ctx.drawTextWithShadow(textRenderer, "drück \"Spawner in der Nähe suchen\" (oder lass das Makro laufen).",
                    x0, y0 + 16, 0xFFFFD866);
        }
        // Letzte Meldung je Spawner rechts neben dem Knopf
        int tx = x0 + Math.min(230, listW - 70) + 6;
        int maxW = x0 + listW - tx;
        for (int r = 0; r < ROWS; r++) {
            int i = page * ROWS + r;
            if (i >= keys.size()) break;
            String info = SpawnerLoot.lastInfo.get(keys.get(i));
            if (info == null) continue;
            String shown = info;
            while (shown.length() > 3 && textRenderer.getWidth(shown) > maxW) shown = shown.substring(0, shown.length() - 2);
            if (!shown.equals(info)) shown = shown.trim() + "…";
            ctx.drawTextWithShadow(textRenderer, shown, tx, y0 + r * 24 + 6, 0xFF9AA0AA);
        }
        String st = SpawnerLoot.status;
        if (st != null) ctx.drawTextWithShadow(textRenderer, st, x0, y0 + ROWS * 24 + 32, 0xFFFFD866);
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
