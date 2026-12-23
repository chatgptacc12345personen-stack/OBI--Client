/** Plain words for what a mod update did. `t` picks German or English. */
export function reportSummary(r, t) {
  const n = (list, one, many) => (list.length ? (list.length === 1 ? one(list[0].title) : many(list.length)) : "");
  return [
    n(r.updated, (m) => t(`${m} aktualisiert`, `${m} updated`), (c) => t(`${c} Mods aktualisiert`, `${c} mods updated`)),
    n(r.added, (m) => t(`${m} ergänzt`, `${m} added`), (c) => t(`${c} fehlende Mods ergänzt`, `${c} missing mods added`)),
    n(r.switchedOn, (m) => t(`${m} eingeschaltet`, `${m} turned on`), (c) => t(`${c} Mods eingeschaltet`, `${c} mods turned on`)),
    n(r.switchedOff, (m) => t(`${m} ausgeschaltet`, `${m} turned off`), (c) => t(`${c} Mods ausgeschaltet`, `${c} mods turned off`)),
  ].filter(Boolean).join(", ");
}

/** Why a mod was switched off. */
export function offReason(c, r, t) {
  switch (c.reason) {
    case "minecraft": return t(`Gibt es noch nicht für Minecraft ${r.gameVersion}`, `Not available for Minecraft ${r.gameVersion} yet`);
    case "missing": return t(`Braucht ${c.detail || "eine Mod"}, das es für diese Version nicht gibt`, `Needs ${c.detail || "a mod"}, which does not exist for this version`);
    case "version": return t(`Braucht eine andere Version von ${c.detail || "einer Mod"}`, `Needs another version of ${c.detail || "a mod"}`);
    case "conflict": return t(`Verträgt sich nicht mit ${c.detail || "einer anderen Mod"}`, `Does not work together with ${c.detail || "another mod"}`);
    case "twice": return t(`Doppelt vorhanden, ${c.detail || "die neuere Datei"} bleibt an`, `There twice, ${c.detail || "the newer file"} stays on`);
    default: return t("Die Datei ist kaputt", "The file is broken");
  }
}

/** All changes as rows: [kind, change, text]. */
export function reportRows(r, t) {
  return [
    ...r.updated.map((c) => ["up", c, c.from && c.from !== c.to ? `${c.from} → ${c.to}` : c.to]),
    ...r.added.map((c) => ["add", c, c.reason ? t(`Neu, gebraucht von ${c.reason}`, `New, needed by ${c.reason}`) : t("Neu", "New")]),
    ...r.switchedOn.map((c) => ["on", c, c.reason ? t(`Eingeschaltet, gebraucht von ${c.reason}`, `Turned on, needed by ${c.reason}`) : t("Eingeschaltet", "Turned on")]),
    ...r.switchedOff.map((c) => ["off", c, offReason(c, r, t)]),
  ];
}
