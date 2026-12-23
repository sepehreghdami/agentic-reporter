package com.agenticreporter.agent;

import org.springframework.ai.util.json.schema.JsonSchemaGenerator;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import java.util.Locale;

/** Describes the input of a tool for the model. The names get underscores, because the views and the SQL use them too. */
final class ToolSchema {

    private static final JsonMapper JSON = new JsonMapper();

    private ToolSchema() {
    }

    static String of(Class<? extends ToolInput> input) {
        return JSON.writeValueAsString(withUnderscores(JSON.readTree(JsonSchemaGenerator.generateForType(input))));
    }

    private static JsonNode withUnderscores(JsonNode schema) {
        if (schema instanceof ObjectNode object) {
            if (object.get("properties") instanceof ObjectNode properties) {
                ObjectNode renamed = JSON.createObjectNode();
                properties.properties().forEach(property -> renamed.set(underscored(property.getKey()), withUnderscores(property.getValue())));
                object.set("properties", renamed);
            }
            if (object.get("required") instanceof ArrayNode required) {
                ArrayNode renamed = JSON.createArrayNode();
                required.forEach(name -> renamed.add(underscored(name.asString())));
                object.set("required", renamed);
            }
            if (object.get("items") instanceof ObjectNode items) {
                withUnderscores(items);
            }
        }
        return schema;
    }

    private static String underscored(String name) {
        return name.replaceAll("([A-Z])", "_$1").toLowerCase(Locale.ROOT);
    }
}
