# Camp – Autarkes Smart-Home- & Energie-Cockpit (Android / Kotlin / IoT & KI)

Eine native Android-Anwendung (entwickelt in **Kotlin** und **Jetpack Compose**) zur zentralen Steuerung, fehlertoleranten Automatisierung, Energieüberwachung und interaktiven 2D/3D-Visualisierung einer vernetzten Wohnwagen- und Gartenanlage.

---

## Hauptfunktionen

### 1. Multi-Cloud-IoT-Steuerung & Netzwerk-Monitoring
* **Tuya Cloud OpenAPI & SwitchBot API v1.1:** Direkte Steuerung von WLAN-Steckdosen, Stromzählern, Klimasensoren und Infrarot-Transmittern mit kryptografischer **HMAC-SHA256-Request-Signierung**.
* **Lokaler Subnetz-Scanner:** Automatisierte IP-Discovery und Live-Erreichbarkeitsprüfung (ICMP/TCP-Probing) der lokalen WLAN-Geräte.
* **Strukturiertes Event-Logbook:** Lückenlose Protokollierung aller Schaltvorgänge, Sensorwerte und Systemereignisse zur schnellen Fehlerdiagnose.

### 2. Fehlertolerante Heizungs- & Thermostat-Automatik
* **Hintergrund-Regelung (`WorkManager`):** Zeit- und temperaturgesteuerte Hysterese-Regelung (Tag-/Nacht-Profile) mit automatischem Backoff-Retry bei temporären DNS- oder WLAN-Unterbrechungen.
* **Leistungs- & Trend-Schutz (Closed-Loop-Control):** Echtzeit-Auswertung von Leistungsaufnahme (`cur_power` in Watt) und Temperaturverlauf, um Fehlschaltungen bei Infrarot-Toggle-Geräten zuverlässig auszuschließen.

### 3. Energie-Analytics & Kostenprognose
* **Echtzeit-Telemetrie & Zeitreihen:** Erfassung von Leistung (W) und Verbrauch (kWh) über Tag, Woche, Monat und Jahr inklusive interaktiver Verbrauchsdiagramme und Stromkostenberechnung.

### 4. Interaktive 3D Map View & Grundriss-Editor (SmartThings-Stil)
* **Maßstabsgetreuer 80-m²-Platzplan:** 3D-Isometrie- und 2D-Draufsicht mit Wohnwagen (*Stern de Luxe* inkl. Umkleidezimmer), abgestuftem 6-m-Vorzelt, asymmetrischer 6×4-m-Satteldach-Überdachung, 3×3-m-Pavillon mit Pyramidendach & Gardinen, Geräteschuppen mit Satteldach, Gerätebox, Waschbecken-Platte, Kirschbäumen, Hecken und geschlossener Holzzaun-Anlage.
* **Bearbeitungsmodus & Objekt-Katalog:** Touch-Verschieben, 90°-Drehung (inkl. Tür-Ausrichtung), Resize-Anfasspunkte, manuelle Maßeingabe (`B × L × H`) sowie Objekt-Template-Bibliothek mit dauerhafter JSON-Persistenz.

### 5. Platz-Projekte & Baumarkt-Einkaufsliste
* Verwaltung von Umbau-Aufgaben nach Bereich und Status (*Geplant*, *In Arbeit*, *Erledigt*) inklusive abhakbarer Material- und Kostenliste mit Live-Gesamtsumme.

### 6. KI-Assistent (Google Gemini API)
* Intelligente Auswertung von System-Logs und Unterstützung bei Automatisierungsregeln direkt in der App.

---

## Screenshots

| 3D-Platzansicht (Außen) | 3D-Schnittansicht (Innen) | Smart-Home-Cockpit |
| :---: | :---: | :---: |
| ![3D-Ansicht](docs/screenshots/3d_overview.png) | ![Innenansicht](docs/screenshots/3d_interior.png) | ![Cockpit](docs/screenshots/cockpit.png) |

## Technologie-Stack
* **Sprache & UI:** Kotlin, Jetpack Compose, Material 3, Custom 2D/3D Canvas Rendering
* **Asynchronität & Hintergrunddienste:** Kotlin Coroutines (`async/await`), Android `WorkManager`
* **Schnittstellen & Security:** REST / JSON (`org.json`), HMAC-SHA256 Signing, Tuya OpenAPI, SwitchBot API v1.1, Google Gemini API
* **Persistenz & Tooling:** `SharedPreferences` + JSON, Gradle (Kotlin DSL), Android Debug Bridge (ADB)

---

## Installation & Build
1. Repository klonen:
   ```bash
   git clone https://github.com/guceririce/Camp.git
   ```
2. Projekt in **Android Studio** öffnen und API-Zugangsdaten (Tuya, SwitchBot, Gemini) in den App-Einstellungen hinterlegen.
3. Per Gradle auf einem Android-Gerät installieren:
   ```powershell
   .\gradlew installDebug
   ```