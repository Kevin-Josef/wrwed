MapArtAssist 1.26.2
SKELETT-SPAWNER LEEREN
- Es wird so lange "Seite droppen" geklickt, bis auf einer Seite zum ersten Mal Pfeile (etwas anderes als Knochen) kommen.
  Dort ist Schluss: die uebrigen Knochen dieser Seite werden einzeln genommen, dann geht es aus dem Spawner raus.
- Kein Stopp mehr bei vollem Inventar: gedroppte Knochen bleiben am Boden liegen und werden beim Liefern aufgesammelt.
  Nur bei extrem vielen Knochen am Boden (ueber 40.000) wird zwischendurch abgeliefert und danach weitergeleert.
- Erfolg beim Droppen wird jetzt an "Knochen im Inventar + am Boden" erkannt, nicht mehr nur am Inventar
  (bei vollem Inventar wuchs das Inventar nicht und die Mod hielt das faelschlich fuer einen Fehler).
- Erst werden alle Spawner in Reichweite geleert, danach wird einmal alles abgeliefert.
ORDER LIEFERN
- Die Mod bleibt im Order-Menue: nach dem Bestaetigen wird nicht mehr rausgegangen und /order neu eingegeben, sondern
  im offenen Menue gleich die naechste Order gewaehlt (nur wenn sich das Menue selbst schliesst, wird /order neu getippt).
  Das geht so lange, bis keine Knochen mehr im Inventar sind und auch keine mehr am Boden liegen (bis zu 8 s Warten).
- "Bestaetigen" wird zuverlaessiger getroffen: geklickt wird erst, wenn sich das Inventar nicht mehr aendert
  (der Server verwirft sonst Klicks waehrend Items aufgesammelt werden). Wurde der Klick auf die Kiste oder auf
  "Bestaetigen" verschluckt, wird bis zu 3 Mal wiederholt.
- Ziel "Spieler: teuerste/billigste": gibt es fuer den Spieler keine Order (oder oeffnet sich kein Menue), wird
  automatisch in die teuerste Order (/order bone) geliefert.
- Nicht gebaut/getestet. Bei Problemen: order-deliver-dump.txt und spawner-dump-fehler.txt schicken.
