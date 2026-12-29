import java.sql.Connection;
import java.time.LocalDate;
import java.util.*;

// Règles métier de la session en cours.
class Pharmacie {
    private final BaseDonnees base;
    private Utilisateur utilisateur;

    Pharmacie(BaseDonnees base) {
        this.base = base;
    }

    private void exiger(boolean condition, String message) {
        if (!condition) throw new IllegalArgumentException(message);
    }

    boolean admin() {
        return utilisateur instanceof Administrateur;
    }

    boolean professionnel() {
        return admin() || utilisateur instanceof Pharmacien;
    }

    Utilisateur connecter(String email, String motDePasse) throws Exception {
        utilisateur = null;
        var comptes = base.lire("SELECT nom,profil,empreinte FROM comptes WHERE email=? AND actif", email);
        exiger(!comptes.isEmpty(), "Identifiants incorrects");
        String[] compte = comptes.get(0);
        Utilisateur candidat = Utilisateur.creer(compte[1], compte[0], email, compte[2]);
        exiger(candidat.seConnecter(motDePasse), "Identifiants incorrects");
        utilisateur = candidat;
        return utilisateur;
    }

    void deconnecter() {
        utilisateur = null;
    }

    void creerCompte(Utilisateur compte) throws Exception {
        exiger(admin(), "Accès administrateur requis");
        base.modifier("INSERT INTO comptes(email,nom,profil,empreinte) VALUES(?,?,?,?)",
                compte.email, compte.nom, compte.role(), compte.empreinte);
    }

    void changerEtat(String email) throws Exception {
        exiger(admin(), "Accès administrateur requis");
        exiger(!email.equals(utilisateur.email), "Compte en cours d’utilisation");
        base.modifier("UPDATE comptes SET actif=NOT actif WHERE email=?", email);
    }

    // Les listes sont filtrées côté serveur avant affichage.
    List<String[]> catalogue(boolean alertes) throws Exception {
        String sql = "SELECT * FROM catalogue";
        if (!professionnel()) {
            sql += " WHERE expiration >= CURRENT_DATE";
        } else if (alertes) {
            sql += " WHERE disponible <= 5 OR expiration <= CURRENT_DATE + 30";
        }
        return base.lire(sql + " ORDER BY nom");
    }

    List<String[]> ventes() throws Exception {
        if (professionnel()) return base.lire("SELECT * FROM historique ORDER BY id DESC");
        return base.lire("SELECT * FROM historique WHERE client=? ORDER BY id DESC", utilisateur.email);
    }

    List<String[]> reservations() throws Exception {
        String sql = "SELECT r.id,client,lot,q,statut,nom FROM reservations r JOIN lots l ON lot=l.id";
        if (utilisateur instanceof Pharmacien) return base.lire(sql);
        exiger(utilisateur instanceof Client, "Accès refusé");
        return base.lire(sql + " WHERE client=?", utilisateur.email);
    }

    List<String[]> comptes() throws Exception {
        exiger(admin(), "Accès refusé");
        return base.lire("SELECT email,nom,profil,actif FROM comptes ORDER BY nom");
    }

    List<String[]> commandes() throws Exception {
        exiger(admin(), "Accès refusé");
        return base.lire("SELECT * FROM commandes ORDER BY id DESC");
    }

    List<String[]> statistiques() throws Exception {
        exiger(admin(), "Accès refusé");
        return base.lire("""
                SELECT jour, COUNT(*), SUM(total), ROUND(AVG(total), 2)
                FROM historique GROUP BY jour ORDER BY jour DESC
                """);
    }

    void enregistrer(Fiche fiche, boolean modification) throws Exception {
        exiger(professionnel(), "Accès refusé");
        Medicament lot = fiche.lot();
        Fournisseur fournisseur = fiche.fournisseur();
        if (modification) {
            base.modifier("""
                    UPDATE lots SET nom=?, prix=?, expiration=?, categorie=?, fournisseur=?, telephone=?
                    WHERE id=? AND stock=?
                    """, lot.nom(), lot.prix(), lot.expiration(), fiche.categorie().nom(),
                    fournisseur.nom(), fournisseur.telephone(), lot.id(), lot.stock());
        } else {
            base.modifier("""
                    INSERT INTO lots(id,nom,prix,stock,expiration,categorie,fournisseur,telephone)
                    VALUES(?,?,?,?,?,?,?,?)
                    """, lot.id(), lot.nom(), lot.prix(), lot.stock(), lot.expiration(),
                    fiche.categorie().nom(), fournisseur.nom(), fournisseur.telephone());
        }
    }

    void reapprovisionner(int lot, int quantite) throws Exception {
        exiger(professionnel() && quantite > 0, "Réapprovisionnement invalide");
        base.modifier("UPDATE lots SET stock=stock+? WHERE id=?", quantite, lot);
    }

    void commander(int lot, int quantite) throws Exception {
        exiger(admin() && quantite > 0, "Commande invalide");
        base.modifier("""
                INSERT INTO commandes(lot,q,fournisseur)
                SELECT id,?,fournisseur FROM lots WHERE id=?
                """, quantite, lot);
    }

