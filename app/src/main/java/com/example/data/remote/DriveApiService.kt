package com.example.data.remote

import com.squareup.moshi.JsonClass
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Streaming

@JsonClass(generateAdapter = true)
data class DriveFileDto(
    val id: String,
    val name: String,
    val mimeType: String? = null,
    val size: String? = null,
    val modifiedTime: String? = null,
    val trashed: Boolean? = false,
    val parents: List<String>? = null,
    val appProperties: Map<String, String>? = null
)

@JsonClass(generateAdapter = true)
data class DriveFileListResponse(
    val files: List<DriveFileDto> = emptyList(),
    val nextPageToken: String? = null
)

@JsonClass(generateAdapter = true)
data class DriveFolderCreateRequest(
    val name: String,
    val mimeType: String = "application/vnd.google-apps.folder"
)

@JsonClass(generateAdapter = true)
data class DriveMetadataPatchRequest(
    val name: String? = null,
    val trashed: Boolean? = null,
    val appProperties: Map<String, String>? = null
)

@JsonClass(generateAdapter = true)
data class DriveRevisionDto(
    val id: String,
    val modifiedTime: String? = null,
    val size: String? = null,
    val originalFilename: String? = null
)

@JsonClass(generateAdapter = true)
data class DriveRevisionListResponse(
    val revisions: List<DriveRevisionDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class DrivePermissionDto(
    val id: String,
    val type: String? = null,
    val role: String? = null,
    val emailAddress: String? = null,
    val displayName: String? = null
)

@JsonClass(generateAdapter = true)
data class DrivePermissionListResponse(
    val permissions: List<DrivePermissionDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class DriveCreatePermissionRequest(
    val type: String = "user",
    val role: String = "reader",
    val emailAddress: String
)

interface DriveApiService {
    @GET("drive/v3/files")
    suspend fun listFiles(
        @Query("q") query: String,
        @Query("spaces") spaces: String = "drive",
        @Query("fields") fields: String = "files(id,name,mimeType,size,modifiedTime,trashed,parents,appProperties),nextPageToken",
        @Query("pageSize") pageSize: Int = 100,
        @Query("pageToken") pageToken: String? = null
    ): Response<DriveFileListResponse>

    @POST("drive/v3/files")
    suspend fun createFolder(
        @Body body: DriveFolderCreateRequest,
        @Query("fields") fields: String = "id,name,mimeType,modifiedTime"
    ): Response<DriveFileDto>

    @Multipart
    @POST("upload/drive/v3/files?uploadType=multipart&fields=id,name,mimeType,size,modifiedTime,trashed,appProperties")
    suspend fun uploadMultipart(
        @Part("metadata") metadata: RequestBody,
        @Part file: MultipartBody.Part
    ): Response<DriveFileDto>

    @Multipart
    @PATCH("upload/drive/v3/files/{fileId}?uploadType=multipart&fields=id,name,mimeType,size,modifiedTime,trashed,appProperties")
    suspend fun updateMultipart(
        @Path("fileId") fileId: String,
        @Part("metadata") metadata: RequestBody,
        @Part file: MultipartBody.Part
    ): Response<DriveFileDto>

    @PATCH("drive/v3/files/{fileId}?fields=id,name,mimeType,size,modifiedTime,trashed,appProperties")
    suspend fun patchMetadata(
        @Path("fileId") fileId: String,
        @Body body: DriveMetadataPatchRequest
    ): Response<DriveFileDto>

    @GET("drive/v3/files/{fileId}")
    suspend fun getFileMetadata(
        @Path("fileId") fileId: String,
        @Query("fields") fields: String = "id,name,mimeType,size,modifiedTime,trashed,appProperties"
    ): Response<DriveFileDto>

    @Streaming
    @GET("drive/v3/files/{fileId}?alt=media")
    suspend fun downloadFile(
        @Path("fileId") fileId: String
    ): Response<ResponseBody>

    @GET("drive/v3/files/{fileId}/revisions")
    suspend fun listRevisions(
        @Path("fileId") fileId: String,
        @Query("fields") fields: String = "revisions(id,modifiedTime,size,originalFilename)"
    ): Response<DriveRevisionListResponse>

    @DELETE("drive/v3/files/{fileId}")
    suspend fun deleteFile(
        @Path("fileId") fileId: String
    ): Response<Unit>

    @GET("drive/v3/files/{fileId}/permissions")
    suspend fun listPermissions(
        @Path("fileId") fileId: String,
        @Query("fields") fields: String = "permissions(id,type,role,emailAddress,displayName)"
    ): Response<DrivePermissionListResponse>

    @POST("drive/v3/files/{fileId}/permissions")
    suspend fun createPermission(
        @Path("fileId") fileId: String,
        @Body body: DriveCreatePermissionRequest,
        @Query("sendNotificationEmail") sendNotificationEmail: Boolean = true,
        @Query("emailMessage") emailMessage: String? = null,
        @Query("fields") fields: String = "id,type,role,emailAddress,displayName"
    ): Response<DrivePermissionDto>

    @DELETE("drive/v3/files/{fileId}/permissions/{permissionId}")
    suspend fun deletePermission(
        @Path("fileId") fileId: String,
        @Path("permissionId") permissionId: String
    ): Response<Unit>
}
