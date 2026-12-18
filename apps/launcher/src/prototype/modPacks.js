/*
 * Ready-made mod packs ("Pakete") and the grouping of Modrinth categories.
 *
 * Every entry is a real Modrinth project (slug) that was checked for a Fabric
 * build for Minecraft 1.21.11 on 2026-12-05. The launcher still asks Modrinth
 * for the profile's exact version and loader and skips what does not fit, so a
 * pack never installs a wrong build. No pack contains anything that gives an
 * unfair advantage on servers.
 */

/** [slug, title, why (de), why (en)] */
const M = {
  "fabric-api": ["Fabric API", "Basis für fast alle Mods", "Base for almost every mod"],
  sodium: ["Sodium", "Neuer Renderer, oft doppelte FPS", "New renderer, often double the FPS"],
  lithium: ["Lithium", "Schnellere Spiellogik (Mobs, Redstone, Physik)", "Faster game logic (mobs, redstone, physics)"],
  "ferrite-core": ["FerriteCore", "Deutlich weniger Arbeitsspeicher", "Far less memory"],
  entityculling: ["EntityCulling", "Zeichnet nur Kreaturen und Kisten, die du siehst", "Only draws mobs and chests you can see"],
  moreculling: ["More Culling", "Überspringt verdeckte Blockseiten und Laub", "Skips hidden block faces and leaves"],
  immediatelyfast: ["ImmediatelyFast", "Schnelleres HUD, Text und Karten", "Faster HUD, text and maps"],
  badoptimizations: ["BadOptimizations", "Spart Arbeit bei Licht, Himmel und Bildschirm", "Saves work on lighting, sky and screen"],
  "dynamic-fps": ["Dynamic FPS", "Fast keine Last, wenn das Spiel im Hintergrund ist", "Almost no load while the game is in the background"],
  krypton: ["Krypton", "Schlankerer Netzwerkcode", "Leaner network code"],
  "c2me-fabric": ["C2ME", "Neue Chunks schneller erzeugen (Einzelspieler)", "Generates new chunks faster (singleplayer)"],
  distanthorizons: ["Distant Horizons", "Zeichnet ferne Landschaft einmal grob vor, statt sie voll zu berechnen", "Pre-draws far terrain once in low detail instead of fully rendering it"],
  iris: ["Iris", "Shader", "Shaders"],
  modmenu: ["Mod Menu", "Mod-Einstellungen im Spiel", "Mod settings in game"],
  appleskin: ["AppleSkin", "Zeigt Sättigung und Hunger genau", "Shows saturation and hunger"],
  jade: ["Jade", "Zeigt, auf welchen Block du schaust", "Shows the block you are looking at"],
  "mouse-tweaks": ["Mouse Tweaks", "Inventar mit der Maus schneller sortieren", "Faster inventory handling with the mouse"],
  "xaeros-minimap": ["Xaero's Minimap", "Minikarte am Bildschirmrand", "Minimap in the corner"],
  "xaeros-world-map": ["Xaero's World Map", "Große Weltkarte auf Taste M", "Full world map on M"],
  zoomify: ["Zoomify", "Heranzoomen wie mit einem Fernglas", "Zoom in like with binoculars"],
  continuity: ["Continuity", "Verbundene Texturen, z. B. Glas ohne Rahmen", "Connected textures, e.g. frameless glass"],
  lambdynamiclights: ["LambDynamicLights", "Fackel in der Hand leuchtet", "A torch in your hand gives light"],
  "presence-footsteps": ["Presence Footsteps", "Bessere Schrittgeräusche", "Better footstep sounds"],
  "simple-voice-chat": ["Simple Voice Chat", "Sprachchat in der Nähe (Server braucht ihn auch)", "Proximity voice chat (server needs it too)"],
  "chat-heads": ["Chat Heads", "Kopf des Spielers neben jeder Chatnachricht", "Player head next to each chat message"],
  "better-ping-display-fabric": ["Better Ping Display", "Ping als Zahl in der Spielerliste", "Ping as a number in the player list"],
  bobby: ["Bobby", "Merkt sich Chunks, mehr Sichtweite auf Servern", "Caches chunks for more view distance on servers"],
  "entity-model-features": ["Entity Model Features", "Eigene Kreaturen-Modelle aus Ressourcenpaketen", "Custom mob models from resource packs"],
  entitytexturefeatures: ["Entity Texture Features", "Abwechslungsreiche Kreaturen-Texturen", "Varied mob textures"],
  "3dskinlayers": ["3D Skin Layers", "Äußere Skin-Ebene in 3D", "Outer skin layer in 3D"],
  "not-enough-animations": ["Not Enough Animations", "Mehr Animationen in der dritten Person", "More third-person animations"],
  controlling: ["Controlling", "Tastenbelegung durchsuchen", "Search your key bindings"],
};

const PERF = ["fabric-api", "sodium", "lithium", "ferrite-core", "entityculling"];

