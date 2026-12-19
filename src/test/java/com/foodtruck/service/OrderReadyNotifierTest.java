package com.foodtruck.service;

import jakarta.enterprise.event.Observes;
import jakarta.enterprise.event.TransactionPhase;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OrderReadyNotifierTest {

    @Test
    void logsExactlyOneNotificationForTheReadyOrder() {
        Logger logger = Logger.getLogger(OrderReadyNotifier.class.getName());
        Level previousLevel = logger.getLevel();
        boolean previousUseParentHandlers = logger.getUseParentHandlers();
        List<LogRecord> records = new ArrayList<>();
        Handler handler = new Handler() {
            @Override
            public void publish(LogRecord record) {
                records.add(record);
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        };
        logger.setLevel(Level.INFO);
        logger.setUseParentHandlers(false);
        logger.addHandler(handler);
        try {
            new OrderReadyNotifier().onOrderReady(new OrderReadyEvent(7L, "P-0007"));
        } finally {
            logger.removeHandler(handler);
            logger.setUseParentHandlers(previousUseParentHandlers);
            logger.setLevel(previousLevel);
        }

        assertEquals(1, records.size());
        String message = records.get(0).getMessage();
        assertTrue(message.contains("P-0007"));
        assertTrue(message.contains("READY"));
    }

    @Test
    void observesReadyEventsOnlyAfterTheTransactionCommits() throws Exception {
        Method method = OrderReadyNotifier.class.getMethod("onOrderReady", OrderReadyEvent.class);
        Observes observes = method.getParameters()[0].getAnnotation(Observes.class);

        assertNotNull(observes);
        assertEquals(TransactionPhase.AFTER_SUCCESS, observes.during());
    }
}
