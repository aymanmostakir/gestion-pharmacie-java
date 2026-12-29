import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

record Medicament(int id, String nom, BigDecimal prix, int stock, LocalDate expiration) {
    Medicament {
        nom = nom.strip();
        if (id <= 0 || nom.isBlank() || nom.contains(";") || prix.signum() <= 0 || stock < 0)
            throw new IllegalArgumentException("Identifiant, nom, prix ou stock invalide.");
        prix = prix.setScale(2, RoundingMode.UNNECESSARY);
    }

    boolean estPerime() {
        return expiration.isBefore(LocalDate.now());
    }

    String ligne() {
        return id + ";" + nom + ";" + prix + ";" + stock + ";" + expiration;
    }

    static Medicament lire(String ligne) {
        String[] c = ligne.split(";", -1);
        if (c.length != 5) throw new IllegalArgumentException("Ligne CSV incorrecte");
        return new Medicament(Integer.parseInt(c[0]), c[1], new BigDecimal(c[2]),
                Integer.parseInt(c[3]), LocalDate.parse(c[4]));
    }
}
