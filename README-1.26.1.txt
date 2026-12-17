MapArtAssist 1.26.1
ORDER LIEFERN (Menue "ORDER BELIEFERN")
- Ablauf jetzt wie von Hand: erst die orange Kiste "Ganzes Inventar liefern" klicken, dann (wenn statt dem roten X
  der gruene Haken "Bestaetigen" da ist) bestaetigen. Danach wieder /order bone, teuerste normale Bone-Order,
  Kiste, Bestaetigen ... so lange, bis keine Knochen mehr im Inventar sind und auch keine mehr am Boden liegen
  (bis zu 8 Sekunden Warten auf Aufgesammeltes, bis zu 60 Durchlaeufe).
SPAWNER LEEREN
- Ursache fuer "hoert zu frueh auf": Inventar war voll, weil das Liefern nicht klappte -> "Inventar voll".
  Das Liefern ist jetzt repariert, danach wird der Spawner automatisch weiter geleert.
- "Spawner leer" wird nicht mehr nach 0,4 s bei kurz leerer Seite (Lag) gemeldet, sondern erst nach 1,5 s
  oder sofort bei Auslastung 0 %. Zeitlimit pro Besuch 3 Minuten statt 1.
- Im Chat steht jetzt der Grund fuer jedes Aufhoeren (Pfeile erreicht / leer / Inventar voll) mit Seitenanzahl.
- Nicht gebaut/getestet. Bei Problemen: order-deliver-dump.txt und spawner-dump-fehler.txt schicken.
