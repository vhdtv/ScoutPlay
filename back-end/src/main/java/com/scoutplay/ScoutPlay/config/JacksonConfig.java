package com.scoutplay.ScoutPlay.config;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.databind.ser.std.StdSerializer;
import org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/**
 * Datas da API saem com fuso (ISO-8601 com offset), ex.: "2026-12-20T10:15:30.123-03:00".
 *
 * As entidades guardam {@link LocalDateTime} gerado por {@code LocalDateTime.now()}, ou seja,
 * no fuso da JVM. Sem o offset no JSON o navegador não sabe de qual fuso é o horário.
 * Aqui só a saída muda: o tipo dos campos e o nome deles continuam os mesmos.
 */
@Configuration
public class JacksonConfig {

    @Bean
    Jackson2ObjectMapperBuilderCustomizer datasComFuso() {
        return builder -> builder.serializerByType(LocalDateTime.class, new LocalDateTimeComFusoSerializer());
    }

    /** Escreve o LocalDateTime como OffsetDateTime no fuso da JVM (o mesmo usado para gerar a data). */
    static class LocalDateTimeComFusoSerializer extends StdSerializer<LocalDateTime> {

        LocalDateTimeComFusoSerializer() {
            super(LocalDateTime.class);
        }

        @Override
        public void serialize(LocalDateTime valor, JsonGenerator gen, SerializerProvider provider)
                throws IOException {
            gen.writeString(valor.atZone(ZoneId.systemDefault())
                .toOffsetDateTime()
                .format(DateTimeFormatter.ISO_OFFSET_DATE_TIME));
        }
    }
}
