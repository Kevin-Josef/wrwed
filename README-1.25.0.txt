==== 1.25.0 ====
SPAWNER-LOOT: LEEREN REPARIERT
- "Jetzt leeren" (frueher "Alle Spawner jetzt pruefen"): startet das Makro bei Bedarf selbst, schliesst das Menue und
  leert JEDEN Spawner in Reichweite einmal, egal wie voll er ist (die Schwelle wird dabei ignoriert).
  Vorher ging er bei < Schwelle einfach wieder raus.
- Entnahme: Seite droppen, wenn nur rauszunehmende Items auf der Seite liegen und alles ins Inventar passt.
  Sonst (oder wenn Droppen nicht wirkt / Knopf fehlt) automatisch Shift-Klick. Wirkt der nicht, wird
  aufnehmen + ins Inventar legen versucht. Der "kaputt"-Merker war vorher dauerhaft, jetzt gilt er nur je Besuch.
- Einzeln herausnehmen: zuerst normaler Klick (der Server legt das Item direkt ins Inventar), dann Shift-Klick.
  Haengt ein Stack am Mauszeiger, wird er in einen freien Slot gelegt. Alle 2 Ticks ein Klick.
- Droppen: wird auch bei fast vollem Inventar benutzt (mind. 4 freie Slots). Fehlerpruefung ueberarbeitet: zwei
  volle Seiten sehen gleich aus und wurden vorher faelschlich als "Droppen wirkt nicht" gewertet.
- Bei jedem Fehlschlag wird das Menue nach config/mapartassist/spawner-dump-fehler.txt geschrieben.

SPAWNER EINZELN EINSTELLEN
- Spawner-Loot > "Einzeln ..." oeffnet die Liste aller bekannten Spawner (Koordinaten, letzte Meldung).
  Ein Klick = eigenes Fenster fuer diesen Spawner: je Loot-Item Zaehlen/Verkaufen/Order, Order-Ziel
  (teuerste / Spieler), Spielername, Leeren ab Auslastung. "Eigene Einstellungen: AUS" = Standard des Typs.
- Spawner erscheinen nach dem ersten Oeffnen oder ueber "Spawner in der Naehe suchen".
- Nicht gebaut/getestet (kein Gradle hier). Bitte bauen und Fehlermeldungen + spawner-dump-fehler.txt schicken.
