package ru.funeralagency.android.model;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Имена полей совпадают с JSON контроллеров КР №3. */
public final class Models {
    private Models() {}

    public static class Login {
        public final String login, password;
        public final String clientType = "NATIVE";

        public Login(String login, String password) {
            this.login = login;
            this.password = password;
        }
    }

    public static class Tokens {
        public String accessToken, refreshToken;
        public User user;
    }

    public static final class User {
        private final String uuid;
        private final String login;
        private final String name;
        private final Set<String> roles;
        private final boolean enabled;
        private final boolean passwordChangeRequired;

        public User(
                String uuid,
                String login,
                String name,
                Set<String> roles,
                boolean enabled,
                boolean passwordChangeRequired) {
            this.uuid = uuid;
            this.login = login;
            this.name = name;
            this.roles = new HashSet<>(roles);
            this.enabled = enabled;
            this.passwordChangeRequired = passwordChangeRequired;
        }

        public String getUuid() {
            return uuid;
        }

        public String getLogin() {
            return login;
        }

        public String getName() {
            return name;
        }

        public Set<String> getRoles() {
            if (roles == null) {
                return Collections.emptySet();
            }
            return Collections.unmodifiableSet(roles);
        }

        public boolean isEnabled() {
            return enabled;
        }

        public boolean isPasswordChangeRequired() {
            return passwordChangeRequired;
        }

        public boolean isAdmin() {
            return getRoles().contains("ADMIN");
        }

        public boolean canEditRequests() {
            return isAdmin() || getRoles().contains("MANAGER");
        }
    }

    public static class Page<T> {
        public List<T> content;
        public int page, size, totalPages;
        public long totalElements;
    }

    public static class Client {
        public long id;
        public String fullName;

        @Override
        public String toString() {
            return fullName;
        }
    }

    public static class Ceremony {
        public long id;
        public String name, code;
        public boolean enabled;

        @Override
        public String toString() {
            return name;
        }
    }

    public static class Tag {
        public long id;
        public String name;

        @Override
        public String toString() {
            return name;
        }
    }

    public static class Request {
        public String uuid,
                requestCode,
                deceasedFullName,
                ceremonyDate,
                status,
                comment,
                createdAt,
                updatedAt;
        public long clientId, version;
        public int priority;
        public BigDecimal price;
        public Ceremony ceremonyType;
        public List<Tag> tags;
        public boolean urgent, archived;
    }

    public static class RequestWrite {
        public long clientId, ceremonyTypeId;
        public Long version;
        public String deceasedFullName, ceremonyDate, comment, status;
        public BigDecimal price;
        public boolean urgent;
    }

    public static class Note {
        public String uuid, text, authorName, createdAt, updatedAt;
        public boolean pinned;
    }

    public static class Summary {
        public long totalRequests, activeRequests, archivedRequests, urgentRequests;
        public BigDecimal averagePrice;
        public List<Group> byCeremonyType, byStatus, byPriority;
    }

    public static class Group {
        public String name, status;
        public int priority;
        public long count;
    }

    public static class BulkResult {
        public List<String> successful;
        public List<RowError> errors;
    }

    public static class RowError {
        public String uuid, message;
        public long line;
    }

    public static class Preview {
        public int validCount, errorCount;
        public List<RowError> errors;

        public boolean canApply() {
            return validCount > 0 && errorCount == 0 && errors != null && errors.isEmpty();
        }
    }

    public static class Imported {
        public long line;
        public String requestCode, uuid;
    }

    public static class Apply {
        public List<Imported> successful;
        public List<RowError> errors;
    }

    public static class Event {
        public String eventType, entityType, entityUuid, timestamp, description, correlationId;
        public Long userId;
    }
}
