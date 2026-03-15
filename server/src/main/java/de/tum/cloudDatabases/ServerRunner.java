// setup
package de.tum.cloudDatabases;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
public class ServerRunner {
    // inspiration: http://dyanarose.github.io/blog/2017/08/26/graceful-shutdown-of-java-apps-under-docker/
    public static void main(String[] args) {
        // pretend the thread shuts down well within docker stop's timeout
        futureFromExecutorService(args);
    }
    private static void futureFromExecutorService(String[] args) {
        // the executor service submit method allows us to get a handle on the thread
        // via a future and set the interrupt in the shutdown hook
        String name = "server";
        ExecutorService service = Executors.newSingleThreadExecutor();

        Future<?> app = service.submit(new KVServer(args));

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            System.out.println(name + " thread: setting interrupt");
            app.cancel(true);
            service.shutdown();

            try {
                // give the thread time to shut down. This needs to be comfortably less than the
                // time the docker stop command will wait for a container to terminate on its own
                // before forcibly killing it.
                if (!service.awaitTermination(170, TimeUnit.SECONDS)) {
                    System.out.println(name + " thread: did not shutdown in time, forcing service shutdown");
                    service.shutdownNow();
                } else {
                    System.out.println(name + " thread: shutdown cleanly");
                }
            } catch (InterruptedException e) {
                System.out.println(name + " thread: shutdown timer interrupted, forcing service shutdown");
                service.shutdownNow();
            }
        }));
    }
}
