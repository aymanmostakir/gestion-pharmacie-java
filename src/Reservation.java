record Reservation(int id, String client, int lot, int quantite, String statut) {
    static Reservation lire(String[] ligne) {
        return new Reservation(Integer.parseInt(ligne[0]), ligne[1], Integer.parseInt(ligne[2]),
                Integer.parseInt(ligne[3]), ligne[4]);
    }
}
