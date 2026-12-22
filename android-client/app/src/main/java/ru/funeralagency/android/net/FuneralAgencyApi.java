package ru.funeralagency.android.net;

import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import okhttp3.ResponseBody;

import retrofit2.Call;
import retrofit2.http.*;

import ru.funeralagency.android.model.Models.*;
import ru.funeralagency.android.model.Models.Tag;

import java.util.List;
import java.util.Map;

public interface FuneralAgencyApi {
    @POST("api/auth/login")
    Call<Tokens> login(@Body Login credentials);

    @POST("api/auth/refresh")
    Call<Tokens> refresh(@Body Map<String, String> token);

    @POST("api/auth/logout")
    Call<Void> logout(@Body Map<String, String> token);

    @GET("api/auth/me")
    Call<User> me();

    @POST("api/auth/change-password")
    Call<Void> password(@Body Map<String, String> passwords);

    @GET("api/analytics/summary")
    Call<Summary> analytics();

    @GET("api/clients")
    Call<List<Client>> clients();

    @GET("api/ceremony-types")
    Call<List<Ceremony>> types();

    @POST("api/ceremony-types")
    Call<Ceremony> createType(@Body Map<String, String> fields);

    @PUT("api/ceremony-types/{id}")
    Call<Ceremony> renameType(@Path("id") long id, @Body Map<String, String> fields);

    @POST("api/ceremony-types/{id}/enable")
    Call<Ceremony> enableType(@Path("id") long id);

    @POST("api/ceremony-types/{id}/disable")
    Call<Ceremony> disableType(@Path("id") long id);

    @GET("api/requests")
    Call<Page<Request>> requests(@QueryMap Map<String, String> filters);

    @GET("api/requests/{uuid}")
    Call<Request> request(@Path("uuid") String uuid);

    @POST("api/requests")
    Call<Request> create(@Body RequestWrite request);

    @PUT("api/requests/{uuid}")
    Call<Request> update(@Path("uuid") String uuid, @Body RequestWrite request);

    @DELETE("api/requests/{uuid}")
    Call<Void> archive(@Path("uuid") String uuid);

    @POST("api/requests/{uuid}/restore")
    Call<Request> restore(@Path("uuid") String uuid);

    @DELETE("api/requests/{uuid}/permanent")
    Call<Void> delete(@Path("uuid") String uuid);

    @GET("api/tags")
    Call<List<Tag>> tags();

    @POST("api/tags")
    Call<Tag> createTag(@Body Map<String, String> name);

    @POST("api/requests/{uuid}/tags/{id}")
    Call<Void> addTag(@Path("uuid") String uuid, @Path("id") long id);

    @DELETE("api/requests/{uuid}/tags/{id}")
    Call<Void> removeTag(@Path("uuid") String uuid, @Path("id") long id);

    @GET("api/requests/{uuid}/notes")
    Call<List<Note>> notes(@Path("uuid") String uuid);

    @POST("api/requests/{uuid}/notes")
    Call<Note> addNote(@Path("uuid") String uuid, @Body Map<String, Object> fields);

    @PUT("api/requests/{uuid}/notes/{note}")
    Call<Note> editNote(
            @Path("uuid") String uuid, @Path("note") String note, @Body Map<String, Object> fields);

    @DELETE("api/requests/{uuid}/notes/{note}")
    Call<Void> deleteNote(@Path("uuid") String uuid, @Path("note") String note);

    @POST("api/requests/bulk")
    Call<BulkResult> bulk(@Body Map<String, Object> command);

    @Multipart
    @POST("api/requests/import/preview")
    Call<Preview> preview(@Part MultipartBody.Part file, @Part("mode") RequestBody mode);

    @Multipart
    @POST("api/requests/import/apply")
    Call<Apply> apply(@Part MultipartBody.Part file, @Part("mode") RequestBody mode);

    @Streaming
    @GET("api/requests/export/csv")
    Call<ResponseBody> export(@QueryMap Map<String, String> filters);

    @GET("api/admin/users")
    Call<Page<User>> users(@Query("page") int page, @Query("size") int size);

    @POST("api/admin/users")
    Call<User> createUser(@Body Map<String, Object> fields);

    @PUT("api/admin/users/{uuid}/roles")
    Call<User> roles(@Path("uuid") String uuid, @Body Map<String, Object> fields);

    @POST("api/admin/users/{uuid}/enable")
    Call<User> enableUser(@Path("uuid") String uuid);

    @POST("api/admin/users/{uuid}/disable")
    Call<User> disableUser(@Path("uuid") String uuid);

    @POST("api/admin/users/{uuid}/reset-password")
    Call<User> reset(@Path("uuid") String uuid, @Body Map<String, String> fields);

    @GET("api/admin/audit")
    Call<Page<Event>> audit(
            @Query("search") String search, @Query("page") int page, @Query("size") int size);
}
