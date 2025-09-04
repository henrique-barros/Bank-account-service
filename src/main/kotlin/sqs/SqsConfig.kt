package org.example.sqs

import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider
import software.amazon.awssdk.regions.Region
import software.amazon.awssdk.services.sqs.SqsClient
import java.net.URI

@Configuration
class SqsConfig(
    @Value("\${app.sqs.endpoint}") private val endpoint: String,
    @Value("\${app.sqs.region}") private val region: String,
    @Value("\${app.sqs.accessKey}") private val accessKey: String,
    @Value("\${app.sqs.secretKey}") private val secretKey: String
) {

    @Bean
    fun sqsClient(): SqsClient =
        SqsClient.builder()
            .region(Region.of(region))
            .endpointOverride(URI.create(endpoint))
            .credentialsProvider(
                StaticCredentialsProvider.create(AwsBasicCredentials.create(accessKey, secretKey))
            )
            .build()
}