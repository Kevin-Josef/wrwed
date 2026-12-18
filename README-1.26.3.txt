MapArtAssist 1.26.3
SKELETT-SPAWNER LEEREN
- Droppen hoert NUR auf, wenn auf einer Seite echte Pfeile liegen (vorher reichte irgendein Item, das kein Knochen ist).
- "Spawner leer" wird erst nach 5 s (bei Auslastung 0 % nach 1,5 s) ohne Items gemeldet, damit Lag nicht zu frueh beendet.
- Der Schutz "zu viele Knochen am Boden" aus 1.26.2 ist raus: es wird wirklich bis zur ersten Pfeil-Seite gedroppt.
- Droppen wird bis zu 10 Mal wiederholt, bevor die Mod aufgibt; Zeitlimit pro Besuch 10 Minuten.
- NEU: config/mapartassist/spawner-log.txt protokolliert jeden Drop (Seite, Auslastung, Knochen-/Pfeil-Stacks) und den
  genauen Grund fuers Aufhoeren. Wird bei jedem Start neu begonnen.
ORDER LIEFERN
- Nach dem Bestaetigen landet man wieder in der Order-Liste. Dort wartet die Mod, bis die Liste ruhig ist (nicht mehr
  nachlaedt), waehlt wieder die aktuell teuerste Bone-Order (die alte, falls noch nicht voll, sonst die naechste),
  Ganzes Inventar liefern, Bestaetigen ... und das immer wieder.
- Ende, wenn 2 Sekunden lang keine Knochen mehr ins Inventar kommen (kurze Pause direkt nach dem Liefern wird
  eingerechnet). Liegen dann noch Knochen am Boden, wird das Menue einmal geschlossen, damit sie aufgesammelt werden.
- Ist das Menue nach dem Liefern unbekannt oder zu, wird /order bone neu eingegeben.
- NEU: order-after-dump.txt zeigt, wie das Menue direkt nach dem Liefern aussieht.
- Nicht gebaut/getestet. Bei Problemen spawner-log.txt, order-after-dump.txt und order-deliver-dump.txt schicken.
