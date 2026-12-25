package ma.emsi.gestion;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;

public class TP7Main {
    private static List<Etudiant> charger(Path csv) throws IOException {
        List<String> lignes = Files.readAllLines(csv);
        if (lignes.isEmpty() || !lignes.get(0).trim().equals("id;nom;note")) throw new IOException("Fichier vide ou en-tête incorrect");
        List<Etudiant> resultat = new ArrayList<>();
        for (int i = 1; i < lignes.size(); i++) {
            if (lignes.get(i).isBlank()) continue;
            String[] c = lignes.get(i).split(";", -1);
            try {
                if (c.length != 3 || c[1].isBlank()) throw new IllegalArgumentException("3 colonnes et nom obligatoire");
                int id = Integer.parseInt(c[0]); double note = Double.parseDouble(c[2]);
                if (!Double.isFinite(note) || note < 0 || note > 20) throw new IllegalArgumentException("note hors [0,20]");
                resultat.add(new Etudiant(id, c[1], note));
            } catch (RuntimeException e) { System.out.println("Ligne " + (i + 1) + " ignorée : " + e.getMessage()); }
        }
        return resultat;
    }

    private static void testEtats(List<Etudiant> etudiants) throws InterruptedException {
        System.out.println("\n=== ETATS / PRIORITE / START-RUN ===");
        Thread t = new Traitements.StatistiquesThread(etudiants);
        t.setPriority(Thread.NORM_PRIORITY + 1);
        System.out.println("Avant start : " + t.getState() + ", alive=" + t.isAlive() + ", priorité=" + t.getPriority());
        t.start();
        Thread.sleep(50);
        System.out.println("Pendant traitement : " + t.getState() + ", alive=" + t.isAlive());
        t.join();
        System.out.println("Après join : " + t.getState() + ", alive=" + t.isAlive());

        AtomicBoolean continuer = new AtomicBoolean(true);
        CountDownLatch pret = new CountDownLatch(1);
        Thread runnable = new Thread(() -> {
            pret.countDown();
            while (continuer.get()) Thread.onSpinWait();
        }, "ETAT-RUNNABLE");
        runnable.start(); pret.await(); Thread.sleep(20);
        System.out.println("État pendant boucle active : " + runnable.getState());
        continuer.set(false); runnable.join();

        CountDownLatch liberation = new CountDownLatch(1);
        Thread waiting = new Thread(() -> {
            try { liberation.await(); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        }, "ETAT-WAITING");
        waiting.start(); Thread.sleep(30);
        System.out.println("État pendant await() : " + waiting.getState());
        liberation.countDown(); waiting.join();

        Thread runDirect = new Thread(() -> System.out.println("run() exécuté dans : " + Thread.currentThread().getName()), "RUN-DIRECT");
        runDirect.run(); // appel direct : reste dans le thread principal
        Thread startNormal = new Thread(() -> System.out.println("start() exécuté dans : " + Thread.currentThread().getName()), "START-THREAD");
        startNormal.start(); startNormal.join();
        System.out.println("Conclusion : run() est un appel normal ; start() crée un nouveau thread.");
    }

    private static void testSurveillance(Thread[] cibles) throws InterruptedException {
        System.out.println("\n=== SURVEILLANCE DAEMON ===");
        Thread surveillance = new Thread(() -> {
            try {
                while (!Thread.currentThread().isInterrupted()) {
                    StringBuilder b = new StringBuilder("SURVEILLANCE : ");
                    for (Thread t : cibles) b.append(t.getName()).append("=").append(t.getState()).append(" ");
                    System.out.println(b);
                    Thread.sleep(150);
                }
            } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        }, "SURVEILLANCE");
        surveillance.setDaemon(true); // obligatoirement avant start
        surveillance.start();
        Thread.sleep(350);
        surveillance.interrupt();
        surveillance.join(500);
        System.out.println("Daemon=" + surveillance.isDaemon() + " ; surveillance arrêtée=" + !surveillance.isAlive());
    }

    private static void testAnnulation(List<Etudiant> etudiants) throws Exception {
        System.out.println("\n=== EXPORT INTERRUPT / FICHIER TEMPORAIRE ===");
        Path cible = Path.of("export_interrupt_test.csv");
        Files.writeString(cible, "ANCIEN_EXPORT_VALIDE");
        AtomicReference<Traitements.StatutExport> resultat = new AtomicReference<>(Traitements.StatutExport.NON_LANCE);
        Thread export = new Thread(() -> resultat.set(Traitements.exporter(etudiants, cible, true)), "EXPORT-ANNULABLE");
        export.start(); Thread.sleep(50); export.interrupt(); export.join();
        boolean ancienPreserve = Files.readString(cible).equals("ANCIEN_EXPORT_VALIDE");
        boolean tempAbsent = !Files.exists(Path.of("export_interrupt_test.csv.tmp"));
        System.out.println("Résultat export : " + resultat.get());
        System.out.println("Ancien export préservé : " + ancienPreserve + " ; temporaire supprimé : " + tempAbsent);
        Files.deleteIfExists(cible);
    }

    public static void main(String[] args) {
        try {
            List<Etudiant> source = charger(Path.of("data", "etudiants_TP7.csv"));
            List<Etudiant> snapshot = Traitements.creerInstantane(source);
            System.out.println("Étudiants chargés : " + snapshot.size());
            System.out.println("Snapshot indépendant : " + (snapshot != source && snapshot.get(0) != source.get(0)));

            System.out.println("\n=== TRAITEMENTS CONCURRENTS ===");
            Thread statistiques = new Traitements.StatistiquesThread(snapshot);
            Thread recherche = new Thread(new Traitements.RechercheRunnable(snapshot), "RECHERCHE");
            Thread export = new Thread(Traitements.creerExport(snapshot), "EXPORT");
            Thread[] taches = {statistiques, recherche, export};
            for (Thread t : taches) System.out.println(t.getName() + " avant start : " + t.getState());
            long debut = System.nanoTime();
            for (Thread t : taches) t.start();
            for (Thread t : taches) t.join();
            long concurrentMs = (System.nanoTime() - debut) / 1_000_000;
            System.out.println("Temps concurrent : " + concurrentMs + " ms");
            try { export.start(); } catch (IllegalThreadStateException e) { System.out.println("Deuxième start : IllegalThreadStateException (attendu)"); }

            long seqDebut = System.nanoTime();
            new Traitements.StatistiquesThread(snapshot).run();
            new Traitements.RechercheRunnable(snapshot).run();
            Traitements.creerExport(snapshot).run();
            long sequentielMs = (System.nanoTime() - seqDebut) / 1_000_000;
            System.out.println("Temps séquentiel : " + sequentielMs + " ms");
            System.out.println("join() attend la fin mais ne protège pas les données partagées.");

            testEtats(snapshot);
            testSurveillance(taches);
            testAnnulation(snapshot);

            System.out.println("\n=== STATUT INTERRUPTION ===");
            Statut.main(new String[0]);
            System.out.println("\n=== INSCRIPTIONS / VOLATILE / ATOMICINTEGER ===");
            Inscriptions.main(new String[0]);
            System.out.println("\n=== DEADLOCK ===");
            Deadlock.main(new String[0]);
            System.out.println("\n=== TABLEAU COMPARATIF ===");
            System.out.println("Version | Visibilité | Atomicité globale | Invariants");
            System.out.println("Simple | non garantie | non | non garantis (race condition)");
            System.out.println("Sync / Bloc | oui | oui, opérations protégées ensemble | oui");
            System.out.println("volatile | oui | non pour ++ | non pour compteur concurrent");
            System.out.println("AtomicInteger naïf | oui | non pour vérifier puis décrémenter | stock peut devenir négatif");
            System.out.println("CAS (stock seul) | oui | oui pour stock isolé | stock protégé, pas la liste");
            System.out.println("\nJDK utilisé pour la validation : Java 21 (le sujet demande d'indiquer le JDK).");
            System.out.println("\n=== FIN DES TESTS AUTOMATIQUES TP7 ===");
        } catch (Exception e) {
            Thread.currentThread().interrupt();
            System.err.println("ÉCHEC TEST TP7 : " + e.getMessage());
            e.printStackTrace();
        }
    }
}
