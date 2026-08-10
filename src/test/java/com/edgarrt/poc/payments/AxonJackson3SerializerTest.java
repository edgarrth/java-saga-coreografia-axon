package com.edgarrt.poc.payments;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.assertNotNull;

class AxonJackson3SerializerTest {

    @Test
    void jackson3SerializerAndObjectMapperAreAvailable() throws Exception {
        Class.forName("tools.jackson.databind.ObjectMapper");

        Class<?> serializerClass =
                Class.forName("org.axonframework.serialization.json.Jackson3Serializer");
        Method factory = serializerClass.getMethod("defaultSerializer");

        assertNotNull(factory.invoke(null));
    }
}
