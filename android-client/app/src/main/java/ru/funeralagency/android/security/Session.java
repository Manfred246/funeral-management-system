package ru.funeralagency.android.security;

import ru.funeralagency.android.model.Models.Tokens;
import ru.funeralagency.android.model.Models.User;

import java.io.IOException;

public final class Session {
    public interface Storage {
        String read() throws Exception;

        void save(String token) throws Exception;

        void clear();
    }

    public record Ticket(long generation, long revision, String access) {}

    private final Storage storage;
    private long generation, revision;
    private String access;
    private User user;

    public Session(Storage storage) {
        this.storage = storage;
    }

    public synchronized Ticket ticket() {
        return new Ticket(generation, revision, access);
    }

    public synchronized User user() {
        return user;
    }

    public synchronized String refreshToken(long expected) throws IOException {
        if (expected != generation) return null;
        try {
            return storage.read();
        } catch (Exception ex) {
            clear(expected);
            throw new IOException("Не удалось прочитать сессию. Войдите снова");
        }
    }

    public synchronized boolean accept(long expected, Tokens tokens) throws IOException {
        if (generation != expected) return false;
        try {
            if (tokens == null
                    || tokens.user == null
                    || tokens.user.getRoles().isEmpty()
                    || tokens.accessToken == null
                    || tokens.refreshToken == null) throw new IllegalStateException();
            storage.save(tokens.refreshToken);
            user = tokens.user;
            access = tokens.accessToken;
            revision++;
            return true;
        } catch (Exception ex) {
            clear(expected);
            throw new IOException("Не удалось сохранить сессию. Выполните вход повторно");
        }
    }

    public synchronized void profile(long expected, User profile) {
        if (generation == expected) user = profile;
    }

    public synchronized void clear(long expected) {
        if (expected != generation) return;
        generation++;
        user = null;
        access = null;
        storage.clear();
    }
}
