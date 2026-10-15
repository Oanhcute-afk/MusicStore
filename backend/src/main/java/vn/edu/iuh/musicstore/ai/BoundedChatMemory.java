package vn.edu.iuh.musicstore.ai;

import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.ai.chat.messages.Message;
import java.util.*;
import java.time.Instant;

final class BoundedChatMemory implements ChatMemory {
    private final ChatMemory delegate = MessageWindowChatMemory.builder().maxMessages(14).build();
    private final LinkedHashMap<String, Instant> expiry = new LinkedHashMap<>(16, .75f, true);
    synchronized void prune() {
        Instant now = Instant.now();
        var expired = expiry.entrySet().stream().filter(e -> !e.getValue().isAfter(now)).map(Map.Entry::getKey).toList();
        expired.forEach(this::clear);
    }

    @Override
    public synchronized void add(String id, List<Message> messages) {
        prune();
        while (expiry.size() >= 500 && !expiry.containsKey(id))
            clear(expiry.keySet().iterator().next());
        delegate.add(id, messages);
        expiry.put(id, Instant.now().plusSeconds(1800));
    }

    @Override
    public synchronized List<Message> get(String id) {
        prune();
        return expiry.containsKey(id) ? delegate.get(id) : List.of();
    }

    @Override
    public synchronized void clear(String id) {
        expiry.remove(id);
        delegate.clear(id);
    }

    synchronized void clearPrefix(String prefix) {
        expiry.keySet().stream().filter(k -> k.startsWith(prefix)).toList().forEach(this::clear);
    }
}
