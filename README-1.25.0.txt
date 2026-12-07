==== 1.25.0 ====
SPAWNER-LOOT: LEEREN REPARIERT
- "Jetzt leeren" (frueher "Alle Spawner jetzt pruefen"): startet das Makro bei Bedarf selbst, schliesst das Menue und
  leert JEDEN Spawner in Reichweite einmal, egal wie voll er ist (die Schwelle wird dabei ignoriert).
  Vorher ging er bei < Schwelle einfach wieder raus.
- Entnahme: Seite droppen, wenn nur rauszunehmende Items auf der Seite liegen und alles ins Inventar passt.
  Sonst (oder wenn Droppen nicht wirkt / Knopf fehlt) automatisch Shift-Klick. Wirkt der nicht, wird
  aufnehmen + ins Inventar legen versucht. Der "kaputt"-Merker war vorher dauerhaft, jetzt gilt er nur je Besuch.
- Shift-Klick schneller (alle 2 Ticks ein Klick).
- Bei jedem Fehlschlag wird das Menue nach config/mapartassist/spawner-dump-fehler.txt geschrieben.

SPAWNER EINZELN EINSTELLEN
- Spawner-Loot > "Einzeln ..." oeffnet die Liste aller bekannten Spawner (Koordinaten, letzte Meldung).
  Ein Klick = eigenes Fenster fuer diesen Spawner: je Loot-Item Zaehlen/Verkaufen/Order, Order-Ziel
  (teuerste / Spieler), Spielername, Leeren ab Auslastung. "Eigene Einstellungen: AUS" = Standard des Typs.
- Spawner erscheinen nach dem ersten Oeffnen oder ueber "Spawner in der Naehe suchen".
- Nicht gebaut/getestet (kein Gradle hier). Bitte bauen und Fehlermeldungen + spawner-dump-fehler.txt schicken.
