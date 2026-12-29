record Commande(int id, int lot, int quantite, String fournisseur, String statut) {
    static Commande lire(String[] ligne) {
        return new Commande(Integer.parseInt(ligne[0]), Integer.parseInt(ligne[1]),
                Integer.parseInt(ligne[2]), ligne[3], ligne[4]);
    }
}
