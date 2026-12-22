package ru.funeralagency.android;

import static org.junit.Assert.*;

import com.google.gson.Gson;

import org.junit.Test;

import ru.funeralagency.android.model.Models.User;

import java.util.HashSet;
import java.util.Set;

public class UserTest {
    @Test
    public void constructorCopiesRoles() {
        Set<String> roles = new HashSet<>();
        roles.add("VIEWER");
        User user = new User("test-user", "test", "Тест", roles, true, false);

        roles.add("ADMIN");

        assertFalse(user.isAdmin());
        assertFalse(user.canEditRequests());
        assertThrows(UnsupportedOperationException.class, () -> user.getRoles().add("ADMIN"));
    }

    @Test
    public void gsonReadsPrivateFieldsAndRolesStayProtected() {
        String json =
                "{\"uuid\":\"test-user\",\"login\":\"test\",\"name\":\"Тест\","
                    + "\"roles\":[\"VIEWER\",\"ADMIN\"],\"enabled\":true,\"passwordChangeRequired\":true}";

        User user = new Gson().fromJson(json, User.class);

        assertEquals("test-user", user.getUuid());
        assertEquals("test", user.getLogin());
        assertEquals("Тест", user.getName());
        assertTrue(user.isAdmin());
        assertTrue(user.canEditRequests());
        assertTrue(user.isEnabled());
        assertTrue(user.isPasswordChangeRequired());
        assertThrows(UnsupportedOperationException.class, () -> user.getRoles().clear());
    }
}
