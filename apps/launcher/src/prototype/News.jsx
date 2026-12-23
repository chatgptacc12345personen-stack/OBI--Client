import React, { useEffect, useState } from "react";
import { ChevronLeft, ChevronRight } from "lucide-react";
import * as api from "../api";
import { scenes } from "./scenes.js";
import obiNews from "../../../../mods/onyx-cosmetics/src/main/resources/assets/obi/news.json";

/** What is new in the OBI Client: the same list the game shows. */
const ours = obiNews.map((n) => ({ ...n, kind: "obi", version: "obi-" + n.version, date: n.date + "T12:00:00Z" }));
const newest = (list) => [...ours.slice(0, 3), ...list].sort((a, b) => Date.parse(b.date) - Date.parse(a.date)).slice(0, 8);

/* Latest official Minecraft Java patch notes (Mojang launcher feed, loaded natively). */
export default function News({ t, en }) {
  const [items, setItems] = useState(() => newest([]));
  const [i, setI] = useState(0);
  useEffect(() => {
    let alive = true;
    api
      .news()
      .then((list) => alive && setItems(newest(list)))
      .catch(() => {});
    return () => {
      alive = false;
    };
  }, []);
  if (!items.length) return null;
  const item = items[i];
  const date = new Date(item.date);
  const when = isNaN(date.getTime())
    ? ""
    : date.toLocaleDateString(en ? "en-GB" : "de-DE", { day: "numeric", month: "short" });
  const obi = item.kind === "obi", lang = en ? "en" : "de";
  const kind = obi ? "OBI" : item.kind === "release" ? "Release" : item.kind === "snapshot" ? "Snapshot" : item.kind;
  return (
    <article className="news" aria-label={t("Minecraft-Neuigkeiten", "Minecraft news")}>
      <div className="news-media" key={item.version}>
        {item.image ? <img src={item.image} alt="" /> : <img src={scenes[0].image} alt="" />}
        <span className={"news-kind " + (obi || item.kind === "release" ? "is-release" : "")}>{kind}</span>
      </div>
      <div className="news-body" key={item.version + "b"}>
        <small>
          {obi ? t("Neu in OBI ", "New in OBI ") + item.version.slice(4) : t("Neu in Minecraft", "New in Minecraft")}
          {when && <> · {when}</>}
        </small>
        <h3>{obi ? item.title[lang] : item.title}</h3>
        <p>{obi ? item.text[lang] : item.summary}</p>
      </div>
      {items.length > 1 && (
        <div className="news-nav">
          <button
            aria-label={t("Vorherige Meldung", "Previous item")}
            onClick={() => setI((i - 1 + items.length) % items.length)}
          >
            <ChevronLeft size={15} />
          </button>
          <span aria-live="polite">
            {i + 1} / {items.length}
          </span>
          <button aria-label={t("Nächste Meldung", "Next item")} onClick={() => setI((i + 1) % items.length)}>
            <ChevronRight size={15} />
          </button>
        </div>
      )}
    </article>
  );
}
