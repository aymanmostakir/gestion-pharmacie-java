import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

record Vente(int id, LocalDate date, String vendeur, String client, List<LigneVente> lignes) {
    BigDecimal total() {
        return lignes.stream()
                .map(LigneVente::sousTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    String recu() {
        StringBuilder texte = new StringBuilder("Vente " + id + " • " + date);
        texte.append("\n").append(vendeur).append(" → ").append(client).append("\n");
        for (LigneVente ligne : lignes) {
            texte.append("\n").append(ligne);
        }
        return texte + "\n\nTotal    " + total();
    }
}
