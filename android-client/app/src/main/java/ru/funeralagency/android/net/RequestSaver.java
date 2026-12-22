package ru.funeralagency.android.net;

import ru.funeralagency.android.model.Models.Request;
import ru.funeralagency.android.model.Models.RequestWrite;
import ru.funeralagency.android.model.Models.Tag;

import java.io.IOException;
import java.util.HashSet;
import java.util.Set;

/** Один экземпляр хранит результат сохранения одной открытой формы. */
public final class RequestSaver {
    private final FuneralAgencyApi api;
    private String savedUuid;
    private String savedRequestCode;

    public RequestSaver(FuneralAgencyApi api) {
        this.api = api;
    }

    public boolean hasSavedRequest() {
        return savedUuid != null;
    }

    public String getSavedUuid() {
        return savedUuid;
    }

    public String getSavedRequestCode() {
        return savedRequestCode;
    }

    public Request save(String uuid, RequestWrite fields, Set<Long> selectedTags)
            throws IOException {
        if (!hasSavedRequest()) {
            Request saved;
            if (uuid == null) {
                saved = Http.read(api.create(fields));
            } else {
                saved = Http.read(api.update(uuid, fields));
            }
            savedUuid = saved.uuid;
            savedRequestCode = saved.requestCode;
        }

        // Ответ на привязку тега мог потеряться после записи. Повтор сверяет связи с сервером.
        Request current = Http.read(api.request(savedUuid));
        Set<Long> attachedTags = new HashSet<>();
        for (Tag tag : current.tags) {
            attachedTags.add(tag.id);
        }
        for (Long tagId : attachedTags) {
            if (!selectedTags.contains(tagId)) {
                Http.read(api.removeTag(savedUuid, tagId));
            }
        }
        for (Long tagId : selectedTags) {
            if (!attachedTags.contains(tagId)) {
                Http.read(api.addTag(savedUuid, tagId));
            }
        }
        return Http.read(api.request(savedUuid));
    }
}
