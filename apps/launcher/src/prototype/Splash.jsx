import React, { useEffect, useState } from "react";

/*
 * App-open moment, plays once per launch (~1.9 s):
 * the obsidian gem's outline is cut, filled, its facets catch light,
 * the wordmark settles from wide tracking, then the splash lifts away.
 * Purely decorative (pointer-events: none). Skipped when motion is off.
 */
export default function Splash({ motion, onDone }) {
  const [leaving, setLeaving] = useState(false);
  useEffect(() => {
    if (!motion) {
      onDone();
      return;
    }
    const a = setTimeout(() => setLeaving(true), 1500);
    const b = setTimeout(onDone, 2050);
    return () => {
      clearTimeout(a);
      clearTimeout(b);
    };
  }, []);
  if (!motion) return null;
  return (
    <div className={"splash" + (leaving ? " leaving" : "")} aria-hidden="true">
      <div className="splash-glow" />
      <svg className="splash-gem" viewBox="0 0 64 64" width="112" height="112">
        <defs>
          <linearGradient id="splash-fill" x2="1" y2="1">
            <stop stopColor="#efe9ff" />
            <stop offset=".5" stopColor="var(--accent)" />
            <stop offset="1" stopColor="#2a1648" />
          </linearGradient>
          <linearGradient id="splash-shine" x1="0" x2="1">
            <stop offset="0" stopColor="#fff" stopOpacity="0" />
            <stop offset=".5" stopColor="#fff" stopOpacity=".85" />
            <stop offset="1" stopColor="#fff" stopOpacity="0" />
          </linearGradient>
          <clipPath id="splash-clip">
            <path fillRule="evenodd" d="M18 5h34l7 11v31L46 59H12L5 48V18ZM23 17 17 24v23h24l6-7V17Z" />
          </clipPath>
        </defs>
        <path
          className="gem-fill"
          fill="url(#splash-fill)"
          fillRule="evenodd"
          d="M18 5h34l7 11v31L46 59H12L5 48V18ZM23 17 17 24v23h24l6-7V17Z"
        />
        <path
          className="gem-outline"
          pathLength="1"
          fill="none"
          stroke="#f4f0ff"
          strokeWidth=".9"
          d="M18 5h34l7 11v31L46 59H12L5 48V18Z"
        />
        <path
          className="gem-facets"
          pathLength="1"
          d="m5 18 12 6 6-7-5-12M47 17l12-1M41 47l5 12"
          fill="none"
          stroke="#f4f0ff"
          strokeOpacity=".7"
          strokeWidth=".8"
        />
        <g clipPath="url(#splash-clip)">
          <rect className="gem-shine" x="-40" y="0" width="28" height="64" fill="url(#splash-shine)" />
        </g>
      </svg>
      <div className="splash-word">OBI</div>
    </div>
  );
}
