// Accent themes. Obsidian is the OBI brand look; any custom color is allowed too.
export const themes = [
  { name: "Obsidian", accent: "#9F86F0" },
  { name: "Glacier", accent: "#8EC5EC" },
  { name: "Jade", accent: "#78D3AE" },
  { name: "Ember", accent: "#F2A46D" },
  { name: "Rose", accent: "#EF9DC1" },
  { name: "Graphite", accent: "#B9BCCB" },
  { name: "Lapis", accent: "#7C93FF" },
  { name: "Crimson", accent: "#F2727F" },
  { name: "Lime", accent: "#B4E06B" },
];

// Launcher styles (settings.uiStyle). The CSS lives in theme/styles.css; `mini` draws the card preview.
export const uiStyles = [
  {
    id: "obsidian",
    name: ["Obsidian", "Obsidian"],
    about: ["Der OBI-Standard: dunkles Glas und ein geschliffener Spielen-Knopf.", "The OBI default: dark glass and a cut-gem play button."],
    mini: { void: "#050409", rail: "#0b0a11", surface: "rgb(17 15 24 / .9)", seam: "rgb(232 224 255 / .12)", text: "#ece8f5", r: "8px", play: "3px", bw: "1px", shadow: "none" },
  },
  {
    id: "carbon",
    name: ["Carbon", "Carbon"],
    about: ["Flach, kantig, ohne Glanz. Ruhig und schnell lesbar.", "Flat and sharp, no gloss. Calm and quick to read."],
    mini: { void: "#070708", rail: "#0c0c0e", surface: "#121214", seam: "rgb(255 255 255 / .1)", text: "#ededef", r: "3px", play: "3px", bw: "1px", shadow: "none" },
  },
  {
    id: "nebula",
    name: ["Nebula", "Nebula"],
    about: ["Weich und rund, mit leichtem Schimmer in deiner Akzentfarbe.", "Soft and round, with a faint haze in your accent color."],
    mini: { void: "#0b0812", rail: "color-mix(in oklab, var(--accent) 14%, #0b0812)", surface: "color-mix(in oklab, var(--accent) 12%, #140f20)", seam: "color-mix(in oklab, var(--accent) 30%, transparent)", text: "#ece8f5", r: "14px", play: "999px", bw: "1px", shadow: "0 6px 18px -8px var(--accent)" },
  },
  {
    id: "crystal",
    name: ["Kristall", "Crystal"],
    about: ["Milchglas mit hellen Kanten. Die Welt scheint durch.", "Frosted glass with bright edges. Your world shines through."],
    mini: { void: "linear-gradient(135deg, #3a2f5c, #12324a)", rail: "rgb(20 20 30 / .5)", surface: "rgb(255 255 255 / .1)", seam: "rgb(255 255 255 / .28)", text: "#ffffff", r: "10px", play: "3px", bw: "1px", shadow: "inset 0 1px 0 rgb(255 255 255 / .3)" },
  },
  {
    id: "block",
    name: ["Block", "Block"],
    about: ["Eckig wie Blöcke: harte Kanten, Pixel-Schatten, Mono-Schrift.", "Square like blocks: hard edges, pixel shadows, mono type."],
    mini: { void: "#0a0a0c", rail: "#0f0e13", surface: "#17161c", seam: "rgb(255 255 255 / .22)", text: "#ededef", r: "0px", play: "0px", bw: "2px", shadow: "3px 3px 0 #000" },
  },
  {
    id: "contrast",
    name: ["Kontrast", "Contrast"],
    about: ["Schwarz und Weiß mit kräftigen Linien. Am besten lesbar.", "Black and white with strong lines. Easiest to read."],
    mini: { void: "#000", rail: "#000", surface: "#000", seam: "rgb(255 255 255 / .6)", text: "#ffffff", r: "6px", play: "4px", bw: "1px", shadow: "none" },
  },
];
