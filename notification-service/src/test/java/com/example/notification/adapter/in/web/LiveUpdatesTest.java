package com.example.notification.adapter.in.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

import com.example.notification.adapter.in.web.LiveUpdates.LiveUpdate;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceClientConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.utility.DockerImageName;
import tools.jackson.databind.json.JsonMapper;

/** Two instances of this service with one Redis. */
class LiveUpdatesTest {

    private final SseNotificationHub hubA = mock(SseNotificationHub.class);
    private final SseNotificationHub hubB = mock(SseNotificationHub.class);

    @Test
    void everyInstanceShouldSendTheUpdateToItsOwnPagesOnce() throws Exception {
        try (GenericContainer<?> redis =
                new GenericContainer<>(DockerImageName.parse("redis:8-alpine")).withExposedPorts(6379)) {
            redis.start();
            LettuceConnectionFactory connections = connect(redis);
            LiveUpdates a = instance(hubA, connections, true);
            LiveUpdates b = instance(hubB, connections, true);

            // B starts while Redis does not answer, and connects later.
            pause(redis, true);
            b.subscribe();
            pause(redis, false);
            a.subscribe();
            b.subscribe();

            UUID user = UUID.randomUUID();
            a.send(new LiveUpdate(user, "transfer-received", Map.of("amount", 5)));
            verify(hubB, timeout(10_000)).sendToUser(user, "transfer-received", "{\"amount\":5}");
            // A gets its own message back from Redis and must not send it a second time.
            verify(hubA, after(500).times(1)).sendToUser(user, "transfer-received", "{\"amount\":5}");

            // Without Redis the pages of the instance that handled the event still get it.
            pause(redis, true);
            UUID other = UUID.randomUUID();
            a.send(new LiveUpdate(other, "transfer-received", Map.of()));
            verify(hubA).sendToUser(other, "transfer-received", "{}");
            pause(redis, false);
            a.close();
            b.close();
            connections.destroy();
        }
    }

    @Test
    void singleInstanceShouldNotNeedRedis() throws Exception {
        LettuceConnectionFactory nowhere = new LettuceConnectionFactory("localhost", 1);
        LiveUpdates only = instance(hubA, nowhere, false);
        only.subscribe();
        UUID user = UUID.randomUUID();
        only.send(new LiveUpdate(user, "transfer-received", Map.of()));
        verify(hubA).sendToUser(user, "transfer-received", "{}");
        verify(hubB, never()).sendToUser(any(), any(), any());
        only.close();
    }

    private static LiveUpdates instance(SseNotificationHub hub, LettuceConnectionFactory connections, boolean redis) {
        return new LiveUpdates(
                hub,
                new StringRedisTemplate(connections),
                connections,
                JsonMapper.builder().build(),
                redis);
    }

    private static LettuceConnectionFactory connect(GenericContainer<?> redis) {
        LettuceConnectionFactory connections = new LettuceConnectionFactory(
                new RedisStandaloneConfiguration(redis.getHost(), redis.getFirstMappedPort()),
                LettuceClientConfiguration.builder()
                        .commandTimeout(Duration.ofMillis(500))
                        .build());
        connections.afterPropertiesSet();
        connections.start();
        return connections;
    }

    private static void pause(GenericContainer<?> redis, boolean paused) {
        var docker = DockerClientFactory.instance().client();
        if (paused) {
            docker.pauseContainerCmd(redis.getContainerId()).exec();
        } else {
            docker.unpauseContainerCmd(redis.getContainerId()).exec();
        }
    }
}
