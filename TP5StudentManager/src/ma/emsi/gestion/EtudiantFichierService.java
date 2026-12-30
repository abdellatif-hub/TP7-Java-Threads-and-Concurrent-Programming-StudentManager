//ajoute un service qui communique avec les fichiers du disque.(impo,expor)
package ma.emsi.gestion;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

public class EtudiantFichierService {

    private final Path dataDir = Path.of("data");
    private final Path backupDir = Path.of("backup");

    private final Path csvPath =
            dataDir.resolve("etudiants.csv");

    private final Path backupPath =
            backupDir.resolve("etudiants_backup.csv");

    // Vérifier si le fichier existe
    public boolean fichierExiste() {
        return Files.exists(csvPath);
    }

    // Retourner le chemin du fichier
    public Path getCsvPath() {
        return csvPath;
    }

    // Valider les données d'un étudiant
    private void validerEtudiant(Etudiant e) {

        if (e == null) {
            throw new IllegalArgumentException("Etudiant null");
        }

        if (e.getId() <= 0) {
            throw new IllegalArgumentException("ID invalide");
        }

        String nom = e.getNom();

        if (nom == null || nom.isBlank()) {
            throw new IllegalArgumentException("Nom vide");
        }

        if (nom.contains(";") || nom.contains("\"")
                || nom.contains("\n") || nom.contains("\r")) {
            throw new IllegalArgumentException(
                    "Nom contient un caractère interdit"
            );
        }

        if (!Double.isFinite(e.getNote())
                || e.getNote() < 0
                || e.getNote() > 20) {
            throw new IllegalArgumentException("Note invalide");
        }
    }

    // 1. Exporter les étudiants en CSV
    public void exporter(List<Etudiant> etudiants)
            throws IOException {

        // Valider avant toute écriture
        Set<Integer> ids = new HashSet<>();

        for (Etudiant e : etudiants) {

            validerEtudiant(e);

            if (!ids.add(e.getId())) {
                throw new IllegalArgumentException(
                        "ID dupliqué : " + e.getId()
                );
            }
        }

        // Créer le dossier data
        Files.createDirectories(dataDir);

        // Écrire le fichier CSV
        try (BufferedWriter writer =
                     Files.newBufferedWriter(
                             csvPath,
                             StandardCharsets.UTF_8,
                             StandardOpenOption.CREATE,
                             StandardOpenOption.TRUNCATE_EXISTING,
                             StandardOpenOption.WRITE)) {

            writer.write("id;nom;note");
            writer.newLine();


            for (Etudiant e : etudiants) {

                writer.write(
                        e.getId() + ";"
                                + e.getNom() + ";"
                                + Double.toString(e.getNote())
                );

                writer.newLine();
            }
        }

        // Créer le dossier backup
        Files.createDirectories(backupDir);

        // Copier le fichier vers backup
        Files.copy(
                csvPath,
                backupPath,
                StandardCopyOption.REPLACE_EXISTING
        );

        // Vérifier que les deux fichiers sont identiques
        if (Files.mismatch(csvPath, backupPath) != -1) {
            throw new IOException(
                    "La copie de sauvegarde est différente"
            );
        }

        System.out.println("Export réussi !");
        System.out.println("Fichier : " + csvPath);
        System.out.println("Backup : " + backupPath);
        System.out.println("Les deux fichiers sont identiques.");
    }

    // 2. Importer les étudiants depuis CSV
    public List<Etudiant> importer() throws IOException {

        List<Etudiant> etudiants = new ArrayList<>();

        // Fichier absent : retourner une liste vide
        if (!Files.exists(csvPath)) {
            System.out.println("Fichier absent.");
            return etudiants;
        }

        Set<Integer> ids = new HashSet<>();

        try (BufferedReader reader =
                     Files.newBufferedReader(
                             csvPath,
                             StandardCharsets.UTF_8)) {

            // Lire et vérifier l'en-tête
            String header = reader.readLine();

            if (header == null) {
                throw new IOException("Fichier CSV vide");
            }

            if (!header.equals("id;nom;note")) {
                throw new IOException("En-tête CSV incorrect");
            }

//recevoir chaque ligne lue.
            String ligne;
            int numeroLigne = 1;

            while ((ligne = reader.readLine()) != null) {

                numeroLigne++;

                // Ignorer les lignes blanches
                if (ligne.isBlank()) {
                    continue;
                }

                try {
                    // Découper les trois colonnes (-1 pour save aussi les vides)
                    String[] colonnes = ligne.split(";", -1);

                    if (colonnes.length != 3) {
                        throw new IllegalArgumentException(
                                "Nombre de colonnes incorrect"
                        );
                    }

                    // Convertir les valeurs
                    int id = Integer.parseInt(
                            colonnes[0].trim()
                    );

                    String nom = colonnes[1];

                    double note = Double.parseDouble(
                            colonnes[2].trim()
                    );

                    // Vérifier les données
                    if (id <= 0) {
                        throw new IllegalArgumentException(
                                "ID invalide"
                        );
                    }

                    if (nom.isBlank()
                            || nom.contains(";")
                            || nom.contains("\"")
                            || nom.contains("\n")
                            || nom.contains("\r")) {

                        throw new IllegalArgumentException(
                                "Nom invalide"
                        );
                    }

                    if (!Double.isFinite(note)
                            || note < 0 || note > 20) {

                        throw new IllegalArgumentException(
                                "Note invalide"
                        );
                    }


                    // Garder la première occurrence valide
                    if (ids.contains(id)) {
                        throw new IllegalArgumentException(
                                "ID dupliqué : " + id
                        );
                    }

                    Etudiant e =
                            new Etudiant(id, nom, note);

                    ids.add(id);
                    etudiants.add(e);

                } catch (IllegalArgumentException e) {

                    System.out.println(
                            "Ligne " + numeroLigne
                                    + " invalide : " + e.getMessage()
                    );
                }
            }
        }

        System.out.println(
                "Import terminé : "
                        + etudiants.size() + " étudiant(s)."
        );

        return etudiants;
    }
}
