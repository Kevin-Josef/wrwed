MapArtAssist 1.27.2 - /sell-Menue
Fehler aus dem Video: Alle ~35 Shift-Klicks kamen im selben Tick an, der Server hat nur ca. 3 davon angenommen und den
Rest verworfen. Danach stimmte die Anzeige nicht mehr mit dem Server ueberein, der gruene Haken wurde ignoriert.
- Items werden jetzt 2 pro Tick hineingeschoben (sinkt automatisch auf 1 pro Tick, wenn der Server Klicks verwirft).
- Danach wird 6 Ticks gewartet, bis Server und Anzeige uebereinstimmen; erst dann wird geprueft, was wirklich im
  Menue liegt. Ist noch Platz und liegt noch etwas im Inventar, wird nachgeschoben (bis zu 12 Runden).
- Erst dann kommt der Klick auf den gruenen Haken. Haengt der Haken noch am Mauszeiger, wird gewartet.
- Verkauft wird, wenn das Menue danach leer ist; sonst bis zu 3 Klicks, dann sell-dump.txt und Neuversuch.
- Neu: config/mapartassist/sell-log.txt meldet, wenn der Server Klicks verwirft.
Nicht gebaut/getestet.
