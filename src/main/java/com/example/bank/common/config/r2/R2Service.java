package com.example.bank.common.config.r2;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.io.InputStream;
import java.util.UUID;
    @Service
    @RequiredArgsConstructor
    @Slf4j
    public class R2Service {

        private final S3Client s3Client;

        @Value("${r2.bucket}")
        private String bucket;

        @Value("${r2.public-url}")
        private String publicUrl;

        public String upload(MultipartFile file, String orderNo) {

            // From the checked content type, never from the user's file name.
            String extension = "image/png".equals(file.getContentType()) ? "png" : "jpg";

            String key =
                    "deposit-proof/" +
                            orderNo +
                            "/" +
                            UUID.randomUUID() +
                            "." +
                            extension;

            try (InputStream is = file.getInputStream()) {

                PutObjectRequest request = PutObjectRequest.builder()
                        .bucket(bucket)
                        .key(key)
                        .contentType(file.getContentType())
                        .build();

                s3Client.putObject(
                        request,
                        RequestBody.fromInputStream(is, file.getSize())
                );

            } catch (IOException e) {
                throw new RuntimeException("R2 upload failed", e);
            }

            return publicUrl + "/" + key;
        }

        /** Deletes a file uploaded by upload(); failures are only logged. */
        public void deleteQuietly(String url) {
            String prefix = publicUrl + "/";
            if (url == null || !url.startsWith(prefix)) {
                return;
            }
            String key = url.substring(prefix.length());
            try {
                s3Client.deleteObject(DeleteObjectRequest.builder().bucket(bucket).key(key).build());
            } catch (Exception e) {
                log.warn("R2 delete failed key={}", key, e);
            }
        }
    }
