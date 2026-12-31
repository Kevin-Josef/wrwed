MapArtAssist 1.27.1
SKELETT-SPAWNER (wahrscheinliche Hauptursache fuers zu fruehe Aufhoeren gefunden)
- Nach dem Klick auf "Ganze Seite droppen" haengt der Knopf kurz (bis der Server korrigiert) am Mauszeiger. Bei vollem
  Inventar hat die Mod das als "Inventar voll" gewertet und den Spawner verlassen. Jetzt wird das abgewartet.
- Pfeile/Knochen werden an der Item-ID erkannt (minecraft:arrow bzw. ...arrow, minecraft:bone). Im Log steht pro Drop,
  welche Item-IDs auf der Seite liegen.
- Ist eine Seite leer, der Spawner laut Auslastung/Seitenzahl aber nicht, wird die Seite gewechselt bzw. gewartet und
  NICHT "fertig" gemeldet, sondern spaeter weitergemacht.
- Kein Wechsel mehr auf das Einzeln-Herausnehmen: wirkt Droppen nicht (30 Versuche), wird gleich neu versucht.
VERKAUFEN (/sell)
- Das Menue bleibt offen: Items per Shift-Klick hinein, gruener Haken unten rechts klicken, warten bis das Menue leer
  ist, dann kommen neue Items sofort wieder hinein. Schliessen erst, wenn 2 s lang nichts mehr zu verkaufen da ist.
- Wird der Haken nicht gefunden, wird wie frueher durch Schliessen verkauft (sell-dump.txt hilft bei der Diagnose).
Nicht gebaut/getestet.
