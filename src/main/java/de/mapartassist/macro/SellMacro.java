package de.mapartassist.macro;

import de.mapartassist.config.ModConfig;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * /sell-Makro: oeffnet das Verkaufsmenue (/sell), schiebt alle Items aus der Filterliste hinein
 * und schliesst das Menue wieder (dabei wird verkauft).
 */
public final class SellMacro {
    private SellMacro() {}

    private enum State { IDLE, PRE, OPEN, MOVE, CONFIRM, SOLD, NEXT, CLOSE, DELAY, RETRY }

    private static State state = State.IDLE;
    private static int timer;
    private static final Deque<Integer> queue = new ArrayDeque<>();
    private static int movedItems, cycles, totalBefore, failStreak, stallStreak, retryTicks;
    /** Slot des gruenen Hakens im /sell-Menue (-1 = nicht gefunden, dann wird wie frueher durch Schliessen verkauft). */
    private static int btnId = -1, clickTries, idleTicks;
    /** So lange (Ticks) bleibt das Menue offen, wenn nichts mehr zu verkaufen da ist, damit neue Items gleich rein koennen. */
    private static final int STAY_TICKS = 40;
        public static String status = "";

    public static boolean running() { return state != State.IDLE; }

    private static void say(String msg, Formatting color) {
        status = msg;
        ClientPlayerEntity p = MinecraftClient.getInstance().player;
        if (p != null) p.sendMessage(Text.literal("[Verkauf] " + msg).formatted(color), false);
    }

    private static Set<Item> filter() {
        Set<Item> set = new HashSet<>();
        for (String id : ModConfig.get().cellItems) {
            try {
                Item it = Registries.ITEM.get(Identifier.of(id));
                set.add(it);
            } catch (Exception ignored) {
            }
        }
        return set;
    }

    public static int countSellable(ClientPlayerEntity p) {
        Set<Item> f = filter();
        int n = 0;
        for (int i = 0; i < 36; i++) {
            ItemStack st = p.getInventory().getStack(i);
            if (!st.isEmpty() && f.contains(st.getItem())) n++;
        }
        return n;
    }

    /** Summe aller Items aus der Filterliste im Inventar (Stueckzahl). */
    private static int sellableTotal(ClientPlayerEntity p) {
        Set<Item> f = filter();
        int n = 0;
        for (int i = 0; i < 36; i++) {
            ItemStack st = p.getInventory().getStack(i);
            if (!st.isEmpty() && f.contains(st.getItem())) n += st.getCount();
        }
        return n;
    }

    private static boolean screenOpen(MinecraftClient c, ClientPlayerEntity p) {
        return c.currentScreen instanceof HandledScreen<?> && p.currentScreenHandler != p.playerScreenHandler;
    }

    /** Startet den naechsten /sell: sofort (Wartezeit 0) oder erst nach der eingestellten Pause. */
    private static void beginSell(ClientPlayerEntity p) {
        timer = 0;
        if (ModConfig.get().cellDelayTicks <= 0) {
            p.networkHandler.sendChatCommand("sell");
            state = State.OPEN;
            status = "Öffne /sell …";
        } else {
            state = State.PRE;
            status = "Warte vor /sell …";
        }
    }

    public static void start(boolean auto) {
        MinecraftClient mc = MinecraftClient.getInstance();
        ClientPlayerEntity p = mc.player;
        if (p == null || running()) return;
        if (ModConfig.get().cellItems.isEmpty()) {
            if (!auto) say("Die Verkaufsliste ist leer.", Formatting.YELLOW);
            return;
        }
        if (countSellable(p) == 0) {
            if (!auto) say("Nichts zu verkaufen: Keins der Items aus der Liste ist im Inventar.", Formatting.YELLOW);
            return;
        }
        if (mc.currentScreen != null) {
            if (!auto) say("Schließe erst das aktuelle Menü.", Formatting.YELLOW);
            return;
        }
        movedItems = 0;
        cycles = 0;
        failStreak = 0;
        stallStreak = 0;
        queue.clear();
        beginSell(p);
    }

