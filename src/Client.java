class Client extends Utilisateur {
    Client(String nom, String email, String empreinte) {
        super(nom, email, empreinte);
    }

    @Override
    String role() {
        return "Client";
    }
}
