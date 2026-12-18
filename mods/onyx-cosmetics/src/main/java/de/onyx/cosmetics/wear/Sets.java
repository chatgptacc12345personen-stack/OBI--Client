package de.onyx.cosmetics.wear;

import de.onyx.cosmetics.wear.Wear.Slot;
import java.util.List;

/** Whole outfits that go together: one click puts everything on. */
final class Sets {
    private Sets() {}

    static void all(List<Wear> l) {
        add(l, "obi", "OBI", "OBI", "CAPE/obi", "HAT/crown", "SHOULDER/obsidian", "HANDS/runes", "FEET/sneakerpurple", "AURA/magic");
        add(l, "angel", "Engel", "Angel", "WINGS/angel", "HALO/holy", "NECK/star", "FEET/hermes", "HANDS/white");
        add(l, "demon", "Dämon", "Demon", "WINGS/demon", "SHOULDER/spiked", "HANDS/demonclaws", "FEET/hooves", "BACK/demontail", "AURA/firecircle");
        add(l, "dragon", "Drache", "Dragon", "WINGS/dragon", "SHOULDER/dragon", "HANDS/dragonclaws", "FEET/claws", "BACK/dragontail", "PET/dragon");
        add(l, "king", "König", "King", "CAPE/royal", "HAT/crown", "SHOULDER/gold", "HANDS/goldgaunt", "FEET/gold", "NECK/goldchain");
        add(l, "knight", "Ritter", "Knight", "CAPE/knight", "SHOULDER/steel", "HANDS/iron", "FEET/iron", "BACK/shield");
        add(l, "vampire", "Vampir", "Vampire", "CAPE/vampire", "NECK/collar", "HANDS/white", "PET/bat", "FEET/obsidian");
        add(l, "santa", "Weihnachten", "Christmas", "CAPE/santa", "HAT/santa", "FEET/santa", "HANDS/mittens", "NECK/scarfcandy", "AURA/snow");
        add(l, "frost", "Eiskönig", "Ice king", "WINGS/icefeather", "CAPE/ice", "SHOULDER/ice", "HANDS/icefists", "FEET/frost", "NECK/flake", "AURA/snow");
        add(l, "inferno", "Inferno", "Inferno", "WINGS/phoenix", "SHOULDER/flame", "HANDS/flamefists", "FEET/lava", "NECK/flame", "AURA/flames");
        add(l, "soul", "Seelenfeuer", "Soul fire", "CAPE/soulflames", "HANDS/soulfists", "PET/soul", "FEET/obsidian", "AURA/soulflames");
        add(l, "cyber", "Cyber", "Cyber", "BACK/core", "SHOULDER/mech", "HANDS/cyber", "FEET/inline", "NECK/headphones");
        add(l, "rgb", "Voll RGB", "Full RGB", "CAPE/rgb", "NECK/rgbchain", "HANDS/rgb", "FEET/sneakerrgb", "SHOULDER/speaker");
        add(l, "kitty", "Kätzchen", "Kitty", "BACK/cattail", "NECK/bell", "HANDS/catpaws", "FEET/bunny", "PET/cat", "AURA/hearts", "HAT/catears");
        add(l, "pirate", "Pirat", "Pirate", "CAPE/pirate", "HAT/pirate", "FEET/cowboy", "FACE/eyepatch", "HANDS/leather", "PET/parrot");
        add(l, "ninja", "Ninja", "Ninja", "CAPE/ninja", "BACK/katanas", "HANDS/bandage", "FEET/ninja", "SHOULDER/samurai");
        add(l, "space", "Astronaut", "Astronaut", "BACK/oxygen", "HAT/astronaut", "FEET/moon", "PET/ufo", "HANDS/white");
        add(l, "galaxy", "Galaxie", "Galaxy", "WINGS/galaxy", "CAPE/galaxy", "SHOULDER/crystal", "HANDS/orbit", "NECK/moon", "FEET/hover");
        add(l, "cowboy", "Cowboy", "Cowboy", "HAT/cowboy", "NECK/bandana", "FEET/cowboy", "HANDS/leather");
        add(l, "gentleman", "Gentleman", "Gentleman", "HAT/tophat", "NECK/bowtie", "FACE/monocle", "HANDS/white", "FEET/ninja");
        add(l, "nature", "Waldgeist", "Forest spirit", "CAPE/forest", "SHOULDER/leaf", "FEET/flowers", "NECK/lei", "PET/bee", "AURA/butterflies");
        add(l, "boxer", "Boxer", "Boxer", "HANDS/boxing", "NECK/medal", "FEET/sneakerwhite", "HAT/backcap");
        add(l, "cloud", "Wolke sieben", "Cloud nine", "WINGS/cherub", "FEET/cloud", "HANDS/pompoms", "NECK/heart", "AURA/bubbles", "CAPE/gradientpink");
        add(l, "clown", "Zirkus", "Circus", "FEET/clown", "BACK/balloons", "NECK/ruff", "HANDS/white", "AURA/confetti");
    }

    static void add(List<Wear> l, String id, String de, String en, String... what) {
        l.add(Wear.set(id, de, en, what));
    }
}
