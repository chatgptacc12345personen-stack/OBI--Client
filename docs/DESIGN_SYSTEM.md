# Designsystem

Tokens: Hintergrund `#0D0D12`, Oberfläche `#16161E`, erhöhte Oberfläche `#20202A`, Text `#F4F4F5`, sekundär `#A1A1AA`, Akzent `#8B5CF6`, Grenze `#30303A`.

Systemschrift Segoe UI mit sans-serif-Fallback, keine Font-Netzwerkanfragen. Abstände überwiegend 8/12/16/24/32 px. Radien 8–15 px. Lucide-SVG-Icons. Logo als einfaches facettiertes O, daraus Tauri-App-Icons generiert. Keine ImageGen-Abhängigkeit und keine fremden Markenbilder als App-Logo.

Animationen maximal 150 ms, keine Endlosschleifen; Betriebssystem-Einstellung `prefers-reduced-motion` wird berücksichtigt. Blur standardmäßig aus. Akzentfarbe, Animationen und Blur lokal speicherbar. CSS-Hintergrundgrafik ohne Bilddownload.

Sichtbare Tastatur-Fokusringe, echte Formulare und Beschriftungen, Fehler als `role=alert`, Status als `role=status`. Informationssymbole erklären Einstellungen. Layout bei 1280 und 720 px browsergetestet. Eine vollständige Accessibility-Abnahme steht noch aus.
