package com.teamresourceful.resourcefulconfig.common.loader.entries;

import com.teamresourceful.resourcefulconfig.api.annotations.ConfigEntry;
import com.teamresourceful.resourcefulconfig.api.types.entries.ResourcefulConfigEntry;
import com.teamresourceful.resourcefulconfig.api.types.entries.ResourcefulConfigUnionListEntry;
import com.teamresourceful.resourcefulconfig.api.types.info.ListEntryInfoProvider;
import com.teamresourceful.resourcefulconfig.api.types.options.EntryData;
import com.teamresourceful.resourcefulconfig.api.types.options.EntryType;
import com.teamresourceful.resourcefulconfig.api.types.options.TranslatableValue;
import com.teamresourceful.resourcefulconfig.common.loader.JavaConfigParser;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public record ParsedListUnionEntry(
        EntryType type,
        Field field,
        Class<?> objectType,
        List<Object> list,
        List<Object> defaultList,
        EntryData options,
        Map<String, TranslatableValue> variants,
        List<ParsedUnionVariant> parsedVariants
) implements ResourcefulConfigUnionListEntry {

    @SuppressWarnings("unchecked")
    public ParsedListUnionEntry(Field field, Class<?> objectType, List<?> list, List<ParsedUnionVariant> parsedVariants) {
        this(
                EntryType.LIST,
                field,
                objectType,
                (List<Object>) list,
                snapshot(parsedVariants, (List<Object>) list),
                EntryData.of(field, field.getType()),
                toVariantMap(parsedVariants),
                List.copyOf(parsedVariants)
        );
    }

    @Override
    public @Nullable String variant(int index) {
        if (list.isEmpty()) return null;
        ParsedUnionVariant resolved = resolveVariant(list.get(wrap(index)), parsedVariants);
        return resolved != null ? resolved.id() : null;
    }

    @Override
    public void add(int index, String variant) {
        if (variant == null) return;
        ParsedUnionVariant resolved = resolveVariantById(variant, parsedVariants);
        if (resolved == null) return;
        int i = list.isEmpty() ? 0 : Math.floorMod(index, list.size() + 1);
        list.add(i, defaultElement(resolved.objectType()));
    }

    @Override
    public int size() {
        return list.size();
    }

    @Override
    public ResourcefulConfigEntry get(int index) {
        int i = wrap(index);
        Object item = list.get(i);

        ParsedUnionVariant resolved = resolveVariant(item, parsedVariants);
        if (resolved == null) {
            throw new IllegalStateException("List element " + item + " is not a registered union variant for " + field.getName());
        }

        ParsedListObjectEntry itemEntry = new ParsedListObjectEntry(field, item);
        JavaConfigParser.populateUnionEntries(item, itemEntry);
        return itemEntry;
    }

    @Override
    public void move(int from, int to) {
        Collections.swap(list, wrap(from), wrap(to));
    }

    @Override
    public void remove(int index) {
        list.remove(wrap(index));
    }

    @Override
    public void clear() {
        list.clear();
    }

    @Override
    public void add(int index) {
        add(index, parsedVariants.getFirst().id());
    }

    @Override
    public void reset() {
        list.clear();
        for (Object def : defaultList) {
            ParsedUnionVariant resolved = resolveVariant(def, parsedVariants);
            if (resolved == null) continue;

            Object item = defaultElement(resolved.objectType());
            copyFields(def, item);
            list.add(item);
        }
    }

    @Override
    public Component getTitle(int index) {
        Object item = list.get(wrap(index));

        if (item instanceof ListEntryInfoProvider provider) {
            return provider.getTitle(index);
        }

        ParsedUnionVariant resolved = resolveVariant(item, parsedVariants);
        if (resolved != null) {
            return resolved.title().toComponent();
        }

        return Component.literal("Entry #" + (index + 1));
    }

    @Override
    public Component getDescription(int index) {
        Object item = list.get(wrap(index));
        if (item instanceof ListEntryInfoProvider provider) {
            return provider.getDescription(index);
        }
        return Component.empty();
    }

    private static Map<String, TranslatableValue> toVariantMap(List<ParsedUnionVariant> parsedVariants) {
        Map<String, TranslatableValue> map = new LinkedHashMap<>(parsedVariants.size());
        for (ParsedUnionVariant parsed : parsedVariants) {
            map.put(parsed.id(), parsed.title());
        }
        return Collections.unmodifiableMap(map);
    }

    private static @Nullable ParsedUnionVariant resolveVariantById(String variantId, List<ParsedUnionVariant> parsedVariants) {
        for (ParsedUnionVariant parsed : parsedVariants) {
            if (parsed.id().equals(variantId)) {
                return parsed;
            }
        }
        return null;
    }

    private static @Nullable ParsedUnionVariant resolveVariant(Object item, List<ParsedUnionVariant> parsedVariants) {
        if (item == null) return null;
        Class<?> itemClass = item.getClass();
        for (ParsedUnionVariant parsed : parsedVariants) {
            if (parsed.objectType() == itemClass) {
                return parsed;
            }
        }
        return null;
    }

    private static Object defaultElement(Class<?> objectType) {
        try {
            return objectType.getDeclaredConstructor().newInstance();
        } catch (Exception e) {
            throw new RuntimeException("Failed to instantiate list element " + objectType, e);
        }
    }

    private static void copyFields(Object from, Object to) {
        if (from == null || to == null) return;
        for (Class<?> current = from.getClass(); current != null && current != Object.class; current = current.getSuperclass()) {
            for (Field f : current.getDeclaredFields()) {
                if (!f.isAnnotationPresent(ConfigEntry.class)) continue;
                try {
                    f.set(to, f.get(from));
                } catch (Exception ignored) {}
            }
        }
    }

    private static List<Object> snapshot(List<ParsedUnionVariant> parsedVariants, List<Object> source) {
        List<Object> snap = new ArrayList<>(source.size());
        for (Object item : source) {
            ParsedUnionVariant resolved = resolveVariant(item, parsedVariants);
            if (resolved == null) continue;

            Object copy = defaultElement(resolved.objectType());
            copyFields(item, copy);
            snap.add(copy);
        }
        return snap;
    }
}
