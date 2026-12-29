import java.math.BigDecimal;

record LigneVente(int lot, String nom, int quantite, BigDecimal prix) {
    BigDecimal sousTotal() {
        return prix.multiply(BigDecimal.valueOf(quantite));
    }

    @Override
    public String toString() {
        return nom + "   " + quantite + " × " + prix + " = " + sousTotal();
    }
}
