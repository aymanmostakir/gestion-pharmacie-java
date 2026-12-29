import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

final class MotDePasse {
    // Les deux parties sont conservées ensemble dans la colonne empreinte.
    static String creerEmpreinte(String motDePasse) {
        byte[] sel = new byte[16];
        new SecureRandom().nextBytes(sel);
        return Base64.getEncoder().encodeToString(sel) + ":" + calculer(motDePasse, sel);
    }

    static boolean verifier(String motDePasse, String empreinte) {
        String[] parties = empreinte.split(":");
        byte[] sel = Base64.getDecoder().decode(parties[0]);
        return parties[1].equals(calculer(motDePasse, sel));
    }

    private static String calculer(String motDePasse, byte[] sel) {
        var parametres = new PBEKeySpec(motDePasse.toCharArray(), sel, 600000, 256);
        try {
            var fabrique = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
            byte[] resultat = fabrique.generateSecret(parametres).getEncoded();
            return Base64.getEncoder().encodeToString(resultat);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        } finally {
            parametres.clearPassword();
        }
    }
}
