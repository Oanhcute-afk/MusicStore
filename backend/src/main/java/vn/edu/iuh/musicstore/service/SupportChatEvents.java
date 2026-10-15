package vn.edu.iuh.musicstore.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Sends invalidation signals only. Every subsequent read is authorized independently. */
@Service
public class SupportChatEvents {
    private record Connection(Long userId, boolean support, SseEmitter emitter) {}

    private final Set<Connection> connections = ConcurrentHashMap.newKeySet();

    public SseEmitter subscribe(Long userId, boolean support) {
        SseEmitter emitter = new SseEmitter(90_000L);
        Connection connection = new Connection(userId, support, emitter);
        connections.add(connection);
        emitter.onCompletion(() -> connections.remove(connection));
        emitter.onTimeout(() -> {
            connections.remove(connection);
            emitter.complete();
        });
        emitter.onError(error -> connections.remove(connection));
        send(connection, "refresh");
        return emitter;
    }

    public void changed(Long customerId) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    broadcast(customerId);
                }
            });
        } else {
            broadcast(customerId);
        }
    }

    private void broadcast(Long customerId) {
        for (Connection connection : connections) {
            if (connection.support() || connection.userId().equals(customerId)) {
                send(connection, "refresh");
            }
        }
    }

    @Scheduled(fixedDelay = 15_000L)
    public void heartbeat() {
        for (Connection connection : connections) {
            send(connection, "heartbeat");
        }
    }

    private void send(Connection connection, String name) {
        try {
            connection.emitter().send(SseEmitter.event().name(name).data("1"));
        } catch (Exception ex) {
            connections.remove(connection);
            try {
                connection.emitter().complete();
            } catch (RuntimeException ignored) {
                // A failed client must not turn a committed message into an API error.
            }
        }
    }
}
