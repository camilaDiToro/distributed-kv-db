package de.tum.cloudDatabases.monitoring;

import de.tum.cloudDatabases.hashRing.HashRing;
import de.tum.cloudDatabases.hashRing.HashRingManager;

import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

//https://martinfowler.com/articles/patterns-of-distributed-systems/heartbeat.html
public class HeartBeatChecker {
    private ScheduledThreadPoolExecutor executor = new ScheduledThreadPoolExecutor(1);
    private final static long INTERVAL = 700;
    private ScheduledFuture<?> scheduledTask;
    private final HashRingManager hashRingManager;

    public HeartBeatChecker(HashRingManager hashRingManager) {
        this.hashRingManager = hashRingManager;
        scheduledTask = executor.scheduleWithFixedDelay(()->hashRingManager.checkBeats(), INTERVAL, INTERVAL, TimeUnit.MILLISECONDS);
    }
}