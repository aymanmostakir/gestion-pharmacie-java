import java.math.BigDecimal;
import java.nio.file.*;
import java.sql.Connection;
import java.time.LocalDate;
import java.util.*;

class TestPharmacie {
    interface Essai {
        void lancer() throws Exception;
    }

    static void verifier(boolean resultat, String message) {
        if (!resultat) throw new AssertionError(message);
    }

    static void refus(Essai action) throws Exception {
        try {
            action.lancer();
        } catch (IllegalArgumentException attendu) {
            return;
        }
        throw new AssertionError("Une action interdite a réussi");
    }

    public static void main(String[] args) throws Exception {
        String schema = "essai_" + UUID.randomUUID().toString().replace("-", "");
        BaseDonnees base = new BaseDonnees() {
            @Override
            Connection ouvrir() throws Exception {
                Connection connexion = super.ouvrir();
                modifier(connexion, "SET search_path TO " + schema);
                return connexion;
            }
        };
        try (var connexion = base.ouvrir()) {
            base.modifier(connexion, "CREATE SCHEMA " + schema);
            try {
                for (String sql : Files.readString(Path.of("schema.sql")).split(";")) {
                    if (!sql.isBlank()) base.modifier(connexion, sql);
                }
                tester(base);
                System.out.println("OK : comptes, stock, commandes, réservations, ventes et statistiques");
            } finally {
                base.modifier(connexion, "DROP SCHEMA " + schema + " CASCADE");
            }
        }
    }

    static void tester(BaseDonnees base) throws Exception {
        Pharmacie p = new Pharmacie(base);
        String hash = MotDePasse.creerEmpreinte("test");
        base.modifier("INSERT INTO comptes VALUES('a@test','A','Administrateur',?)", hash);
        refus(() -> p.connecter("a@test", "incorrect"));
        p.connecter("a@test", "test");
        p.creerCompte(new Client("C", "c@test", hash));
        p.creerCompte(new Pharmacien("P", "p@test", hash));
        verifier(p.comptes().size() == 3, "Comptes");

        LocalDate demain = LocalDate.now().plusDays(60);
        Categorie categorie = new Categorie("Divers");
        Fournisseur fournisseur = new Fournisseur("Test", "123");
        for (int id = 1; id <= 3; id++) {
            LocalDate date = id == 3 ? LocalDate.now().minusDays(1) : demain;
            Medicament lot = new Medicament(id, "Lot " + id, new BigDecimal("2.50"), 5, date);
            p.enregistrer(new Fiche(lot, categorie, fournisseur), false);
        }
        Medicament modifie = new Medicament(1, "A", BigDecimal.ONE, 5, demain);
        p.enregistrer(new Fiche(modifie, categorie, fournisseur), true);
        p.reapprovisionner(1, 1);
        p.commander(1, 2);
        p.receptionner(1);
        refus(() -> p.receptionner(1));
        verifier(p.commandes().get(0)[4].equals("Reçue"), "Commande");
        verifier(p.catalogue(true).size() == 2, "Alertes");
        verifier(p.catalogue(false).get(0)[3].equals("8"), "Stock");

        p.connecter("c@test", "test");
        verifier(p.catalogue(false).size() == 2, "Lot périmé visible");
        refus(p::comptes);
        refus(() -> p.vendre(null, Map.of(1, 1)));
        refus(() -> p.reserver(3, 1));
        p.reserver(2, 1);
        p.annuler(1);
        p.reserver(2, 5);
        p.connecter("a@test", "test");
        p.changerEtat("c@test");
        p.connecter("p@test", "test");
        refus(() -> p.retirer(2));
        verifier(p.reservations().stream().anyMatch(r -> r[4].equals("Active")), "Rollback retrait");
        p.connecter("a@test", "test");
        p.changerEtat("c@test");
        p.connecter("p@test", "test");
        refus(() -> p.vendre(null, Map.of(1, 1, 2, 1)));
        refus(() -> p.vendre(null, Map.of(3, 1)));
        verifier(p.ventes().isEmpty() && p.catalogue(false).get(0)[3].equals("8"), "Vente partielle");
        verifier(p.retirer(2).total().toString().equals("12.50"), "Total retrait");
        refus(() -> p.retirer(2));
        p.reapprovisionner(2, 3);
        verifier(p.vendre(null, Map.of(1, 2, 2, 1)).total().toString().equals("4.50"), "Total panier");
        p.connecter("c@test", "test");
        verifier(p.ventes().size() == 1, "Historique personnel");
        p.connecter("a@test", "test");
        verifier(p.statistiques().get(0)[2].equals("17.00"), "Chiffre d’affaires");
    }
}
