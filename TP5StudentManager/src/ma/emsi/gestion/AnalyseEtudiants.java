//analyser étudiants pour récupérer les noms une condition.
package ma.emsi.gestion;

import java.util.List;
import java.util.function.Predicate;

public class AnalyseEtudiants {

    public static List<String> nomsAdmis(
            List<Etudiant> etudiants,
            Predicate<Etudiant> condition
    ) {
//traiter les éléments
        return etudiants.stream()
                .filter(condition)
                .map(Etudiant::getNom)
                .toList();
    }
}