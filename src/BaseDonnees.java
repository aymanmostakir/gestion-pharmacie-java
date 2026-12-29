import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

// Toute la gestion technique de JDBC se trouve ici.
class BaseDonnees {
    private static final String URL = "jdbc:postgresql://127.0.0.1:55432/";

    private String cle(String fichier) throws Exception {
        return Files.readString(Path.of("localdb", fichier)).strip();
    }

    Connection ouvrir() throws Exception {
        return DriverManager.getConnection(URL + "pharmacie", "pharma", cle("app"));
    }

    // Un seul mécanisme de transaction pour les ventes, les réservations et les commandes.
    @FunctionalInterface
    interface Operation<T> {
        T executer(Connection connexion) throws Exception;
    }

    <T> T transaction(Operation<T> operation) throws Exception {
        try (Connection connexion = ouvrir()) {
            connexion.setAutoCommit(false);
            try {
                T resultat = operation.executer(connexion);
                connexion.commit();
                return resultat;
            } catch (Exception erreur) {
                connexion.rollback();
                throw erreur;
            }
        }
    }

    private void remplir(PreparedStatement requete, Object[] valeurs) throws SQLException {
        // Les positions JDBC commencent à 1, les indices du tableau à 0.
        for (int i = 0; i < valeurs.length; i++) {
            requete.setObject(i + 1, valeurs[i]);
        }
    }

    int modifier(Connection connexion, String sql, Object... valeurs) throws SQLException {
        try (var requete = connexion.prepareStatement(sql)) {
            remplir(requete, valeurs);
            return requete.executeUpdate();
        }
    }

    List<String[]> lire(Connection connexion, String sql, Object... valeurs) throws SQLException {
        List<String[]> lignes = new ArrayList<>();
        try (var requete = connexion.prepareStatement(sql)) {
            remplir(requete, valeurs);
            try (var resultat = requete.executeQuery()) {
                int colonnes = resultat.getMetaData().getColumnCount();
                while (resultat.next()) {
                    String[] ligne = new String[colonnes];
                    for (int i = 0; i < colonnes; i++) {
                        ligne[i] = resultat.getString(i + 1);
                    }
                    lignes.add(ligne);
                }
            }
        }
        return lignes;
    }

    List<String[]> lire(String sql, Object... valeurs) throws Exception {
        try (var connexion = ouvrir()) {
            return lire(connexion, sql, valeurs);
        }
    }

    void modifier(String sql, Object... valeurs) throws Exception {
        try (var connexion = ouvrir()) {
            if (modifier(connexion, sql, valeurs) == 0) {
                throw new IllegalArgumentException("Aucune modification. Actualisez la liste.");
            }
        }
    }

    void initialiser() throws Exception {
        preparerServeur();
        transaction(connexion -> {
            if (!lire(connexion, "SELECT 1 FROM pg_tables WHERE schemaname='public' AND tablename='lots'").isEmpty()) {
                return false; // Ne jamais réimporter le stock d'une base existante.
            }
            for (String sql : Files.readString(Path.of("schema.sql")).split(";")) {
                if (!sql.isBlank()) modifier(connexion, sql);
            }
            for (Medicament lot : StockCsv.importer()) {
                modifier(connexion, "INSERT INTO lots(id,nom,prix,stock,expiration) VALUES(?,?,?,?,?)",
                        lot.id(), lot.nom(), lot.prix(), lot.stock(), lot.expiration());
            }
            compteDemo(connexion, "admin", "Administrateur");
            compteDemo(connexion, "pharmacien", "Pharmacien");
            compteDemo(connexion, "client", "Client");
            return true;
        });
    }

    private void compteDemo(Connection connexion, String login, String role) throws SQLException {
        modifier(connexion, "INSERT INTO comptes(email,nom,profil,empreinte) VALUES(?,?,?,?)",
                login + "@pharma.test", role, role, MotDePasse.creerEmpreinte(login + "123"));
    }

    private void preparerServeur() throws Exception {
        try (var connexion = DriverManager.getConnection(URL + "postgres", "postgres", cle("admin"))) {
            if (lire(connexion, "SELECT 1 FROM pg_roles WHERE rolname='pharma'").isEmpty()) {
                String secret = cle("app");
                if (!secret.matches("[0-9a-f]{32}")) throw new IllegalArgumentException("Clé incorrecte");
                modifier(connexion, "CREATE ROLE pharma LOGIN PASSWORD '" + secret + "'");
            }
            if (lire(connexion, "SELECT 1 FROM pg_database WHERE datname='pharmacie'").isEmpty()) {
                modifier(connexion, "CREATE DATABASE pharmacie OWNER pharma");
            }
        }
    }
}
