
package ma.emsi.gestion;

public class Statut {

    public static void main(String[] args) throws InterruptedException {

        Thread t = new Thread(() -> {
            System.out.println("Thread démarré");

            while (!Thread.currentThread().isInterrupted()) {
                try {
                    Thread.sleep(100);
                } catch (InterruptedException e) {
                    System.out.println("Interruption détectée");
                    System.out.println("isInterrupted() : "
                            + Thread.currentThread().isInterrupted());

                    Thread.currentThread().interrupt();
                }
            }

            System.out.println("Thread terminé");
        }, "TEST-STATUT");

        t.start();

        Thread.sleep(300);

        System.out.println("\nAvant interruption :");
        System.out.println("isInterrupted() : " + t.isInterrupted());

        t.interrupt();

        System.out.println("\nAprès interruption :");
        System.out.println("isInterrupted() : " + t.isInterrupted());

        t.join();

        System.out.println("\nThread terminé : " + !t.isAlive());

        Thread test = new Thread(() -> {
            System.out.println("\nThread.interrupted() : "
                    + Thread.interrupted());

            Thread.currentThread().interrupt();

            System.out.println("Après interrupt() : "
                    + Thread.currentThread().isInterrupted());

            System.out.println("Thread.interrupted() : "
                    + Thread.interrupted());

            System.out.println("Après lecture : "
                    + Thread.currentThread().isInterrupted());
        });

        test.start();
        test.join();
    }
}
