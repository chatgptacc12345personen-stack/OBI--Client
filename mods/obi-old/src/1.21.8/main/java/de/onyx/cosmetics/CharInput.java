package de.onyx.cosmetics;

/** A typed letter as newer versions describe it. */
public record CharInput(char letter, int modifiers) {
    public boolean isValidChar() {
        return net.minecraft.util.StringHelper.isValidChar(letter);
    }

    public String asString() {
        return String.valueOf(letter);
    }
}
