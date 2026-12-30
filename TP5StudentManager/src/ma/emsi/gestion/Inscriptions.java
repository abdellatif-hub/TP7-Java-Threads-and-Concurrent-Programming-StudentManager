package ma.emsi.gestion;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

// Étapes 3 et 4 : Race Condition, synchronized, volatile, AtomicInteger, CAS, pool
public class Inscriptions {

    interface Promotion {
        boolean inscrire(Etudiant e);
        int compteur();
        List<Etudiant> liste();
    }

    // Version 1 : aucune protection -> Race Condition
    static class Simple implements Promotion {
        private final List<Etudiant> liste = new ArrayList<>(); // ressource partagée
        private int compteur = 0;                               // ressource partagée

        // Toute cette méthode est la section critique
        public boolean inscrire(Etudiant e) {
            if (compteur >= 100 || liste.contains(e)) { // equals() compare les id
                return false;
            }
            int lu = compteur;        // 1. lire
            Traitements.dormir(1);    // laisse le temps aux autres threads d'intervenir
            liste.add(e);
            compteur = lu + 1;        // 2. écrire : une mise à jour peut être perdue
            return true;
        }

        public int compteur() {
            return compteur;
        }

        public List<Etudiant> liste() {
            return new ArrayList<>(liste);
        }
    }

    // Version 2 : même code, mais un seul thread à la fois (verrou = this)
    static class Sync extends Simple {
        @Override
        public synchronized boolean inscrire(Etudiant e) {
            return super.inscrire(e);
        }

        @Override
        public synchronized int compteur() {
            return super.compteur();
        }

        @Override
        public synchronized List<Etudiant> liste() {
            return super.liste();
        }
    }

    // Version 3 : même protection avec un verrou dédié
    static class Bloc extends Simple {
        // private : invisible de l'extérieur ; final : toujours le même verrou
        private final Object verrou = new Object();

        @Override
        public boolean inscrire(Etudiant e) {
            synchronized (verrou) {
                return super.inscrire(e);
            }
        }

        @Override
        public int compteur() {
            synchronized (verrou) {
                return super.compteur();
            }
        }

        @Override
        public List<Etudiant> liste() {
            synchronized (verrou) {
                return super.liste();
            }
        }
    }

    // Travail d'un agent : inscrire "nombre" étudiants à partir de l'id "debut"
    static void agent(Promotion p, int debut, int nombre, AtomicInteger acceptees, AtomicInteger refus) {
        for (int id = debut; id < debut + nombre; id++) {
            try {
                if (p.inscrire(new Etudiant(id, "Etudiant" + id, 12))) {
                    acceptees.incrementAndGet();
                } else {
                    refus.incrementAndGet();
                }
            } catch (RuntimeException e) {
                System.out.println("Exception : " + e); // possible avec Simple
            }
        }
    }

    // Lance les trois agents A, B et C
    static void lancerAgents(String version, Promotion p) throws InterruptedException {
        AtomicInteger acceptees = new AtomicInteger();
        AtomicInteger refus = new AtomicInteger();
        Thread a = new Thread(() -> agent(p, 1000, 40, acceptees, refus), "A");
        Thread b = new Thread(() -> agent(p, 1100, 35, acceptees, refus), "B");
        Thread c = new Thread(() -> agent(p, 1200, 35, acceptees, refus), "C");
        a.start();
        b.start();
        c.start();
        Thread.sleep(20);
        // Avec un verrou : un agent dort en gardant le verrou, les autres sont BLOCKED
        System.out.println("États : " + a.getState() + " | " + b.getState() + " | " + c.getState());
        a.join();
        b.join();
        c.join();
        bilan(version, p, acceptees.get(), refus.get());
    }

    static void bilan(String version, Promotion p, int acceptees, int refus) {
        int effectif = p.liste().size();
        int uniques = new HashSet<>(p.liste()).size(); // un Set élimine les doublons
        int compteur = p.compteur();
        boolean valide = effectif <= 100 && uniques == effectif
                && acceptees == effectif && compteur == effectif;
        System.out.println(version + " : demandes=110 acceptées=" + acceptees + " refus=" + refus
                + " effectif=" + effectif + " compteur=" + compteur
                + " reste=" + (100 - compteur) + " valide=" + valide);
    }

    // Deux inscriptions du même identifiant : une seule doit être acceptée
    static void testerDoublon() throws InterruptedException {
        Promotion p = new Bloc();
        Thread t1 = new Thread(() -> System.out.println("Doublon : " + p.inscrire(new Etudiant(1, "Ali", 12))));
        Thread t2 = new Thread(() -> System.out.println("Doublon : " + p.inscrire(new Etudiant(1, "Ali", 12))));
        t1.start();
        t2.start();
        t1.join();
        t2.join();
        System.out.println("Effectif après doublon : " + p.liste().size());
    }