export const PACKS = [
  {
    id: "basic",
    name: ["Basis", "Basics"],
    tagline: ["Das Nötigste für jedes Profil", "The essentials for every profile"],
    about: [
      "Die Mods, die fast jeder braucht: mehr FPS, weniger RAM, Shader-Unterstützung und Mod-Einstellungen.",
      "The mods almost everyone wants: more FPS, less RAM, shader support and mod settings.",
    ],
    mods: [...PERF, "immediatelyfast", "iris", "modmenu"],
  },
  {
    id: "fps",
    name: ["Max FPS", "Max FPS"],
    tagline: ["Für schwache PCs und Laptops", "For weak PCs and laptops"],
    about: [
      "Alles, was nachweislich FPS bringt, ohne das Spiel zu verändern. Tipp: Sichtweite auf 8 bis 12 Chunks und in Sodium „Grafik: Schnell“ stellen.",
      "Everything that is known to raise FPS without changing gameplay. Tip: view distance 8 to 12 chunks and Sodium \"Graphics: Fast\".",
    ],
    mods: [...PERF, "moreculling", "immediatelyfast", "badoptimizations", "dynamic-fps", "krypton", "c2me-fabric", "modmenu"],
  },
  {
    id: "far",
    name: ["Weitsicht", "Far view"],
    tagline: ["Riesige Sichtweite bei hohen FPS", "Huge view distance at high FPS"],
    about: [
      "Die Welt in der Nähe wird normal gezeichnet, alles dahinter einmal grob vorgezeichnet und nur noch angezeigt. So siehst du sehr weit, ohne dass die FPS einbrechen. Tipp: normale Sichtweite auf 8 bis 10 Chunks, die Ferne übernimmt Distant Horizons.",
      "Nearby terrain is drawn normally, everything beyond is pre-drawn once in low detail and then only shown. You see very far without losing FPS. Tip: normal view distance 8 to 10 chunks, Distant Horizons handles the distance.",
    ],
    mods: [...PERF, "distanthorizons", "moreculling","immediatelyfast", "badoptimizations", "dynamic-fps", "modmenu"],
  },
  {
    id: "chill",
    name: ["Entspannt", "Chill"],
    tagline: ["Gemütliche Einzelspieler-Welt", "Cozy singleplayer world"],
    about: [
      "Flüssig spielen mit Karte, Infos und schönen Kleinigkeiten. Nichts davon ändert die Spielregeln.",
      "Smooth play with a map, info overlays and small touches. None of it changes the rules of the game.",
    ],
    mods: [...PERF, "appleskin", "jade", "mouse-tweaks", "xaeros-minimap", "xaeros-world-map", "zoomify", "continuity", "lambdynamiclights", "presence-footsteps", "modmenu"],
  },
  {
    id: "smp",
    name: ["SMP", "SMP"],
    tagline: ["Für Server mit Freunden", "For servers with friends"],
    about: [
      "Leistung plus Komfort für Server. Bewusst ohne Minikarte, weil viele Server sie verbieten. Sprachchat geht nur, wenn der Server ihn auch hat.",
      "Performance plus comfort for servers. No minimap on purpose, since many servers forbid one. Voice chat only works if the server has it too.",
    ],
    mods: [...PERF, "immediatelyfast", "simple-voice-chat", "chat-heads", "better-ping-display-fabric", "appleskin", "mouse-tweaks", "bobby", "zoomify", "modmenu"],
  },
  {
    id: "pretty",
    name: ["Schöne Grafik", "Eye candy"],
    tagline: ["Shader und lebendige Welt", "Shaders and a livelier world"],
    about: [
      "Iris für Shader, dazu bessere Texturen, Licht und Animationen. Braucht eine stärkere Grafikkarte als die anderen Pakete.",
      "Iris for shaders, plus better textures, lighting and animations. Needs a stronger GPU than the other packs.",
    ],
    mods: ["fabric-api", "sodium", "iris", "entityculling", "continuity", "entity-model-features", "entitytexturefeatures", "lambdynamiclights", "3dskinlayers", "not-enough-animations", "modmenu"],
  },
];

/** Title and reason for a pack member, in the UI language. */
export function packMod(slug, en) {
  const m = M[slug];
  return m ? { slug, title: m[0], why: en ? m[2] : m[1] } : { slug, title: slug, why: "" };
}
export const KNOWN_MODS = Object.keys(M);

/** Modrinth mod categories, grouped so the filter row is easy to scan. */
export const CATEGORY_GROUPS = [
  ["Leistung", "Performance", ["optimization", "library"]],
  ["Komfort", "Comfort", ["utility", "management", "social"]],
  ["Spielwelt", "World", ["adventure", "worldgen", "mobs", "magic"]],
  ["Bauen & Technik", "Build & tech", ["decoration", "technology", "storage", "transportation"]],
  ["Spielinhalt", "Gameplay", ["equipment", "game-mechanics", "food", "economy", "minigame", "cursed"]],
];

/**
 * Installed mods sorted into sections: what you chose, what came along as a
 * dependency, and your own files. Each section is sorted by title.
 */
export function groupInstalled(list) {
  const by = (a, b) => a.title.localeCompare(b.title);
  return {
    chosen: list.filter((m) => m.projectId && !m.requiredBy).sort(by),
    deps: list.filter((m) => m.projectId && m.requiredBy).sort(by),
    own: list.filter((m) => !m.projectId).sort(by),
  };
}
