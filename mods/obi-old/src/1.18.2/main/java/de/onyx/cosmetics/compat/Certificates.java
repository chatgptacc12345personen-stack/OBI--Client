package de.onyx.cosmetics.compat;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import net.minecraft.client.MinecraftClient;

/**
 * Minecraft 1.19+ fetches the player's certificate (key pair signed by Mojang) at start; 1.18 does not have it yet.
 * OBI asks Mojang's own service for it the same way (player/certificates with the player's session), only to prove
 * to the OBI server who is logging in. Nothing is stored.
 */
public final class Certificates {
    private static final String URL = "https://api.minecraftservices.com/player/certificates";

    /** The part of PlayerPublicKey.PublicKeyData and the signer of 1.19 that OBI's login uses. */
    public record Cert(PublicKey key, Instant expiresAt, byte[] keySignature, PrivateKey privateKey) {
        public Cert data() { return this; }

        public byte[] sign(byte[] data) {
            try {
                Signature s = Signature.getInstance("SHA256withRSA");
                s.initSign(privateKey);
                s.update(data);
                return s.sign();
            } catch (Exception e) {
                throw new IllegalStateException("signing failed", e);
            }
        }
    }

    private Certificates() { }

    public static Cert fetch(MinecraftClient mc) throws Exception {
        HttpRequest req = HttpRequest.newBuilder(URI.create(URL)).timeout(Duration.ofSeconds(20))
                .header("Authorization", "Bearer " + mc.getSession().getAccessToken())
                .POST(HttpRequest.BodyPublishers.noBody()).build();
        HttpResponse<String> r = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build().send(req, HttpResponse.BodyHandlers.ofString());
        if (r.statusCode() != 200) throw new IllegalStateException("no player certificate (" + r.statusCode() + ")");
        JsonObject o = JsonParser.parseString(r.body()).getAsJsonObject();
        JsonObject pair = o.getAsJsonObject("keyPair");
        KeyFactory rsa = KeyFactory.getInstance("RSA");
        PrivateKey priv = rsa.generatePrivate(new PKCS8EncodedKeySpec(pem(pair.get("privateKey").getAsString())));
        PublicKey pub = rsa.generatePublic(new X509EncodedKeySpec(pem(pair.get("publicKey").getAsString())));
        byte[] sig = Base64.getDecoder().decode(o.get("publicKeySignatureV2").getAsString());
        return new Cert(pub, Instant.parse(o.get("expiresAt").getAsString()), sig, priv);
    }

    private static byte[] pem(String text) {
        return Base64.getMimeDecoder().decode(text.replaceAll("-----[A-Z ]+-----", "").trim());
    }
}
