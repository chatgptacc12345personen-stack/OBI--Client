# Trainingsdaten: Waffen & Tools mit Fake-Hand

Erzeugt Übungsbeispiele für die Design-KI (Qwen3.5-2B + LoRA), damit sie Wünsche wie
„lila fade karambit rückwärts 😈“ oder „chrome katana, kein handschuh“ in ein komplettes Tool-Design übersetzt.
Das Format ist genau das, was der Launcher schickt (`src-tauri/src/ai.rs`, Zweig `tool`):

- system = `ai/design/system.txt` + `ai/design/tool-rules.txt`
- user = `CURRENT: <Design als JSON>\nREQUEST: <Wunsch>`
- assistant = das neue Design als JSON, Feldreihenfolge wie `ai/design/tool.schema.json`

## Ablauf auf dem PC (nicht in der Cloud)

```powershell
npx tsx ai-lab/tool-design/gen_tool_data.ts ai-lab/tool-design/out 6000
# → out/train.jsonl (6000) und out/eval.jsonl (2000, nie trainiert)
```

1. `out/train.jsonl` zu den bisherigen Design-Daten aus `ONYX-AI-Lab\v4-design` legen (beide mischen, damit Schwert und Himmel nicht verlernt werden).
2. Mit dem gewohnten LoRA-Skript aus v4-design trainieren und den Adapter als neue Version speichern.
3. Mit `out/eval.jsonl` prüfen: Modell + Feldwerte vergleichen (besonders `model`, `finish`, `pose`, `hand`, `colors.main`).
4. Adapter nach `apps/launcher/src-tauri/resources/` legen (Name wie bisher) und `.\scripts\ai-test.ps1` starten.

Bis dahin läuft der Tools-Bereich mit dem bisherigen Adapter plus den neuen Regeln/Schema und der Stichwort-Schicht (`readToolRequest`), funktioniert also auch ohne neues Training.
Erzeugte Dateien (`out/`) werden nicht eingecheckt.
