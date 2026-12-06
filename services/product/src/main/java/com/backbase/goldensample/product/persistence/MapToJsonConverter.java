package com.backbase.goldensample.product.persistence;

import static org.springframework.util.CollectionUtils.isEmpty;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.io.IOException;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.util.StringUtils;

@Slf4j
@Converter
public class MapToJsonConverter implements AttributeConverter<Map<String, String>, String> {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private static final TypeReference<Map<String, String>> MAP_OF_STRINGS_TYPE_REFERENCE =
        new TypeReference<>() {
        };

    @Override
    public String convertToDatabaseColumn(Map<String, String> attribute) {
        if (isEmpty(attribute)) {
            return null;
        }
        try {
            return OBJECT_MAPPER.writeValueAsString(attribute);
        } catch (JsonProcessingException e) {
            log.error("Failed to serialize additions map to JSON", e);
            throw new IllegalArgumentException("Failed to serialize additions map to JSON", e);
        }
    }

    @Override
    public Map<String, String> convertToEntityAttribute(String dbData) {
        if (!StringUtils.hasText(dbData)) {
            return null;
        }
        try {
            return OBJECT_MAPPER.readValue(dbData, MAP_OF_STRINGS_TYPE_REFERENCE);
        } catch (IOException ex) {
            log.error("Failed to deserialize additions JSON from database", ex);
            throw new IllegalStateException("Failed to deserialize additions JSON from database", ex);
        }
    }
}
