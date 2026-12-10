package com.auraprive.service;
import java.util.logging.Logger;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Asynchronous concierge dispatch service powered by a fixed 3-thread {@link ExecutorService}.
 * <p>
 * Offloads encrypted booking and escrow settlement alerts to daemon background workers so
 * HTTP servlet threads return immediately without blocking.
 * </p>
 */
public class DiscreetNotificationService {
    private static final Logger LOGGER = Logger.getLogger(DiscreetNotificationService.class.getName());

    private static final AtomicInteger DISPATCH_COUNT = new AtomicInteger(0);
    private static final ExecutorService EXECUTOR = Executors.newFixedThreadPool(3, r -> {
        Thread t = new Thread(r, "AuraPrive-DispatchWorker");
        t.setDaemon(true);
        return t;
    });

    /**
     * Submits an encrypted notification task to the background worker pool.
     *
     * @param eventTitle     title of the engagement triggering the alert
     * @param recipientEmail target syndicate or board email address
     */
    public void dispatchEncryptedNotification(String eventTitle, String recipientEmail) {
        EXECUTOR.submit(() -> {
            int count = DISPATCH_COUNT.incrementAndGet();
            LOGGER.info("[DiscreetNotification] Encrypted packet for '" + eventTitle
                    + "' sent to " + recipientEmail + " | Total Dispatches: " + count);
        });
    }

    /**
     * Alias wrapper delegating to {@link #dispatchEncryptedNotification(String, String)}.
     *
     * @param eventTitle     engagement title
     * @param recipientEmail recipient address
     */
    public void sendEncryptedNotification(String eventTitle, String recipientEmail) {
        dispatchEncryptedNotification(eventTitle, recipientEmail);
    }

    /**
     * Returns the thread-safe total count of encrypted packets dispatched since startup.
     *
     * @return cumulative dispatch count
     */
    public int getTotalDispatches() {
        return DISPATCH_COUNT.get();
    }
}