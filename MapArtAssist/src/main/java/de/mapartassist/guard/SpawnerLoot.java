package de.mapartassist.guard;

import de.mapartassist.config.ModConfig;
import de.mapartassist.macro.AutoRtp;
import de.mapartassist.macro.SellMacro;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Spawner-Loot: Spawner in Reichweite (auf denen man AFK steht) oeffnen, Auslastung lesen und, wenn sie voll genug
 * sind, den Loot je Item verarbeiten:
 *   Zaehlen    = liegen lassen
 *   Verkaufen  = Items herausnehmen und mit dem normalen /sell-Makro verkaufen
 *   Order      = Items herausnehmen und per /order in eine Order liefern
 * Herausnehmen: Seite droppen (Standard) oder Shift-Klick.
 *
 * Die Menues der Spawner und Orders kenne ich nur von Screenshots. Beim ersten Mal wird deshalb der Inhalt der
 * Menues nach config/mapartassist/*-dump.txt geschrieben (Namen, Items, Lore), damit man nachschaerfen kann.
 */
public final class SpawnerLoot {
    private SpawnerLoot() {}

    // ------------------------------------------------------------------ Spawner-Typen
    public enum Type {
        SKELETON("Skeleton", 6.55, new String[]{"bone", "arrow"}, new String[]{"Knochen", "Pfeile"}),
        CREEPER("Creeper", 7.68, new String[]{"gunpowder"}, new String[]{"Pulver"}),
        BLAZE("Blaze", 7.68, new String[]{"blaze_rod"}, new String[]{"Stäbe"}),
        IRON_GOLEM("Golem", 19.2, new String[]{"iron_ingot"}, new String[]{"Eisen"}),
        SPIDER("Spider", 4.8, new String[]{"string", "spider_eye"}, new String[]{"String", "Augen"}),
        COW("Cow", 12.8, new String[]{"beef"}, new String[]{"Beef"}),
        PIGLIN("Piglin", 4.27, new String[]{"gold_nugget", "rotten_flesh"}, new String[]{"Nuggets", "Fleisch"});

        public final String label;
        /** Stunden bis ein einzelner Spawner voll ist. */
        public final double hours;
        public final String[] items;
        public final String[] names;

        Type(String label, double hours, String[] items, String[] names) {
            this.label = label;
            this.hours = hours;
            this.items = items;
            this.names = names;
        }

        public Item item(int i) {
            return Registries.ITEM.get(Identifier.of("minecraft", items[i]));
        }

        int indexOf(Item it) {
            for (int i = 0; i < items.length; i++) if (item(i) == it) return i;
            return -1;
        }

        static Type fromName(String raw) {
            String n = raw.toLowerCase(Locale.ROOT);
            if (n.contains("zombified") || n.contains("piglin") || n.contains("pigman")) return PIGLIN;
            if (n.contains("iron golem") || n.contains("eisengolem") || n.contains("iron_golem")) return IRON_GOLEM;
            if (n.contains("skeleton") || n.contains("skelett")) return SKELETON;
            if (n.contains("creeper")) return CREEPER;
            if (n.contains("blaze")) return BLAZE;
            if (n.contains("spider") || n.contains("spinne")) return SPIDER;
            if (n.contains("cow") || n.contains("kuh")) return COW;
            return null;
        }
    }

    public static final String[] MODE_NAMES = {"Zählen", "Verkaufen", "Order"};

    public static int mode(Type t, int i) {
        int[] a = ModConfig.get().lootModes.get(t.name());
        return a != null && i < a.length ? Math.max(0, Math.min(2, a[i])) : 0;
    }

    public static void setMode(Type t, int i, int m) {
        int[] a = ModConfig.get().lootModes.get(t.name());
        if (a == null || a.length < t.items.length) {
            int[] n = new int[t.items.length];
            if (a != null) System.arraycopy(a, 0, n, 0, Math.min(a.length, n.length));
            a = n;
            ModConfig.get().lootModes.put(t.name(), a);
        }
        a[i] = m;
    }

    // ------------------------------------------------------------------ Einstellungen je Spawner
    public static String keyOf(BlockPos p) {
        return p.getX() + "," + p.getY() + "," + p.getZ();
    }

    public static ModConfig.SpawnerCfg cfgOf(String key) {
        return ModConfig.get().lootSpawners.get(key);
    }

