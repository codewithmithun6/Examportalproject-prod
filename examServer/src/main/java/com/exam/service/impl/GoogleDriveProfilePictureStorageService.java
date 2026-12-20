package com.exam.service.impl;

import com.exam.service.ProfilePictureStorageService;
import com.google.api.client.googleapis.javanet.GoogleNetHttpTransport;
import com.google.api.client.http.InputStreamContent;
import com.google.api.client.json.gson.GsonFactory;
import com.google.api.services.drive.Drive;
import com.google.api.services.drive.DriveScopes;
import com.google.api.services.drive.model.File;
import com.google.api.services.drive.model.Permission;
import com.google.auth.http.HttpCredentialsAdapter;
import com.google.auth.oauth2.GoogleCredentials;
import com.google.auth.oauth2.UserCredentials;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@ConditionalOnProperty(name = "exam.profile-picture.storage", havingValue = "google-drive")
public class GoogleDriveProfilePictureStorageService implements ProfilePictureStorageService {
    private static final long MAX_FILE_SIZE = 5 * 1024 * 1024;
    private static final Map<String, String> IMAGE_EXTENSIONS = Map.of(
            "image/jpeg", ".jpg",
            "image/png", ".png",
            "image/gif", ".gif",
            "image/webp", ".webp");
    private static final String FOLDER_NAME = "Exam Portal profile pictures";
    private static final String FOLDER_MIME_TYPE = "application/vnd.google-apps.folder";

    private final String clientId;
    private final String clientSecret;
    private final String refreshToken;
    private volatile String folderId;

    public GoogleDriveProfilePictureStorageService(
            @Value("${google.drive.oauth-client-id:}") String clientId,
            @Value("${google.drive.oauth-client-secret:}") String clientSecret,
            @Value("${google.drive.oauth-refresh-token:}") String refreshToken) {
        if (clientId.isBlank()) {
            throw new IllegalStateException("GOOGLE_OAUTH_CLIENT_ID must be configured");
        }
        if (clientSecret.isBlank()) {
            throw new IllegalStateException("GOOGLE_OAUTH_CLIENT_SECRET must be configured");
        }
        if (refreshToken.isBlank()) {
            throw new IllegalStateException("GOOGLE_OAUTH_REFRESH_TOKEN must be configured");
        }
        this.clientId = clientId;
        this.clientSecret = clientSecret;
        this.refreshToken = refreshToken;
    }

    @Override
    public String store(MultipartFile image) throws IOException {
        if (image == null || image.isEmpty()) {
            throw new IllegalArgumentException("Select a profile picture");
        }
        if (image.getSize() > MAX_FILE_SIZE) {
            throw new IllegalArgumentException("Profile picture must be 5 MB or smaller");
        }

        String extension = IMAGE_EXTENSIONS.get(image.getContentType());
        if (extension == null) {
            throw new IllegalArgumentException("Choose a JPG, PNG, GIF, or WEBP image");
        }

        GoogleCredentials credentials = UserCredentials.newBuilder()
                        .setClientId(clientId)
                        .setClientSecret(clientSecret)
                        .setRefreshToken(refreshToken)
                        .build()
                        .createScoped(Collections.singleton(DriveScopes.DRIVE_FILE));
        Drive drive = createDriveClient(credentials);
        File metadata = new File()
                .setName(UUID.randomUUID() + extension)
                        .setParents(Collections.singletonList(getOrCreateFolderId(drive)));
        File uploaded = drive.files()
                .create(metadata, new InputStreamContent(image.getContentType(), image.getInputStream()))
                .setSupportsAllDrives(true)
                .setFields("id")
                .execute();
        drive.permissions()
                .create(uploaded.getId(), new Permission().setType("anyone").setRole("reader"))
                .setSupportsAllDrives(true)
                .execute();

        return "https://drive.google.com/uc?export=view&id=" + uploaded.getId();
    }

    private synchronized String getOrCreateFolderId(Drive drive) throws IOException {
        if (folderId != null) {
            return folderId;
        }

        String query = "name = '" + FOLDER_NAME + "' and mimeType = '"
                + FOLDER_MIME_TYPE + "' and trashed = false";
        List<File> folders = drive.files().list()
                .setQ(query)
                .setSpaces("drive")
                .setFields("files(id)")
                .setPageSize(1)
                .execute()
                .getFiles();
        if (folders != null && !folders.isEmpty()) {
            folderId = folders.get(0).getId();
            return folderId;
        }

        File folder = drive.files().create(new File()
                        .setName(FOLDER_NAME)
                        .setMimeType(FOLDER_MIME_TYPE))
                .setFields("id")
                .execute();
        folderId = folder.getId();
        return folderId;
    }

    private Drive createDriveClient(GoogleCredentials credentials) throws IOException {
        try {
            return new Drive.Builder(
                    GoogleNetHttpTransport.newTrustedTransport(),
                    GsonFactory.getDefaultInstance(),
                    new HttpCredentialsAdapter(credentials))
                    .setApplicationName("Exam Portal")
                    .build();
        } catch (GeneralSecurityException ex) {
            throw new IOException("Unable to initialize Google Drive connection", ex);
        }
    }
}
