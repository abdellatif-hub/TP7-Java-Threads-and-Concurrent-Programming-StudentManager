
package ma.emsi.gestion;

import java.util.concurrent.CountDownLatch;

public class Deadlock {

    private static final Object inscriptions = new Object();
    private static final Object resultats = new Object();

    public static void main(String[] args) throws InterruptedException {

        CountDownLatch depart = new CountDownLatch(2);

        // Thread 1 : inscriptions puis résultats
        Thread t1 = new Thread(() -> {
            synchronized (inscriptions) {
                System.out.println("Thread 1 : verrou inscriptions obtenu");
                depart.countDown();

                try {
                    depart.await();
                    Thread.sleep(100);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }

                synchronized (resultats) {
                    System.out.println("Thread 1 : verrou résultats obtenu");
                }
            }
        }, "THREAD-1");

        // Thread 2 : résultats puis inscriptions
        Thread t2 = new Thread(() -> {
            synchronized (resultats) {
                System.out.println("Thread 2 : verrou résultats obtenu");
                depart.countDown();

                try {
                    depart.await();
                    Thread.sleep(100);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }

                synchronized (inscriptions) {
                    System.out.println("Thread 2 : verrou inscriptions obtenu");
                }
            }
        }, "THREAD-2");

        // Daemon pour éviter de bloquer la JVM
        t1.setDaemon(true);
        t2.setDaemon(true);

        System.out.println("=== TEST DEADLOCK ===");

        t1.start();
        t2.start();

        t1.join(1000);
        t2.join(1000);

        System.out.println("État Thread 1 : " + t1.getState());
        System.out.println("État Thread 2 : " + t2.getState());

        if (t1.isAlive() && t2.isAlive()) {
            System.out.println("Deadlock détecté !");
        }

        System.out.println("\n=== SOLUTION : ORDRE COMMUN ===");

        Object verrou1 = new Object();
        Object verrou2 = new Object();

        Runnable travail = () -> {
            synchronized (verrou1) {
                synchronized (verrou2) {
                    System.out.println(
                            Thread.currentThread().getName()
                                    + " : travail terminé"
                    );
                }
            }
        };

        Thread a = new Thread(travail, "AGENT-A");
        Thread b = new Thread(travail, "AGENT-B");

        a.start();
        b.start();

        a.join();
        b.join();

        System.out.println("Aucun deadlock avec l'ordre commun.");
    }
}
