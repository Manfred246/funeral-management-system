package ru.funeralagency.android;

import static org.junit.Assert.*;

import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;

import org.junit.Test;

import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

import ru.funeralagency.android.model.Models.RequestWrite;
import ru.funeralagency.android.net.FuneralAgencyApi;
import ru.funeralagency.android.net.Http;
import ru.funeralagency.android.net.RequestSaver;

import java.util.Set;
import java.util.concurrent.TimeUnit;

public class RequestSaverTest {
    private static final String CREATED =
            "{\"uuid\":\"test-request\",\"requestCode\":\"TEST\",\"tags\":[]}";
    private static final String BEFORE =
            "{\"uuid\":\"test-request\",\"tags\":[{\"id\":1},{\"id\":2}]}";
    private static final String AFTER =
            "{\"uuid\":\"test-request\",\"version\":3,\"tags\":[{\"id\":2},{\"id\":3}]}";

    @Test
    public void retryAfterTagFailureKeepsCreatedRequestAndChecksActualTags() throws Exception {
        try (MockWebServer server = new MockWebServer()) {
            server.enqueue(new MockResponse().setResponseCode(201).setBody(CREATED));
            server.enqueue(new MockResponse().setBody(BEFORE));
            server.enqueue(new MockResponse().setResponseCode(204));
            server.enqueue(new MockResponse().setResponseCode(500));
            // Сервер мог сохранить тег перед потерей ответа.
            server.enqueue(new MockResponse().setBody(AFTER));
            server.enqueue(new MockResponse().setBody(AFTER));
            server.start();
            FuneralAgencyApi api =
                    new Retrofit.Builder()
                            .baseUrl(server.url("/"))
                            .addConverterFactory(GsonConverterFactory.create())
                            .build()
                            .create(FuneralAgencyApi.class);
            RequestSaver saver = new RequestSaver(api);
            RequestWrite fields = new RequestWrite();

            assertThrows(Http.Failure.class, () -> saver.save(null, fields, Set.of(2L, 3L)));
            assertTrue(saver.hasSavedRequest());
            assertEquals("test-request", saver.getSavedUuid());
            assertEquals("TEST", saver.getSavedRequestCode());

            assertEquals(3, saver.save(null, fields, Set.of(2L, 3L)).version);

            String[] expectedMethods = {"POST", "GET", "DELETE", "POST", "GET", "GET"};
            String[] expectedPaths = {
                "/api/requests",
                "/api/requests/test-request",
                "/api/requests/test-request/tags/1",
                "/api/requests/test-request/tags/3",
                "/api/requests/test-request",
                "/api/requests/test-request"
            };
            assertEquals(6, server.getRequestCount());
            for (int i = 0; i < expectedMethods.length; i++) {
                RecordedRequest request = server.takeRequest(1, TimeUnit.SECONDS);
                assertNotNull(request);
                assertEquals(expectedMethods[i], request.getMethod());
                assertEquals(expectedPaths[i], request.getPath());
            }
        }
    }
}
