
package ma.emsi.gestion;

import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.CountDownLatch;

public class Inscriptions {

    static final int CAPACITE = 100;

    interface Promotion {
        boolean inscrire(Etudiant e);
        int compteur();
        List<Etudiant> liste();
    }

    // VERSION 1 : SANS SYNCHRONISATION
    static class Simple implements Promotion {

        private final List<Etudiant> etudiants = new ArrayList<>();
        private int compteur = 0;

        public boolean inscrire(Etudiant e) {
            if (compteur >= CAPACITE) return false;

            boolean existe = etudiants.stream()
                    .anyMatch(x -> x.getId() == e.getId());

            if (existe) return false;

            etudiants.add(e);
            compteur++;
            return true;
        }

        public int compteur() {
            return compteur;
        }

        public List<Etudiant> liste() {
            return new ArrayList<>(etudiants);
        }
    }

    // VERSION 2 : SYNCHRONISATION DE METHODES
    static class Sync implements Promotion {

        private final List<Etudiant> etudiants = new ArrayList<>();
        private int compteur = 0;

        public synchronized boolean inscrire(Etudiant e) {
            if (compteur >= CAPACITE) return false;

            boolean existe = etudiants.stream()
                    .anyMatch(x -> x.getId() == e.getId());

            if (existe) return false;

            etudiants.add(e);
            compteur++;
            return true;
        }

        public synchronized int compteur() {
            return compteur;
        }

        public synchronized List<Etudiant> liste() {
            return new ArrayList<>(etudiants);
        }
    }

    // VERSION 3 : BLOC SYNCHRONISE
    static class Bloc implements Promotion {

        private final Object verrou = new Object();
        private final List<Etudiant> etudiants = new ArrayList<>();
        private int compteur = 0;

        public boolean inscrire(Etudiant e) {
            synchronized (verrou) {
                if (compteur >= CAPACITE) return false;

                boolean existe = etudiants.stream()
                        .anyMatch(x -> x.getId() == e.getId());

                if (existe) return false;

                etudiants.add(e);
                compteur++;
                return true;
            }
        }

        public int compteur() {
            synchronized (verrou) {
                return compteur;
            }
        }

        public List<Etudiant> liste() {
            synchronized (verrou) {
                return new ArrayList<>(etudiants);
            }
        }
    }

    // TEST DES TROIS AGENTS : compte les demandes, acceptations, refus et erreurs.
    static void tester(Promotion promotion) throws InterruptedException {
        AtomicInteger acceptees = new AtomicInteger();
        AtomicInteger refusees = new AtomicInteger();
        AtomicInteger erreurs = new AtomicInteger();
        Thread a = new Thread(() -> inscrireAgent(promotion, 1000, 40, acceptees, refusees, erreurs), "Agent A");
        Thread b = new Thread(() -> inscrireAgent(promotion, 1100, 35, acceptees, refusees, erreurs), "Agent B");
        Thread c = new Thread(() -> inscrireAgent(promotion, 1200, 35, acceptees, refusees, erreurs), "Agent C");
        a.start(); b.start(); c.start();
        a.join(); b.join(); c.join();

        List<Etudiant> liste = promotion.liste();
        int taille = liste.size();
        int compteur = promotion.compteur();
        long uniques = liste.stream().map(Etudiant::getId).distinct().count();
        boolean valide = taille <= CAPACITE && taille == compteur
                && acceptees.get() == taille && uniques == taille
                && compteur <= CAPACITE && CAPACITE - compteur >= 0;
        System.out.println("Demandes : 110 ; acceptées : " + acceptees.get()
                + " ; refusées : " + refusees.get() + " ; exceptions : " + erreurs.get());
        System.out.println("Effectif réel : " + taille + " ; compteur : " + compteur
                + " ; places restantes : " + (CAPACITE - compteur));
        System.out.println("Identifiants uniques : " + uniques);
        System.out.println("Invariants valides : " + valide);
    }

    private static void inscrireAgent(Promotion promotion, int debut, int nombre,
                                      AtomicInteger acceptees, AtomicInteger refusees,
                                      AtomicInteger erreurs) {
        for (int i = 0; i < nombre; i++) {
            try {
                boolean ok = promotion.inscrire(new Etudiant(debut + i, "Etudiant" + (debut + i), 12));
                if (ok) acceptees.incrementAndGet(); else refusees.incrementAndGet();
            } catch (RuntimeException e) {
                erreurs.incrementAndGet();
                System.out.println("Race condition capturée : " + e.getClass().getSimpleName());
            }
        }
    }