    void receptionner(int numero) throws Exception {
        exiger(admin(), "Accès refusé");
        base.transaction(connexion -> {
            var lignes = base.lire(connexion, """
                    UPDATE commandes SET statut='Reçue'
                    WHERE id=? AND statut='En attente' RETURNING id,lot,q,fournisseur,statut
                    """, numero);
            exiger(!lignes.isEmpty(), "Commande absente ou déjà reçue");
            Commande commande = Commande.lire(lignes.get(0));
            return base.modifier(connexion, "UPDATE lots SET stock=stock+? WHERE id=?",
                    commande.quantite(), commande.lot());
        });
    }

    // Une réservation bloque des unités sans réduire le stock physique.
    void reserver(int lot, int quantite) throws Exception {
        exiger(utilisateur instanceof Client, "Accès refusé");
        base.transaction(connexion -> {
            verifier(connexion, lot, quantite);
            return base.modifier(connexion, "INSERT INTO reservations(client,lot,q) VALUES(?,?,?)",
                    utilisateur.email, lot, quantite);
        });
    }

    void annuler(int numero) throws Exception {
        boolean pharmacien = utilisateur instanceof Pharmacien;
        exiger(pharmacien || utilisateur instanceof Client, "Accès refusé");
        base.modifier("""
                UPDATE reservations SET statut='Annulée'
                WHERE id=? AND statut='Active' AND (client=? OR ?)
                """, numero, utilisateur.email, pharmacien);
    }

    private Medicament verifier(Connection connexion, int lot, int quantite) throws Exception {
        // Le verrou reste actif jusqu'au commit ou au rollback.
        var lots = base.lire(connexion,
                "SELECT id,nom,prix,stock,expiration FROM lots WHERE id=? FOR UPDATE", lot);
        exiger(!lots.isEmpty(), "Lot inconnu");
        Medicament medicament = Medicament.lire(String.join(";", lots.get(0)));
        exiger(!medicament.estPerime(), "Lot périmé");

        var somme = base.lire(connexion,
                "SELECT COALESCE(SUM(q),0) FROM reservations WHERE lot=? AND statut='Active'", lot);
        int disponible = medicament.stock() - Integer.parseInt(somme.get(0)[0]);
        exiger(quantite > 0 && quantite <= disponible, "Quantité indisponible");
        return medicament;
    }

    Vente vendre(String client, Map<Integer, Integer> panier) throws Exception {
        exiger(professionnel() && !panier.isEmpty(), "Vente impossible");
        return base.transaction(connexion -> encaisser(connexion, client, panier));
    }

    Vente retirer(int numero) throws Exception {
        exiger(utilisateur instanceof Pharmacien, "Pharmacien requis");
        return base.transaction(connexion -> {
            // Si la vente échoue, le rollback réactive aussi la réservation.
            var lignes = base.lire(connexion, """
                    UPDATE reservations SET statut='Retirée'
                    WHERE id=? AND statut='Active' RETURNING id,client,lot,q,statut
                    """, numero);
            exiger(!lignes.isEmpty(), "Réservation indisponible");
            Reservation retrait = Reservation.lire(lignes.get(0));
            return encaisser(connexion, retrait.client(), Map.of(retrait.lot(), retrait.quantite()));
        });
    }

    private Vente encaisser(Connection connexion, String client, Map<Integer, Integer> panier) throws Exception {
        if (client != null) {
            var comptes = base.lire(connexion,
                    "SELECT 1 FROM comptes WHERE email=? AND profil='Client' AND actif", client);
            exiger(!comptes.isEmpty(), "Client inconnu");
        }

        // 1. Vérifier tout le panier dans le même ordre pour toutes les ventes.
        List<LigneVente> lignes = new ArrayList<>();
        for (var article : new TreeMap<>(panier).entrySet()) {
            int quantite = article.getValue();
            Medicament lot = verifier(connexion, article.getKey(), quantite);
            lignes.add(new LigneVente(lot.id(), lot.nom(), quantite, lot.prix()));
        }

        // 2. Créer la vente et récupérer son numéro.
        var resultat = base.lire(connexion, "INSERT INTO ventes(vendeur,client) VALUES(?,?) RETURNING id",
                utilisateur.email, client);
        int numero = Integer.parseInt(resultat.get(0)[0]);

        // 3. Enregistrer les articles et déduire les quantités vendues.
        for (LigneVente ligne : lignes) {
            base.modifier(connexion, "INSERT INTO lignes(vente,lot,nom,q,prix) VALUES(?,?,?,?,?)",
                    numero, ligne.lot(), ligne.nom(), ligne.quantite(), ligne.prix());
            base.modifier(connexion, "UPDATE lots SET stock=stock-? WHERE id=?", ligne.quantite(), ligne.lot());
        }
        String acheteur = client == null ? "Comptoir" : client;
        return new Vente(numero, LocalDate.now(), utilisateur.email, acheteur, lignes);
    }
}
