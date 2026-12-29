import java.util.*;

// T représente la valeur associée au choix : un nom de page ou une action.
class Menu<T> {
    private final Map<String, T> options = new LinkedHashMap<>();

    void ajouter(String titre, T valeur) {
        options.put(titre, valeur);
    }

    T choisir(String retour) {
        int numero = 1;
        for (String titre : options.keySet()) {
            System.out.println(numero + ". " + titre);
            numero++;
        }
        System.out.println("0. " + retour);
        int choix = Saisie.entier("Choix");
        if (choix == 0) return null;
        if (choix < 0 || choix > options.size()) {
            throw new IllegalArgumentException("Choix inconnu");
        }
        return new ArrayList<>(options.values()).get(choix - 1);
    }
}
