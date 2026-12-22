package ru.funeralagency.android.util;

import android.content.ContentResolver;
import android.net.Uri;

import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;

import java.io.*;

public final class CsvFile {
    private final byte[] bytes;

    private CsvFile(byte[] bytes) {
        this.bytes = bytes;
    }

    public static CsvFile read(ContentResolver resolver, Uri uri) throws IOException {
        try (InputStream in = resolver.openInputStream(uri);
                ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            if (in == null) throw new IOException("Не удалось открыть CSV");
            byte[] buffer = new byte[8192];
            int count;
            while ((count = in.read(buffer)) != -1) {
                if (output.size() + count > 1048576)
                    throw new IOException("CSV превышает лимит загрузки сервера (1 МиБ)");
                output.write(buffer, 0, count);
            }
            return new CsvFile(output.toByteArray());
        }
    }

    public MultipartBody.Part part() {
        return MultipartBody.Part.createFormData(
                "file", "requests.csv", RequestBody.create(bytes, MediaType.get("text/csv")));
    }

    public static RequestBody mode(String mode) {
        return RequestBody.create(mode, MediaType.get("text/plain"));
    }
}
