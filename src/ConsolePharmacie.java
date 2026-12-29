import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.CancellationException;

class ConsolePharmacie {
    private final Pharmacie pharmacie;
    private List<String[]> lignes;
    private String filtre;

    @FunctionalInterface
    interface Action {
        void executer() throws Exception;
    }

    ConsolePharmacie(Pharmacie pharmacie) {
        this.pharmacie = pharmacie;
    }

    void demarrer() {
        Utilisateur session = null;
        while (true) {
            try {
                if (session == null) {
                    System.out.println("\nPHARMACIE | Connexion • /retour pour annuler une saisie");
                    String email = Saisie.lire("Email (0 pour quitter)");
                    if (email.equals("0")) return;
                    session = pharmacie.connecter(email, Saisie.motDePasse());
                }
                System.out.println("\n" + session.nom + " | " + session.role());
                String page = choisirPage();
                if (page == null) {
                    pharmacie.deconnecter();
                    session = null;
                } else {
                    consulter(page);
                }
            } catch (NoSuchElementException fin) {
                return;
            } catch (CancellationException annulation) {
                System.out.println("Annulé");
            } catch (NumberFormatException erreur) {
                System.out.println("Nombre invalide");
            } catch (Exception erreur) {
                System.out.println("Erreur : " + erreur.getMessage());
            }
        }
    }

    private String choisirPage() {
        Menu<String> menu = new Menu<>();
        menu.ajouter("Catalogue", "Catalogue");
        String historique = pharmacie.professionnel() ? "Ventes" : "Mes achats";
        menu.ajouter(historique, historique);
        if (!pharmacie.admin()) menu.ajouter("Réservations", "Réservations");
        if (pharmacie.professionnel()) menu.ajouter("Alertes", "Alertes");
        if (pharmacie.admin()) {
            menu.ajouter("Utilisateurs", "Utilisateurs");
            menu.ajouter("Commandes", "Commandes");
            menu.ajouter("Statistiques", "Statistiques");
        }
        return menu.choisir("Déconnexion");
    }

    private void consulter(String page) throws Exception {
        filtre = "";
        while (true) {
            System.out.println("\n--- " + page + " ---");
            Menu<Action> menu = new Menu<>();
            switch (page) {
                case "Catalogue", "Alertes" -> catalogue(menu, page.equals("Alertes"));
                case "Ventes", "Mes achats" -> afficher("N°;Date;Vendeur;Client;Articles;Total", pharmacie.ventes());
                case "Réservations" -> reservations(menu);
                case "Utilisateurs" -> utilisateurs(menu);
                case "Commandes" -> {
                    afficher("N°;Lot;Quantité;Fournisseur;Statut", pharmacie.commandes());
                    menu.ajouter("Réceptionner", () -> pharmacie.receptionner(id()));
                }
                case "Statistiques" -> afficher("Jour;Ventes;Chiffre d’affaires;Panier moyen", pharmacie.statistiques());
            }
            menu.ajouter("Rechercher (vide pour tout afficher)", this::rechercher);
            Action action = menu.choisir("Retour");
            if (action == null) return;
            action.executer();
            System.out.println("OK");
        }
    }

    private void rechercher() {
        filtre = Saisie.lire("Recherche").toLowerCase(Locale.ROOT);
    }

    private void afficher(String titres, List<String[]> donnees) {
        // Stream : conserver uniquement les lignes contenant le texte recherché.
        lignes = donnees.stream()
                .filter(ligne -> String.join(" ", ligne).toLowerCase(Locale.ROOT).contains(filtre))
                .toList();
        System.out.println(titres.replace(";", " | "));
        lignes.forEach(ligne -> System.out.println(String.join(" | ", ligne)));
        System.out.println(lignes.size() + " résultat(s)\n");
    }

    private String[] selection() {
        String cle = Saisie.lire("Identifiant de la première colonne");
        return lignes.stream()
                .filter(ligne -> ligne[0].equals(cle))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Ligne inconnue"));
    }

    private int id() {
        return Integer.parseInt(selection()[0]);
    }

