package com.example.paymentService.Payment.service;

import com.example.paymentService.Payment.DTO.enums.KafkaTopics;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.concurrent.Future;
import java.util.logging.Level;
import java.util.logging.Logger;

@Service
public class KafkaProducerService {

    @Autowired
    private KafkaProducer<String, String> kafkaProducer;

    private final Logger logger = Logger.getLogger(KafkaProducerService.class.getName());

    public void Publish(String payload, KafkaTopics topic, String key) {

        ProducerRecord<String, String> record =
                new ProducerRecord<>(topic.getKafkaTopicName(), key, payload);

        kafkaProducer.send(record, (metadata, exception) -> {

            if (exception != null) {
                logger.log(Level.SEVERE,
                        "Error sending record to topic: " + topic.getKafkaTopicName(),
                        exception);
                return;
            }

            logger.info("Successfully published event: topic=%s, key=%s, offset=%d"
                    .formatted(
                            metadata.topic(),
                            key,
                            metadata.offset()
                    ));
        });
    }
}
