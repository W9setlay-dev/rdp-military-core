package com.rdp.militarycore.config;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;

import java.io.IOException;
import java.io.StringReader;
import java.math.BigDecimal;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Reads validated JSON tokens before Gson's tree model can discard duplicate keys. */
public final class StrictJson {
    public static final int MAX_BYTES = 1024 * 1024;

    private StrictJson() { }

    public static byte[] readBytes(Path path) throws IOException {
        if (Files.size(path) > MAX_BYTES) {
            throw new IOException("JSON exceeds " + MAX_BYTES + " bytes: " + path);
        }
        return Files.readAllBytes(path);
    }

    public static JsonObject parseObject(byte[] bytes, String source) throws IOException {
        if (bytes.length > MAX_BYTES) {
            throw new IOException("JSON exceeds " + MAX_BYTES + " bytes: " + source);
        }
        try {
            String text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
            try (JsonReader reader = new JsonReader(new StringReader(text))) {
                reader.setLenient(false);
                JsonElement root = read(reader, 0);
                if (!root.isJsonObject() || reader.peek() != JsonToken.END_DOCUMENT) {
                    throw new IOException("Expected exactly one JSON object");
                }
                return root.getAsJsonObject();
            }
        } catch (IOException | IllegalArgumentException | IllegalStateException error) {
            throw new IOException(source + ": " + error.getMessage(), error);
        }
    }

    private static JsonElement read(JsonReader reader, int depth) throws IOException {
        if (depth > 48) {
            throw new IOException("JSON nesting exceeds limit");
        }
        switch (reader.peek()) {
            case BEGIN_OBJECT:
                JsonObject object = new JsonObject();
                reader.beginObject();
                while (reader.hasNext()) {
                    String name = reader.nextName();
                    if (object.has(name)) {
                        throw new IOException("Duplicate JSON key " + reader.getPath());
                    }
                    object.add(name, read(reader, depth + 1));
                }
                reader.endObject();
                return object;
            case BEGIN_ARRAY:
                JsonArray array = new JsonArray();
                reader.beginArray();
                while (reader.hasNext()) {
                    array.add(read(reader, depth + 1));
                }
                reader.endArray();
                return array;
            case STRING:
                return new JsonPrimitive(reader.nextString());
            case NUMBER:
                String number = reader.nextString();
                if (number.length() > 128) {
                    throw new IOException("Number exceeds limit at " + reader.getPath());
                }
                return new JsonPrimitive(new BigDecimal(number));
            case BOOLEAN:
                return new JsonPrimitive(reader.nextBoolean());
            case NULL:
                reader.nextNull();
                return JsonNull.INSTANCE;
            default:
                throw new IOException("Unexpected JSON token at " + reader.getPath());
        }
    }
}
