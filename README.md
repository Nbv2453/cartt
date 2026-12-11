# Auto Cart (Fabric 1.21.11)

Mit dem Bogen schießen -> die Mod berechnet, wo der Pfeil landet, baut dort eine Schiene
und setzt eine Lore darauf. Dazu gibt es ein Menü (Standardtaste: **Rechts-Shift**).

## Was die Mod kann

Reine **Client-Mod**: Sie funktioniert auf jedem Server (auch ohne Mod auf dem Server), im Einzelspieler
und braucht nur **Fabric API**. Sie platziert mit ganz normalen Block-Interaktionen, so als würdest du es selbst tun.

| Einstellung | Bedeutung |
|---|---|
| Mod aktiv | Mod an/aus |
| Cart-Anzahl | 1 = Einzel, 2 = Doppel, 3 = Dreifach (Schienen + Loren in Schussrichtung) |
| Auto-Nachfüllen | leere Schiene bekommt automatisch eine neue Lore |
| Tick-Speed | wie schnell nachgefüllt wird (20 Ticks = 1 Sekunde) |
| Design | 4 Farbschemata |

**Wichtig zu wissen**
- **Schienen und Loren müssen in der Hotbar liegen** (die Mod wechselt kurz den Slot und gibt ihn zurück).
- Platziert wird nur **in Reichweite (ca. 4,5 Blöcke)**, das ist die Grenze jedes Servers.
  Ist das Ziel weiter weg, wartet die Mod bis zu 60 Sekunden, bis du nah genug bist.
- Strenge Anti-Cheat-Plugins könnten automatisches Platzieren bemängeln. Im Zweifel den Serverbetreiber fragen.

---

## Anleitung: GitHub (ohne etwas am PC zu installieren)

### 1. Repository erstellen
1. Auf https://github.com einloggen -> oben rechts **+** -> **New repository**.
2. Name: `autocart`, **Public**, Haken bei "Add a README" **nicht** setzen -> **Create repository**.

### 2. Dateien hochladen
1. ZIP entpacken.
2. Im neuen Repo auf **uploading an existing file** klicken.
3. **Den Inhalt** des entpackten Ordners ins Browserfenster ziehen
   (`src`, `build.gradle`, `settings.gradle`, `gradle.properties`, `README.md`, `.gitignore`).
4. Unten **Commit changes**.

### 3. Build-Datei anlegen (falls `.github` nicht mit hochgeladen wurde)
Versteckte Ordner werden beim Ziehen oft ausgelassen. Dann von Hand:
1. **Add file -> Create new file**.
2. Als Dateiname exakt `.github/workflows/build.yml` eintippen (die Schrägstriche erzeugen die Ordner).
3. Den Inhalt aus der Datei `.github/workflows/build.yml` aus der ZIP hineinkopieren -> **Commit changes**.

### 4. Bauen lassen
1. Oben auf **Actions**. Der Build startet nach jedem Commit automatisch
   (oder: Workflow `build` -> **Run workflow**).
2. Warten (ca. 3-6 Minuten). Grüner Haken = fertig.
3. Auf den Lauf klicken -> unten bei **Artifacts** `autocart-jar` herunterladen und entpacken.
   Darin liegt `autocart-1.0.0.jar`.

### 5. Installieren
- `autocart-1.0.0.jar` und **Fabric API** (für 1.21.11) in den `mods`-Ordner.
- Im Spiel: Rechts-Shift -> Menü. Schienen + Loren in die Hotbar, Bogen nehmen, schießen.

### 6. Fertige Version für Freunde (optional)
Im Repo rechts **Releases -> Create a new release**, Tag `v1.0.0` eingeben -> **Publish**.
GitHub baut dann automatisch und hängt die `.jar` als Download an die Release-Seite.

---

## Wenn der Build rot wird
1. **Actions** -> roten Lauf anklicken -> Schritt **Build** öffnen.
2. Die roten Zeilen (`error:` / `Could not find ...`) kopieren und mir schicken.

Typische Ursachen:
- `Could not find net.fabricmc.fabric-api:fabric-api:...` -> in `gradle.properties` die Zeile
  `fabric_api_version` auf die aktuelle 1.21.11-Version setzen (steht auf Modrinth bei "Fabric API").
- `Could not find net.fabricmc:fabric-loader:...` -> `loader_version` entsprechend ändern.
- Fehler in `.java`-Dateien (`cannot find symbol`) -> Minecraft hat in 1.21.11 Namen geändert; Log schicken.
