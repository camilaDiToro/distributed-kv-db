package de.tum.cloudDatabases.monitoring;

import de.tum.cloudDatabases.communication.IOServerSocket;

import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

public class HeartBeatScheduler {
    private ScheduledThreadPoolExecutor executor = new ScheduledThreadPoolExecutor(1);
    private final static long INTERVAL = 700;
    private ScheduledFuture<?> scheduledTask;

    private final IOServerSocket server;

    public HeartBeatScheduler(IOServerSocket server) {
        this.server = server;
        scheduledTask = executor.scheduleWithFixedDelay(()->server.println("BEAT"), INTERVAL, INTERVAL, TimeUnit.MILLISECONDS);
    }
}
