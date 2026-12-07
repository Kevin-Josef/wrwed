package de.mapartassist.gui;

import de.mapartassist.config.ModConfig;
import de.mapartassist.guard.SpawnerLoot;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

/**
 * Eigenes Fenster fuer genau einen Spawner: was mit dem Loot jedes Items passiert (Zaehlen / Verkaufen / Order),
 * in welche Order geliefert wird und ab welcher Auslastung geleert wird.
 */
public class SpawnerSettingsScreen extends Screen {
    private static final String[] TARGETS = {"Teuerste Order (alle Spieler)", "Spieler: teuerste Order", "Spieler: billigste Order"};
    private static final int[] STEPS = {10, 30, 50, 70, 80, 90, 95, 100};

    private final Screen parent;
    private final String key;
    private int x0, y0, w;

    public SpawnerSettingsScreen(Screen parent, String key) {
        super(Text.literal("Spawner-Einstellungen"));
        this.parent = parent;
        this.key = key;
    }

    private ModConfig.SpawnerCfg cfg() {
        ModConfig.SpawnerCfg c = ModConfig.get().lootSpawners.get(key);
        if (c == null) {
            c = new ModConfig.SpawnerCfg();
            ModConfig.get().lootSpawners.put(key, c);
        }
        return c;
    }

    @Override
    protected void init() {
        ModConfig.SpawnerCfg c = cfg();
        SpawnerLoot.Type t = SpawnerLoot.typeOf(c);
        w = Math.min(width - 20, 300);
        x0 = (width - w) / 2;
        y0 = Math.max(8, (height - 230) / 2) + 24;
        int y = y0;

        addDrawableChild(ButtonWidget.builder(Text.literal("Typ: " + (t == null ? "unbekannt" : t.label) + "  (wird beim Öffnen erkannt)"),
                b -> {
                    SpawnerLoot.Type[] all = SpawnerLoot.Type.values();
                    SpawnerLoot.Type cur = SpawnerLoot.typeOf(c);
                    SpawnerLoot.Type next = all[cur == null ? 0 : (cur.ordinal() + 1) % all.length];
                    c.type = next.name();
                    SpawnerLoot.copyDefaults(c, next);
                    ModConfig.save();
                    clearAndInit();
                }).dimensions(x0, y, w, 20).build());
        y += 26;

        addDrawableChild(ButtonWidget.builder(Text.literal(c.own ? "Eigene Einstellungen: AN" : "Eigene Einstellungen: AUS (Standard des Typs)"),
                b -> {
                    c.own = !c.own;
                    if (c.own) SpawnerLoot.copyDefaults(c, SpawnerLoot.typeOf(c)); // Start = bisherige Standardwerte
                    ModConfig.save();
                    clearAndInit();
                }).dimensions(x0, y, w, 20).build());
        y += 28;

        if (t != null) {
            if (c.modes.length < t.items.length) SpawnerLoot.copyDefaults(c, t);
            int bw = (w - 4 * (t.items.length - 1)) / t.items.length;
            for (int k = 0; k < t.items.length; k++) {
                final int idx = k;
                int m = c.own ? Math.max(0, Math.min(2, c.modes[idx])) : SpawnerLoot.mode(t, idx);
                ButtonWidget b = addDrawableChild(ButtonWidget.builder(
                        Text.literal(t.names[idx] + ": " + SpawnerLoot.MODE_NAMES[m]), bb -> {
                            c.modes[idx] = (c.modes[idx] + 1) % 3;
                            ModConfig.save();
                            clearAndInit();
                        }).dimensions(x0 + k * (bw + 4), y, bw, 20).build());
                b.active = c.own;
            }
            y += 28;
        }

        ButtonWidget target = addDrawableChild(ButtonWidget.builder(
                Text.literal(TARGETS[c.own ? c.orderTarget : ModConfig.get().lootOrderTarget]), b -> {
                    c.orderTarget = (c.orderTarget + 1) % 3;
                    ModConfig.save();
                    clearAndInit();
                }).dimensions(x0, y, w, 20).build());
        target.active = c.own;
        y += 24;

        TextFieldWidget pf = new TextFieldWidget(textRenderer, x0, y, w, 18, Text.literal("Spielername"));
        pf.setMaxLength(16);
        pf.setText(c.own ? c.orderPlayer : ModConfig.get().lootOrderPlayer);
        pf.setChangedListener(s -> { if (c.own) c.orderPlayer = s.trim(); });
        pf.setEditable(c.own && c.orderTarget != 0);
        addDrawableChild(pf);
        y += 26;

        int thr = c.own ? c.threshold : ModConfig.get().lootThreshold;
        ButtonWidget th = addDrawableChild(ButtonWidget.builder(Text.literal("Leeren ab Auslastung: " + thr + " %"), b -> {
            int cur = c.threshold, next = STEPS[0];
            for (int s : STEPS) if (s > cur) { next = s; break; }
            c.threshold = next;
            ModConfig.save();
            clearAndInit();
        }).dimensions(x0, y, w, 20).build());
        th.active = c.own;
        y += 30;

        addDrawableChild(ButtonWidget.builder(Text.literal("Spawner vergessen"), b -> {
            ModConfig.get().lootSpawners.remove(key);
            ModConfig.save();
            close();
        }).dimensions(x0, y, w / 2 - 2, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Fertig"), b -> close())
                .dimensions(x0 + w / 2 + 2, y, w / 2 - 2, 20).build());
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        ModConfig.SpawnerCfg c = ModConfig.get().lootSpawners.get(key);
        SpawnerLoot.Type t = SpawnerLoot.typeOf(c);
        ctx.drawTextWithShadow(textRenderer, (t == null ? "Spawner" : t.label + "-Spawner") + " bei " + key.replace(",", ", "),
                x0, y0 - 20, 0xFFFFFFFF);
        String info = SpawnerLoot.lastInfo.get(key);
        if (info != null) ctx.drawTextWithShadow(textRenderer, info, x0, y0 - 9, 0xFF9AA0AA);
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
