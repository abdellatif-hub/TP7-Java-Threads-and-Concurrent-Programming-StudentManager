package ma.emsi.gestion;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;

public class Traitements {
    public static List<Etudiant> creerInstantane(List<Etudiant> etudiants) {
        return etudiants.stream().map(e -> new Etudiant(e.getId(), e.getNom(), e.getNote())).toList();
    }

    public static class StatistiquesThread extends Thread {
        private final List<Etudiant> etudiants;
        public StatistiquesThread(List<Etudiant> etudiants) { this.etudiants = etudiants; setName("STATISTIQUES"); }
        @Override public void run() {
            try {
                Thread.sleep(300);
                System.out.println("\n--- STATISTIQUES [" + Thread.currentThread().getName() + ", id=" + Thread.currentThread().threadId() + "] ---");
                if (etudiants.isEmpty()) { System.out.println("Aucun étudiant."); return; }
                System.out.println("Effectif : " + etudiants.size());
                System.out.printf("Moyenne : %.2f%n", etudiants.stream().mapToDouble(Etudiant::getNote).average().orElse(0));
                System.out.println("Minimum : " + etudiants.stream().mapToDouble(Etudiant::getNote).min().orElse(0));
                System.out.println("Maximum : " + etudiants.stream().mapToDouble(Etudiant::getNote).max().orElse(0));
                System.out.println("Nombre d'admis : " + etudiants.stream().filter(e -> e.getNote() >= 10).count());
            } catch (InterruptedException e) { Thread.currentThread().interrupt(); System.out.println("Statistiques interrompues."); }
        }
    }

    public static class RechercheRunnable implements Runnable {
        private final List<Etudiant> etudiants;
        public RechercheRunnable(List<Etudiant> etudiants) { this.etudiants = etudiants; }
        @Override public void run() {
            try {
                Thread.sleep(400);
                System.out.println("\n--- RECHERCHE [" + Thread.currentThread().getName() + ", id=" + Thread.currentThread().threadId() + "] ---");
                etudiants.stream().filter(e -> e.getNote() >= 10).forEach(System.out::println);
            } catch (InterruptedException e) { Thread.currentThread().interrupt(); System.out.println("Recherche interrompue."); }
        }
    }

    public enum StatutExport { NON_LANCE, REUSSI, INTERROMPU, ECHEC }

    public static Runnable creerExport(List<Etudiant> etudiants) {
        return () -> exporter(etudiants, Path.of("export.csv"), false);
    }

    // Export transactionnel : le fichier final n'est remplacé qu'après la réussite complète.
    public static StatutExport exporter(List<Etudiant> etudiants, Path fichierFinal, boolean delai) {
        Path temporaire = fichierFinal.resolveSibling(fichierFinal.getFileName() + ".tmp");
        try {
            Path parent = fichierFinal.toAbsolutePath().getParent();
            if (parent != null) Files.createDirectories(parent);
            try (BufferedWriter writer = Files.newBufferedWriter(temporaire, StandardCharsets.UTF_8)) {
                writer.write("id;nom;note"); writer.newLine();
                for (Etudiant e : etudiants) {
                    if (Thread.currentThread().isInterrupted()) throw new InterruptedException("Annulation demandée");
                    if (delai) Thread.sleep(120);
                    writer.write(e.getId() + ";" + e.getNom() + ";" + e.getNote()); writer.newLine();
                }
            }
            if (Thread.currentThread().isInterrupted()) throw new InterruptedException("Annulation avant publication");
            try { Files.move(temporaire, fichierFinal, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE); }
            catch (IOException ex) { Files.move(temporaire, fichierFinal, StandardCopyOption.REPLACE_EXISTING); }
            System.out.println("Export terminé : " + fichierFinal.toAbsolutePath());
            return StatutExport.REUSSI;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            System.out.println("Export interrompu : fichier temporaire supprimé.");
            try { Files.deleteIfExists(temporaire); } catch (IOException ignored) { }
            return StatutExport.INTERROMPU;
        } catch (IOException e) {
            System.out.println("Échec export : " + e.getMessage());
            try { Files.deleteIfExists(temporaire); } catch (IOException ignored) { }
            return StatutExport.ECHEC;
        }
    }
}