    private static void testerDoublon(Promotion promotion) {
        boolean premier = promotion.inscrire(new Etudiant(9999, "Test", 12));
        boolean second = promotion.inscrire(new Etudiant(9999, "Test bis", 13));
        System.out.println("Test ID dupliqué : première=" + premier + ", deuxième=" + second
                + " (deuxième doit être false)");
    }

    // TEST VOLATILE
    static class TestVolatile {

        private volatile boolean inscriptionsOuvertes = true;
        private volatile int compteur = 0;

        void tester() throws InterruptedException {

            Thread observateur = new Thread(() -> {
                while (inscriptionsOuvertes) {
                    Thread.yield();
                }
                System.out.println("Fermeture détectée");
            });

            observateur.start();
            Thread.sleep(200);

            inscriptionsOuvertes = false;
            observateur.join();

            // Deux threads exécutent chacun 100 000 opérations de lecture-modification-écriture.
            // La barrière rend visible le défaut d'atomicité : les deux lisent la même valeur avant d'écrire.
            java.util.concurrent.CyclicBarrier barriere = new java.util.concurrent.CyclicBarrier(2);
            Thread t1 = new Thread(() -> incrementationsVolatile(barriere));
            Thread t2 = new Thread(() -> incrementationsVolatile(barriere));
            t1.start(); t2.start();
            t1.join(); t2.join();

            System.out.println("Compteur volatile : " + compteur);
            System.out.println("Résultat attendu : 200000");
        }

        private void incrementationsVolatile(java.util.concurrent.CyclicBarrier barriere) {
            try {
                for (int i = 0; i < 100000; i++) {
                    int valeurLue = compteur;
                    barriere.await();
                    compteur = valeurLue + 1;
                    barriere.await();
                }
            } catch (Exception e) { Thread.currentThread().interrupt(); }
        }
    }

    // TEST ATOMICINTEGER
    static class TestAtomic {

        void tester() throws InterruptedException {

            AtomicInteger valeur = new AtomicInteger(10);

            System.out.println("get : " + valeur.get());
            valeur.set(20);
            System.out.println("set : " + valeur.get());
            System.out.println("incrementAndGet : "
                    + valeur.incrementAndGet());
            System.out.println("getAndIncrement : "
                    + valeur.getAndIncrement());
            System.out.println("decrementAndGet : "
                    + valeur.decrementAndGet());
            System.out.println("addAndGet : "
                    + valeur.addAndGet(5));

            // Version naïve
            AtomicInteger stockNaif = new AtomicInteger(1);

            CountDownLatch deuxLectures = new CountDownLatch(2);
            Runnable demandeNaive = () -> {
                int disponible = stockNaif.get();
                deuxLectures.countDown();
                try { deuxLectures.await(); } catch (InterruptedException e) { Thread.currentThread().interrupt(); return; }
                if (disponible > 0) stockNaif.decrementAndGet();
            };

            Thread n1 = new Thread(demandeNaive);
            Thread n2 = new Thread(demandeNaive);

            n1.start();
            n2.start();
            n1.join();
            n2.join();

            System.out.println("Stock naïf : " + stockNaif.get());

            // Version CAS
            AtomicInteger stockCAS = new AtomicInteger(1);

            Runnable demandeCAS = () -> {
                int actuel;

                do {
                    actuel = stockCAS.get();

                    if (actuel <= 0) return;

                } while (!stockCAS.compareAndSet(actuel, actuel - 1));

                System.out.println("Place réservée par "
                        + Thread.currentThread().getName());
            };

            Thread c1 = new Thread(demandeCAS, "Agent 1");
            Thread c2 = new Thread(demandeCAS, "Agent 2");

            c1.start();
            c2.start();
            c1.join();
            c2.join();

            System.out.println("Stock CAS : " + stockCAS.get());
        }
    }

    public static void main(String[] args) throws InterruptedException {

        System.out.println("=== SIMPLE (3 essais, résultats non déterministes) ===");
        for (int i = 1; i <= 3; i++) { System.out.println("Essai " + i); tester(new Simple()); }

        System.out.println("\n=== SYNCHRONIZED ===");
        tester(new Sync());
        testerDoublon(new Sync());

        System.out.println("\n=== BLOC ===");
        tester(new Bloc());
        testerDoublon(new Bloc());

        System.out.println("\n=== VOLATILE ===");
        new TestVolatile().tester();

        System.out.println("\n=== ATOMIC INTEGER ===");
        new TestAtomic().tester();
    }
}
