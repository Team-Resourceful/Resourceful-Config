package com.teamresourceful.resourcefulconfig.common.loader.entries;

import com.teamresourceful.resourcefulconfig.api.types.ResourcefulConfigElement;
import com.teamresourceful.resourcefulconfig.api.types.entries.ResourcefulConfigObjectEntry;
import com.teamresourceful.resourcefulconfig.api.types.info.Translatable;
import com.teamresourceful.resourcefulconfig.api.types.options.AnnotationGetter;
import com.teamresourceful.resourcefulconfig.api.types.options.EntryData;
import com.teamresourceful.resourcefulconfig.api.types.options.EntryType;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;

import java.lang.annotation.Annotation;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

public record ParsedObjectEntry(
        EntryType type,
        Field field,
        EntryData options,
        List<ResourcefulConfigElement> elements
) implements ResourcefulConfigObjectEntry {

    public ParsedObjectEntry(Field field) {
        this(EntryType.OBJECT, field, entryDataOf(field, field.getType()), new ArrayList<>());
    }

    static EntryData entryDataOf(Field field, Class<?> objectType) {
        AnnotationGetter getter = new AnnotationGetter() {
            @Override
            public <T extends Annotation> T get(Class<T> annotationClass) {
                T annotation = field.getAnnotation(annotationClass);
                return annotation != null ? annotation : objectType.getAnnotation(annotationClass);
            }
        };
        return EntryData.of(getter, objectType);
    }

    @Override
    public Object instance() {
        try {
            return field.get(null);
        } catch (IllegalAccessException e) {
            return null;
        }
    }

    @Override
    public Component getTitle(@NotNull Component fallback) {
        try {
           return Translatable.toSpeifiedComponent(field.get(null), fallback);
        } catch (Exception e) {
            return fallback;
        }
    }
}
