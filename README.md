# Pharmacie en console

## Démarrage sur Windows 10/11 x64

1. [Télécharger le ZIP](https://github.com/aymanmostakir/gestion-pharmacie-java/archive/refs/heads/main.zip) et extraire tout le dossier dans un emplacement accessible en écriture.
2. Double-cliquer sur **Pharmacie.cmd**. Garder la connexion Internet pendant le premier lancement.
3. Attendre le menu de connexion et utiliser un compte ci-dessous.

Le lanceur détecte un JDK 17+ ou télécharge Temurin 21 dans le dossier local. Il installe PostgreSQL et le pilote JDBC, compile Java et démarre le serveur. Python et VS Code sont facultatifs. Windows doit disposer de curl.exe et tar.exe. Le port 55432 doit être libre pour cette instance.

Dans le terminal intégré de VS Code, ouvrir le dossier du projet et exécuter `.\Pharmacie.cmd`. Le bouton Run Java seul ne démarre pas PostgreSQL.

Chaque copie possède sa propre base dans localdb. Réutiliser le même dossier pour conserver ses données. Si le serveur est déjà lancé depuis une autre copie, arrêter cette ancienne instance depuis son dossier avec `.\localdb\bin\pg_ctl.exe -D localdb/cluster stop` après avoir fermé son application.

## Comptes de démonstration

| Profil | Email | Mot de passe de démonstration |
|---|---|---|
| Administrateur | admin@pharma.test | admin123 |
| Pharmacien | pharmacien@pharma.test | pharmacien123 |
| Client | client@pharma.test | client123 |

Saisir le numéro du menu. Utiliser 0 pour revenir, se déconnecter ou quitter à la connexion. La commande /retour annule une saisie. Entrée conserve la valeur entre crochets.

Le catalogue permet de vendre ou réserver selon le rôle. Les retraits se font dans Réservations avec le compte pharmacien.

PostgreSQL local conserve les opérations dans pharmacie sur 127.0.0.1 port 55432. Le fichier data/stock.csv sert au premier import. Un thread exporte le stock toutes les 10 secondes dans data/sauvegarde.csv. Cet export couvre seulement les lots. Conserver localdb et lib sur cette machine et garder les clés locales privées.

## Comprendre le code

Commencer par `src/Main.java`. La méthode main prépare PostgreSQL, lance un export périodique et ouvre le menu.

| Notion | Où regarder | Exemple |
|---|---|---|
| Héritage et polymorphisme | Utilisateur, Client, Administrateur, Pharmacien | Chaque profil redéfinit role() et partage la vérification du mot de passe. |
| Généricité | Menu<T> | Un menu retourne un nom de rubrique ou une action à exécuter. |
| Interface fonctionnelle | ConsolePharmacie.Action | Une option appelle une méthode Java via une lambda. |
| Collections | ConsolePharmacie.vente | TreeMap associe les numéros des lots aux quantités cumulées. |
| Stream API | ConsolePharmacie.afficher et Vente.total | filter recherche du texte. map et reduce additionnent les sous-totaux. |
| Transactions | BaseDonnees.transaction et Pharmacie.encaisser | Une erreur annule toutes les écritures de la vente. |
| Threads et fichiers | Main et StockCsv | Runnable exporte les lots via FileOutputStream. Le premier import utilise FileInputStream. |

### Suivre un achat

1. Le client réserve un lot dans le catalogue. La quantité disponible baisse, le stock physique reste inchangé.
2. Le pharmacien choisit Réservations puis Encaisser le retrait. La méthode retirer récupère les données de la réservation.
3. La méthode encaisser vérifie tous les lots, crée la vente et déduit les quantités. La transaction valide ces opérations ensemble.
4. La console imprime le reçu. Le client retrouve la vente dans Mes achats.

### Vérifier la logique métier

Après un premier lancement, laisser le serveur local actif. Avec un JDK 17+ accessible dans PowerShell, exécuter depuis le dossier du projet :

```powershell
javac -encoding UTF-8 -d out/tests (Get-ChildItem src/*.java,tests/*.java).FullName
java -cp "out/tests;lib/*" TestPharmacie
```

Le test crée son propre schéma PostgreSQL puis le supprime.
