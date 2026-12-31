MapArtAssist 1.26.0
SPAWNER-LOOT: SKELETT-SPAWNER SCHNELL LEEREN
- Neu: "Nur Skelett-Spawner" (Spawner-Loot > Mehr ...). Alle anderen Spawner-Typen werden in Ruhe gelassen.
- Skelett-Spawner: "Ganze Seite droppen" wird immer wieder geklickt, sobald sich die Seite geaendert hat
  (kein feste Wartezeit mehr). Es wird gedroppt, bis die erste Seite mit Pfeilen kommt (auch nur 16 Pfeile).
  Diese Seite wird nicht gedroppt; die restlichen Knochen darauf werden einzeln genommen, dann ist der Spawner fertig.
  Option "Pfeile: Seite mit Pfeilen auch droppen" droppt stattdessen alles bis der Spawner leer ist.
- Behoben: Der Spawner wurde oefter nur geoeffnet und sofort wieder verlassen, weil der Inhalt noch nicht geladen war
  oder der Kopf-Eintrag (Auslastung/Typ) nicht gelesen wurde. Jetzt wird auf den Inhalt gewartet, der Typ notfalls
  aus dem Loot erkannt (Knochen/Pfeile = Skelett) und fehlende Auslastung ignoriert.
- Einzelklick-Entnahme: ein Klick pro Tick statt alle 2 Ticks. Nach dem Droppen nur noch 12 statt 25 Ticks warten.
- Danach: /order bone -> die Order-Liste wird Seite fuer Seite durchgeblaettert (blauer Pfeil), bis normale Knochen
  (nicht Bone Block / Bone Meal) auftauchen. Es wird die teuerste normale Bone-Order dieser Seite gewaehlt
  (die Liste wird als nach Preis sortiert angenommen). Maximal 40 Seiten.
AUKTIONS-MAKRO
- Neu im Auktions-Tab: Preisfeld. Item in der Verkaufsliste (Name) anklicken, Betrag eintragen (200k, 1.5m, 240000)
  und "Preis setzen": das Item wird dann immer zu diesem Festpreis eingestellt statt zum guenstigsten Auktionspreis.
  Leer oder "auto" = wieder automatisch. Verkauft werden weiterhin nur volle Stacks von Items der Verkaufsliste
  (Item-Filter), nichts anderes aus dem Inventar.
- Nicht gebaut/getestet (kein Gradle hier). Bei Fehlern: spawner-dump.txt, order-dump.txt und
  spawner-dump-fehler.txt aus config/mapartassist/ schicken.