    private void catalogue(Menu<Action> menu, boolean alertes) throws Exception {
        afficher("Lot;Nom;Prix;Stock;Disponible;Expiration;Catégorie;Fournisseur;Téléphone",
                pharmacie.catalogue(alertes));
        if (!pharmacie.professionnel()) {
            menu.ajouter("Réserver", () -> pharmacie.reserver(id(), Saisie.quantite()));
            return;
        }
        menu.ajouter("Ajouter un lot", () -> fiche(false));
        menu.ajouter("Modifier", () -> fiche(true));
        menu.ajouter("Réapprovisionner", () -> pharmacie.reapprovisionner(id(), Saisie.quantite()));
        menu.ajouter("Nouvelle vente", this::vente);
        if (pharmacie.admin()) {
            menu.ajouter("Commander", () -> pharmacie.commander(id(), Saisie.quantite()));
        }
    }

    private void fiche(boolean modification) throws Exception {
        String[] ancienne = modification ? selection() : new String[9];
        System.out.println("Fiche du lot");
        int numero = Integer.parseInt(Saisie.champ("ID", ancienne[0]));
        String nom = Saisie.champ("Nom", ancienne[1]);
        BigDecimal prix = new BigDecimal(Saisie.champ("Prix", ancienne[2]).replace(',', '.'));
        int stock = Integer.parseInt(Saisie.champ("Stock", ancienne[3]));
        if (modification && (numero != Integer.parseInt(ancienne[0]) || stock != Integer.parseInt(ancienne[3]))) {
            throw new IllegalArgumentException("ID et stock fixes. Utilisez Réapprovisionner pour ajouter du stock.");
        }
        LocalDate date = LocalDate.parse(Saisie.champ("Expiration AAAA-MM-JJ", ancienne[5]));
        Categorie categorie = new Categorie(Saisie.champ("Catégorie", ancienne[6]));
        String fournisseur = Saisie.champ("Fournisseur", ancienne[7]);
        String telephone = Saisie.champ("Téléphone", ancienne[8]);

        Medicament lot = new Medicament(numero, nom, prix, stock, date);
        Fiche fiche = new Fiche(lot, categorie, new Fournisseur(fournisseur, telephone));
        pharmacie.enregistrer(fiche, modification);
    }

    private void vente() throws Exception {
        // La clé est le numéro du lot, la valeur est la quantité totale demandée.
        Map<Integer, Integer> panier = new TreeMap<>();
        do {
            System.out.println("Panier " + panier);
            int lot = Saisie.entier("ID du lot");
            panier.merge(lot, Saisie.quantite(), Math::addExact);
        } while (Saisie.lire("Ajouter un article ? (o/n)").equalsIgnoreCase("o"));

        System.out.println("Valider la vente " + panier);
        String email = Saisie.champ("Email client ou - pour vente libre", "-");
        if (email.equals("-")) email = null;
        Vente vente = pharmacie.vendre(email, panier);
        System.out.println(vente.recu());
    }

    private void reservations(Menu<Action> menu) throws Exception {
        afficher("N°;Client;Lot;Quantité;Statut;Article", pharmacie.reservations());
        menu.ajouter("Annuler la réservation", () -> pharmacie.annuler(id()));
        if (pharmacie.professionnel()) {
            menu.ajouter("Encaisser le retrait", () -> System.out.println(pharmacie.retirer(id()).recu()));
        }
    }

    private void utilisateurs(Menu<Action> menu) throws Exception {
        afficher("Email;Nom;Rôle;Actif", pharmacie.comptes());
        menu.ajouter("Créer un compte", this::creerCompte);
        menu.ajouter("Activer / désactiver", () -> pharmacie.changerEtat(selection()[0]));
    }

    private void creerCompte() throws Exception {
        String nom = Saisie.champ("Nom", null);
        String email = Saisie.champ("Email", null);
        String role = Saisie.champ("Rôle", "Client");
        String secret = Saisie.motDePasse();
        if (secret.isBlank()) throw new IllegalArgumentException("Mot de passe obligatoire");
        String empreinte = MotDePasse.creerEmpreinte(secret);
        pharmacie.creerCompte(Utilisateur.creer(role, nom, email, empreinte));
    }
}
