class Pharmacien extends Utilisateur {
    Pharmacien(String nom, String email, String empreinte) {
        super(nom, email, empreinte);
    }

    @Override
    String role() {
        return "Pharmacien";
    }
}
