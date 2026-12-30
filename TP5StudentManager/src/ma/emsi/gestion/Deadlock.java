package ma.emsi.gestion;

// Étape 4 : provoquer un deadlock, puis le corriger
public class Deadlock {

    // Prend un premier verrou, puis un second
    static void travailler(Object premier, Object second) {
        synchronized (premier) {
            Traitements.afficher("a le premier verrou");
            Traitements.dormir(100); // laisse l'autre thread prendre son premier verrou
            synchronized (second) {
                Traitements.afficher("a les deux verrous");
            }
        }
    }

    static void tester(boolean ordreCommun) throws InterruptedException {
        Object inscriptions = new Object();
        Object resultats = new Object();

        Thread t1 = new Thread(() -> travailler(inscriptions, resultats), "T1");
        Thread t2 = new Thread(() -> {
            if (ordreCommun) travailler(inscriptions, resultats); // même ordre que T1
            else travailler(resultats, inscriptions);             // ordre opposé
        }, "T2");
        t1.setDaemon(true); // un thread bloqué n'empêche pas la JVM de finir
        t2.setDaemon(true);
        t1.start();
        t2.start();
        t1.join(1000); // main attend 1 s maximum, mais le deadlock existe toujours
        t2.join(1000);
        System.out.println("T1=" + t1.getState() + " T2=" + t2.getState());
    }

    public static void main(String[] args) throws InterruptedException {
        System.out.println("--- Ordres opposés : deadlock ---");
        tester(false);
        System.out.println("--- Ordre commun : corrigé ---");
        tester(true);
    }
}