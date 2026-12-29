abstract class Utilisateur {
    final String nom;
    final String email;
    final String empreinte; // Valeur enregistrée en base pour vérifier le mot de passe.

    Utilisateur(String nom, String email, String empreinte) {
        this.nom = nom;
        this.email = email;
        this.empreinte = empreinte;
    }

    // Chaque classe fille indique son propre rôle.
    abstract String role();

    boolean seConnecter(String motDePasse) {
        return MotDePasse.verifier(motDePasse, empreinte);
    }

    // Le rôle vient du menu de création ou de la base de données.
    static Utilisateur creer(String role, String nom, String email, String empreinte) {
        if (!email.matches("[^@\\s]+@[^@\\s]+")) {
            throw new IllegalArgumentException("Adresse invalide");
        }

        switch (role) {
            case "Client":
                return new Client(nom, email, empreinte);
            case "Pharmacien":
                return new Pharmacien(nom, email, empreinte);
            case "Administrateur":
                return new Administrateur(nom, email, empreinte);
            default:
                throw new IllegalArgumentException("Rôle inconnu");
        }
    }
}
