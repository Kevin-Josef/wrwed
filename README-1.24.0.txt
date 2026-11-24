==== 1.24.0 ====
NEU: AUTO-RTP (Menue: Portal-Symbol oben rechts, oder Extras > Auto-RTP)
- Sendet /rtp, klickt im RTP-Menue die eingestellte Dimension (Overworld / Nether / End) an und wiederholt das,
  bis nach einem Teleport ein anderer Spieler in Reichweite des Spieler-ESP auftaucht (Reichweite: Tab Spieler-ESP).
- Dann stoppt es und meldet den Namen + Entfernung im Chat. Das Spieler-ESP muss dafuer nicht eingeschaltet sein.
- Bedienung: Menue-Schalter, Taste Numpad 3 (aenderbar), oder Befehl:
    /rtpmacro              startet mit der gespeicherten Dimension
    /rtpmacro overworld | nether | end   stellt die Dimension ein und startet
    /rtpmacro stop         stoppt
- Einstellungen: "Warten nach Teleport" (so lange wird nach Spielern gesucht, bevor wieder /rtp kommt) und
  "Pause nach Fehlversuch" (kein Menue wegen Cooldown, kein Teleport ...).
- Den Slot findet die Mod ueber den Item-Namen (Overworld/Nether/End), sonst ueber die Lage im Menue
  (3 Bloecke nebeneinander). Der Menue-Inhalt steht danach in config/mapartassist/rtp-dump.txt (Diagnose).
- Stoppt automatisch bei Tod, Verlassen des Servers oder 12 Fehlversuchen hintereinander.
- Nicht gebaut/getestet (kein Gradle hier). Bitte bauen und Fehlermeldungen schicken.

AUTO-RTP: UNSICHTBARKEIT BEIM FUND
- Sobald ein Spieler gefunden wird: kurzer Ping (immer) und Unsichtbarkeitstrank benutzen (Menue-Schalter, Standard an).
- Reihenfolge: Hotbar vor Inventar, Trank zum Trinken vor Wurftrank. Aus dem Inventar wird der Trank in den
  aktuellen Hotbar-Slot getauscht und danach zurueckgetauscht, der alte Slot wird wieder gewaehlt.
- Wurftrank wird nach unten auf die eigenen Fuesse geworfen (Blick wird danach zurueckgesetzt).
- Kein Trank dabei: nur Ping + Chatmeldung.

SPAWNER-SCHUTZ UEBERARBEITET
- Schleichen: Die Mod prueft jetzt, ob schon geschlichen wird (auch bei "Schleichen umschalten") und drueckt
  Shift nur, wenn es noetig ist. Vorher wurde im Umschalt-Modus jeden Tick neu umgeschaltet. Nach dem Abbau
  steht sie nur wieder auf, wenn sie selbst geschlichen ist.
- Zielen: Fuer jeden Spawner wird per Raycast ein Punkt mit freier Sicht gesucht (alle 6 Seiten, Gitter pro Seite).
  Verdeckte Spawner (z. B. diagonal im Kaefig) kommen dran, sobald die Sicht frei ist. Geht die Sicht verloren,
  wird zum naechsten Spawner gewechselt statt haengenzubleiben. Angegriffen wird nur, wenn das Fadenkreuz
  wirklich den Ziel-Spawner trifft.
- Tempo: Der Schleich-Schritt pro Spawner entfaellt. Nach dem letzten Abbau wird sofort verlassen, sobald alle
  Spawner im Inventar liegen (Zaehlung statt feste Wartezeit).
- Nicht gebaut/getestet. Bitte bauen und Fehlermeldungen schicken.

AUTO-RTP: SPIELER-ERKENNUNG
- Vorher wurde nur kurz direkt nach dem Teleport nach Spielern gesucht. Jetzt wird ab dem ersten Teleport in
  JEDER Phase (/rtp senden, Menue, Teleport, Warten) nach Spielern gesucht, mit denselben Regeln und demselben
  Radius wie das Spieler-ESP (Abstand Kamera -> Spieler, Spectator/Minimis ignoriert).
- Vor dem ersten Teleport wird nicht geprueft (am Start stehen oft schon andere herum).
- Beim Fund wird ein offenes RTP-Menue geschlossen.

