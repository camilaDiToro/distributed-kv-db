package de.tum.cloudDatabases;

import de.tum.cloudDatabases.ECS.ECServer;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

public class ECSRunner {
    // inspiration: http://dyanarose.github.io/blog/2017/08/26/graceful-shutdown-of-java-apps-under-docker/
    public static void main(String[] args) {
        // pretend the thread shuts down well within docker stop's timeout
        futureFromExecutorService(args);
    }

    private static void futureFromExecutorService(String[] args) {
        // the executor service submit method allows us to get a handle on the thread
        // via a future and set the interrupt in the shutdown hook
        String name = "ECserver";
        ExecutorService service = Executors.newSingleThreadExecutor();

        Future<?> app = service.submit(new ECServer(args));

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            app.cancel(true);
            service.shutdown();

            try {
                // give the thread time to shut down. This needs to be comfortably less than the
                // time the docker stop command will wait for a container to terminate on its own
                // before forcibly killing it.
                if (!service.awaitTermination(7, TimeUnit.SECONDS)) {
                    service.shutdownNow();
                }
            } catch (InterruptedException e) {
                service.shutdownNow();
            }
        }));
    }
}