    public static Type typeOf(ModConfig.SpawnerCfg c) {
        if (c == null || c.type == null || c.type.isEmpty()) return null;
        try {
            return Type.valueOf(c.type);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** Kopiert die Standard-Einstellungen (Typ-Tabelle + globale Order/Schwelle) in die Einzel-Einstellung. */
    public static void copyDefaults(ModConfig.SpawnerCfg c, Type t) {
        ModConfig g = ModConfig.get();
        c.modes = new int[t == null ? 0 : t.items.length];
        for (int i = 0; i < c.modes.length; i++) c.modes[i] = mode(t, i);
        c.orderTarget = g.lootOrderTarget;
        c.orderPlayer = g.lootOrderPlayer == null ? "" : g.lootOrderPlayer;
        c.threshold = g.lootThreshold;
    }

    /** Legt den Spawner in der Liste an (falls neu) und merkt sich den Typ. */
    private static void register(BlockPos pos, Type t) {
        String k = keyOf(pos);
        ModConfig.SpawnerCfg c = cfgOf(k);
        boolean changed = false;
        if (c == null) {
            c = new ModConfig.SpawnerCfg();
            ModConfig.get().lootSpawners.put(k, c);
            changed = true;
        }
        String tn = t == null ? "" : t.name();
        if (t != null && !tn.equals(c.type)) {
            c.type = tn;
            if (c.modes.length != t.items.length) copyDefaults(c, t);
            changed = true;
        }
        if (changed) ModConfig.save();
    }

    /** Spawner in Reichweite in die Liste aufnehmen (Typ ist erst nach dem ersten Oeffnen bekannt). */
    public static int scanNearby(MinecraftClient mc) {
        if (mc.player == null || mc.world == null) return 0;
        BlockPos base = mc.player.getBlockPos();
        Vec3d eye = mc.player.getEyePos();
        int n = 0;
        for (BlockPos pos : BlockPos.iterate(base.add(-SCAN, -SCAN, -SCAN), base.add(SCAN, SCAN, SCAN))) {
            if (!mc.world.getBlockState(pos).isOf(Blocks.SPAWNER)) continue;
            if (eye.squaredDistanceTo(Vec3d.ofCenter(pos)) > REACH * REACH) continue;
            if (cfgOf(keyOf(pos)) == null) {
                register(pos.toImmutable(), null);
                n++;
            }
        }
        return n;
    }

    /** Modus eines Loot-Items fuer genau diesen Spawner (eigene Einstellung, sonst Typ-Standard). */
    private static int modeFor(String key, Type t, int i) {
        ModConfig.SpawnerCfg c = cfgOf(key);
        if (c != null && c.own && c.modes != null && i < c.modes.length) return Math.max(0, Math.min(2, c.modes[i]));
        return mode(t, i);
    }

    /** Letzte Meldung je Spawner (nur Laufzeit, fuer die Liste). */
    public static final Map<String, String> lastInfo = new HashMap<>();

    // ------------------------------------------------------------------ Zustand
    private enum Ph { WAIT, OPEN, GUI_WAIT, READ, TAKE, CLOSING, ORD_CMD, ORD_LIST, ORD_AFTER, ORD_DELIVER, ORD_VERIFY, ORD_NEXT, SELL_START, SELL_WAIT }

    private static final double REACH = 4.4;
    private static final int SCAN = 5;

    private static boolean running;
    private static Ph ph = Ph.WAIT;
    private static int timer, cool;
    public static String status = "Aus.";

    private static final Map<BlockPos, Long> nextVisit = new HashMap<>();
    private static BlockPos target;
    private static Vec3d aim;
    private static Type cur;
    private static int curStack = 1;
    private static final List<Item> orderItems = new ArrayList<>();
    private static final List<Item> sellItems = new ArrayList<>();
    /** Items, die aus dem Spawner raus sollen (nur Leeren, kein Verkaufen/Order). */
    private static final List<Item> takeItems = new ArrayList<>();
    /** Spawner, die noch nicht fertig geleert sind: beim naechsten Besuch egal welche Auslastung weitermachen. */
    private static final Set<BlockPos> emptying = new HashSet<>();
    private static boolean takeComplete, sellPending, dropBroken;
    /** Entnahme per Klick: 0 = normaler Klick (Server gibt das Item direkt ins Inventar), 1 = Shift-Klick. */
    private static int clickMethod;
    private static int lastDropSig = -1, lastDropInv, dropFail, drops;
    /** Einstellungen des gerade besuchten Spawners (werden beim Lesen des Menues gesetzt). */
    private static int vTarget, vThreshold = 90;
    private static String vPlayer = "";
    /** "Alle Spawner jetzt pruefen": jeder Spawner wird einmal geleert, egal wie voll er ist. */
    private static boolean force;
    private static final Set<BlockPos> forced = new HashSet<>();
    private static long pendingNext;
    private static int lastSlot = -1, lastCount, stuck, prevSel = -1;

    /** Schnelles Seiten-Droppen (Skelett): wartet nach jedem Klick, bis sich die Seite geaendert hat. */
    private static boolean dropPending, clickOnly;
    private static int dropKey, dropInv, dropWait, dropTries, emptyWait, cursorWait;
    /** Order-Liste durchblaettern. */
    private static boolean ordPending;
    private static int ordPages, ordSigBefore, ordRetries, groundWait;

    private static final ArrayDeque<Item> queue = new ArrayDeque<>();
    /** Order-Einstellung je Item in der Warteschlange (Spawner koennen unterschiedlich eingestellt sein). */
    private static final Map<Item, Integer> qTarget = new HashMap<>();
    private static final Map<Item, String> qPlayer = new HashMap<>();
    /** Fuer dieses Item gibt es keine Order des Spielers: ab jetzt in die teuerste Order liefern. */
    private static boolean delFallback;
    /** Das Order-Menue war nach dem Liefern noch offen und wird weiterbenutzt (statt neu /order). */
    private static boolean reused;
    private static int stableLast = -1, stableFor, confirmClicks, allClicks;
    /** Nach einer Lieferung: Warten auf neue Knochen (Fortschritts-Signatur, Ticks ohne Fortschritt, unbekanntes Menue). */
    private static int nextSig = -1, nextWait, unkWait;
    private static boolean pickupTried, dumpedAfter;
    /** Stabilitaet der Order-Liste (sie laedt nach / aktualisiert sich nach dem Liefern). */
    private static int listSig = -1, listStable;
    private static Item delItem;
    private static int delTries, beforeCount, delStage, delMoves, delStuck, delLast;
    private static boolean dumpedSpawner, dumpedOrder, dumpedDeliver;
    public static final Map<String, Long> delivered = new HashMap<>();

    public static boolean running() { return running; }

    /** Alle Spawner sofort wieder pruefen (Wartezeiten vergessen). */
    public static void visitNow() {
        MinecraftClient mc = MinecraftClient.getInstance();
        nextVisit.clear();
        forced.clear();
        emptying.clear();
        force = true;
        if (!running) start(mc);
        status = "Alle Spawner werden jetzt einmal geleert (egal wie voll).";
    }

    private static boolean isExtract(Item it) {
        return takeItems.contains(it);
    }

    private static Ph afterQueue() {
        return queue.isEmpty() ? (sellPending ? Ph.SELL_START : Ph.WAIT) : Ph.ORD_CMD;
    }

    private static void say(String msg, Formatting color) {
        status = msg;
        log(msg);
        if (target != null) lastInfo.put(keyOf(target), msg);
        ClientPlayerEntity p = MinecraftClient.getInstance().player;
        if (p != null) p.sendMessage(Text.literal("[Spawner-Loot] " + msg).formatted(color), false);
    }

    public static void set(MinecraftClient mc, boolean on) {
        if (on) start(mc); else stop(mc);
    }

    public static void start(MinecraftClient mc) {
        if (running) return;
        if (mc.player == null || mc.world == null) {
            status = "Du musst im Spiel sein.";
            return;
        }
        running = true;
        ph = Ph.WAIT;
        timer = 0;
        cool = 0;
        nextVisit.clear();
        emptying.clear();
        queue.clear();
        qTarget.clear();
        qPlayer.clear();
        delFallback = false;
        reused = false;
        pickupTried = false;
        dumpedAfter = false;
        sellPending = false;
        dumpedSpawner = dumpedOrder = dumpedDeliver = false;
        try {
            Files.deleteIfExists(FabricLoader.getInstance().getConfigDir().resolve("mapartassist").resolve("spawner-log.txt"));
        } catch (Exception ignored) {
        }
        say("Gestartet. Prüfe Spawner in Reichweite.", Formatting.GREEN);
    }

    public static void stop(MinecraftClient mc) {
        if (!running) return;
        if (mc.player != null) abort(mc.player, mc);
        running = false;
        say("Gestoppt.", Formatting.YELLOW);
    }

    private static void abort(ClientPlayerEntity p, MinecraftClient mc) {
        if (screenOpen(mc, p)) p.closeHandledScreen();
        restoreHand(p);
        queue.clear();
        delFallback = false;
        reused = false;
        ph = Ph.WAIT;
        timer = 0;
    }

    private static boolean screenOpen(MinecraftClient c, ClientPlayerEntity p) {
        return c.currentScreen instanceof HandledScreen<?> && p.currentScreenHandler != p.playerScreenHandler;
    }

    // ------------------------------------------------------------------ Hilfen: Items / Slots / Text
    private static List<String> lore(ItemStack st) {
        List<String> out = new ArrayList<>();
        LoreComponent lc = st.get(DataComponentTypes.LORE);
        if (lc != null) for (Text t : lc.lines()) out.add(t.getString());
        return out;
    }

    private static List<Slot> topSlots(ClientPlayerEntity p) {
        List<Slot> out = new ArrayList<>();
        for (Slot s : p.currentScreenHandler.slots) if (!(s.inventory instanceof PlayerInventory)) out.add(s);
        return out;
    }

    /** Der Lagerbereich: alle Menue-Slots ausser der letzten Reihe (Knoepfe). */
    private static List<Slot> storage(ClientPlayerEntity p) {
        List<Slot> top = topSlots(p);
        return top.size() > 9 ? top.subList(0, top.size() - 9) : top;
    }

    private static int countItem(ClientPlayerEntity p, Item it) {
        int n = 0;
        for (int i = 0; i < 36; i++) {
            ItemStack st = p.getInventory().getStack(i);
            if (st.getItem() == it) n += st.getCount();
        }
        return n;
    }

    private static int freeSlots(ClientPlayerEntity p) {
        int n = 0;
        for (int i = 0; i < 36; i++) if (p.getInventory().getStack(i).isEmpty()) n++;
        return n;
    }

    private static Slot firstPlayerSlotWith(ClientPlayerEntity p, Item it) {
        for (Slot s : p.currentScreenHandler.slots) {
            if (s.inventory instanceof PlayerInventory && s.getStack().getItem() == it) return s;
        }
        return null;
    }

    private static void click(MinecraftClient mc, ClientPlayerEntity p, int slotId, SlotActionType t) {
        mc.interactionManager.clickSlot(p.currentScreenHandler.syncId, slotId, 0, t, p);
    }

    /** Knopf im Menue ueber den Namen suchen, sonst feste Position (Slot-Nummer) benutzen. */
    private static int findButton(ClientPlayerEntity p, String regex, int fallbackId) {
        Pattern pat = Pattern.compile(regex, Pattern.CASE_INSENSITIVE);
        for (Slot s : topSlots(p)) {
            ItemStack st = s.getStack();
            if (!st.isEmpty() && pat.matcher(st.getName().getString()).find()) return s.id;
        }
        return fallbackId < p.currentScreenHandler.slots.size() ? fallbackId : -1;
    }

    private static String itemArg(Item it) {
        return Registries.ITEM.getId(it).getPath();
    }

    // ------------------------------------------------------------------ Spawner-Kopf lesen
    private record Head(Type type, String name, int stack, int page, int pages, int util, List<String> lore) {}

    private static final Pattern P_STACK = Pattern.compile("^\\s*(\\d+)\\s*x", Pattern.CASE_INSENSITIVE);
    private static final Pattern P_PAGE = Pattern.compile("(?:seite|page)\\s*(\\d+)\\s*/\\s*(\\d+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern P_UTIL = Pattern.compile("(?:auslastung|utilization|capacity)\\D*(\\d+)\\s*%", Pattern.CASE_INSENSITIVE);

    private static Head readHead(ClientPlayerEntity p) {
        List<Slot> top = topSlots(p);
        Head fallback = null;
        for (int i = 0; i < top.size(); i++) {
            Slot s = top.get(i);
            ItemStack st = s.getStack();
            if (st.isEmpty()) continue;
            List<String> lore = lore(st);
            String joined = String.join("\n", lore);
            String low = joined.toLowerCase(Locale.ROOT);
            String name = st.getName().getString();
            boolean hasUtil = low.contains("auslastung") || low.contains("utilization") || low.contains("capacity");
            boolean inButtons = i >= top.size() - 9;
            if (!hasUtil && !(inButtons && fallback == null && Type.fromName(name + " " + joined) != null)) continue;
            int stack = 1, page = 1, pages = 1, util = -1;
            Matcher m = P_STACK.matcher(name);
            if (m.find()) stack = Integer.parseInt(m.group(1));
            m = P_PAGE.matcher(name + "\n" + joined);
            if (m.find()) {
                page = Integer.parseInt(m.group(1));
                pages = Integer.parseInt(m.group(2));
            }
            m = P_UTIL.matcher(joined);
            if (m.find()) util = Integer.parseInt(m.group(1));
            Type ty = Type.fromName(name);
            if (ty == null) ty = Type.fromName(joined);
            Head h = new Head(ty, name, stack, page, pages, util, lore);
            if (hasUtil) return h;
            fallback = h;
        }
        return fallback;
    }

    /** Spawner-Typ aus dem Loot erraten, falls der Kopf im Menue nicht lesbar war. */
    private static Type inferType(ClientPlayerEntity p) {
        for (Slot s : storage(p)) {
            ItemStack st = s.getStack();
            if (st.isEmpty()) continue;
            for (Type t : Type.values()) if (t.indexOf(st.getItem()) >= 0) return t;
        }
        return null;
    }

    // ------------------------------------------------------------------ Order-Preise lesen
    private static final Pattern P_PRICE = Pattern.compile("\\$\\s*([0-9][0-9.,]*)\\s*([kKmMbB])?");

    static double parsePrice(ItemStack st) {
        List<String> lines = lore(st);
        String pick = null;
        for (String l : lines) {
            if (!l.contains("$")) continue;
            String low = l.toLowerCase(Locale.ROOT);
            if (low.contains("pro") || low.contains("each") || low.contains("per ") || low.contains("stück")
                    || low.contains("stueck") || low.contains("/")) {
                pick = l;
                break;
            }
            if (pick == null) pick = l;
        }
        if (pick == null) return Double.NaN;
        Matcher m = P_PRICE.matcher(pick);
        if (!m.find()) return Double.NaN;
        String num = m.group(1);
        int lastDot = num.lastIndexOf('.'), lastComma = num.lastIndexOf(',');
        if (lastDot >= 0 && lastComma >= 0) {
            boolean commaDecimal = lastComma > lastDot;
            num = commaDecimal ? num.replace(".", "").replace(',', '.') : num.replace(",", "");
        } else if (lastComma >= 0) {
            num = num.length() - lastComma - 1 <= 2 ? num.replace(',', '.') : num.replace(",", "");
        } else if (lastDot >= 0 && num.indexOf('.') != lastDot) {
            num = num.replace(".", "");
        }
        try {
            double v = Double.parseDouble(num);
            String suf = m.group(2);
            if (suf != null) {
                switch (suf.toLowerCase(Locale.ROOT)) {
                    case "k" -> v *= 1e3;
                    case "m" -> v *= 1e6;
                    case "b" -> v *= 1e9;
                    default -> { }
                }
            }
            return v;
        } catch (NumberFormatException e) {
            return Double.NaN;
        }
    }

    /** Passende Order im Order-Menue: exakt das Item (Bone != Bone Block), teuerste oder billigste. */
    private static Slot pickOrder(ClientPlayerEntity p, Item it, int targetMode) {
        Slot best = null, first = null;
        double bestPrice = Double.NaN;
        for (Slot s : storage(p)) {
            ItemStack st = s.getStack();
            if (st.isEmpty() || st.getItem() != it) continue;
            if (first == null) first = s;
            double price = parsePrice(st);
            if (Double.isNaN(price)) continue;
            boolean cheapest = targetMode == 2;
            if (best == null || (cheapest ? price < bestPrice : price > bestPrice)) {
                best = s;
                bestPrice = price;
            }
        }
        return best != null ? best : first;
    }

    /** Blauer "Naechste Seite"-Pfeil im Order-Menue (ueber den Namen, wie beim Auktionsmakro). */
    private static Slot findNextOrderPage(ClientPlayerEntity p) {
        Pattern next = Pattern.compile("nächste|naechste|next|weiter|vorw", Pattern.CASE_INSENSITIVE);
        Pattern prev = Pattern.compile("vorherige|previous|zurück|zurueck|prev|back", Pattern.CASE_INSENSITIVE);
        for (Slot s : topSlots(p)) {
            ItemStack st = s.getStack();
            if (st.isEmpty()) continue;
            String n = st.getName().getString();
            if (next.matcher(n).find() && !prev.matcher(n).find()) return s;
        }
        return null;
    }

    /** Pruefsumme der sichtbaren Seite, um zu erkennen, ob das Umblaettern geklappt hat. */
    private static int orderPageSig(ClientPlayerEntity p) {
        int h = 17;
        for (Slot s : topSlots(p)) {
            ItemStack st = s.getStack();
            if (st.isEmpty()) { h *= 31; continue; }
            h = h * 31 + Registries.ITEM.getId(st.getItem()).hashCode() * 7 + st.getCount() * 13 + lore(st).hashCode();
        }
        return h;
    }

    /** Orange Kiste im Liefer-Menue: "Ganzes Inventar liefern". */
    private static Slot findDeliverAll(ClientPlayerEntity p) {
        Pattern name = Pattern.compile("ganzes inventar|inventar liefern|whole inventory|entire inventory|deliver all",
                Pattern.CASE_INSENSITIVE);
        for (Slot s : topSlots(p)) {
            ItemStack st = s.getStack();
            if (!st.isEmpty() && name.matcher(st.getName().getString()).find()) return s;
        }
        return null;
    }

    /** Gruener Haken "Bestaetigen" (erst da, wenn die Kiste geklickt wurde; vorher ist dort ein rotes X). */
    private static Slot findConfirm(ClientPlayerEntity p) {
        Pattern name = Pattern.compile("bestätig|bestaetig|confirm", Pattern.CASE_INSENSITIVE);
        for (Slot s : topSlots(p)) {
            ItemStack st = s.getStack();
            if (!st.isEmpty() && name.matcher(st.getName().getString()).find()) return s;
        }
        return null;
    }

    /** Liegen noch Items dieser Sorte um den Spieler (frisch gedroppt, werden gerade aufgesammelt)? */
    private static boolean groundItems(MinecraftClient mc, ClientPlayerEntity p, Item it) {
        if (mc.world == null) return false;
        return !mc.world.getEntitiesByClass(ItemEntity.class, p.getBoundingBox().expand(8.0),
                e -> e.getStack().isOf(it)).isEmpty();
    }

    /** Anzahl der Items dieser Sorte, die direkt um den Spieler am Boden liegen (frisch gedroppt). */
    private static int groundCount(MinecraftClient mc, ClientPlayerEntity p, Item it) {
        if (mc.world == null) return 0;
        int n = 0;
        for (ItemEntity e : mc.world.getEntitiesByClass(ItemEntity.class, p.getBoundingBox().expand(8.0),
                e -> e.getStack().isOf(it))) n += e.getStack().getCount();
        return n;
    }

    /** true, wenn sich die Anzahl im Inventar die letzten Ticks nicht mehr geaendert hat (pro Tick einmal aufrufen). */
    private static boolean invStable(ClientPlayerEntity p, Item it) {
        int c = countItem(p, it);
        if (c != stableLast) {
            stableLast = c;
            stableFor = 0;
            return false;
        }
        return ++stableFor >= 5;
    }

    private static int targetOf(Item it) {
        if (delFallback) return 0;
        Integer t = qTarget.get(it);
        return t == null ? vTarget : t;
    }

    private static String playerOf(Item it) {
        String n = qPlayer.get(it);
        return n == null ? vPlayer : n;
    }

    // ------------------------------------------------------------------ Hand / Zielen
    private static void prepareHand(ClientPlayerEntity p) {
        prevSel = -1;
        if (p.getMainHandStack().isEmpty()) return;
        for (int i = 0; i < 9; i++) {
            if (p.getInventory().getStack(i).isEmpty()) { // leere Hand: es kann nichts versehentlich platziert werden
                prevSel = p.getInventory().getSelectedSlot();
                p.getInventory().setSelectedSlot(i);
                return;
            }
        }
    }

    private static void restoreHand(ClientPlayerEntity p) {
        if (prevSel >= 0 && p != null) p.getInventory().setSelectedSlot(prevSel);
        prevSel = -1;
    }

    private static BlockHitResult rayHit(MinecraftClient mc, ClientPlayerEntity p, Vec3d pt, BlockPos pos) {
        Vec3d eye = p.getEyePos();
        Vec3d dir = pt.subtract(eye);
        double len = dir.length();
        if (len < 1.0e-3) return null;
        Vec3d end = eye.add(dir.multiply((len + 0.5) / len));
        BlockHitResult hit = mc.world.raycast(new RaycastContext(eye, end,
                RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, p));
        return hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(pos) ? hit : null;
    }

    private static void postpone(BlockPos pos, long ms) {
        if (pos != null) nextVisit.put(pos, System.currentTimeMillis() + ms);
    }

    /** Ablaufprotokoll nach config/mapartassist/spawner-log.txt (wird bei jedem Start neu begonnen). */
    private static void log(String msg) {
        try {
            Path f = FabricLoader.getInstance().getConfigDir().resolve("mapartassist").resolve("spawner-log.txt");
            Files.createDirectories(f.getParent());
            Files.writeString(f, java.time.LocalTime.now().withNano(0) + " " + msg + "\n",
                    java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND);
        } catch (Exception ignored) {
        }
    }

    private static void dump(MinecraftClient mc, ClientPlayerEntity p, String file) {
        List<String> lines = new ArrayList<>();
        lines.add("Titel: " + (mc.currentScreen == null ? "?" : mc.currentScreen.getTitle().getString()));
        for (Slot s : topSlots(p)) {
            ItemStack st = s.getStack();
            if (st.isEmpty()) {
                lines.add("slot " + s.id + ": (leer)");
                continue;
            }
            lines.add("slot " + s.id + ": " + Registries.ITEM.getId(st.getItem()) + " x" + st.getCount()
                    + " | " + st.getName().getString() + " | " + String.join(" ¦ ", lore(st)));
        }
        try {
            Path f = FabricLoader.getInstance().getConfigDir().resolve("mapartassist").resolve(file);
            Files.createDirectories(f.getParent());
            Files.write(f, lines);
        } catch (Exception ignored) {
        }
    }

    // ------------------------------------------------------------------ Tick
    public static void tick(MinecraftClient mc) {
        if (!running) return;
        ClientPlayerEntity p = mc.player;
        if (p == null || mc.world == null || mc.interactionManager == null || mc.getNetworkHandler() == null) {
            running = false;
            status = "Gestoppt (nicht mehr im Spiel).";
            return;
        }
        if (SpawnerGuard.active() || AutoRtp.running()) {
            if (ph != Ph.WAIT) abort(p, mc);
            status = "Pausiert (Spawner-Schutz/Auto-RTP aktiv).";
            return;
        }
        timer++;
        if (cool > 0) {
            cool--;
            return;
        }
        ModConfig cfg = ModConfig.get();

        switch (ph) {
            case WAIT -> {
                if (timer < 20) return; // einmal pro Sekunde schauen
                timer = 0;
                if (mc.currentScreen != null) return;
                long now = System.currentTimeMillis();
                Vec3d eye = p.getEyePos();
                BlockPos base = p.getBlockPos();
                BlockPos best = null;
                Vec3d bestAim = null;
                double bd = Double.MAX_VALUE;
                boolean any = false;
                long soon = Long.MAX_VALUE;
                for (BlockPos pos : BlockPos.iterate(base.add(-SCAN, -SCAN, -SCAN), base.add(SCAN, SCAN, SCAN))) {
                    if (!mc.world.getBlockState(pos).isOf(Blocks.SPAWNER)) continue;
                    double d = eye.squaredDistanceTo(Vec3d.ofCenter(pos));
                    if (d > REACH * REACH) continue;
                    any = true;
                    BlockPos ip = pos.toImmutable();
                    long nv = nextVisit.getOrDefault(ip, 0L);
                    if (nv > now) {
                        soon = Math.min(soon, nv);
                        continue;
                    }
                    if (d >= bd) continue;
                    Vec3d a = SpawnerGuard.findAim(mc, p, ip);
                    if (a == null) continue;
                    bd = d;
                    best = ip;
                    bestAim = a;
                }
                if (best != null) {
                    target = best;
                    aim = bestAim;
                    ph = Ph.OPEN;
                    timer = 0;
                    return;
                }
                if (!queue.isEmpty() || sellPending) { // alle Spawner sind leer: jetzt alles auf einmal abliefern
                    ph = afterQueue();
                    timer = 0;
                    return;
                }
                if (force) { // alle in Reichweite sind einmal drangewesen (oder nicht erreichbar)
                    force = false;
                    forced.clear();
                    target = null;
                    say("Durchgang fertig: alle Spawner in Reichweite geprüft.", Formatting.GREEN);
                    return;
                }
                if (!any) status = "Keine Spawner in Reichweite.";
                else if (soon == Long.MAX_VALUE) status = "Warte auf freie Sicht auf einen Spawner ...";
                else status = "Nächster Besuch in " + Math.max(1, (soon - now) / 60000) + " min.";
            }
            case OPEN -> {
                if (mc.currentScreen != null) {
                    ph = Ph.WAIT;
                    timer = 0;
                    return;
                }
                if (timer == 1) {
                    prepareHand(p);
                    SpawnerGuard.lookAt(p, aim);
                    return;
                }
                if (timer < 4) return;
                BlockHitResult hit = rayHit(mc, p, aim, target);
                if (hit == null) {
                    postpone(target, 60_000);
                    restoreHand(p);
                    ph = Ph.WAIT;
                    timer = 0;
                    return;
                }
                mc.interactionManager.interactBlock(p, Hand.MAIN_HAND, hit);
                p.swingHand(Hand.MAIN_HAND);
                ph = Ph.GUI_WAIT;
                timer = 0;
                status = "Öffne Spawner ...";
            }
            case GUI_WAIT -> {
                if (screenOpen(mc, p)) {
                    // Inhalt kommt nach dem Oeffnen nach: erst weiter, wenn der Kopf (Auslastung) da ist
                    if (timer >= 4 && (readHead(p) != null || timer >= 24)) {
                        ph = Ph.READ;
                        timer = 0;
                    }
                } else if (timer > 40) {
                    status = "Spawner ließ sich nicht öffnen.";
                    postpone(target, 60_000);
                    restoreHand(p);
                    ph = Ph.WAIT;
                    timer = 0;
                }
            }
            case READ -> {
                orderItems.clear();
                sellItems.clear();
                takeItems.clear();
                Head h = readHead(p);
                if (!dumpedSpawner) {
                    dumpedSpawner = true;
                    dump(mc, p, "spawner-dump.txt");
                }
                Type ty = h != null ? h.type() : null;
                if (ty == null) ty = inferType(p);
                if (h == null && ty == null) {
                    status = "Kein Spawner-Menü erkannt (siehe spawner-dump.txt).";
                    pendingNext = 10 * 60_000L;
                    ph = Ph.CLOSING;
                    timer = 0;
                    return;
                }
                if (ty == null) {
                    status = "Unbekannter Spawner-Typ: " + (h == null ? "?" : h.name());
                    pendingNext = 10 * 60_000L;
                    ph = Ph.CLOSING;
                    timer = 0;
                    return;
                }
                cur = ty;
                int util = h == null ? -1 : h.util();
                curStack = Math.max(1, h == null ? 1 : h.stack());
                register(target, cur);
                if (cur != Type.SKELETON) {
                    say(cur.label + "-Spawner übersprungen (nur Skelett-Spawner werden geleert).", Formatting.GRAY);
                    emptying.remove(target);
                    pendingNext = 30 * 60_000L;
                    ph = Ph.CLOSING;
                    timer = 0;
                    return;
                }
                long interval = Math.max(1, cfg.lootIntervalMin) * 60_000L;
                ModConfig.SpawnerCfg sc = cfgOf(keyOf(target));
                boolean own = sc != null && sc.own;
                vTarget = own ? sc.orderTarget : cfg.lootOrderTarget;
                vPlayer = (own ? sc.orderPlayer : cfg.lootOrderPlayer).trim();
                vThreshold = cfg.lootThreshold;
                boolean cont = emptying.contains(target); // schon angefangen: zu Ende leeren, egal wie voll
                if (force && forced.add(target.toImmutable())) cont = true; // "jetzt pruefen": nicht auf die Schwelle warten
                if (!cont && util >= 0 && util < vThreshold) {
                    say(cur.label + ": " + util + " % - noch nicht voll genug (ab " + vThreshold + " %).", Formatting.GRAY);
                    pendingNext = interval;
                    ph = Ph.CLOSING;
                    timer = 0;
                    return;
                }
                takeItems.add(cur.item(0)); // Knochen
                if (cfg.lootSkeletonOrder) orderItems.add(cur.item(0)); // Knochen danach in eine Order liefern
                if (cfg.lootSkeletonDropArrows) takeItems.add(cur.item(1)); // Modus "alles": auch Pfeile
                say("Skelett-Spawner " + util + " %: leere ("
                        + (cfg.lootSkeletonDropArrows ? "kompletter Inhalt" : "bis zu den ersten Pfeilen") + ") ...", Formatting.AQUA);
                takeComplete = true;
                dropBroken = false;
                clickOnly = false;
                dropPending = false;
                dropTries = 0;
                dropWait = 0;
                emptyWait = 0;
                clickMethod = 0;
                lastSlot = -1;
                stuck = 0;
                lastDropSig = -1;
                dropFail = 0;
                drops = 0;
                ph = Ph.TAKE;
                timer = 0;
            }
            case TAKE -> takeTick(mc, p, cfg);
            case CLOSING -> {
                if (screenOpen(mc, p)) p.closeHandledScreen();
                restoreHand(p);
                postpone(target, pendingNext);
                for (Item it : orderItems) {
                    if (countItem(p, it) <= 0 && !groundItems(mc, p, it)) continue;
                    qTarget.put(it, vTarget);
                    qPlayer.put(it, vPlayer);
                    if (!queue.contains(it)) queue.add(it);
                }
                for (Item it : sellItems) if (countItem(p, it) > 0) sellPending = true;
                delTries = 0;
                ph = Ph.WAIT; // erst die naechsten Spawner leeren, geliefert wird, wenn alle durch sind
                timer = 20;
            }
            case SELL_START -> {
                if (mc.currentScreen != null) {
                    if (screenOpen(mc, p)) p.closeHandledScreen();
                    return;
                }
                if (SellMacro.running()) return;
                boolean changed = false;
                for (Item it : sellItems) { // die Loot-Items kommen in die Filterliste des Verkaufs-Makros
                    String id = Registries.ITEM.getId(it).toString();
                    if (!cfg.cellItems.contains(id)) {
                        cfg.cellItems.add(id);
                        changed = true;
                    }
                }
                if (changed) ModConfig.save();
                SellMacro.start(true);
                if (SellMacro.running()) {
                    status = "Verkaufe Loot (/sell) ...";
                    ph = Ph.SELL_WAIT;
                } else {
                    sellPending = false;
                    say("Verkaufs-Makro konnte nicht starten.", Formatting.YELLOW);
                    ph = Ph.WAIT;
                }
                timer = 0;
            }
            case SELL_WAIT -> {
                if (!SellMacro.running() || timer > 3600) {
                    sellPending = false;
                    status = "Loot verkauft.";
                    ph = Ph.WAIT;
                    timer = 0;
                }
            }
            case ORD_CMD -> {
                if (mc.currentScreen != null) {
                    if (screenOpen(mc, p)) p.closeHandledScreen();
                    return;
                }
                delItem = queue.peekFirst();
                if (delItem == null) {
                    ph = afterQueue();
                    timer = 0;
                    return;
                }
                if (countItem(p, delItem) <= 0) {
                    // Gedropptes wird noch aufgesammelt: kurz warten, dann weiter liefern
                    if (groundWait < 12 && groundItems(mc, p, delItem)) { // 12 x 5 Ticks = 3 s
                        groundWait++;
                        cool = 5;
                        status = "Warte auf aufgesammelte " + delItem.getName().getString() + " ...";
                        return;
                    }
                    queue.pollFirst();
                    delTries = 0;
                    delFallback = false;
                    groundWait = 0;
                    return;
                }
                groundWait = 0;
                pickupTried = false;
                listSig = -1;
                listStable = 0;
                // Ziel "Spieler" ohne Namen: wie "teuerste Order" behandeln
                String arg = (targetOf(delItem) == 0 || playerOf(delItem).isEmpty()) ? itemArg(delItem) : playerOf(delItem);
                p.networkHandler.sendChatCommand("order " + arg);
                ordPages = 0;
                ordRetries = 0;
                ordPending = false;
                reused = false;
                ph = Ph.ORD_LIST;
                timer = 0;
                status = "/order " + arg;
            }
            case ORD_LIST -> {
                if (!screenOpen(mc, p)) {
                    if (timer > 60) noOrder(mc, p, "Order-Menü ging nicht auf");
                    return;
                }
                if (ordPending) { // nach dem Umblaettern auf neuen Inhalt warten
                    if (timer < 3) return;
                    if (orderPageSig(p) == ordSigBefore) {
                        if (timer < 14) return;
                        if (ordRetries < 3) { // Klick evtl. verschluckt
                            Slot again = findNextOrderPage(p);
                            if (again != null) {
                                click(mc, p, again.id, SlotActionType.PICKUP);
                                ordRetries++;
                                timer = 0;
                                return;
                            }
                        }
                        noOrder(mc, p, "Keine normale Order für " + delItem.getName().getString()
                                + " gefunden (" + (ordPages + 1) + " Seiten durchsucht)");
                        return;
                    }
                    ordPending = false;
                    ordRetries = 0;
                    listSig = -1;
                    listStable = 0;
                    timer = 0;
                    return;
                }
                // Inhalt laedt nach / aktualisiert sich nach einer Lieferung: erst klicken, wenn die Liste ruhig ist
                int sigNow = orderPageSig(p);
                if (sigNow != listSig) {
                    listSig = sigNow;
                    listStable = 0;
                } else {
                    listStable++;
                }
                if (listStable < (ordPages == 0 ? 8 : 4) && timer < 60) return;
                if (!dumpedOrder) {
                    dumpedOrder = true;
                    dump(mc, p, "order-dump.txt");
                }
                Slot best = pickOrder(p, delItem, targetOf(delItem));
                if (best == null) { // nur Bone Blocks / Bone Meal o. ae. auf dieser Seite: weiterblaettern
                    Slot next = findNextOrderPage(p);
                    if (next == null && ordPages == 0 && timer < 100) return; // Liste laedt evtl. noch (leer + Platzhalter)
                    if (next == null || ordPages >= 40) {
                        noOrder(mc, p, "Keine passende Order für " + delItem.getName().getString() + " gefunden");
                        return;
                    }
                    ordSigBefore = orderPageSig(p);
                    click(mc, p, next.id, SlotActionType.PICKUP);
                    ordPages++;
                    ordRetries = 0;
                    ordPending = true;
                    timer = 0;
                    status = "Suche Order für " + delItem.getName().getString() + ": Seite " + (ordPages + 1) + " ...";
                    return;
                }
                // Klick nur, wenn das Inventar gerade nicht mehr ruckelt (sonst verwirft der Server den Klick)
                if (!invStable(p, delItem) && timer < 80) return;
                beforeCount = countItem(p, delItem);
                click(mc, p, best.id, SlotActionType.PICKUP);
                status = "Order gewählt, liefere " + delItem.getName().getString() + " ...";
                ph = Ph.ORD_AFTER;
                timer = 0;
            }
            case ORD_AFTER -> {
                if (timer < 6) return;
                if (countItem(p, delItem) < beforeCount) { // schon automatisch geliefert
                    delivered(p, beforeCount - countItem(p, delItem));
                    return;
                }
                if (screenOpen(mc, p)) {
                    if (!dumpedDeliver) {
                        dumpedDeliver = true;
                        dump(mc, p, "order-deliver-dump.txt");
                    }
                    ph = Ph.ORD_DELIVER;
                    timer = 0;
                    delStage = 0;
                    delMoves = 0;
                    delStuck = 0;
                    delLast = -1;
                } else if (timer > 30) {
                    retryOrFail(mc, p, "Nach dem Klick auf die Order passierte nichts");
                }
            }
            case ORD_DELIVER -> {
                if (!screenOpen(mc, p)) {
                    ph = Ph.ORD_VERIFY;
                    timer = 0;
                    return;
                }
                if (delStage == 0) { // 1) orange Kiste "Ganzes Inventar liefern"
                    if (timer < 4) return; // Menue laedt nach
                    Slot all = findDeliverAll(p);
                    if (all == null) {
                        if (timer > 40) retryOrFail(mc, p, "Kiste \"Ganzes Inventar liefern\" nicht gefunden");
                        return;
                    }
                    if (!invStable(p, delItem) && timer < 60) return;
                    beforeCount = countItem(p, delItem);
                    click(mc, p, all.id, SlotActionType.PICKUP);
                    allClicks = 1;
                    confirmClicks = 0;
                    delStage = 1;
                    timer = 0;
                } else if (delStage == 1) { // 2) gruener Haken "Bestaetigen" (vorher rotes X)
                    if (timer < 3) return;
                    Slot conf = findConfirm(p);
                    if (conf != null) {
                        click(mc, p, conf.id, SlotActionType.PICKUP);
                        confirmClicks = 1;
                        delStage = 2;
                        timer = 0;
                    } else if (timer % 20 == 0) {
                        // Der Klick auf die Kiste wurde evtl. verschluckt: nochmal, bis zu 3 Mal
                        Slot all = findDeliverAll(p);
                        if (all != null && allClicks < 3) {
                            click(mc, p, all.id, SlotActionType.PICKUP);
                            allClicks++;
                        } else if (timer > 100) {
                            ph = Ph.ORD_VERIFY;
                            timer = 0;
                        }
                    }
                } else { // 3) Bestaetigung abwarten, bei Bedarf nochmal klicken
                    if (countItem(p, delItem) < beforeCount) {
                        ph = Ph.ORD_VERIFY;
                        timer = 0;
                    } else if (timer % 20 == 0) {
                        Slot conf = findConfirm(p);
                        if (conf != null && confirmClicks < 3) {
                            click(mc, p, conf.id, SlotActionType.PICKUP);
                            confirmClicks++;
                        } else if (timer >= 60) {
                            ph = Ph.ORD_VERIFY;
                            timer = 0;
                        }
                    }
                }
            }
            case ORD_VERIFY -> {
                // Menue NICHT schliessen: ob geliefert wurde, sieht man am Inventar
                int now = countItem(p, delItem);
                if (now < beforeCount) {
                    delivered(p, beforeCount - now);
                    return;
                }
                if (timer < 30) return; // Server braucht evtl. etwas
                retryOrFail(mc, p, "Liefern hat nicht geklappt (siehe order-deliver-dump.txt)");
            }
            case ORD_NEXT -> orderNextTick(mc, p);
        }
    }

    /**
     * Nach einer Lieferung: im Order-Menue bleiben und wieder die teuerste Order waehlen, so lange Knochen ins
     * Inventar kommen. Kommen laenger als 2 Sekunden keine mehr, ist Schluss.
     */
    private static void orderNextTick(MinecraftClient mc, ClientPlayerEntity p) {
        if (delItem == null) {
            ph = Ph.WAIT;
            return;
        }
        int have = countItem(p, delItem);
        if (have <= 0) {
            // Kurz keine Knochen: sie werden gerade wieder aufgesammelt. Ohne Fortschritt nach 2 s ist Schluss.
            int ground = groundCount(mc, p, delItem);
            if (ground != nextSig) {
                nextSig = ground;
                nextWait = 0;
            }
            if (++nextWait < 60) { // 3 Sekunden ohne neue Knochen = Ende
                status = "Warte auf Knochen im Inventar ...";
                return;
            }
            if (ground > 0 && !pickupTried) { // evtl. wird bei offenem Menue nicht aufgesammelt: einmal schliessen
                pickupTried = true;
                nextSig = -1;
                nextWait = 0;
                log("Knochen liegen noch am Boden, Menue wird geschlossen zum Aufsammeln");
                if (screenOpen(mc, p)) p.closeHandledScreen();
                groundWait = 0;
                ph = Ph.ORD_CMD;
                timer = 0;
                return;
            }
            say("Keine Knochen mehr im Inventar - Liefern beendet.", Formatting.GRAY);
            if (screenOpen(mc, p)) p.closeHandledScreen();
            nextSig = -1;
            nextWait = 0;
            pickupTried = false;
            queue.pollFirst();
            delTries = 0;
            delFallback = false;
            groundWait = 0;
            ph = afterQueue();
            timer = 0;
            return;
        }
        nextSig = -1;
        nextWait = 0;
        pickupTried = false;
        if (!screenOpen(mc, p)) { // evtl. nur kurz beim Menuewechsel: ein Moment abwarten, dann /order neu
            if (++unkWait < 10) return;
            unkWait = 0;
            ph = Ph.ORD_CMD;
            timer = 0;
            return;
        }
        if (++unkWait < 6) return; // Menue aktualisiert sich
        if (!dumpedAfter) {
            dumpedAfter = true;
            dump(mc, p, "order-after-dump.txt"); // so sieht das Menue nach dem Liefern aus
        }
        if (findDeliverAll(p) != null) { // direkt wieder im Liefer-Menue
            log("Nach Lieferung: Liefer-Menue");
            reused = true;
            unkWait = 0;
            ph = Ph.ORD_DELIVER;
            delStage = 0;
            timer = 0;
            return;
        }
        if (pickOrder(p, delItem, targetOf(delItem)) != null || findNextOrderPage(p) != null) { // Order-Liste
            log("Nach Lieferung: Order-Liste, waehle wieder die teuerste Order");
            reused = true;
            unkWait = 0;
            ordPages = 0;
            ordRetries = 0;
            ordPending = false;
            listSig = -1;
            listStable = 0;
            ph = Ph.ORD_LIST;
            timer = 0;
            return;
        }
        if (unkWait > 40) { // unbekanntes Menue: schliessen und /order neu
            log("Nach Lieferung: unbekanntes Menue, oeffne /order neu");
            unkWait = 0;
            p.closeHandledScreen();
            ph = Ph.ORD_CMD;
            timer = 0;
        }
    }

    /** Keine Order gefunden: bei Spieler-Ziel auf die teuerste Order ausweichen, sonst aufgeben. */
    private static void noOrder(MinecraftClient mc, ClientPlayerEntity p, String why) {
        if (!delFallback && qTarget.getOrDefault(delItem, vTarget) != 0) {
            delFallback = true;
            say("Keine Order von " + playerOf(delItem) + " - nehme die teuerste Order.", Formatting.YELLOW);
            if (screenOpen(mc, p)) p.closeHandledScreen();
            ph = Ph.ORD_CMD;
            timer = 0;
            return;
        }
        retryOrFail(mc, p, why);
    }

    /** Wurde ein weiterbenutztes Menue nicht mehr angenommen, einmal ganz neu /order oeffnen, sonst aufgeben. */
    private static void retryOrFail(MinecraftClient mc, ClientPlayerEntity p, String why) {
        if (reused && ++delTries < 60) {
            reused = false;
            if (screenOpen(mc, p)) p.closeHandledScreen();
            ph = Ph.ORD_CMD;
            timer = 0;
            return;
        }
        failOrder(mc, p, why);
    }

    // ------------------------------------------------------------------ Herausnehmen
    private static boolean pageHasLaterItems(ClientPlayerEntity p, int maxIdx) {
        for (Slot s : storage(p)) {
            ItemStack st = s.getStack();
            if (!st.isEmpty() && cur.indexOf(st.getItem()) > maxIdx) return true;
        }
        return false;
    }

    /** Ein freier Slot im Spieler-Inventar (Slot-Id im offenen Menue), sonst null. */
    private static Slot freePlayerSlot(ClientPlayerEntity p) {
        for (Slot s : p.currentScreenHandler.slots) {
            if (s.inventory instanceof PlayerInventory && s.getStack().isEmpty() && s.id >= 0) {
                // nur Haupt-Inventar und Hotbar (36 Slots), keine Ruestung/Offhand
                if (s.getIndex() >= 0 && s.getIndex() < 36) return s;
            }
        }
        return null;
    }

    /** Anzahl aller Items im Inventar, die aus dem Spawner raus sollen. */
    private static int extractInInventory(ClientPlayerEntity p) {
        int n = 0;
        for (Item it : takeItems) n += countItem(p, it);
        return n;
    }

    private static void takeTick(MinecraftClient mc, ClientPlayerEntity p, ModConfig cfg) {
        // Haengt nach einem Klick ein Stack am Mauszeiger, sofort in einen freien Slot legen
        if (!p.currentScreenHandler.getCursorStack().isEmpty()) {
            // Nach dem Klick auf den Drop-Knopf haengt er kurz (bis der Server korrigiert) am Mauszeiger. Das ist
            // KEIN volles Inventar: einfach abwarten.
            if (cur == Type.SKELETON && !dropBroken && cursorWait++ < 40) return;
            Slot dst = freePlayerSlot(p);
            if (dst == null) {
                finishTake(false, "Inventar voll - liefere erst ab");
                return;
            }
            click(mc, p, dst.id, SlotActionType.PICKUP);
            return;
        }
        cursorWait = 0;
        if (timer > 12000) { // 10 min
            dump(mc, p, "spawner-dump-fehler.txt");
            finishTake(false, "Zeitlimit beim Leeren (10 min, Menü steht in spawner-dump-fehler.txt)");
            return;
        }
        if (!screenOpen(mc, p)) {
            finishTake(false, "Menü wurde geschlossen");
            return;
        }
        // Skelett-Spawner: schnelles Seiten-Droppen (Knochen), stoppt bei der ersten Seite mit Pfeilen
        if (cur == Type.SKELETON && !dropBroken && !clickOnly) {
            if (skeletonDropTick(mc, p, cfg)) return;
        }
        int free = freeSlots(p);
        int maxIdx = -1;
        for (Item it : takeItems) maxIdx = Math.max(maxIdx, cur.indexOf(it));

        List<Slot> ex = new ArrayList<>();
        int nonEmpty = 0, sig = 0;
        for (Slot s : storage(p)) {
            ItemStack st = s.getStack();
            if (st.isEmpty()) continue;
            nonEmpty++;
            sig += st.getCount() + s.id;
            if (isExtract(st.getItem())) ex.add(s);
        }

        if (nonEmpty > 0) emptyWait = 0;
        if (nonEmpty == 0 && emptyWait < 10) { // Inhalt laedt evtl. noch nach: nicht sofort "leer" melden
            emptyWait++;
            return;
        }
        if (ex.isEmpty()) {
            // Auf dieser Seite ist nichts (mehr) von den Items, die raus sollen: naechste Seite oder fertig
            Head h = readHead(p);
            if (h == null || h.page() >= h.pages() || pageHasLaterItems(p, maxIdx)) {
                finishTake(true, null);
                return;
            }
            int next = findButton(p, "näch|naech|next|weiter", 41);
            if (next < 0) {
                finishTake(true, null);
                return;
            }
            click(mc, p, next, SlotActionType.PICKUP);
            lastSlot = -1;
            stuck = 0;
            lastDropSig = -1;
            dropFail = 0;
            cool = 8;
            return;
        }

        // 1) Ganze Seite droppen (schnellste Variante): nur wenn ausschliesslich rauszunehmende Items auf der Seite
        //    liegen und alles ins Inventar passt. Klappt es nicht, geht es automatisch per Klick weiter.
        boolean pure = ex.size() == nonEmpty;
        int inv = extractInInventory(p);
        if (cfg.lootTakeMode == 0 && pure && !dropBroken && free >= Math.min(nonEmpty, 4)) {
            // Erfolg = die Seite hat sich geaendert ODER es sind mehr Items im Inventar als vor dem letzten Droppen.
            // (Zwei volle Seiten sehen identisch aus - nur die Seite zu vergleichen wuerde faelschlich Fehler melden.)
            if (lastDropSig != -1 && sig == lastDropSig && inv <= lastDropInv) {
                if (++dropFail >= 2) {
                    dropBroken = true;
                    dump(mc, p, "spawner-dump-fehler.txt");
                    say("Seite droppen wirkt nicht - nehme die Items einzeln heraus.", Formatting.YELLOW);
                    return;
                }
            } else {
                dropFail = 0;
            }
            int id = findButton(p, "dropp|drop|wegwerf|auswerf|rauswerf", 44);
            if (id < 0) {
                dropBroken = true;
                dump(mc, p, "spawner-dump-fehler.txt");
                say("Drop-Knopf nicht gefunden - nehme die Items einzeln heraus.", Formatting.YELLOW);
                return;
            }
            lastDropSig = sig;
            lastDropInv = inv;
            drops++;
            status = cur.label + ": Seite gedroppt (" + drops + ") ...";
            click(mc, p, id, SlotActionType.PICKUP);
            cool = 30; // Items einsammeln lassen
            return;
        }

        // 2) Einzeln herausnehmen (Shift-Klick, ersatzweise aufnehmen + ins Inventar legen)
        if (free == 0) {
            finishTake(false, "Inventar voll - liefere erst ab");
            return;
        }
        Slot s = ex.get(0);
        ItemStack st = s.getStack();
        if (s.id == lastSlot && st.getCount() == lastCount) {
            if (++stuck >= 5) {
                stuck = 0;
                lastSlot = -1;
                if (clickMethod == 0) {
                    clickMethod = 1;
                    say("Normaler Klick wirkt nicht - versuche Shift-Klick.", Formatting.YELLOW);
                } else {
                    dump(mc, p, "spawner-dump-fehler.txt");
                    finishTake(false, "Items lassen sich nicht herausnehmen (siehe spawner-dump-fehler.txt)");
                }
                return;
            }
        } else {
            lastSlot = s.id;
            lastCount = st.getCount();
            stuck = 0;
        }
        status = cur.label + ": nehme " + st.getName().getString() + " heraus ...";
        click(mc, p, s.id, clickMethod == 0 ? SlotActionType.PICKUP : SlotActionType.QUICK_MOVE);
        cool = 0; // ein Klick pro Tick
    }

    /**
     * Skelett-Spawner schnell leeren: "Ganze Seite droppen" klicken, sobald sich die Seite geaendert hat, gleich wieder.
     * Knochen kommen zuerst, Pfeile danach. Sobald eine Seite mit Pfeilen kommt (auch nur 16), wird sie nicht
     * gedroppt: die uebrigen Knochen darauf werden einzeln genommen und der Spawner gilt als geleert.
     * Gibt true zurueck, wenn dieser Tick verbraucht ist; false = normale Entnahme per Klick uebernimmt.
     */
    /** Knochen im Inventar + am Boden (frisch gedroppt): waechst nach jedem erfolgreichen Droppen, auch bei vollem Inventar. */
    private static int boneTotal(MinecraftClient mc, ClientPlayerEntity p) {
        return countItem(p, cur.item(0)) + groundCount(mc, p, cur.item(0));
    }

    /**
     * Skelett-Spawner: "Seite droppen" klicken, bis auf einer Seite zum allerersten Mal Pfeile liegen. Nur echte Pfeile
     * beenden das Droppen (andere Gegenstaende nicht), und "leer" gilt erst nach laengerem Warten.
     */
    private static boolean skeletonDropTick(MinecraftClient mc, ClientPlayerEntity p, ModConfig cfg) {
        int nonEmpty = 0, sig = 0, bones = 0, arrows = 0;
        java.util.TreeMap<String, Integer> ids = new java.util.TreeMap<>();
        for (Slot s : storage(p)) {
            ItemStack st = s.getStack();
            if (st.isEmpty()) continue;
            nonEmpty++;
            sig += st.getCount() * 31 + s.id;
            String id = Registries.ITEM.getId(st.getItem()).toString(); // z. B. minecraft:bone / minecraft:arrow
            ids.merge(id, 1, Integer::sum);
            String path = Registries.ITEM.getId(st.getItem()).getPath();
            if (path.contains("arrow")) arrows++;
            else if (path.equals("bone")) bones++;
        }
        Head h = readHead(p);
        int pageKey = ((sig * 31 + nonEmpty) * 31 + (h == null ? -1 : h.pages())) * 31 + (h == null ? 0 : h.util());

        if (dropPending) {
            boolean changed = pageKey != dropKey || nonEmpty == 0;
            if (!changed && ++dropWait >= 10) {
                if (boneTotal(mc, p) > dropInv) {
                    changed = true; // Knochen mehr da: Seite wurde gedroppt (zwei volle Seiten sehen gleich aus)
                } else if (++dropTries >= 30) {
                    dump(mc, p, "spawner-dump-fehler.txt");
                    finishTake(false, "Seite droppen wirkt nicht (siehe spawner-dump-fehler.txt) - versuche es gleich nochmal");
                    return true;
                } else {
                    int id = findButton(p, "dropp|drop|wegwerf|auswerf|rauswerf", 44);
                    if (id >= 0) click(mc, p, id, SlotActionType.PICKUP);
                    log("Drop-Klick wiederholt (Versuch " + dropTries + ")");
                    dropWait = 0;
                    return true;
                }
            }
            if (!changed) return true;
            dropPending = false;
            dropTries = 0;
            dropWait = 0;
            drops++;
        }

        if (nonEmpty == 0) {
            boolean surelyEmpty = h != null && h.util() == 0 && drops > 0;
            boolean mayHaveMore = h != null && !surelyEmpty && (h.util() > 0 || h.pages() > 1);
            emptyWait++;
            if (mayHaveMore && emptyWait % 40 == 0 && emptyWait < 400) {
                // Seite leer, aber der Spawner ist laut Auslastung/Seitenzahl nicht leer: Seite wechseln
                int id = h.page() > 1 ? findButton(p, "zurück|zurueck|vorher|prev|back", -1)
                        : findButton(p, "näch|naech|next|weiter", 41);
                log("Leere Seite, Auslastung " + h.util() + "%, Seite " + h.page() + "/" + h.pages() + " - wechsle Seite");
                if (id >= 0) click(mc, p, id, SlotActionType.PICKUP);
                return true;
            }
            if (emptyWait < (surelyEmpty ? 30 : mayHaveMore ? 400 : 100)) return true;
            log("Seite leer, Auslastung " + (h == null ? "?" : h.util() + "%") + ", Seite "
                    + (h == null ? "?" : h.page() + "/" + h.pages()));
            if (mayHaveMore) {
                finishTake(false, "Seite leer, aber Auslastung " + h.util() + " % - versuche es gleich nochmal");
                return true;
            }
            say("Skelett-Spawner leer (" + drops + " Seiten gedroppt).", Formatting.GREEN);
            finishTake(true, null);
            return true;
        }
        emptyWait = 0;

        if (arrows > 0 && !cfg.lootSkeletonDropArrows) {
            // Allererste Seite mit Pfeilen: hier wird nicht mehr gedroppt, der Spawner wird verlassen.
            log("Pfeile gefunden: " + ids);
            say("Erste Pfeile erreicht nach " + drops + " gedroppten Seiten - fertig.", Formatting.GREEN);
            finishTake(true, null);
            return true;
        }

        int id = findButton(p, "dropp|drop|wegwerf|auswerf|rauswerf", 44);
        if (id < 0) {
            dump(mc, p, "spawner-dump-fehler.txt");
            finishTake(false, "Drop-Knopf nicht gefunden (siehe spawner-dump-fehler.txt)");
            return true;
        }
        dropKey = pageKey;
        dropInv = boneTotal(mc, p);
        dropWait = 0;
        dropPending = true;
        log("Drop " + (drops + 1) + ": Seite " + (h == null ? "?" : h.page() + "/" + h.pages()) + ", Auslastung "
                + (h == null ? "?" : h.util() + "%") + ", Items " + ids);
        status = cur.label + ": Seite gedroppt (" + (drops + 1) + ") ...";
        click(mc, p, id, SlotActionType.PICKUP);
        return true;
    }

    private static void finishTake(boolean complete, String msg) {
        takeComplete = complete;
        if (msg != null) say(msg, complete ? Formatting.YELLOW : Formatting.RED);
        if (complete) emptying.remove(target); else emptying.add(target);
        finishVisit();
        if (drops > 0) cool = 12; // Gedropptes kurz einsammeln lassen, bevor das Menue schliesst
    }

    /** Spawner schliessen und naechsten Besuch planen. */
    private static void finishVisit() {
        long interval = Math.max(1, ModConfig.get().lootIntervalMin) * 60_000L;
        if (takeComplete) {
            // Nach dem Leeren dauert es mindestens einen Teil der Fuellzeit (mehr Stacks = schneller)
            long afterEmpty = (long) (0.5 * cur.hours * 3_600_000.0 / curStack);
            pendingNext = Math.max(interval, afterEmpty);
        } else {
            pendingNext = 5_000; // nicht fertig geworden (z. B. Inventar voll): nach dem Abliefern gleich weiter
        }
        ph = Ph.CLOSING;
        timer = 0;
    }

    // ------------------------------------------------------------------ Liefern
    private static void delivered(ClientPlayerEntity p, int n) {
        MinecraftClient mc = MinecraftClient.getInstance();
        String key = itemArg(delItem);
        delivered.merge(key, (long) n, Long::sum);
        say(n + "x " + delItem.getName().getString() + " in Order geliefert (gesamt "
                + delivered.get(key) + ").", Formatting.GREEN);
        groundWait = 0;
        nextSig = -1;
        nextWait = 0;
        unkWait = 0;
        pickupTried = false;
        if ((countItem(p, delItem) > 0 || groundItems(mc, p, delItem)) && ++delTries < 60) {
            ph = Ph.ORD_NEXT; // im Order-Menue bleiben und gleich weiterliefern
        } else {
            if (screenOpen(mc, p)) p.closeHandledScreen();
            queue.pollFirst();
            delTries = 0;
            delFallback = false;
            ph = afterQueue();
        }
        timer = 0;
    }

    private static void failOrder(MinecraftClient mc, ClientPlayerEntity p, String why) {
        say(why, Formatting.RED);
        if (screenOpen(mc, p)) p.closeHandledScreen();
        queue.pollFirst();
        delTries = 0;
        delFallback = false;
        reused = false;
        ph = afterQueue();
        timer = 0;
    }
}