ESP-FARBEN UND GLOW (neues Palette-Symbol oben rechts, Extras > ESP-Farben)
- Fuer Block-, Entity- und Spieler-ESP getrennt: eigene Umriss-Farbe, eigene Tracer-Farbe (sonst = Umriss-Farbe),
  Farbfeld + Hex + Voreinstellungen, "Standard" stellt die bisherigen Farben wieder her.
- Ohne "Eigene Farbe" bleiben die bisherigen Standardfarben (Bloecke/Entities je nach Typ, Spieler rot).
- Glow: an/aus und Breite 1-12 px, wirkt auf Umriss, Tracer und Punkte der jeweiligen ESP.

SPAWNER-LOOT (neues Truhen-Symbol oben rechts, Makros > Spawner-Loot, Befehl /spawnerloot [stop])
- Prueft die Spawner in Reichweite (4,4 Bloecke, dort stehst du AFK), oeffnet sie per Rechtsklick, liest Typ,
  Stackzahl und "Auslastung" aus dem Kopf-Item und leert nur Spawner ab der eingestellten Auslastung (Standard 90 %).
- Je Spawner-Typ und Loot-Item einstellbar: Zaehlen (liegen lassen) / Verkaufen ("Alles verkaufen"-Knopf) /
  Order (Items herausnehmen, /order <item> oeffnen, Order waehlen, liefern).
  Typen: Skeleton (Knochen, Pfeile), Creeper (Pulver), Blaze (Staebe), Golem (Eisen), Spider (String, Augen),
  Cow (Beef), Piglin (Nuggets, Fleisch). Fuellzeiten (6,55 / 7,68 / 7,68 / 19,2 / 4,8 / 12,8 / 4,27 h) stehen im Menue
  und bestimmen, wann ein geleerter Spawner wieder besucht wird (mindestens "Erneut pruefen nach").
- Reihenfolge je Besuch: erst Order-Items herausnehmen (Seitenweise, hoert auf, sobald spaetere Loot-Typen kommen),
  dann "Alles verkaufen" (nur wenn nichts zum Ordern mehr im Spawner liegt), dann Spawner schliessen und liefern.
- Order-Ziel: teuerste Order aller Spieler (/order <item>), oder teuerste/billigste Order eines Spielers
  (/order <Spielername>). Es wird exakt das Item genommen (Bone != Bone Block).
- Entnahme: Shift-Klick auf die Stacks (Standard) oder "Seite droppen" (nur wenn alle Stacks der Seite ins Inventar passen).
- Pausiert, solange Spawner-Schutz oder Auto-RTP aktiv ist. Bei vollem Inventar wird erst geliefert, dann geht es weiter.
- UNGEPRUEFT/GERATEN: Preis-Format der Orders, das Liefer-Menue nach dem Klick auf eine Order und der Bestaetigen-Knopf.
  Beim ersten Mal werden die Menues nach config/mapartassist/spawner-dump.txt, order-dump.txt und
  order-deliver-dump.txt geschrieben. Bitte schicken, falls etwas nicht passt.

SPAWNER-LOOT UEBERARBEITET
- Entnahme-Standard ist jetzt "Seite droppen" (der Shift-Klick wird im Spawner-Menue vermutlich blockiert; deshalb
  ist er nur noch die Alternative und wird fuer gemischte Seiten genutzt). Es werden nur Seiten gedroppt, auf denen
  ausschliesslich Items liegen, die raus sollen; dafuer muessen genug freie Inventar-Slots da sein
  (Meldung nennt "x noetig, y frei").
- Verkaufen = Items herausnehmen und mit dem normalen /sell-Makro verkaufen (die Items kommen automatisch in dessen
  Filterliste). Der Knopf "Alles verkaufen" im Spawner wird nicht mehr benutzt.
- Ein Spawner, der angefangen wurde, wird beim naechsten Besuch zu Ende geleert, egal wie die Auslastung dann ist.
- Chat/Status zeigen jetzt, was passiert (Typ, Auslastung, Plan) und woran es scheitert.
- Neuer Knopf "Alle Spawner jetzt pruefen".

ELYTRA (neues Fluegel-Symbol oben rechts, Extras > Elytra)
- "W in der Luft sperren": Mit angelegter Elytra und in der Luft hat W keine Wirkung, am Boden laeuft man normal.
  Gilt nicht im Wasser/Lava, an Leitern und im Creative-Flug. Standard: aus (Schalter im Elytra-Tab).
- Wird W beim Landen noch gehalten, zaehlt es sofort wieder.
