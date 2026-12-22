package ru.funeralagency.android;

import static org.junit.Assert.*;

import okhttp3.mockwebserver.*;

import org.junit.Test;

import ru.funeralagency.android.model.Models.*;
import ru.funeralagency.android.net.*;
import ru.funeralagency.android.security.Session;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

public class SessionTest {
    private static class Memory implements Session.Storage {
        String value;

        public String read() {
            return value;
        }

        public void save(String token) {
            value = token;
        }

        public void clear() {
            value = null;
        }
    }

    private static Tokens tokens() {
        Tokens tokens = new Tokens();
        tokens.accessToken = "synthetic-access";
        tokens.refreshToken = "synthetic-refresh";
        tokens.user = new User("test-user", "synthetic", "Тест", Set.of("VIEWER"), true, false);
        return tokens;
    }

    @Test
    public void logoutRejectsLateRefresh() throws Exception {
        Session session = new Session(new Memory());
        long generation = session.ticket().generation();
        session.clear(generation);
        assertFalse(session.accept(generation, tokens()));
        assertNull(session.user());
    }

    @Test
    public void concurrentUnauthorizedResponsesRefreshOnce() throws Exception {
        Session session = new Session(new Memory());
        session.accept(session.ticket().generation(), tokens());
        CountDownLatch initial = new CountDownLatch(2);
        AtomicInteger refreshes = new AtomicInteger();
        AtomicInteger protectedRequests = new AtomicInteger();
        try (MockWebServer server = new MockWebServer()) {
            server.setDispatcher(
                    new Dispatcher() {
                        @Override
                        public MockResponse dispatch(RecordedRequest request)
                                throws InterruptedException {
                            if (request.getPath().equals("/api/auth/refresh")) {
                                assertNull(request.getHeader("Authorization"));
                                refreshes.incrementAndGet();
                                return new MockResponse()
                                        .setHeader("Content-Type", "application/json")
                                        .setBody(new com.google.gson.Gson().toJson(tokens()));
                            }
                            if (protectedRequests.incrementAndGet() <= 2) {
                                initial.countDown();
                                initial.await(5, TimeUnit.SECONDS);
                                return new MockResponse().setResponseCode(401);
                            }
                            return new MockResponse().setBody("{\"roles\":[\"VIEWER\"]}");
                        }
                    });
            server.start();
            AgencyNetwork network = new AgencyNetwork(server.url("/").toString(), session);
            ExecutorService pool = Executors.newFixedThreadPool(2);
            try {
                Future<User> first = pool.submit(() -> Http.read(network.api.me()));
                Future<User> second = pool.submit(() -> Http.read(network.api.me()));
                assertNotNull(first.get(10, TimeUnit.SECONDS));
                assertNotNull(second.get(10, TimeUnit.SECONDS));
                assertEquals(1, refreshes.get());
            } finally {
                pool.shutdownNow();
            }
        }
    }
}
