class Administrateur extends Utilisateur {
    Administrateur(String nom, String email, String empreinte) {
        super(nom, email, empreinte);
    }

    @Override
    String role() {
        return "Administrateur";
    }
}
