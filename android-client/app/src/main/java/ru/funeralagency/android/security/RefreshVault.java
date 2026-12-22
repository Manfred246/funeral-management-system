package ru.funeralagency.android.security;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.nio.charset.StandardCharsets;
import java.security.KeyStore;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

public final class RefreshVault implements Session.Storage {
    private static final String ALIAS = "agency.refresh";
    private final SharedPreferences storage;

    public RefreshVault(Context context) {
        storage = context.getSharedPreferences("session", Context.MODE_PRIVATE);
    }

    private SecretKey key() throws Exception {
        KeyStore store = KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        if (store.containsAlias(ALIAS)) return (SecretKey) store.getKey(ALIAS, null);
        KeyGenerator keys = KeyGenerator.getInstance("AES", "AndroidKeyStore");
        keys.init(
                new KeyGenParameterSpec.Builder(
                                ALIAS,
                                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                        .build());
        return keys.generateKey();
    }

    public void save(String token) throws Exception {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, key());
        String encrypted =
                Base64.encodeToString(
                        cipher.doFinal(token.getBytes(StandardCharsets.UTF_8)), Base64.NO_WRAP);
        String iv = Base64.encodeToString(cipher.getIV(), Base64.NO_WRAP);
        if (!storage.edit().putString("iv", iv).putString("ciphertext", encrypted).commit())
            throw new java.io.IOException("Не удалось сохранить сессию");
    }

    public String read() throws Exception {
        String text = storage.getString("ciphertext", null);
        if (text == null) return null;
        byte[] iv = Base64.decode(storage.getString("iv", ""), Base64.NO_WRAP);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(128, iv));
        return new String(
                cipher.doFinal(Base64.decode(text, Base64.NO_WRAP)), StandardCharsets.UTF_8);
    }

    public void clear() {
        storage.edit().clear().apply();
    }
}
