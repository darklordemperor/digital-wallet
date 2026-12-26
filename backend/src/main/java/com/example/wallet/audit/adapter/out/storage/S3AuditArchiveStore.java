package com.example.wallet.audit.adapter.out.storage;

import com.example.wallet.audit.application.port.out.AuditArchiveStore;
import java.net.URI;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.ResponseTransformer;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.ObjectLockMode;

/** Any storage with the S3 API: AWS, or a server of our own (docker-compose.archive.yml). */
@Component
@EnableConfigurationProperties(AuditArchiveProperties.class)
class S3AuditArchiveStore implements AuditArchiveStore, DisposableBean {

    private final AuditArchiveProperties properties;
    private S3Client client;

    S3AuditArchiveStore(AuditArchiveProperties properties) {
        this.properties = properties;
    }

    @Override
    public void put(String key, Path file, Instant retainUntil) {
        try {
            // The bucket was created with object lock. Until the date not even our own access key can delete the file.
            client().putObject(
                            request -> request.bucket(properties.bucket())
                                    .key(key)
                                    .contentType("application/gzip")
                                    .objectLockMode(ObjectLockMode.COMPLIANCE)
                                    .objectLockRetainUntilDate(retainUntil),
                            file);
        } catch (SdkException ex) {
            throw new DataAccessResourceFailureException("Object storage did not take " + key, ex);
        }
    }

    @Override
    public boolean get(String key, Path target) {
        try {
            client().getObject(
                            request -> request.bucket(properties.bucket()).key(key),
                            ResponseTransformer.toFile(target));
            return true;
        } catch (NoSuchKeyException ex) {
            return false;
        } catch (SdkException ex) {
            throw new DataAccessResourceFailureException("Object storage did not return " + key, ex);
        }
    }

    /** On first use: most installations archive nothing. */
    private synchronized S3Client client() {
        if (client == null) {
            client = S3Client.builder()
                    .endpointOverride(URI.create(properties.endpoint()))
                    .region(Region.of(properties.region()))
                    .forcePathStyle(true)
                    .credentialsProvider(StaticCredentialsProvider.create(
                            AwsBasicCredentials.create(properties.accessKey(), properties.secretKey())))
                    .httpClientBuilder(UrlConnectionHttpClient.builder()
                            .connectionTimeout(Duration.ofSeconds(3))
                            .socketTimeout(Duration.ofSeconds(30)))
                    .build();
        }
        return client;
    }

    @Override
    public synchronized void destroy() {
        if (client != null) {
            client.close();
        }
    }
}
