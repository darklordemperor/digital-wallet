package com.example.notification.adapter.in.web;

import jakarta.annotation.PreDestroy;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import tools.jackson.databind.ObjectMapper;

/**
 * Brings a live update to the user's open pages. A page is connected to one instance, but Kafka gives the event to any
 * instance. So the one that handled it sends it to its own pages and tells the others through Redis Pub/Sub.
 *
 * <p>Redis keeps nothing: an instance that is not listening misses the update. That is fine, because the notification
 * is in the inbox, which is what the page reads when it opens.
 */
@Component
public class LiveUpdates {

    static final String CHANNEL = "notification:live";
    private static final Logger log = LoggerFactory.getLogger(LiveUpdates.class);

    private final String instanceId = UUID.randomUUID().toString();
    private final SseNotificationHub hub;
    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;
    private final RedisMessageListenerContainer subscription;

    @Autowired
    LiveUpdates(
            SseNotificationHub hub,
            StringRedisTemplate redis,
            RedisConnectionFactory connectionFactory,
            ObjectMapper objectMapper,
            @Value("${notification.redis.enabled:false}") boolean redisEnabled) {
        this.hub = hub;
        this.redis = redis;
        this.objectMapper = objectMapper;
        this.subscription = redisEnabled ? new RedisMessageListenerContainer() : null;
        if (subscription != null) {
            subscription.setConnectionFactory(connectionFactory);
            subscription.addMessageListener(
                    (message, pattern) -> receive(new String(message.getBody(), StandardCharsets.UTF_8)),
                    new ChannelTopic(CHANNEL));
            subscription.afterPropertiesSet();
        }
    }

    /** After the commit, so that a page which reads the inbox on this signal finds the notification there. */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    void send(LiveUpdate update) {
        String data = objectMapper.writeValueAsString(update.payload());
        hub.sendToUser(update.userId(), update.name(), data);
        if (subscription == null) {
            return;
        }
        try {
            redis.convertAndSend(
                    CHANNEL,
                    objectMapper.writeValueAsString(new Broadcast(instanceId, update.userId(), update.name(), data)));
        } catch (RuntimeException ex) {
            log.warn(
                    "Other instances were not told about a live update: {}",
                    ex.getClass().getSimpleName());
        }
    }

    private void receive(String message) {
        Broadcast broadcast = objectMapper.readValue(message, Broadcast.class);
        if (!instanceId.equals(broadcast.sender())) {
            hub.sendToUser(broadcast.userId(), broadcast.name(), broadcast.data());
        }
    }

    /** The first connection is tried until Redis is there. After that the container reconnects by itself. */
    @Scheduled(fixedDelay = 5_000)
    void subscribe() {
        if (subscription == null || subscription.isRunning()) {
            return;
        }
        try {
            subscription.start();
            log.info("Listening for live updates of other instances");
        } catch (RuntimeException ex) {
            subscription.stop();
            log.warn(
                    "Cannot listen for live updates of other instances yet: {}",
                    ex.getClass().getSimpleName());
        }
    }

    @PreDestroy
    void close() throws Exception {
        if (subscription != null) {
            subscription.destroy();
        }
    }

    /** Published inside the transaction that stores the notification. */
    public record LiveUpdate(UUID userId, String name, Object payload) {}

    record Broadcast(String sender, UUID userId, String name, String data) {}
}
