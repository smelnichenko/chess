package io.schnappy.chess.kafka;

import io.schnappy.chess.ChessGameDto;
import org.apache.kafka.common.serialization.Serializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.core.io.ClassPathResource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.Objects;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The event as the live pages get it: Centrifugo passes the Kafka record's bytes on unchanged. Its times are text, as the
 * REST API writes them - as a number of seconds (Kafka's mapper's way) a page would show the year 1970.
 */
class EventEnvelopeJsonTest {

    private static final Instant AT = Instant.parse("2026-12-11T18:30:00.123456789Z");

    @Test
    void timesAreTextAsTheRestApiWritesThem() throws Exception {
        var payload = ChessGameDto.builder().gameUuid("g-1").updatedAt(AT).build();
        var envelope = EventEnvelope.of("move.made", "game:g-1", "someone", payload);

        JsonNode sent = asKafkaGetsIt(envelope);

        assertThat(sent.get("type").stringValue()).isEqualTo("move.made");
        assertThat(sent.get("ts").stringValue()).isEqualTo(envelope.ts().toString());
        assertThat(sent.get("payload").get("gameUuid").stringValue()).isEqualTo("g-1");
        assertThat(sent.get("payload").get("updatedAt").stringValue()).isEqualTo(AT.toString());
    }

    /** Through the serializer application.yml names, as Kafka's producer makes it. */
    private static JsonNode asKafkaGetsIt(EventEnvelope envelope) throws ReflectiveOperationException {
        var yaml = new YamlPropertiesFactoryBean();
        yaml.setResources(new ClassPathResource("application.yml"));
        String named = Objects.requireNonNull(yaml.getObject()).getProperty("spring.kafka.producer.value-serializer");
        @SuppressWarnings("unchecked")
        var serializer = (Serializer<Object>) Class.forName(named).getDeclaredConstructor().newInstance();
        try (serializer) {
            return JsonMapper.shared().readTree(serializer.serialize(EventEnvelopeProducer.TOPIC, envelope));
        }
    }
}
