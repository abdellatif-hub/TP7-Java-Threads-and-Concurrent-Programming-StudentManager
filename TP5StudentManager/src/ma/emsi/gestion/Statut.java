package ma.emsi.gestion;

// Étape 2 : comparer isInterrupted() et Thread.interrupted()
public class Statut {

    public static void main(String[] args) throws InterruptedException {
        Thread moi = Thread.currentThread();

        System.out.println("Avant : isInterrupted() = " + moi.isInterrupted());      // false
        System.out.println("Avant : interrupted()   = " + Thread.interrupted());     // false
        moi.interrupt();
        // isInterrupted() lit le statut sans le modifier
        System.out.println("Après : isInterrupted() = " + moi.isInterrupted());      // true
        System.out.println("Après : isInterrupted() = " + moi.isInterrupted());      // true
        // Thread.interrupted() lit le statut puis l'efface
        System.out.println("Après : interrupted()   = " + Thread.interrupted());     // true
        System.out.println("Après : interrupted()   = " + Thread.interrupted());     // false

        // interrupt() est une demande : le thread décide lui-même de s'arrêter
        Thread t = new Thread(() -> {
            while (!Thread.currentThread().isInterrupted()) {
                // travail en cours
            }
            System.out.println("Demande reçue, mais je continue encore un peu...");
            System.out.println("Je termine moi-même.");
        });
        t.start();
        Thread.sleep(100);
        t.interrupt();
        t.join();
    }
}