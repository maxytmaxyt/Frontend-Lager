Recherchiere im Workspace und über die offizielle Dokumentation, wie der aktuelle "Add-to-App"-Ansatz funktioniert, um ein Flutter-Modul als Quellcode-Abhängigkeit in ein bestehendes Android-Java-Projekt einzubinden. Das Flutter-Modul liegt im Nachbarordner unter `../mein_schoenes_ui`.

Führe nach deiner Recherche die Integration direkt in folgenden Dateien aus:

1. Analysiere #file:settings.gradle und binde dort das Flutter-Modul über das korrekte Gradle-Binding (`setBinding`, `evaluate`, `include_flutter.groovy`) ein.
2. Analysiere #file:app/build.gradle :
   - Aktualisiere die `compileOptions` (Stelle sicher, dass mindestens Java 11 oder Java 17 aktiv ist, wie von modernen Flutter-Versionen gefordert).
   - Füge das `:flutter` Projekt sauber zu den `dependencies` hinzu.
3. Analysiere #file:app/src/main/AndroidManifest.xml und registriere dort die `io.flutter.embedding.android.FlutterActivity`.
4. Analysiere deine Haupt-Aktivität (z. B. #file:app/src/main/java/.../MainActivity.java ) und integriere dort einen Aufruf, der bei Klick auf ein UI-Element die `FlutterActivity` mit dem Default-Intent startet.

Verwende für die Bearbeitung direkt die Inline-Änderungen, damit ich den Code prüfen und das Projekt synchronisieren kann.
