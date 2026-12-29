import java.io.*;
import java.util.List;
import static java.nio.charset.StandardCharsets.UTF_8;

// Le thread secondaire ouvre sa propre connexion, indépendante du menu.
class StockCsv implements Runnable {
    private final BaseDonnees base;

    StockCsv(BaseDonnees base) {
        this.base = base;
    }

    static List<Medicament> importer() throws IOException {
        try (var fichier = new FileInputStream("data/stock.csv");
             var lecteur = new BufferedReader(new InputStreamReader(fichier, UTF_8))) {
            return lecteur.lines()
                    .filter(ligne -> !ligne.isBlank())
                    .map(Medicament::lire)
                    .toList();
        }
    }

    // Deux appels simultanés dans la même JVM ne doivent pas mélanger leurs écritures.
    static synchronized void exporter(List<String[]> lignes) throws IOException {
        try (var fichier = new FileOutputStream("data/sauvegarde.csv");
             var sortie = new BufferedWriter(new OutputStreamWriter(fichier, UTF_8))) {
            for (String[] ligne : lignes) {
                sortie.write(String.join(";", ligne));
                sortie.newLine();
            }
        }
    }

    @Override
    public void run() {
        try {
            exporter(base.lire("SELECT id,nom,prix,stock,expiration FROM lots ORDER BY id"));
        } catch (Exception erreur) {
            System.err.println("Échec de l’export CSV : " + erreur.getMessage());
        }
    }
}
