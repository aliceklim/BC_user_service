package school.faang.user_service.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;
import school.faang.user_service.messaging.notification.BackgroundKafkaTemplate;

@Configuration
public class KafkaConfig {

    @Bean
    @SuppressWarnings("unchecked")
    KafkaTemplate<String, Object> kafkaTemplate(ProducerFactory<?, ?> producerFactory) {
        return new BackgroundKafkaTemplate((ProducerFactory<String, Object>) producerFactory);
    }
}
