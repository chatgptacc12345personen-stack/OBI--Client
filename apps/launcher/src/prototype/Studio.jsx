// AI Studio: everything you design for the game, one area per tab. Two tabs hold a pair that belongs
// together (weapon look + movement, crosshair + block outline). Every area is its own editor.
import React, { useState } from "react";
import { Crosshair, Gauge, Gem, Image, Shirt, Swords, UserRound } from "lucide-react";
import { obiMod, OBI_RANGE } from "../obiVersions";
// three.js only loads when an editor opens
const DesignEditor = React.lazy(() => import("../studio/DesignEditor"));
const ToolAnimEditor = React.lazy(() => import("../studio/ToolAnimEditor"));
const ItemDesigns = React.lazy(() => import("../studio/ItemDesigns"));
const SkinEditor = React.lazy(() => import("../studio/SkinEditor"));
const CapeEditor = React.lazy(() => import("../studio/CapeEditor"));
const CrosshairEditor = React.lazy(() => import("../studio/CrosshairEditor"));
const OutlineEditor = React.lazy(() => import("../studio/OutlineEditor"));
const PresetEditor = React.lazy(() => import("../studio/PresetEditor"));

const AREAS = [
  { id: "weapons", icon: Swords, name: ["Waffen", "Weapons"], about: ["So sehen deine Waffen und Werkzeuge in der Hand aus.", "How your weapons and tools look in your hand."], parts: [["look", "Aussehen", "Look"], ["motion", "Bewegung", "Movement"]] },
  { id: "items", icon: Gem, name: ["Items", "Items"], about: ["Eigener Look für Kristalle, Totems, Blöcke und mehr.", "Your own look for crystals, totems, blocks and more."] },
  { id: "sky", icon: Image, name: ["Himmel", "Sky"], about: ["Wähl einen fertigen Himmel oder beschreib deinen eigenen.", "Pick a finished sky or describe your own."] },
  { id: "skin", icon: UserRound, name: ["Skin", "Skin"], about: ["Dein Skin in deinem Spiel. Andere sehen ihn erst, wenn du die PNG auf minecraft.net hochlädst.", "Your skin in your game. Others see it only after you upload the PNG on minecraft.net."] },
  { id: "cape", icon: Shirt, name: ["Umhang", "Cape"], about: ["Dein eigener Umhang. Nur du siehst ihn.", "Your own cape. Only you see it."] },
  { id: "aim", icon: Crosshair, name: ["Fadenkreuz", "Crosshair"], about: ["Fadenkreuz und der Rand um den Block, auf den du schaust.", "Crosshair and the edge around the block you look at."], parts: [["crosshair", "Fadenkreuz", "Crosshair"], ["outline", "Blockrand", "Block outline"]] },
  { id: "video", icon: Gauge, name: ["Grafik & FPS", "Graphics & FPS"], about: ["Minecraft-Grafik mit einem Klick auf FPS oder Schönheit stellen.", "Set Minecraft's graphics for FPS or beauty with one click."] },
];

export default function Studio({ t, profile = null, aiEnabled = true }) {
  const [id, setId] = useState("weapons");
  const [parts, setParts] = useState({ weapons: "look", aim: "crosshair" });
  const area = AREAS.find((a) => a.id === id);
  const part = parts[id];
  const fits = !profile?.version || (obiMod(profile.version) && (profile.loader === "fabric" || profile.loader === "vanilla"));
  const p = { t, aiEnabled };
  return (
    <>
      {!fits && (
        <p className="area-note studio-profile-note" role="note">
          {t(`Dein Profil „${profile.name}“ läuft mit ${profile.version} (${profile.loader}). Designs aus dem AI Studio erscheinen im Spiel nur mit Minecraft ${OBI_RANGE[0]} bis ${OBI_RANGE[1]} (Vanilla oder Fabric). Wähle unter Profile ein passendes Profil.`,
            `Your profile "${profile.name}" runs ${profile.version} (${profile.loader}). AI Studio designs only show in game on Minecraft ${OBI_RANGE[0]} to ${OBI_RANGE[1]} (vanilla or Fabric). Pick a matching profile under Profiles.`)}
        </p>
      )}
      <div className="creation-types studio-areas" role="group" aria-label={t("Was möchtest du gestalten?", "What do you want to design?")}>
        {AREAS.map(({ id: k, icon: Icon, name }) => (
          <button key={k} aria-pressed={id === k} className={id === k ? "chosen" : ""} onClick={() => setId(k)}>
            <Icon size={18} />
            {t(...name)}
          </button>
        ))}
      </div>
      <div className="studio-head">
        <p>{t(...area.about)}</p>
        {area.parts && (
          <div className="tabs" role="tablist" aria-label={t(...area.name)}>
            {area.parts.map(([k, de, en]) => (
              <button key={k} role="tab" aria-selected={part === k} className={part === k ? "chosen" : ""} onClick={() => setParts({ ...parts, [id]: k })}>{t(de, en)}</button>
            ))}
          </div>
        )}
      </div>
      <React.Suspense fallback={<p className="area-note">{t("Editor lädt …", "Loading editor …")}</p>}>
        {id === "weapons" && (part === "look" ? <DesignEditor key="tool" kind="tool" {...p} /> : <ToolAnimEditor {...p} />)}
        {id === "items" && <ItemDesigns profileId={profile?.id} {...p} />}
        {id === "sky" && <DesignEditor key="sky" kind="sky" {...p} />}
        {id === "skin" && <SkinEditor {...p} />}
        {id === "cape" && <CapeEditor {...p} />}
        {id === "aim" && (part === "crosshair" ? <CrosshairEditor {...p} /> : <OutlineEditor {...p} />)}
        {id === "video" && <PresetEditor {...p} />}
      </React.Suspense>
    </>
  );
}