    // ----- Étape 4 -----

    static volatile boolean inscriptionsOuvertes = true;
    static int compteurSimple = 0;
    static volatile int compteurVolatile = 0;
    static AtomicInteger compteurAtomic = new AtomicInteger();

    // volatile : l'observateur voit immédiatement la fermeture
    static void testerIndicateur() throws InterruptedException {
        Thread observateur = new Thread(() -> {
            while (inscriptionsOuvertes) {
                // attend la fermeture
            }
            System.out.println("Fermeture observée");
        });
        observateur.start();
        Thread.sleep(100);
        inscriptionsOuvertes = false; // main ferme les inscriptions
        observateur.join();
    }

    // Deux threads font chacun 100 000 incrémentations
    static void testerCompteurs() throws InterruptedException {
        Runnable tache = () -> {
            for (int i = 0; i < 100_000; i++) {
                compteurSimple++;                 // ni visible ni atomique
                compteurVolatile++;               // visible, mais pas atomique
                compteurAtomic.incrementAndGet(); // visible et atomique
            }
        };
        Thread t1 = new Thread(tache);
        Thread t2 = new Thread(tache);
        t1.start();
        t2.start();
        t1.join();
        t2.join();
        System.out.println("Attendu 200000 : simple=" + compteurSimple
                + " volatile=" + compteurVolatile + " atomic=" + compteurAtomic.get());
    }

    static void testerMethodesAtomic() {
        AtomicInteger n = new AtomicInteger(10);
        System.out.println("get = " + n.get());                         // 10
        n.set(20);
        System.out.println("incrementAndGet = " + n.incrementAndGet()); // 21
        System.out.println("getAndIncrement = " + n.getAndIncrement()); // 21, puis n vaut 22
        System.out.println("decrementAndGet = " + n.decrementAndGet()); // 21
        System.out.println("addAndGet(5) = " + n.addAndGet(5));         // 26
    }

    // Naïf : un autre thread peut passer entre la vérification et la décrémentation
    static void reserverNaif(AtomicInteger stock) {
        if (stock.get() > 0) {
            Traitements.dormir(1);
            stock.decrementAndGet();
        }
    }

    // CAS : décrémente seulement si la valeur n'a pas changé, sinon recommence
    static void reserverCas(AtomicInteger stock) {
        int actuel = stock.get();
        while (actuel > 0 && !stock.compareAndSet(actuel, actuel - 1)) {
            actuel = stock.get();
        }
    }

    // Une demande par thread
    static void testerStock(int places, int demandes, boolean cas) throws InterruptedException {
        AtomicInteger stock = new AtomicInteger(places);
        List<Thread> threads = new ArrayList<>();
        for (int i = 0; i < demandes; i++) {
            Thread t = new Thread(() -> {
                if (cas) reserverCas(stock);
                else reserverNaif(stock);
            });
            threads.add(t);
            t.start();
        }
        for (Thread t : threads) {
            t.join();
        }
        int reste = stock.get();
        int acceptees = places - reste;
        System.out.println((cas ? "CAS " : "Naïf") + " : places=" + places + " demandes=" + demandes
                + " acceptées=" + acceptees + " refus=" + (demandes - acceptees)
                + " reste=" + reste + " valide=" + (reste >= 0));
    }

    // Trois agents, mais seulement deux threads : le troisième attend son tour
    static void testerPool() throws InterruptedException {
        Promotion p = new Bloc();
        AtomicInteger acceptees = new AtomicInteger();
        AtomicInteger refus = new AtomicInteger();
        ExecutorService pool = Executors.newFixedThreadPool(2);
        pool.submit(() -> agent(p, 1000, 40, acceptees, refus));
        pool.submit(() -> agent(p, 1100, 35, acceptees, refus));
        pool.submit(() -> agent(p, 1200, 35, acceptees, refus));
        pool.shutdown();                             // n'accepte plus de tâches
        pool.awaitTermination(10, TimeUnit.SECONDS); // attend la fin des tâches
        bilan("Pool", p, acceptees.get(), refus.get());
    }

    public static void main(String[] args) throws InterruptedException {
        System.out.println("--- Étape 3 ---");
        for (int essai = 1; essai <= 3; essai++) { // promotion neuve à chaque essai
            lancerAgents("Simple", new Simple());
            lancerAgents("Sync", new Sync());
            lancerAgents("Bloc", new Bloc());
        }
        testerDoublon();

        System.out.println("\n--- Étape 4 ---");
        testerIndicateur();
        testerCompteurs();
        testerMethodesAtomic();
        testerStock(100, 110, false);
        testerStock(1, 2, false);
        testerStock(100, 110, true);
        testerStock(1, 2, true);
        testerPool();
    }
}