    public static void stop() {
        if (!running()) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player != null && screenOpen(mc, mc.player)) mc.player.closeHandledScreen();
        state = State.IDLE;
        queue.clear();
        say("Gestoppt.", Formatting.YELLOW);
    }

    /** Kein Abbruch: kurz warten (wird bei wiederholten Fehlern laenger, max. 5 s) und /sell neu versuchen. */
    private static void retryLater(String why) {
        MinecraftClient mc = MinecraftClient.getInstance();
        ClientPlayerEntity p = mc.player;
        if (p != null && screenOpen(mc, p)) p.closeHandledScreen();
        queue.clear();
        failStreak++;
        retryTicks = 2;
        status = why + " - versuche sofort erneut";
        state = State.RETRY;
        timer = 0;
    }

    private static void finishDone() {
        say(movedItems > 0
                ? "Fertig: " + movedItems + " Items in " + cycles + " Durchgang/Durchgängen verkauft."
                : "Nichts (mehr) zu verkaufen.", movedItems > 0 ? Formatting.GREEN : Formatting.YELLOW);
        state = State.IDLE;
    }

    private static void fail(String msg) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player != null && screenOpen(mc, mc.player)) mc.player.closeHandledScreen();
        state = State.IDLE;
        queue.clear();
        say(msg, Formatting.RED);
    }

    public static void tick(MinecraftClient client) {
        try {
            inner(client);
        } catch (Throwable t) {
            state = State.IDLE;
            queue.clear();
            status = "FEHLER: " + t;
            if (client.player != null) client.player.sendMessage(Text.literal("[Verkauf] FEHLER: " + t).formatted(Formatting.RED), false);
        }
    }

    private static boolean inMenu(Slot s) {
        return !(s.inventory instanceof PlayerInventory);
    }

    /** Gruener Haken: der letzte nicht leere Slot des Menues, der kein Verkaufs-Item ist (Name "Verkauf/Bestaetigen" bevorzugt). */
    private static int findSellButton(ClientPlayerEntity p) {
        Set<Item> f = filter();
        int last = -1, named = -1;
        for (Slot s : p.currentScreenHandler.slots) {
            if (!inMenu(s)) continue;
            ItemStack st = s.getStack();
            if (st.isEmpty() || f.contains(st.getItem())) continue;
            last = s.id;
            String n = st.getName().getString().toLowerCase(java.util.Locale.ROOT);
            if (n.matches(".*(verkauf|bestätig|bestaetig|confirm|sell|accept|abschlie).*")) named = s.id;
        }
        return named >= 0 ? named : last;
    }

    /** Alle Stacks im Menue ausser dem Haken. */
    private static int itemsInMenu(ClientPlayerEntity p) {
        int n = 0;
        for (Slot s : p.currentScreenHandler.slots) {
            if (inMenu(s) && s.id != btnId && !s.getStack().isEmpty()) n++;
        }
        return n;
    }

    private static int fillQueue(ClientPlayerEntity p) {
        Set<Item> f = filter();
        queue.clear();
        for (Slot s : p.currentScreenHandler.slots) {
            if (!(s.inventory instanceof PlayerInventory)) continue;
            ItemStack st = s.getStack();
            if (!st.isEmpty() && f.contains(st.getItem())) queue.add(s.id);
        }
        return queue.size();
    }

    private static void inner(MinecraftClient client) {
        ClientPlayerEntity p = client.player;
        ModConfig cfg = ModConfig.get();
        if (state == State.IDLE) {
            if (!cfg.cellAuto || p == null || client.world == null) return;
            boolean busy = AuctionMacro.running() || AutoRepair.running()
                    || MovementRecorder.state != MovementRecorder.State.IDLE
                    || client.currentScreen != null;
            // Dauerbetrieb: Sobald etwas aus der Liste im Inventar liegt, sofort verkaufen (kein Timer).
            if (!busy && countSellable(p) > 0) start(true);
            return;
        }
        if (p == null || client.world == null || client.interactionManager == null) {
            state = State.IDLE;
            return;
        }
        timer++;
        switch (state) {
            case PRE -> {
                if (client.currentScreen != null || timer < cfg.cellDelayTicks) return;
                if (countSellable(p) == 0) {
                    finishDone();
                    return;
                }
                p.networkHandler.sendChatCommand("sell");
                state = State.OPEN;
                timer = 0;
                status = "Öffne /sell …";
            }
            case OPEN -> {
                if (screenOpen(client, p) && timer >= 1) {
                    btnId = findSellButton(p);
                    if (btnId < 0 && timer < 8) return; // Menue laedt evtl. noch
                    if (fillQueue(p) == 0) {
                        if (screenOpen(client, p)) p.closeHandledScreen();
                        finishDone();
                        return;
                    }
                    if (btnId < 0) dump(client); // Haken nicht gefunden: wie frueher durch Schliessen verkaufen
                    totalBefore = sellableTotal(p);
                    clickTries = 0;
                    idleTicks = 0;
                    state = State.MOVE;
                    timer = 0;
                } else if (timer > 40) {
                    retryLater("/sell hat sich nicht geöffnet");
                }
            }
            case MOVE -> {
                if (!screenOpen(client, p)) {
                    retryLater("Menü wurde geschlossen");
                    return;
                }
                // Alles in einem einzigen Tick hineinschieben (Shift-Klick auf jeden passenden Stack).
                int syncId = p.currentScreenHandler.syncId;
                while (!queue.isEmpty()) {
                    int id = queue.poll();
                    if (p.currentScreenHandler.slots.get(id).getStack().isEmpty()) continue;
                    client.interactionManager.clickSlot(syncId, id, 0, SlotActionType.QUICK_MOVE, p);
                }
                int moved = totalBefore - sellableTotal(p);
                if (moved <= 0) {
                    if (++stallStreak >= 100) {
                        fail("Das Verkaufsmenü nimmt dauerhaft nichts an. Abgebrochen.");
                    } else {
                        retryLater("Verkaufsmenü nimmt gerade nichts an");
                    }
                    return;
                }
                stallStreak = 0;
                failStreak = 0;
                movedItems += moved;
                cycles++;
                status = "Verkaufe … Durchgang " + cycles + ", bisher " + movedItems + " Items";
                state = btnId >= 0 ? State.CONFIRM : State.CLOSE;
                timer = 0;
            }
            case CONFIRM -> { // Items sind im Menue: gruenen Haken druecken
                if (!screenOpen(client, p)) {
                    retryLater("Menü wurde geschlossen");
                    return;
                }
                if (timer < 3) return; // Server die Items verbuchen lassen
                if (btnId >= p.currentScreenHandler.slots.size() || p.currentScreenHandler.slots.get(btnId).getStack().isEmpty()) {
                    retryLater("Grüner Haken nicht mehr da");
                    return;
                }
                client.interactionManager.clickSlot(p.currentScreenHandler.syncId, btnId, 0, SlotActionType.PICKUP, p);
                clickTries = 1;
                state = State.SOLD;
                timer = 0;
            }
            case SOLD -> { // warten, bis das Menue leer ist (= verkauft)
                if (!screenOpen(client, p)) { // Menue hat sich selbst geschlossen
                    state = State.DELAY;
                    timer = 0;
                    return;
                }
                if (itemsInMenu(p) == 0) {
                    state = State.NEXT;
                    timer = 0;
                    idleTicks = 0;
                } else if (timer >= 20) {
                    if (clickTries < 3) {
                        client.interactionManager.clickSlot(p.currentScreenHandler.syncId, btnId, 0, SlotActionType.PICKUP, p);
                        clickTries++;
                        timer = 0;
                    } else {
                        retryLater("Grüner Haken verkauft nicht");
                    }
                }
            }
            case NEXT -> { // im Menue bleiben: neue Items sofort hineinschieben und wieder verkaufen
                if (!screenOpen(client, p)) {
                    state = State.DELAY;
                    timer = 0;
                    return;
                }
                if (countSellable(p) > 0 && fillQueue(p) > 0) {
                    totalBefore = sellableTotal(p);
                    clickTries = 0;
                    idleTicks = 0;
                    state = State.MOVE;
                    timer = 0;
                    return;
                }
                if (!cfg.cellRepeat || ++idleTicks >= STAY_TICKS) {
                    p.closeHandledScreen();
                    state = State.DELAY;
                    timer = 0;
                }
            }
            case CLOSE -> {
                if (timer >= 1) {
                    p.closeHandledScreen();
                    state = State.DELAY;
                    timer = 0;
                }
            }
            case DELAY -> {
                if (cfg.cellRepeat && client.currentScreen == null && countSellable(p) > 0) {
                    // Es liegt (wieder) etwas aus der Liste im Inventar: naechster Durchgang.
                    beginSell(p);
                } else {
                    finishDone();
                }
            }
            case RETRY -> {
                if (timer < retryTicks || client.currentScreen != null) return;
                if (countSellable(p) == 0) {
                    finishDone();
                } else if (!cfg.cellRepeat && cycles > 0) {
                    finishDone();
                } else {
                    beginSell(p);
                }
            }
            default -> { }
        }
    }

    /** Schreibt den Inhalt des offenen Menues in config/mapartassist/sell-dump.txt (Diagnose). */
    public static void dump(MinecraftClient client) {
        if (client.player == null) return;
        List<String> lines = new ArrayList<>();
        for (Slot s : client.player.currentScreenHandler.slots) {
            ItemStack st = s.getStack();
            if (st.isEmpty()) continue;
            lines.add("slot " + s.id + ": " + Registries.ITEM.getId(st.getItem()) + " x" + st.getCount() + " | " + st.getName().getString());
        }
        try {
            Path f = FabricLoader.getInstance().getConfigDir().resolve("mapartassist").resolve("sell-dump.txt");
            Files.createDirectories(f.getParent());
            Files.write(f, lines);
        } catch (Exception ignored) {
        }
    }
}
