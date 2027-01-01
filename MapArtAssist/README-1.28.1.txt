MapArtAssist 1.28.1 - Skelett-Spawner + Order + /sell (alles in einer Version)
(Im Menue Makros > Spawner-Loot steht oben "v1.28.1": so erkennst du, dass die richtige Jar laeuft.)

SPAWNER-LOOT-MENUE (nur Skelett-Spawner)
- Schalter "Skelett-Spawner-Makro laeuft"
- Droppen: "nur bis zu den ersten Pfeilen" oder "kompletter Spawner-Inhalt"
- Schalter "Bones danach in eine Order liefern"
- Ziel: "teuerste Bone-Order" oder "Order eines Spielers" (Textfeld fuer den Namen; keine Order des Spielers ->
  teuerste Bone-Order)
- Regler "Leeren ab" / "Pruefen alle", Knoepfe "Jetzt leeren" und "Spawner in der Naehe suchen"
ABLAUF: alle Spawner leeren, dann /order -> teuerste Bone-Order -> Ganzes Inventar liefern -> Bestaetigen -> zurueck
in der Liste wieder die teuerste Bone-Order ... Ende, wenn 3 Sekunden keine neuen Bones ins Inventar kommen.
Die Order-Liste laedt nach einer Lieferung kurz leer: die Mod wartet bis zu 5 s statt aufzugeben.
Droppen: echte Pfeil-Erkennung ueber die Item-ID, Cursor-Stack nach dem Drop-Klick wird abgewartet
(kein "Inventar voll" mehr), leere Seiten fuehren nicht mehr zu "fertig".

/SELL-MENUE
- Menue bleibt offen, Items hinein, gruener Haken unten rechts, warten bis leer, naechste Runde.
- Selbstanpassendes Tempo: Runden zu 6 Stacks, Abgleich mit dem Server; verwirft er Klicks, wird der Abstand
  verdoppelt, danach Wechsel auf "Stack aufnehmen und ablegen". Log: config/mapartassist/sell-log.txt.

Logs: config/mapartassist/spawner-log.txt, sell-log.txt, order-after-dump.txt.
Nicht gebaut/getestet (Quelltext auf Syntax geprueft).
