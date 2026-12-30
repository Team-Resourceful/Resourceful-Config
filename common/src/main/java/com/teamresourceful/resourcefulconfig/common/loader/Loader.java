package com.teamresourceful.resourcefulconfig.common.loader;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.teamresourceful.resourcefulconfig.api.types.ResourcefulConfig;
import com.teamresourceful.resourcefulconfig.api.types.ResourcefulConfigElement;
import com.teamresourceful.resourcefulconfig.api.types.elements.ResourcefulConfigEntryElement;
import com.teamresourceful.resourcefulconfig.api.types.entries.ResourcefulConfigEntry;
import com.teamresourceful.resourcefulconfig.api.types.entries.ResourcefulConfigListEntry;
import com.teamresourceful.resourcefulconfig.api.types.entries.ResourcefulConfigObjectEntry;
import com.teamresourceful.resourcefulconfig.api.types.entries.ResourcefulConfigUnionListEntry;
import com.teamresourceful.resourcefulconfig.api.types.entries.ResourcefulConfigValueEntry;
import com.teamresourceful.resourcefulconfig.api.types.entries.SerializableObject;
import com.teamresourceful.resourcefulconfig.api.types.options.EntryType;
import com.teamresourceful.resourcefulconfig.common.config.ParsingUtils;
import com.teamresourceful.resourcefulconfig.common.utils.ModUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.BiConsumer;

public class Loader {

    public static void loadConfig(ResourcefulConfig config, JsonObject json) {
        forEach(config.elements(), (id, entry) -> {
            JsonElement data = json.get(id);
            if (data == null) return;
            load(entry, id, data);
        });

        config.categories().forEach((id, category) -> {
            JsonElement data = json.get(id);
            if (!(data instanceof JsonObject object)) return;
            loadConfig(category, object);
        });
    }

    private static void load(ResourcefulConfigEntry entry, String context, JsonElement data) {
        if (entry instanceof ResourcefulConfigListEntry listEntry) {
            if (!(data instanceof JsonArray array)) return;
            listEntry.clear();
            if (listEntry instanceof ResourcefulConfigUnionListEntry unionEntry) {
                for (JsonElement element : array) {
                    if (!(element instanceof JsonObject wrapper) || wrapper.size() != 1) {
                        ModUtils.log("Invalid union list element for " + context);
                        continue;
                    }
                    var pair = wrapper.entrySet().iterator().next();
                    String variantId = pair.getKey();
                    if (!unionEntry.variants().containsKey(variantId)) {
                        ModUtils.log("Unknown union variant '" + variantId + "' for " + context);
                        continue;
                    }
                    unionEntry.add(variantId);
                    ResourcefulConfigEntry itemEntry = unionEntry.get(-1);
                    load(itemEntry, context + "." + variantId, pair.getValue());
                }
            } else {
                for (JsonElement element : array) {
                    listEntry.add();
                    ResourcefulConfigEntry itemEntry = listEntry.get(-1);
                    load(itemEntry, context, element);
                }
            }
        } else if (entry instanceof ResourcefulConfigObjectEntry objectEntry) {
            if (objectEntry.instance() instanceof SerializableObject serializable) {
                serializable.load(data);
            } else if (data instanceof JsonObject object) {
                loadObject(objectEntry, object);
            }
        } else if (entry instanceof ResourcefulConfigValueEntry value) {
            if (!setValue(data, context, value)) {
                ModUtils.log("Failed to set value for " + context);
            }
        }
    }

    private static void loadObject(ResourcefulConfigObjectEntry object, JsonObject json) {
        forEach(object.elements(), (id, entry) -> {
            if (entry instanceof ResourcefulConfigValueEntry value) {
                JsonElement data = json.get(id);
                if (data == null || data instanceof JsonObject) return;
                if (!setValue(data, id, value)) {
                    ModUtils.log("Failed to set value for " + id);
                }
            }
        });
    }

    private static Object convert(JsonElement element, String context, ResourcefulConfigValueEntry entry) {
        if (element instanceof JsonArray array) {
            List<Object> list = new ArrayList<>();
            array.forEach(e -> list.add(convert(e, context, entry)));
            list.removeIf(Objects::isNull);
            return list;
        } else if (element instanceof JsonPrimitive primitive) {
            if (primitive.isBoolean()) {
                return primitive.getAsBoolean();
            } else if (primitive.isNumber()) {
                Number number = primitive.getAsNumber();
                return switch (entry.type()) {
                    case BYTE -> number.byteValue();
                    case SHORT -> number.shortValue();
                    case INTEGER -> number.intValue();
                    case LONG -> number.longValue();
                    case FLOAT -> number.floatValue();
                    case DOUBLE -> number.doubleValue();
                    default -> number;
                };
            } else if (primitive.isString()) {
                if (entry.type() == EntryType.ENUM) {
                    Enum<?> value = ParsingUtils.parseEnum(entry.objectType(), primitive.getAsString());
                    if (value != null) {
                        return value;
                    }
                    ModUtils.log("Failed to parse enum value for " + context);
                }
                return primitive.getAsString();
            }
        }
        return null;
    }

    private static boolean setValue(JsonElement json, String context, ResourcefulConfigValueEntry data) {
        Object o = convert(json, context, data);
        if (o instanceof List<?> list) return data.setArray(list.toArray());
        else if (o instanceof String string) return data.setString(string);
        else if (o instanceof Boolean booleanValue) return data.setBoolean(booleanValue);
        else if (o instanceof Short shortValue) return data.setShort(shortValue);
        else if (o instanceof Byte byteValue) return data.setByte(byteValue);
        else if (o instanceof Float floatValue) return data.setFloat(floatValue);
        else if (o instanceof Integer integerValue) return data.setInt(integerValue);
        else if (o instanceof Long longValue) return data.setLong(longValue);
        else if (o instanceof Double doubleValue) return data.setDouble(doubleValue);
        else if (o instanceof Enum<?> enumValue) return data.setEnum(enumValue);
        return true;
    }

    private static void forEach(List<ResourcefulConfigElement> elements, BiConsumer<String, ResourcefulConfigEntry> consumer) {
        for (ResourcefulConfigElement element : elements) {
            if (element instanceof ResourcefulConfigEntryElement entry) {
                consumer.accept(entry.id(), entry.entry());
            }
        }
    }
}