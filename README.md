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
