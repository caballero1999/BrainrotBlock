# BrainrotBlock v0.1 – So kommt die App auf dein Realme

## 1. APK bauen (einmalig ca. 15 Min. Einrichtung)
1. **Android Studio** installieren: developer.android.com/studio
2. ZIP entpacken → Android Studio → **Open** → Ordner `BrainrotBlock` wählen.
   Beim ersten Öffnen lädt Studio Gradle und das Android SDK (dauert ein paar Minuten).
   Fragt Studio nach einem Upgrade (AGP/Gradle): einfach zustimmen.
3. Am Handy: **Einstellungen → Über das Telefon → Version → 7× auf „Build-Nummer“** tippen → Entwickleroptionen.
   Dort **USB-Debugging** einschalten. Handy per USB an den PC, „Zulassen“ tippen.
4. In Android Studio oben dein Handy auswählen → grüner **▶ Run**-Button. Fertig, die App ist drauf.

   Alternativ ohne Kabel: **Build → Generate App Bundles or APKs → Build APK(s)**
   → `app/build/outputs/apk/debug/app-debug.apk` aufs Handy schicken und installieren.

## 2. In der App einrichten (Reihenfolge wichtig)
1. **Benachrichtigungen erlauben.**
2. **Akku-Optimierung:** Button „Im Hintergrund erlauben“. Zusätzlich in den Realme-Einstellungen
   → Akku → App-Akkuverwaltung → BrainrotBlock → Hintergrundaktivität zulassen.
   Sonst beendet Realme den Schutz nach ein paar Stunden.
3. **Reels-Dienst:** „Dienst einrichten“ → Bedienungshilfen → Heruntergeladene Apps → BrainrotBlock → an.
   Ist der Schalter ausgegraut (Android-Schutz bei APKs, die nicht aus dem Play Store kommen):
   Einstellungen → Apps → BrainrotBlock → ⋮ oben rechts → **„Eingeschränkte Einstellungen zulassen“**, dann nochmal.
4. **Porn-Free-Modus** einschalten → VPN-Anfrage bestätigen.
   Optional, aber stark: VPN-Einstellungen → BrainrotBlock ⚙️ → „Durchgehend aktives VPN“ + „Verbindungen ohne VPN blockieren“.
   **„Privates DNS“** muss auf Aus oder Automatisch stehen (Einstellungen → Verbindung & Freigabe), sonst wird der Filter umgangen.

## 3. Testen
- Instagram → Reels-Tab antippen → sollte sofort zurückspringen + Sperrbildschirm.
- YouTube → Shorts antippen → genauso.
- Browser → eine bekannte Pornoseite → „Seite nicht erreichbar“.
- Google-Bildersuche → SafeSearch ist fest an.
- Porn-Free ausschalten → Wartezeit startet (Testmodus: 1 Min.) → danach den Satz „Ich wähle bewusst Brainrot“ tippen.

**Reels werden nicht erkannt?** Instagram/YouTube benennen intern manchmal Elemente um.
Diagnose-Modus an → kurz Reels/Shorts öffnen → „Gefundene IDs teilen“ → mir die Liste schicken, dann passe ich die Erkennung an.

## 4. Wenn alles läuft: scharf schalten
- Wartezeit hochsetzen (z. B. 30 Min. oder 1 Std.). Länger geht sofort, kürzer nur mit Wartezeit.
- **Selbstschutz** an → blockt Einstellungs-Seiten, auf denen BrainrotBlock abgeschaltet/gelöscht werden könnte.
- **Deinstallationsschutz** aktivieren.
- Zum Entfernen: Abschalt-Anfrage „Selbstschutz ausschalten“ → warten → bestätigen. Das nimmt auch den Deinstallationsschutz raus.

## Was drin ist
| Teil | Wie |
|---|---|
| Reels & Shorts | Bedienungshilfen-Dienst erkennt die Reels-/Shorts-Ansicht und geht zurück. DMs, Feed, normale Videos bleiben. |
| TikTok | Optional ganz gesperrt (zurück zum Startbildschirm). |
| Porn-Free | Lokales DNS-VPN, ~999.000 Porno-Domains (StevenBlack + Blocklist Project) inkl. aller Subdomains, Cloudflare-Familienfilter (1.1.1.3) als zweite Schicht, SafeSearch für Google/Bing/DuckDuckGo, DoH-Umgehungen geblockt. Nur DNS läuft durchs VPN, kein Tempoverlust. |
| Reibung | Wartezeit (1 Min. bis 24 Std.) + Bestätigungssatz, 10-Min.-Fenster, sonst verfällt die Anfrage. |
| Selbstschutz | Erkennt Einstellungen/Deinstallation/VPN-Trennen für BrainrotBlock und springt zurück. VPN startet nach „Trennen“ von selbst neu. |

## Bekannte Grenzen (v0.1)
- Nacktbilder in der Galerie oder in Apps (z. B. Reddit, X) werden noch nicht erkannt – das kommt als nächste Stufe (On-Device-KI).
- YouTube Shorts im Browser (m.youtube.com/shorts) werden nicht geblockt, nur in der App.
- Wer wirklich will, kommt an jedem Blocker vorbei (z. B. abgesicherter Modus). Ziel ist genug Reibung, damit der Impuls verpufft.
