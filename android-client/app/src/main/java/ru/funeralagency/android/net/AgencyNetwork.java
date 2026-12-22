package ru.funeralagency.android.net;

import okhttp3.ConnectionPool;
import okhttp3.Interceptor;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.Route;

import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

import ru.funeralagency.android.model.Models.*;
import ru.funeralagency.android.security.Session;

import java.io.IOException;
import java.util.Collections;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

public final class AgencyNetwork {
    public final FuneralAgencyApi api;
    private final FuneralAgencyApi auth;
    public final Session session;
    private final Object refreshLock = new Object();

    public AgencyNetwork(String url, Session session) {
        this.session = session;
        OkHttpClient plain =
                new OkHttpClient.Builder()
                        .retryOnConnectionFailure(false)
                        // После долгого выбора документа старое соединение может быть закрыто
                        // сервером.
                        .connectionPool(new ConnectionPool(0, 1, TimeUnit.SECONDS))
                        .followRedirects(false)
                        .followSslRedirects(false)
                        .addInterceptor(this::addCorrelationId)
                        .build();
        auth = service(url, plain);
        OkHttpClient secured =
                plain.newBuilder()
                        .addInterceptor(this::authorize)
                        .authenticator(this::authenticate)
                        .build();
        api = service(url, secured);
    }

    private Response addCorrelationId(Interceptor.Chain chain) throws IOException {
        Request request =
                chain.request()
                        .newBuilder()
                        .header("X-Correlation-Id", UUID.randomUUID().toString())
                        .build();
        return chain.proceed(request);
    }

    private Response authorize(Interceptor.Chain chain) throws IOException {
        Session.Ticket ticket = session.ticket();
        if (ticket.access() == null) {
            throw new IOException("Войдите снова");
        }
        return chain.proceed(withToken(chain.request(), ticket));
    }

    private Request authenticate(Route route, Response response) throws IOException {
        if (response.request().url().encodedPath().endsWith("/auth/change-password")) {
            return null;
        }
        Session.Ticket sent = response.request().tag(Session.Ticket.class);
        synchronized (refreshLock) {
            Session.Ticket current = session.ticket();
            if (sent == null
                    || current.generation() != sent.generation()
                    || current.access() == null) {
                return null;
            }
            if (response.priorResponse() != null) {
                if (current.revision() == sent.revision()) {
                    session.clear(sent.generation());
                }
                return null;
            }
            // JWT двух ответов в одну секунду могут совпасть. Сравниваем номер обновления.
            if (current.revision() == sent.revision() && !refresh(current.generation())) {
                return null;
            }
            current = session.ticket();
            if (current.generation() != sent.generation() || current.access() == null) {
                return null;
            }
            return withToken(response.request(), current);
        }
    }

    private static FuneralAgencyApi service(String url, OkHttpClient client) {
        return new Retrofit.Builder()
                .baseUrl(url)
                .client(client)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(FuneralAgencyApi.class);
    }

    private static Request withToken(Request request, Session.Ticket ticket) {
        return request.newBuilder()
                .header("Authorization", "Bearer " + ticket.access())
                .tag(Session.Ticket.class, ticket)
                .build();
    }

    public void login(String login, String password) throws IOException {
        long generation = session.ticket().generation();
        session.accept(generation, Http.read(auth.login(new Login(login, password))));
    }

    private boolean refresh(long generation) throws IOException {
        try {
            String token = session.refreshToken(generation);
            if (token == null) return false;
            return session.accept(
                    generation,
                    Http.read(auth.refresh(Collections.singletonMap("refreshToken", token))));
        } catch (IOException ex) {
            session.clear(generation);
            throw ex;
        }
    }

    public boolean restore() throws IOException {
        long generation = session.ticket().generation();
        try {
            if (!refresh(generation)) return false;
            session.profile(generation, Http.read(api.me()));
            return session.user() != null;
        } catch (IOException ex) {
            session.clear(generation);
            throw ex;
        }
    }

    public void logout() throws IOException {
        long generation = session.ticket().generation();
        String token;
        try {
            token = session.refreshToken(generation);
        } finally {
            session.clear(generation);
        }
        if (token != null) Http.read(auth.logout(Collections.singletonMap("refreshToken", token)));
    }
}
