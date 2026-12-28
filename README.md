# Pharmacie en console

Dans PowerShell, depuis ce dossier, exécuter `./lancer.ps1`. Le script compile les sources, démarre PostgreSQL si nécessaire et ouvre le menu texte.

| Profil | Email | Mot de passe de démonstration |
|---|---|---|
| Administrateur | admin@pharma.test | admin123 |
| Pharmacien | pharmacien@pharma.test | pharmacien123 |
| Client | client@pharma.test | client123 |

Saisir le numéro du menu. Utiliser 0 pour revenir, se déconnecter ou quitter à la connexion. La commande /retour annule une saisie. Entrée conserve la valeur entre crochets.

Le catalogue permet de vendre ou réserver selon le rôle. Les retraits se font dans Réservations avec le compte pharmacien.

PostgreSQL local conserve les opérations dans pharmacie sur 127.0.0.1 port 55432. Le fichier data/stock.csv sert au premier import. Un thread exporte le stock toutes les 10 secondes dans data/sauvegarde.csv. Cet export couvre seulement les lots. Conserver localdb et lib sur cette machine et garder les clés locales privées.

## Installation après clonage

Sous Windows x64, prévoir un JDK 17 ou supérieur, Python 3.12 ou supérieur et le port 55432 libre. Depuis la racine du dépôt dans PowerShell, exécuter une fois le premier script, puis le second à chaque lancement.

```powershell
.\installer.ps1
.\lancer.ps1
```

Le premier script télécharge PostgreSQL et le pilote JDBC, vérifie leurs empreintes SHA-256 et crée une instance locale avec de nouvelles clés. Le second démarre le serveur et initialise les tables au premier lancement. Pour utiliser Ctrl+F5 dans VS Code, installer Extension Pack for Java et démarrer PostgreSQL au préalable.

Projet pédagogique avec comptes de démonstration. Utiliser uniquement des données fictives. Le dépôt ne contient ni la base locale ni les exports.
