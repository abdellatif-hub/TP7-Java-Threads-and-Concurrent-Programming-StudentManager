package ma.emsi.gestion;

// Lance tous les tests du TP7
public class TP7Main {

    public static void main(String[] args) throws InterruptedException {
        System.out.println("\n===== Interruption de l'export =====");
        Traitements.main(new String[]{"interrupt"});

        System.out.println("\n===== Statut d'interruption =====");
        Statut.main(args);

        System.out.println("\n===== Inscriptions =====");
        Inscriptions.main(args);

        System.out.println("\n===== Deadlock =====");
        Deadlock.main(args);

        // En dernier : SURVEILLANCE est un daemon infini, il s'arrête avec la JVM
        System.out.println("\n===== Traitements concurrents =====");
        Traitements.main(new String[0]);
    }
}