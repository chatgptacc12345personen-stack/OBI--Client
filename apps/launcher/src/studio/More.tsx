// Folded part of a Studio editor: everything you rarely need, so the first look stays short.
import type { ReactNode } from "react";

/** The three steps every area shares: wish or pick, look at it, use it in the game. */
export function Step({ n, children }: { n: number; children?: ReactNode }) {
  return <strong className="step"><b aria-hidden="true">{n}</b>{children}</strong>;
}

export default function More({ label, children }: { label: string; children: ReactNode }) {
  return (
    <details className="tool-more studio-more">
      <summary>{label}</summary>
      <div className="visuals-controls">{children}</div>
    </details>
  );
}
