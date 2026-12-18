> **Stand 0.0.10:** Die lokale KI (Qwen + LoRA, Download) ist ersetzt. Studio fragt jetzt den OBI-KI-Server
> (`services/ai-proxy`, OpenAI gpt-6-luna, Prompts und Fachwissen in `services/ai-proxy/prompts`). Der Rest dieses
> Dokuments beschreibt die alte lokale KI und bleibt als Verlauf.

# KI-System — Studio-Planer (Testphase)

Optionaler, lokaler Planer für AI Studio. Er läuft nur auf 127.0.0.1, ohne Cloud und ohne Telemetrie.

- **Modell:** Qwen3.5-2B Q4_K_M (Apache-2.0) mit eigenem ONYX-LoRA-Adapter (22 MB), Laufzeit llama.cpp b12966 (MIT). Paketgröße ca. 1,47 GB. Wird noch nicht ausgeliefert oder automatisch heruntergeladen.
- **Ablauf:** Studio → `ai_plan` (Rust, `src-tauri/src/ai.rs`) → Modell schlägt JSON vor → `src/ai/planner.ts` prüft es (Schema + Abgleich mit dem eingegebenen Text) und schreibt die Meldung selbst auf DE/EN → der Nutzer übernimmt oder verwirft den Vorschlag, mit Rückgängig. Das Modell ändert nie direkt etwas.
- **Felder:** Palette (6 Studio-Paletten), kompakt (nur Client Preset/HUD), Name (max. 40 Zeichen), Konzepttext. Keine Bilder, Sounds, Modelle, Dateien, Befehle, Konten oder Spielmechanik.
- **Ressourcen:** wird erst bei der ersten Anfrage geladen und nach 60 s Leerlauf entladen. Beim Spielstart sofort entladen; während ein Spiel oder eine Installation läuft, wird nichts geladen. Stufe nach Hardware: unter 8 GB RAM aus, mit Vulkan-Runtime und mindestens 4 GB VRAM Grafikkarte, sonst CPU mit niedriger Priorität.
- **Testen:** `.\scripts\ai-test.ps1` (setzt `ONYX_AI_DIR` auf das Paket aus ONYX-AI-Lab und startet `npm run tauri dev`). End-to-End-Test: `cargo test ai_smoke -- --ignored` mit gesetztem `ONYX_AI_DIR`.
- **Messung** (Details in ONYX-AI-Lab/v2): 138/144 auf vier handgeschriebenen Testsets, die nie trainiert wurden. Das Basismodell mit Beispielen schafft 116/144. Antwortzeit ca. 0,3 s auf der Grafikkarte, ca. 1,5 s auf der CPU.

## Design-KI: Waffen & Tools (0.0.9)

- Eigener Zweig `tool` in `ai.rs`: Regeln `ai/design/tool-rules.txt`, Grammatik aus `ai/design/tool.schema.json` (Feldreihenfolge model, size, finish, shine, handle, glow, pose, idle, hand, skin, colors, name; Test `tool_schema_keeps_the_trained_field_order`).
- Die KI wählt nur ein Grundmodell (24 Stück) und Werte aus festen Listen. Geometrie, Hand und Animation baut der Launcher selbst; die KI erzeugt nie Dateien oder Code.
- `design.ts` `mergeTool`: Die KI darf den Slot (z. B. Schwert → Axt) nur wechseln, wenn der Text das Modell nennt. Stichwörter aus dem Text haben Vorrang.
- Trainingsdaten: `ai-lab/tool-design/gen_tool_data.ts` (DE/EN, Slang, Tippfehler, Emojis, Themen). Training nur auf dem PC, siehe `ai-lab/tool-design/README.md`. Stand: noch nicht trainiert.
