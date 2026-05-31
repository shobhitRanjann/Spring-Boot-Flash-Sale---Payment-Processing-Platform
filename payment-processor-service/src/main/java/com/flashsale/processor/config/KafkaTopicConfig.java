package com.flashsale.processor.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class KafkaTopicConfig {

    @Value("${kafka.topics.payment-requested}")
    private String paymentRequestedTopic;

    @Value("${kafka.topics.payment-requested-retry}")
    private String paymentRequestedRetryTopic;

    @Value("${kafka.topics.payment-requested-dlq}")
    private String paymentRequestedDlqTopic;

    @Value("${kafka.topics.payment-success}")
    private String paymentSuccessTopic;

    @Value("${kafka.topics.payment-failed}")
    private String paymentFailedTopic;

    @Bean
    public NewTopic paymentRequested() {
        return TopicBuilder.name(paymentRequestedTopic).partitions(3).replicas(1).build();
    }

    @Bean
    public NewTopic paymentRequestedRetry() {
        return TopicBuilder.name(paymentRequestedRetryTopic).partitions(3).replicas(1).build();
    }

    @Bean
    public NewTopic paymentRequestedDlq() {
        return TopicBuilder.name(paymentRequestedDlqTopic).partitions(1).replicas(1).build();
    }

    @Bean
    public NewTopic paymentSuccess() {
        return TopicBuilder.name(paymentSuccessTopic).partitions(3).replicas(1).build();
    }

    @Bean
    public NewTopic paymentFailed() {
        return TopicBuilder.name(paymentFailedTopic).partitions(3).replicas(1).build();
    }
}

