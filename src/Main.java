import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public class Main {
    public static void main(String[] args) throws Exception {
        BaseDonnees base = new BaseDonnees();
        base.initialiser();

        // Un thread exporte le stock pendant que le thread principal lit le clavier.
        var service = Executors.newSingleThreadScheduledExecutor();
        service.scheduleWithFixedDelay(new StockCsv(base), 0, 10, TimeUnit.SECONDS);
        try {
            Pharmacie pharmacie = new Pharmacie(base);
            new ConsolePharmacie(pharmacie).demarrer();
        } finally {
            service.shutdown();
        }
    }
}
