package ru.funeralagency.android.util;

import ru.funeralagency.android.model.Models.*;
import ru.funeralagency.android.net.*;

import java.io.IOException;
import java.util.*;

public final class Lookups {
    public final List<Client> clients;
    public final List<Ceremony> types;
    public final List<Tag> tags;
    private final Map<Long, String> names = new HashMap<>();

    public Lookups(FuneralAgencyApi api) throws IOException {
        clients = Http.read(api.clients());
        types = Http.read(api.types());
        tags = Http.read(api.tags());
        for (Client c : clients) names.put(c.id, c.fullName);
    }

    public String client(long id) {
        return names.getOrDefault(id, "Клиент №" + id);
    }
}
