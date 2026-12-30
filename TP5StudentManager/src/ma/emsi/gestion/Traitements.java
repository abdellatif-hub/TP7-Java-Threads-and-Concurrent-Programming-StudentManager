package ma.emsi.gestion;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;

// Étapes 1 et 2 : trois traitements concurrents, interruption et surveillance
public class Traitements {

    // volatile : la valeur écrite par EXPORT est visible par main
    static volatile String statutExport = "NON LANCÉ";

    // Affiche le nom et le numéro du thread qui exécute cette ligne
    static void afficher(String message) {
        Thread t = Thread.currentThread();
        System.out.println("[" + t.getName() + " #" + t.threadId() + "] " + message);
    }

    // sleep() sans répéter try/catch partout
    static void dormir(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt(); // on restaure le statut
        }
    }

    // Tâche 1 : STATISTIQUES (extends Thread)
    static class Statistiques extends Thread {
        private final List<Etudiant> liste;

        Statistiques(List<Etudiant> liste) {
            super("STATISTIQUES"); // nom du thread
            this.liste = liste;
        }

        @Override
        public void run() {
            dormir(300);
            if (liste.isEmpty()) {
                afficher("liste vide");
                return;
            }
            // Calcule effectif, moyenne, min et max en un seul Stream
            DoubleSummaryStatistics s = liste.stream()
                    .mapToDouble(Etudiant::getNote).summaryStatistics();
            long admis = liste.stream().filter(e -> e.getNote() >= 10).count();
            afficher(String.format("effectif=%d moyenne=%.2f min=%.1f max=%.1f admis=%d",
                    s.getCount(), s.getAverage(), s.getMin(), s.getMax(), admis));
        }
    }

    // Tâche 2 : RECHERCHE (implements Runnable)
    static class Recherche implements Runnable {
        private final List<Etudiant> liste;

        Recherche(List<Etudiant> liste) {
            this.liste = liste;
        }

        @Override
        public void run() {
            dormir(400);
            List<String> admis = liste.stream()
                    .filter(e -> e.getNote() >= 10).map(Etudiant::getNom).toList();
            afficher("admis : " + admis);
        }
    }

    // Tâche 3 : EXPORT (appelée dans une lambda)
    static void exporter(List<Etudiant> liste, String fichier) {
        statutExport = "EN COURS";
        Path fichierFinal = Path.of(fichier);
        Path temporaire = Path.of(fichier + ".tmp");
        try {
            try (BufferedWriter w = Files.newBufferedWriter(temporaire)) {
                w.write("id;nom;note\n");
                for (Etudiant e : liste) {
                    verifierInterruption();
                    Thread.sleep(120);
                    w.write(e.getId() + ";" + e.getNom() + ";" + e.getNote() + "\n");
                }
            }
            verifierInterruption();
            // Tout est écrit : on publie le fichier final
            Files.move(temporaire, fichierFinal, StandardCopyOption.REPLACE_EXISTING);
            statutExport = "RÉUSSI";
        } catch (InterruptedException e) {
            statutExport = "INTERROMPU";
            Thread.currentThread().interrupt(); // sleep() a effacé le statut
        } catch (IOException e) {
            // Une interruption pendant l'écriture arrive aussi ici
            statutExport = Thread.currentThread().isInterrupted() ? "INTERROMPU" : "ÉCHOUÉ";
        } finally {
            temporaire.toFile().delete(); // supprime le temporaire s'il existe encore
        }
        afficher("export " + statutExport);
    }

    static void verifierInterruption() throws InterruptedException {
        if (Thread.currentThread().isInterrupted()) {
            throw new InterruptedException();
        }
    }

    // SURVEILLANCE : affiche les états toutes les 150 ms
    static void surveiller(Thread a, Thread b, Thread c) {
        Thread t = new Thread(() -> {
            while (true) {
                afficher(a.getState() + " | " + b.getState() + " | " + c.getState());
                dormir(150);
            }
        }, "SURVEILLANCE");
        t.setDaemon(true); // avant start() ; la JVM n'attend pas un daemon
        t.start();
    }

    // Question 2 : start() et run()
    static void testerStart() throws InterruptedException {
        System.out.println("\n--- start() et run() ---");
        Thread a = new Thread(() -> afficher("appel de run()"), "A");
        a.run();   // simple appel de méthode : exécuté par main
        Thread b = new Thread(() -> afficher("appel de start()"), "B");
        b.start(); // nouveau thread : exécuté par B
        b.join();
        try {
            b.start();
        } catch (IllegalThreadStateException e) {
            System.out.println("Deuxième start() interdit : " + e);
        }
    }

    // Question 3 : états et priorité
    static void testerEtats() throws InterruptedException {
        System.out.println("\n--- États ---");
        Thread t = new Thread(() -> dormir(300), "T");
        Thread attente = new Thread(() -> {
            try {
                t.join(); // attend T sans limite de temps
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }, "ATTENTE");
        t.setPriority(Thread.MAX_PRIORITY); // simple indication, aucune garantie d'ordre

        System.out.println("avant start() : " + t.getState() + " isAlive=" + t.isAlive());
        t.start();
        System.out.println("après start() : " + t.getState() + " isAlive=" + t.isAlive());
        attente.start();
        Thread.sleep(100);
        System.out.println("pendant sleep() : " + t.getState() + " priorité=" + t.getPriority());
        System.out.println("pendant join() : " + attente.getState());
        attente.join();
        System.out.println("à la fin : " + t.getState() + " isAlive=" + t.isAlive());
    }

    // Question 4 : exécute les trois tâches et retourne la durée en ms
    static long executer(List<Etudiant> liste, boolean concurrent) throws InterruptedException {
        // Un thread ne démarre qu'une fois : on en crée de nouveaux à chaque test
        Thread stats = new Statistiques(liste);
        Thread recherche = new Thread(new Recherche(liste), "RECHERCHE");
        Thread export = new Thread(() -> exporter(liste, "export.csv"), "EXPORT");

        long debut = System.nanoTime();
        if (concurrent) {
            surveiller(stats, recherche, export);
            stats.start();
            recherche.start();
            export.start();
            stats.join(); // main attend la fin des trois tâches
            recherche.join();
            export.join();
        } else {
            stats.start();
            stats.join(); // la suivante ne démarre qu'après la fin de celle-ci
            recherche.start();
            recherche.join();
            export.start();
            export.join();
        }
        return (System.nanoTime() - debut) / 1_000_000;
    }

    // Question 5 : annule EXPORT après 50 ms
    static void testerInterruption(List<Etudiant> liste) throws InterruptedException {
        System.out.println("Statut avant start() : " + statutExport);
        Thread export = new Thread(() -> exporter(liste, "export.csv"), "EXPORT");
        export.start();
        Thread.sleep(50);
        export.interrupt();
        export.join();

        // Dossier inexistant : provoque une erreur d'écriture
        Thread erreur = new Thread(() -> exporter(liste, "absent/export.csv"), "EXPORT-ERREUR");
        erreur.start();
        erreur.join();
    }

    public static void main(String[] args) throws InterruptedException {
        System.out.println("JDK : " + Runtime.version());
        List<Etudiant> originale;
        try {
            originale = new EtudiantFichierService().importer();
        } catch (IOException e) {
            System.out.println("Erreur de lecture : " + e.getMessage());
            return;
        }
        // Instantané : on copie chaque étudiant, la liste originale reste intacte
        List<Etudiant> copie = originale.stream()
                .map(e -> new Etudiant(e.getId(), e.getNom(), e.getNote())).toList();

        if (args.length > 0 && args[0].equals("interrupt")) {
            testerInterruption(copie);
            return;
        }
        testerStart();
        testerEtats();
        System.out.println("\n--- Séquentiel ---");
        long sequentiel = executer(copie, false);
        System.out.println("\n--- Concurrent ---");
        long concurrent = executer(copie, true);
        System.out.println("\nSéquentiel : " + sequentiel + " ms, concurrent : " + concurrent + " ms");
        System.out.println("Fin de main : la JVM s'arrête malgré le while(true) de SURVEILLANCE");
    }
}