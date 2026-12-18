# Microsoft-Anmeldung: Implementierung und persönliche Schritte

## Implementiert

Systembrowser mit Authorization Code + PKCE/S256, zufälligem State und kurzlebigem Callback auf 127.0.0.1. Registrierter Redirect: http://localhost; zur Laufzeit zufälliger Port. Drei Minuten Timeout, Abbruch und Prüfung gegen falschen State/doppelte Callback-Parameter. Kein Passwortformular und kein Client-Secret.

Native Kette: Microsoft → Xbox User Token → XSTS → Minecraft-Token → Entitlements/Spielbesitz → Minecraft-Profil. Ohne verifizierten Besitz und gültiges Profil entsteht keine Session. Access-Tokens bleiben nativ im Arbeitsspeicher; Refresh-Tokens werden ausschließlich im Windows Credential Manager unter ONYX/<eigene-client-id>/microsoft-refresh gespeichert. Kein Klartext-Fallback. Konto wechseln, Wiederherstellen und Abmelden sind angebunden. Der vollständige echte Login ist mangels eigener zugelassener Client-ID noch nicht abgenommen.

## Schritte für den Projektinhaber

1. Im [Microsoft Entra Admin Center](https://entra.microsoft.com/) unter **App registrations → New registration** eine eigene Anwendung ONYX Client registrieren. Persönliche Microsoft-Konten müssen unterstützt werden. Wenn dein Konto keine App-Registrierungen anlegen darf, muss ein berechtigter Verzeichnisinhaber das ermöglichen. Keine kostenpflichtige ONYX-Infrastruktur oder eingebettetes Client-Secret erforderlich.
2. Unter **Authentication → Add a platform → Mobile and desktop applications** den Redirect **http://localhost** registrieren. Keine SPA-/vertrauliche Web-App und keine impliziten Grants. ONYX verwendet Public-Client-Authorization-Code mit PKCE, keinen Passwort- oder Client-Credentials-Flow.
3. Die **Application (client) ID** kopieren. Diese öffentliche Kennung muss der eigenen ONYX-App gehören. Keine Microsoft-Graph-Berechtigungen notwendig. Die OAuth-Anfrage nutzt **XboxLive.signin XboxLive.offline_access** entsprechend der Xbox-Dokumentation; die Zulässigkeit für die eigene Public-Client-App muss bei der Freigabe bestätigt werden.
4. Eigenen Zugang zur **Java Game Service API** bei Mojang/Microsoft prüfen/freigeben lassen. Der offizielle Einstieg [aka.ms/mce-reviewappid](https://aka.ms/mce-reviewappid) leitete bei der Recherche auf Microsoft Forms weiter; Formularinhalt und aktuelle Annahme neuer Anträge konnten nicht verifiziert werden. Der [frühere Supportartikel](https://help.minecraft.net/hc/en-us/articles/16254801392141-New-Java-Edition-Game-Service-API-Review-or-Application-Process) lieferte nur die Seitenhülle. Falls das Formular nicht verfügbar ist, über den offiziellen Minecraft-Support nach dem aktuellen **Java Game Service API application review** fragen. Eigene Client-ID, Launcher-Zweck, Projektkontakt/Website und Datenschutzangaben vorbereiten; tatsächlich geforderte Angaben im offiziellen Formular prüfen. Keine automatische Zulassung oder Bearbeitungsfrist annehmen.
5. Nach bestätigter Berechtigung ONYX mit der eigenen öffentlichen ID starten:

```powershell
$env:ONYX_MICROSOFT_CLIENT_ID = 'HIER-DIE-EIGENE-APPLICATION-CLIENT-ID'
& '.\artifacts\ONYX.exe'
```

Die Variable gilt nur für diese PowerShell-Sitzung. Für einen späteren Release kann dieselbe öffentliche ID beim Build gesetzt und über option_env! eingebettet werden. Es wird keine Client-ID mitgeliefert; keine Tokens in Umgebungsvariablen eintragen.

6. In ONYX **Nicht angemeldet → Mit Microsoft anmelden** wählen, dann die Anmeldung selbst im Microsoft-Systembrowser durchführen. Ein Konto mit Minecraft-Java-Besitz verwenden. Anschließend Ownership, Refresh, Logout und Kontowechsel praktisch prüfen; danach Vanilla/Fabric starten. HTTP 403 erfordert Klärung der eigenen Freigabe, keinen Wechsel zu fremden Client-IDs.

## Quellen und Grenzen

- [Microsoft: Desktop-App-Registrierung](https://learn.microsoft.com/en-us/entra/identity-platform/scenario-desktop-app-registration) – Public Client/Systembrowser/Loopback.
- [Microsoft: Authorization Code und PKCE](https://learn.microsoft.com/en-us/entra/identity-platform/v2-oauth2-auth-code-flow).
- [Microsoft: Xbox-Dienste](https://learn.microsoft.com/en-us/gaming/gdk/docs/services/fundamentals/s2s-auth-calls/service-authentication/live-website-authentication) – Xbox-Scopes und User-Token-Austausch. Das dortige vertrauliche Web-App-Beispiel wird nicht mit Client-Secret in den Desktop-Client übernommen.
- [Microsoft: Credential Manager](https://learn.microsoft.com/en-us/windows/win32/api/wincred/).

Diese Quellen garantieren nicht die Zulassung beliebiger Minecraft-Drittlauncher. Device Code ist ein Microsoft-Verfahren, aber kein Ausweichweg bei fehlender Minecraft-Zulassung. Automatisierte Tests prüfen PKCE, Callback-Validierung, Ownership-Prüfung und einen echten Credential-Manager-Roundtrip mit synthetischem Testwert. Sie behaupten keine erfolgreiche Kontoanmeldung.

### Kurz erklärt für den Projektinhaber

Die Client-ID ist eine öffentliche Kennnummer für den Launcher ONYX bei Microsoft, nicht deine Minecraft-Kontonummer. App-Registrierung und API-Freigabe müssen einmal für ONYX erfolgen; spätere Spieler sollen das nicht selbst einrichten müssen. Falls das Entra-Portal wegen eines fehlenden Verzeichnisses oder fehlender Rechte keinen Zugriff zulässt, zunächst die konkrete Meldung klären. Keine kostenpflichtige Infrastruktur nur auf Verdacht buchen. Eine Client-ID allein garantiert keine Minecraft-API-Freigabe.

## Eigene ONYX-App eingerichtet · 30.11.2026

Die eigene öffentliche Application-ID aa50b5af-1c39-493e-b932-8ce8518dd09f ist jetzt als Standard im nativen Authentication-Service hinterlegt. Registrierung im Eigentümer-Verzeichnis persönlich überprüft: PersonalMicrosoftAccount, api.requestedAccessTokenVersion = 2, Public-Client-Redirect http://localhost. Keine Client-Secrets angelegt. Laufzeit-/Build-Override ONYX_MICROSOFT_CLIENT_ID bleibt für autorisierte Entwicklungsregistrierungen verfügbar.

Die vorherigen Hinweise „keine Client-ID mitgeliefert“ sind für den neuen Build überholt. Start per Doppelklick reicht zur Konfiguration; eine Umgebungsvariable ist nicht mehr notwendig. Dies bestätigt die App-Registrierung, NICHT die Minecraft-API-Freigabe. Echte Anmeldung, Eigentumsprüfung und Spielstart bleiben bis zur persönlichen Anmeldung ungeprüft. Dienstfehler nennen jetzt die betroffene Stufe (Microsoft, Xbox, XSTS, Minecraft) und den HTTP-Status, ohne Tokens oder Antwortkörper offenzulegen.
