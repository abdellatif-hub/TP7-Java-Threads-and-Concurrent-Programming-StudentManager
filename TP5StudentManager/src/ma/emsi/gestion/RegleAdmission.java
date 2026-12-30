//si un étudiant respecte les conditions d'admission.
package ma.emsi.gestion;

//Annotation -méthode abstraite
@FunctionalInterface

public interface RegleAdmission {

    boolean valider(Etudiant e);
}