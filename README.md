# Binds Optimizer (Fabric, Minecraft 1.21.11)

Mehrere Tasten fuer dieselbe Aktion belegen.

## Bauen
Voraussetzung: JDK 21 und Internet (Gradle laedt Minecraft + Fabric).

    ./gradlew build        # Windows: gradlew.bat build

Die fertige Mod liegt danach in `build/libs/binds-optimizer-1.0.0.jar`
(nicht die `-sources.jar`). Zum Testen: `./gradlew runClient`.

## Benutzung (im Spiel)
    /binds list
    /binds add key.jump x          # Leertaste UND X springen
    /binds remove key.jump x

Aktionsnamen (z. B. `key.jump`, `key.attack`) werden per Tab vervollstaendigt.
Tasten: `x`, `f6`, `left.shift` oder der volle Name `key.keyboard.x`.
Gespeichert in `config/binds_optimizer.json`.

Hinweis: Nur Tastatur, keine Maustasten (v1.0.0).
