import java.util.*;
import java.util.concurrent.CancellationException;

class Saisie {
    private static final Scanner clavier = new Scanner(System.in);

    static String lire(String question) {
        System.out.print(question + " > ");
        String texte = clavier.nextLine().strip();
        if (texte.equals("/retour")) throw new CancellationException();
        return texte;
    }

    static String motDePasse() {
        if (System.console() == null) return lire("Mot de passe");
        char[] caracteres = System.console().readPassword("Mot de passe > ");
        if (caracteres == null) throw new NoSuchElementException();
        String secret = new String(caracteres);
        Arrays.fill(caracteres, ' ');
        if (secret.equals("/retour")) throw new CancellationException();
        return secret;
    }

    static String champ(String nom, String defaut) {
        if (defaut != null) nom += " [" + defaut + "]";
        String texte = lire(nom);
        if (texte.isEmpty() && defaut != null) texte = defaut;
        if (texte.isBlank() || texte.contains(";")) {
            throw new IllegalArgumentException("Champ vide ou point-virgule interdit");
        }
        return texte;
    }

    static int entier(String question) {
        return Integer.parseInt(lire(question));
    }

    static int quantite() {
        int nombre = Integer.parseInt(champ("Quantité", "1"));
        if (nombre <= 0) throw new IllegalArgumentException("Quantité positive requise");
        return nombre;
    }
}
