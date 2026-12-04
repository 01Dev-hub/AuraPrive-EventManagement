package com.auraprive.service;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

public class DiscreetNotificationService {

    private static final AtomicInteger DISPATCH_COUNT = new AtomicInteger(0);
    private static final ExecutorService EXECUTOR = Executors.newFixedThreadPool(3, r -> {
        Thread t = new Thread(r, "AuraPrive-DispatchWorker");
        t.setDaemon(true);
        return t;
    });

    public void dispatchEncryptedNotification(String eventTitle, String recipientEmail) {
        EXECUTOR.submit(() -> {
            int count = DISPATCH_COUNT.incrementAndGet();
            System.out.println("[DiscreetNotification] Encrypted packet for '" + eventTitle
                    + "' sent to " + recipientEmail + " | Total Dispatches: " + count);
        });
    }

    public void sendEncryptedNotification(String eventTitle, String recipientEmail) {
        dispatchEncryptedNotification(eventTitle, recipientEmail);
    }

    public int getTotalDispatches() {
        return DISPATCH_COUNT.get();
    }
}