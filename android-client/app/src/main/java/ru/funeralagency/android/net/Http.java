package ru.funeralagency.android.net;

import com.google.gson.Gson;

import okhttp3.ResponseBody;

import retrofit2.Call;
import retrofit2.Response;

import java.io.IOException;
import java.net.SocketTimeoutException;

public final class Http {
    private Http() {}

    public static class Failure extends IOException {
        public final int code;

        Failure(int code, String text) {
            super(text);
            this.code = code;
        }
    }

    private static class ErrorBody {
        String message, correlationId;
    }

    public static <T> T read(Call<T> call) throws IOException {
        Response<T> response;
        try {
            response = execute(call);
        } catch (SocketTimeoutException ex) {
            throw new IOException("Истекло время ожидания ответа");
        } catch (IOException ex) {
            throw new IOException("Нет связи с сервером. Проверьте сеть и адрес API");
        }
        if (response.isSuccessful()) return response.body();
        int code = response.code();
        String message =
                switch (code) {
                    case 400 -> "Проверьте введённые данные";
                    case 401 -> "Неверные учётные данные или сессия истекла";
                    case 403 -> "Недостаточно прав";
                    case 404 -> "Запись не найдена";
                    case 409 -> "Конфликт данных";
                    default -> "Ошибка сервера (HTTP " + code + ")";
                };
        String id = response.headers().get("X-Correlation-Id");
        try (ResponseBody body = response.errorBody()) {
            if (body != null) {
                ErrorBody error = new Gson().fromJson(body.charStream(), ErrorBody.class);
                if (error != null) {
                    if (code < 500 && error.message != null) message = error.message;
                    if (error.correlationId != null) id = error.correlationId;
                }
            }
        } catch (RuntimeException ignored) {
            // Прокси может вернуть обычную HTML-страницу.
        }
        throw new Failure(code, message + (id == null ? "" : "\nКод запроса: " + id));
    }

    private static <T> Response<T> execute(Call<T> call) throws IOException {
        try {
            return call.execute();
        } catch (SocketTimeoutException exception) {
            throw exception;
        } catch (IOException exception) {
            // После долгого выбора файла соединение могло закрыться. GET безопасно повторить.
            if (!call.request().method().equals("GET")) {
                throw exception;
            }
            return call.clone().execute();
        }
    }
}
