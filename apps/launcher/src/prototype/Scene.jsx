import React, { useEffect, useRef, useState } from "react";

/*
 * Full-bleed world backdrop.
 * First mount: one slow "settle" (zoom + focus pull) that stops.
 * World change: the new picture crossfades over the old one, then the old layer is dropped.
 * Nothing loops, so the launcher idles at zero animation cost while the game runs.
 */
export default function Scene({ scene }) {
  const first = useRef(true);
  const [layers, setLayers] = useState([{ ...scene, first: true }]);
  useEffect(() => {
    if (first.current) {
      first.current = false;
      return;
    }
    setLayers((l) =>
      l[l.length - 1].name === scene.name ? l : [l[l.length - 1], { ...scene, first: false }],
    );
  }, [scene]);
  const settle = (name) =>
    setLayers((l) => (l.length > 1 && l[l.length - 1].name === name ? [l[l.length - 1]] : l));
  return (
    <div className="scene-backdrop" aria-hidden="true">
      {layers.map((s, i) => (
        <div
          key={s.name}
          className={
            "scene-picture " +
            (i === layers.length - 1 ? (s.first ? "is-first" : "is-entering") : "is-leaving")
          }
          onAnimationEnd={(e) => e.target === e.currentTarget && i === layers.length - 1 && settle(s.name)}
        >
          <img src={s.image} alt="" decoding="async" />
        </div>
      ))}
      <div className="scene-shade" />
    </div>
  );
}
