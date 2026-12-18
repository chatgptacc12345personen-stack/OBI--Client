# OBI Client

Ein Minecraft-Java-Client für Windows, der vor allem für **Customization** und **hohe FPS** gemacht ist.
*A Minecraft Java client for Windows, built for customization and high FPS.*

> Nicht offiziell. Nicht mit Mojang oder Microsoft verbunden. Keine Cheat-Funktionen.
> *Not an official Minecraft product. Not affiliated with Mojang or Microsoft. No cheat features.*

## Was drin ist / What's inside

| Teil | Ordner | Technik |
|---|---|---|
| Launcher (Desktop-App) | `apps/launcher` | Tauri 2, Rust, React 19, Vite |
| Microsoft-Login | `services/authentication` | OAuth PKCE → Xbox → XSTS → Minecraft, Token nur im Windows Credential Manager |
| Spielstart, Downloads | `services/game-launcher` | Offizielle Hosts, SHA-1-Prüfung, Fabric, Java-Erkennung |
| Ingame-Mod | `mods/` | Fabric, Minecraft 1.15 bis 26.x |
| Server (KI, Social, Shop, Discord) | `services/*-worker` | Cloudflare Workers |
| Webseite | `apps/website` | Statische Seite auf Cloudflare |

Funktionen: eigene Himmel (auch 3D), Item- und Waffen-Designs, Cosmetics (Capes, Flügel), Fadenkreuz, GUI-Stile, Skin-Editor, KI-Studio, Community-Chat, Microsoft-Freunde und Partys.

## Entwickeln / Develop

```powershell
npm install
npm run dev        # Browser-Vorschau / browser preview: http://127.0.0.1:1420
npm test           # Unit-Tests
npm run build      # TypeScript + Vite
.\scripts\build-windows.ps1   # Tests + Release-EXE + Installer nach artifacts/
```

Releases werden auch per GitHub Actions gebaut (`.github/workflows`). Details: [CLAUDE.md](CLAUDE.md), [PROJECT_STATUS.md](PROJECT_STATUS.md), [ROADMAP.md](ROADMAP.md), [docs/](docs).

Geheime Schlüssel (OpenAI, Stripe, Discord, Update-Signatur) liegen **nie** im Repository. Sie werden als Cloudflare-Secrets bzw. GitHub-Secrets eingetragen.
*No secrets live in this repository.*

## Lizenz / License

Code: siehe [LICENSE](LICENSE). Schriften unter `apps/website/site/fonts` stehen unter der SIL Open Font License. Minecraft ist eine Marke von Mojang/Microsoft; dieses Repository enthält keine Minecraft-Spieldateien.
