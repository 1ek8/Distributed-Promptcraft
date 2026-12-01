package com.promptcraft.common.config;

import com.promptcraft.common.kafka.KafkaTopics;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.context.annotation.Bean;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaAdmin;

/**
 * Creates the saga topics at startup, next to the constants that name them.
 * <p>
 * Doing this once in the shared library keeps both services on the same topic
 * names and partition counts. Services that do not have spring-kafka on the
 * classpath (account, gateway) skip this configuration entirely.
 * <p>
 * Partitions and replication factor are properties because local development
 * runs one broker (replication 1) while a cluster needs three.
 */
@AutoConfiguration
@ConditionalOnClass(KafkaAdmin.class)
public class SharedKafkaAutoConfiguration {

    @Bean
    NewTopic fileStorageRequestsTopic(
            @Value("${app.kafka.topic-partitions:3}") int partitions,
            @Value("${app.kafka.topic-replication-factor:1}") short replicationFactor) {
        return TopicBuilder.name(KafkaTopics.FILE_STORAGE_REQUESTS)
                .partitions(partitions)
                .replicas(replicationFactor)
                .build();
    }

    @Bean
    NewTopic fileStoreResponsesTopic(
            @Value("${app.kafka.topic-partitions:3}") int partitions,
            @Value("${app.kafka.topic-replication-factor:1}") short replicationFactor) {
        return TopicBuilder.name(KafkaTopics.FILE_STORE_RESPONSES)
                .partitions(partitions)
                .replicas(replicationFactor)
                .build();
    }
}
