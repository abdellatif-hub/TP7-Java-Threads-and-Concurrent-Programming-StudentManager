
package ma.emsi.gestion;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Scanner;

public class TP6Main {

    public static void main(String[] args) {
//on a crée un objet service qui va gérer les opérations sur les fichiers CSV.

        EtudiantFichierService service =
                new EtudiantFichierService();

        // 1. Charger les données avant de construire le stockage
        List<Etudiant> charges;

        boolean fichierAbsent = !service.fichierExiste();

        try {
            charges = service.importer();

        } catch (IOException e) {

            System.out.println(
                    "Erreur globale d'importation : "
                            + e.getMessage()
            );

            System.out.println(
                    "Aucune sauvegarde automatique."
            );
//arrête main().
            return;
        }

        // Initialiser les six étudiants si le CSV n'existe pas
        if (fichierAbsent) {
            charges = creerEtudiantsInitials();
        }

        // 2. Intégrer les étudiants dans StockageMemoire
        StockageMemoire<Etudiant> stockage =
                new StockageMemoire<>();

        for (Etudiant e : charges) {
            stockage.ajouter(e);
        }

        System.out.println("\n===== STUDENT MANAGER TP6 =====");

        Scanner scanner = new Scanner(System.in);

        boolean continuer = true;

        while (continuer) {

            System.out.println("\n1. Afficher les étudiants et statistiques");
            System.out.println("2. Modifier Youssef et supprimer Karim");
            System.out.println("3. Sauvegarder (CSV + Backup)");
            System.out.println("0. Sauvegarder et quitter");

            System.out.print("Votre choix : ");

            String choix = scanner.nextLine().trim();

            switch (choix) {

                case "1":

                    afficherStatistiques(stockage.lister());
                    break;

                case "2":

                    stockage = modifierEtSupprimer(stockage);
                    break;

                case "3":

                    sauvegarder(service, stockage.lister());
                    break;

                case "0":

                    sauvegarder(service, stockage.lister());
                    System.out.println("Fermeture du programme.");
                    continuer = false;
                    break;

                default:

                    System.out.println("Choix invalide.");
            }
        }

        scanner.close();
    }

    // Créer les six étudiants du TP5
    private static List<Etudiant> creerEtudiantsInitials() {

        List<Etudiant> etudiants = new ArrayList<>();

        etudiants.add(new Etudiant(1, "Amina", 15.0));
        etudiants.add(new Etudiant(2, "Youssef", 9.0));
        etudiants.add(new Etudiant(3, "Sara", 12.5));
        etudiants.add(new Etudiant(4, "Omar", 14.0));
        etudiants.add(new Etudiant(5, "Lina", 18.0));
        etudiants.add(new Etudiant(6, "Karim", 7.5));

        return etudiants;
    }

    // Afficher les étudiants, les admis et la moyenne
    private static void afficherStatistiques(
            List<Etudiant> etudiants) {

        System.out.println("\n===== LISTE DES ETUDIANTS =====");

        etudiants.forEach(System.out::println);

        // Réutiliser RegleAdmission
        RegleAdmission regle =
                e -> e.getNote() >= 10;

        System.out.println("\n===== ETUDIANTS ADMIS =====");

        List<String> admis =
                AnalyseEtudiants.nomsAdmis(
                        etudiants,
                        regle::valider
                );

        admis.forEach(System.out::println);

        // Calculer la moyenne avec Stream
        double moyenne = etudiants.stream()
                .mapToDouble(Etudiant::getNote)
                .average()
                .orElse(0.0);

        System.out.printf(
                Locale.US,
                "\nMoyenne : %.2f%n",
                moyenne
        );

        System.out.println(
                "Nombre d'étudiants : " + etudiants.size()
        );
    }

    // Modifier Youssef et supprimer Karim
    private static StockageMemoire<Etudiant> modifierEtSupprimer(
            StockageMemoire<Etudiant> stockage) {

        List<Etudiant> copie = stockage.lister();

        boolean youssefTrouve = false;
        boolean karimTrouve = false;

        // Modifier la note de Youssef à 11
        for (Etudiant e : copie) {

            if (e.getNom().equalsIgnoreCase("Youssef")) {
                e.setNote(11.0);
                youssefTrouve = true;
            }

            if (e.getNom().equalsIgnoreCase("Karim")) {
                karimTrouve = true;
            }
        }

        if (youssefTrouve) {
            System.out.println("Youssef : note modifiée à 11.");
        } else {
            System.out.println("Youssef introuvable.");
        }

        // Supprimer Karim en reconstruisant le stockage
        List<Etudiant> filtres = copie.stream()
                .filter(e ->
                        !e.getNom().equalsIgnoreCase("Karim"))
                .toList();

        StockageMemoire<Etudiant> nouveauStockage =
                new StockageMemoire<>();

        for (Etudiant e : filtres) {
            nouveauStockage.ajouter(e);
        }

        System.out.println(
                karimTrouve
                        ? "Karim supprimé."
                        : "Karim introuvable."
        );

        return nouveauStockage;
    }

    // Sauvegarder explicitement
    private static void sauvegarder(
            EtudiantFichierService service,
            List<Etudiant> etudiants) {

        try {

            service.exporter(etudiants);

        } catch (IOException | IllegalArgumentException e) {

            System.out.println(
                    "Erreur de sauvegarde : " + e.getMessage()
            );
        }
    }
}
