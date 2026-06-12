package com.climbe.api.config;

import com.climbe.api.service.external.GoogleSheetsClient;
import com.climbe.api.service.external.GoogleSheetsClientImpl;
import com.climbe.api.service.external.NoopGoogleSheetsClient;
import com.google.api.client.googleapis.javanet.GoogleNetHttpTransport;
import com.google.api.client.http.HttpRequestInitializer;
import com.google.api.client.http.HttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import com.google.api.services.drive.Drive;
import com.google.api.services.drive.DriveScopes;
import com.google.auth.http.HttpCredentialsAdapter;
import com.google.auth.oauth2.GoogleCredentials;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.FileInputStream;
import java.io.IOException;
import java.security.GeneralSecurityException;
import java.util.List;

@Configuration
public class GoogleSheetsConfig {

    @Value("${climbe.google.credentials-path:}")
    private String credentialsPath;

    @Value("${climbe.google.application-name:Climbe API}")
    private String applicationName;

    @Value("${climbe.google.copy-folder-id:}")
    private String copyFolderId;

    @Bean
    public GoogleSheetsClient googleSheetsClient() {
        if (credentialsPath == null || credentialsPath.isBlank()) {
            return new NoopGoogleSheetsClient();
        }
        try {
            GoogleCredentials credentials;
            try (FileInputStream in = new FileInputStream(credentialsPath)) {
                credentials = GoogleCredentials.fromStream(in)
                    .createScoped(List.of(DriveScopes.DRIVE_FILE));
            }
            HttpTransport transport = GoogleNetHttpTransport.newTrustedTransport();
            HttpRequestInitializer requestInitializer = new HttpCredentialsAdapter(credentials);
            Drive drive = new Drive.Builder(transport, GsonFactory.getDefaultInstance(), requestInitializer)
                .setApplicationName(applicationName)
                .build();
            return new GoogleSheetsClientImpl(drive, copyFolderId);
        } catch (IOException | GeneralSecurityException e) {
            return new NoopGoogleSheetsClient();
        }
    }
}
