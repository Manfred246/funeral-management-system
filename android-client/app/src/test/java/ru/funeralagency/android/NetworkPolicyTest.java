package ru.funeralagency.android;

import static org.junit.Assert.*;

import com.google.gson.Gson;
import com.google.gson.JsonParser;

import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import okhttp3.mockwebserver.SocketPolicy;

import org.junit.Test;

import ru.funeralagency.android.model.Models.Tokens;
import ru.funeralagency.android.model.Models.User;
import ru.funeralagency.android.net.AgencyNetwork;
import ru.funeralagency.android.net.Http;
import ru.funeralagency.android.security.Session;

import java.io.IOException;
import java.util.Collections;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

public class NetworkPolicyTest {
    private static class Memory implements Session.Storage {
        private String token;

        public String read() {
            return token;
        }

        public void save(String token) {
            this.token = token;
        }

        public void clear() {
            token = null;
        }
    }

    private Tokens tokens() {
        Tokens tokens = new Tokens();
        tokens.accessToken = "synthetic-access";
        tokens.refreshToken = "synthetic-refresh";
        tokens.user = new User("test-user", "test", "Тест", Set.of("VIEWER"), true, false);
        return tokens;
    }

    private AgencyNetwork signedIn(MockWebServer server) throws Exception {
        Session session = new Session(new Memory());
        session.accept(session.ticket().generation(), tokens());
        return new AgencyNetwork(server.url("/").toString(), session);
    }

    @Test
    public void loginSendsNativeJsonAndCorrelationWithoutAuthorization() throws Exception {
        try (MockWebServer server = new MockWebServer()) {
            server.enqueue(new MockResponse().setBody(new Gson().toJson(tokens())));
            AgencyNetwork network =
                    new AgencyNetwork(server.url("/").toString(), new Session(new Memory()));

            network.login("synthetic", "x".repeat(8));

            RecordedRequest request = server.takeRequest(1, TimeUnit.SECONDS);
            assertNotNull(request);
            assertEquals("/api/auth/login", request.getPath());
            assertNull(request.getHeader("Authorization"));
            UUID.fromString(request.getHeader("X-Correlation-Id"));
            var json = JsonParser.parseString(request.getBody().readUtf8()).getAsJsonObject();
            assertEquals("NATIVE", json.get("clientType").getAsString());
            assertEquals("synthetic", json.get("login").getAsString());
        }
    }

    @Test
    public void forbiddenResponseDoesNotRefreshOrClearSession() throws Exception {
        try (MockWebServer server = new MockWebServer()) {
            server.enqueue(new MockResponse().setResponseCode(403));
            AgencyNetwork network = signedIn(server);

            Http.Failure error =
                    assertThrows(Http.Failure.class, () -> Http.read(network.api.me()));

            assertEquals(403, error.code);
            assertEquals(1, server.getRequestCount());
            assertNotNull(network.session.user());
        }
    }

    @Test
    public void incorrectCurrentPasswordDoesNotRefreshOrClearSession() throws Exception {
        try (MockWebServer server = new MockWebServer()) {
            server.enqueue(new MockResponse().setResponseCode(401));
            AgencyNetwork network = signedIn(server);

            assertThrows(
                    Http.Failure.class,
                    () -> Http.read(network.api.password(Collections.emptyMap())));

            assertEquals(1, server.getRequestCount());
            assertNotNull(network.session.user());
        }
    }

    @Test
    public void protectedRequestIsRetriedOnlyOnceAndThenSessionIsCleared() throws Exception {
        try (MockWebServer server = new MockWebServer()) {
            server.enqueue(new MockResponse().setResponseCode(401));
            server.enqueue(new MockResponse().setBody(new Gson().toJson(tokens())));
            server.enqueue(new MockResponse().setResponseCode(401));
            AgencyNetwork network = signedIn(server);

            assertThrows(Http.Failure.class, () -> Http.read(network.api.me()));

            assertEquals(3, server.getRequestCount());
            assertNull(network.session.user());
            assertEquals("/api/auth/me", server.takeRequest().getPath());
            RecordedRequest refresh = server.takeRequest();
            assertEquals("/api/auth/refresh", refresh.getPath());
            assertNull(refresh.getHeader("Authorization"));
            assertEquals("/api/auth/me", server.takeRequest().getPath());
        }
    }

    @Test
    public void interruptedGetIsRetriedOnce() throws Exception {
        try (MockWebServer server = new MockWebServer()) {
            server.enqueue(
                    new MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AFTER_REQUEST));
            server.enqueue(new MockResponse().setBody(new Gson().toJson(tokens().user)));
            AgencyNetwork network = signedIn(server);

            assertEquals("test", Http.read(network.api.me()).getLogin());
            assertEquals(2, server.getRequestCount());
        }
    }

    @Test
    public void interruptedWriteIsNotRepeated() throws Exception {
        try (MockWebServer server = new MockWebServer()) {
            server.enqueue(
                    new MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AFTER_REQUEST));
            AgencyNetwork network = signedIn(server);

            assertThrows(
                    IOException.class, () -> Http.read(network.api.bulk(Collections.emptyMap())));
            assertEquals(1, server.getRequestCount());
        }
    }
}
