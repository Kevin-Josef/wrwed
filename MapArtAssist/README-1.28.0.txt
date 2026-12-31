MapArtAssist 1.28.0 - Skelett-Spawner: Bones wieder in eine Order liefern
MENUE (Spawner-Loot):
- Schalter "Bones danach in eine Order liefern" (an).
- Ziel (Knopf):
    "teuerste Bone-Order"   -> /order bone, die teuerste Bone-Order
    "Order eines Spielers"  -> Textfeld fuer den Spielernamen, es wird /order <Name> eingegeben.
                               Gibt es keine Order dieses Spielers, wird in die teuerste Bone-Order geliefert.
- Droppen-Modus, "Leeren ab", "Pruefen alle", "Jetzt leeren", "Spawner suchen" wie bisher.
ABLAUF (wie im Video):
- Spawner leeren (bis zu den ersten Pfeilen oder komplett), alle Spawner in Reichweite, dann
- /order -> teuerste Bone-Order -> "Ganzes Inventar liefern" -> Bestaetigen -> zurueck in der Order-Liste wieder die
  teuerste Bone-Order ... immer weiter im Menue.
- Ende: 3 Sekunden lang keine neuen Bones im Inventar -> Menue schliessen, fertig.
- Die Order-Liste laedt nach einer Lieferung kurz leer (Platzhalter): die Mod wartet bis zu 5 s darauf, statt
  aufzugeben.
Nicht gebaut/getestet. Bei Problemen: config/mapartassist/spawner-log.txt, order-after-dump.txt, order-dump.txt schicken.
