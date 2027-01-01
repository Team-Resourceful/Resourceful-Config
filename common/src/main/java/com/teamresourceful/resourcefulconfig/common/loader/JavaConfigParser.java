package com.teamresourceful.resourcefulconfig.common.loader;

import com.teamresourceful.resourcefulconfig.api.annotations.Category;
import com.teamresourceful.resourcefulconfig.api.annotations.Config;
import com.teamresourceful.resourcefulconfig.api.annotations.ConfigButton;
import com.teamresourceful.resourcefulconfig.api.annotations.ConfigEntry;
import com.teamresourceful.resourcefulconfig.api.annotations.ConfigObject;
import com.teamresourceful.resourcefulconfig.api.annotations.ConfigOption;
import com.teamresourceful.resourcefulconfig.api.annotations.ListUnion;
import com.teamresourceful.resourcefulconfig.api.loader.ConfigParser;
import com.teamresourceful.resourcefulconfig.api.types.ResourcefulConfig;
import com.teamresourceful.resourcefulconfig.api.types.ResourcefulConfigElement;
import com.teamresourceful.resourcefulconfig.api.types.entries.Observable;
import com.teamresourceful.resourcefulconfig.api.types.entries.ResourcefulConfigValueEntry;
import com.teamresourceful.resourcefulconfig.api.types.options.EntryType;
import com.teamresourceful.resourcefulconfig.api.types.options.TranslatableValue;
import com.teamresourceful.resourcefulconfig.common.config.ParsingUtils;
import com.teamresourceful.resourcefulconfig.common.info.ParsedInfo;
import com.teamresourceful.resourcefulconfig.common.loader.elements.ParsedButtonElement;
import com.teamresourceful.resourcefulconfig.common.loader.elements.ParsedEntryElement;
import com.teamresourceful.resourcefulconfig.common.loader.elements.ParsedListEntryElement;
import com.teamresourceful.resourcefulconfig.common.loader.elements.ParsedObjectEntryElement;
import com.teamresourceful.resourcefulconfig.common.loader.elements.ParsedSeparator;
import com.teamresourceful.resourcefulconfig.common.loader.entries.ParsedInstanceEntry;
import com.teamresourceful.resourcefulconfig.common.loader.entries.ParsedListEntry;
import com.teamresourceful.resourcefulconfig.common.loader.entries.ParsedListObjectEntry;
import com.teamresourceful.resourcefulconfig.common.loader.entries.ParsedListUnionEntry;
import com.teamresourceful.resourcefulconfig.common.loader.entries.ParsedObjectEntry;
import com.teamresourceful.resourcefulconfig.common.loader.entries.ParsedObservableEntry;
import com.teamresourceful.resourcefulconfig.common.loader.entries.ParsedUnionVariant;
import org.jetbrains.annotations.ApiStatus;

import java.lang.annotation.Annotation;
import java.lang.reflect.AnnotatedElement;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@ApiStatus.Internal
public class JavaConfigParser implements ConfigParser {

    @Override
    public int priority() {
        return Integer.MIN_VALUE;
    }

    @Override
    public ResourcefulConfig parse(Class<?> clazz) {
        Config data = assertAnnotation(clazz, Config.class);
        return populateEntries(clazz, new ParsedConfig(data, ParsedInfo.of(clazz, data.value())), data.categories());
    }

    private static <T extends ResourcefulConfig> T populateEntries(Class<?> clazz, T config, Class<?>[] categories) {
        assertValidClass(clazz);

        for (Field field : clazz.getDeclaredFields()) {
            ConfigEntry data = assertEntry(field);
            if (data != null) {
                var type = getEntryType(field);
                if (type != EntryType.LIST && field.isAnnotationPresent(ListUnion.class)) {
                    throw new IllegalArgumentException("Entry " + field.getName() + " has @ListUnion but is not a List!");
                }
                var separator = field.getAnnotation(ConfigOption.Separator.class);

                if (separator != null) {
                    config.elements().add(ParsedSeparator.of(field));
                }

                if (type == EntryType.OBJECT) {
                    Object instance = ParsingUtils.getField(field, null);
                    ParsedObjectEntry objectEntry = new ParsedObjectEntry(field);
                    populateEntries(instance, objectEntry);
                    config.elements().add(new ParsedObjectEntryElement(data.id(), objectEntry));
                } else if (type == EntryType.LIST) {
                    Class<?> objectType = getListObjectType(field);
                    if (objectType == null) {
                        throw new IllegalArgumentException("List entry " + field.getName() + " must have a generic type parameter!");
                    }
                    ListUnion union = field.getAnnotation(ListUnion.class);
                    if (union != null) {
                        List<?> listInstance = (List<?>) ParsingUtils.getField(field, null);
                        if (listInstance == null) {
                            throw new IllegalArgumentException("List union " + field.getName() + " must not be null!");
                        }
                        List<ParsedUnionVariant> variants = parseUnionVariants(field, objectType, union.value(), listInstance);
                        config.elements().add(new ParsedListEntryElement(data.id(), new ParsedListUnionEntry(field, objectType, listInstance, variants)));
                    } else {
                        boolean isObjectType = objectType.isAnnotationPresent(ConfigObject.class);
                        if (!isObjectType && !getEntryType(objectType).isAllowedInArrays()) {
                            throw new IllegalArgumentException("List entry " + field.getName() + " element type must be a @ConfigObject or a supported value type (byte, short, int, long, float, double, boolean, String, Enum)!");
                        }
                        if (isObjectType) {
                            assertListObjectElement(field.getName(), objectType, false);
                        }
                        List<?> listInstance = (List<?>) ParsingUtils.getField(field, null);
                        config.elements().add(new ParsedListEntryElement(data.id(), new ParsedListEntry(field, objectType, listInstance)));
                    }
                } else if (field.getType() == Observable.class) {
                    ParsedObservableEntry observableEntry = ParsedObservableEntry.of(type, field, null);
                    config.elements().add(new ParsedEntryElement(data.id(), observableEntry));
                    if (observableEntry.defaultValue() == null) {
                        throw new IllegalArgumentException("Entry " + field.getName() + " must not have a null default value!");
                    }
                } else {
                    ParsedInstanceEntry instanceEntry = new ParsedInstanceEntry(type, field, null);
                    config.elements().add(new ParsedEntryElement(data.id(), instanceEntry));
                    if (instanceEntry.defaultValue() == null) {
                        throw new IllegalArgumentException("Entry " + field.getName() + " must not have a null default value!");
                    }
                }
            }
            ConfigButton button = assertButton(field);
            if (button != null) {
                config.elements().add(ParsedButtonElement.of(field));
            }
        }

        for (Class<?> category : categories) {
            Category data = assertAnnotation(category, Category.class);
            config.categories().put(
                    data.value(),
                    populateEntries(
                            category,
                            new ParsedCategory(data, ParsedInfo.of(category, data.value()), config),
                            data.categories()
                    )
            );
        }

        return config;
    }

    static void populateEntries(Object instance, ParsedObjectEntry entry) {
        populateObjectEntryElements(instance, entry.elements(), false);
    }

    public static void populateEntries(Object instance, ParsedListObjectEntry entry) {
        populateObjectEntryElements(instance, entry.elements(), false);
    }

    public static void populateUnionEntries(Object instance, ParsedListObjectEntry entry) {
        populateObjectEntryElements(instance, entry.elements(), true);
    }

    private static void populateObjectEntryElements(Object instance, List<ResourcefulConfigElement> elements, boolean includeSuperclasses) {
        assertValidClass(instance.getClass());
        List<Field> fields = includeSuperclasses
                ? collectObjectFields(instance.getClass())
                : List.of(instance.getClass().getDeclaredFields());
        Set<String> seenIds = includeSuperclasses ? new HashSet<>() : null;
        for (Field field : fields) {
            ConfigEntry data = assertAccessibleEntry(instance, field);
            if (data == null) continue;
            if (seenIds != null && !seenIds.add(data.id())) {
                throw new IllegalArgumentException("Object class " + instance.getClass().getName() + " has duplicate entry id '" + data.id() + "'!");
            }
            EntryType type = getEntryType(field);
            if (type == EntryType.OBJECT) {
                throw new IllegalArgumentException("Entry " + field.getName() + " cannot be an object!");
            }
            if (type == EntryType.LIST) {
                throw new IllegalArgumentException("Entry " + field.getName() + " cannot be a list inside an object!");
            }

            var separator = field.getAnnotation(ConfigOption.Separator.class);

            if (separator != null) {
                elements.add(ParsedSeparator.of(field));
            }

            ResourcefulConfigValueEntry valueEntry;
            if (field.getType() == Observable.class) {
                valueEntry = ParsedObservableEntry.of(type, field, null);
            } else {
                valueEntry = new ParsedInstanceEntry(type, field, instance);
            }

            if (valueEntry.defaultValue() == null) {
                throw new IllegalArgumentException("Entry " + field.getName() + " must not have a null default value!");
            }
            elements.add(new ParsedEntryElement(data.id(), valueEntry));
        }
    }

    private static List<Field> collectObjectFields(Class<?> clazz) {
        List<Class<?>> hierarchy = new ArrayList<>();
        for (Class<?> current = clazz; current != null && current != Object.class; current = current.getSuperclass()) {
            hierarchy.add(current);
        }
        List<Field> fields = new ArrayList<>();
        for (int i = hierarchy.size() - 1; i >= 0; i--) {
            Class<?> current = hierarchy.get(i);
            boolean hasEntries = false;
            for (Field field : current.getDeclaredFields()) {
                if (field.isAnnotationPresent(ConfigEntry.class)) {
                    hasEntries = true;
                    break;
                }
            }
            if (hasEntries && current != clazz) {
                boolean accessible = Modifier.isPublic(current.getModifiers())
                        && (current.getEnclosingClass() == null || Modifier.isStatic(current.getModifiers()));
                if (!accessible) {
                    throw new IllegalArgumentException("Superclass " + current.getName() + " declaring @ConfigEntry fields must be public and static!");
                }
            }
            for (Field field : current.getDeclaredFields()) {
                fields.add(field);
            }
        }
        return fields;
    }

    private static void assertListObjectElement(String fieldName, Class<?> objectType, boolean strictUnion) {
        assertValidClass(objectType);
        if (strictUnion && Modifier.isAbstract(objectType.getModifiers())) {
            throw new IllegalArgumentException("List union " + fieldName + " variant class " + objectType.getSimpleName() + " cannot be abstract!");
        }
        try {
            var constructor = objectType.getDeclaredConstructor();
            if (!Modifier.isPublic(constructor.getModifiers())) {
                throw new IllegalArgumentException("List entry " + fieldName + " element class " + objectType.getSimpleName() + " must have a public no-arg constructor!");
            }
        } catch (NoSuchMethodException e) {
            throw new IllegalArgumentException("List entry " + fieldName + " element class " + objectType.getSimpleName() + " must have a public no-arg constructor!");
        }

        Object instance;
        try {
            instance = objectType.getDeclaredConstructor().newInstance();
        } catch (Exception e) {
            throw new RuntimeException("Failed to instantiate " + objectType.getSimpleName() + " for validation", e);
        }
        if (strictUnion) {
            populateObjectEntryElements(instance, new ArrayList<>(), true);
        } else {
            for (Field field : objectType.getDeclaredFields()) {
                assertAccessibleEntry(instance, field);
            }
        }
    }

    private static List<ParsedUnionVariant> parseUnionVariants(Field field, Class<?> baseType, ListUnion.Variant[] declared, List<?> listInstance) {
        if (declared.length == 0) {
            throw new IllegalArgumentException("List union " + field.getName() + " must declare at least one variant!");
        }

        List<ParsedUnionVariant> variants = new ArrayList<>(declared.length);
        Set<String> seenIds = new HashSet<>();
        Set<Class<?>> seenTypes = new HashSet<>();

        for (ListUnion.Variant variant : declared) {
            String id = variant.id();
            if (id.isBlank() || id.contains(".")) {
                throw new IllegalArgumentException("List union " + field.getName() + " has invalid variant id '" + id + "'!");
            }
            if (!seenIds.add(id)) {
                throw new IllegalArgumentException("List union " + field.getName() + " has duplicate variant id '" + id + "'!");
            }

            Class<?> variantType = variant.type();
            if (!baseType.isAssignableFrom(variantType)) {
                throw new IllegalArgumentException("List union " + field.getName() + " variant '" + id + "' type " + variantType.getName() + " is not assignable to " + baseType.getName() + "!");
            }
            if (!seenTypes.add(variantType)) {
                throw new IllegalArgumentException("List union " + field.getName() + " has duplicate variant type " + variantType.getName() + "!");
            }
            if (!variantType.isAnnotationPresent(ConfigObject.class)) {
                throw new IllegalArgumentException("List union " + field.getName() + " variant '" + id + "' class " + variantType.getName() + " must be annotated with @ConfigObject!");
            }

            assertListObjectElement(field.getName(), variantType, true);

            TranslatableValue title = new TranslatableValue(id, variant.translation());
            variants.add(new ParsedUnionVariant(id, title, variantType));
        }

        for (Object item : listInstance) {
            if (item == null) {
                throw new IllegalArgumentException("List union " + field.getName() + " must not contain null default elements!");
            }
            if (!seenTypes.contains(item.getClass())) {
                throw new IllegalArgumentException("List union " + field.getName() + " default element of type " + item.getClass().getName() + " is not a declared variant!");
            }
        }

        return variants;
    }

    private static ConfigButton assertButton(Field field) {
        ConfigButton data = field.getAnnotation(ConfigButton.class);
        if (data == null) return null;
        if (!Modifier.isPublic(field.getModifiers())) throw new IllegalArgumentException("Button " + field.getName() + " is not public!");
        if (!Modifier.isStatic(field.getModifiers())) throw new IllegalArgumentException("Button " + field.getName() + " is not static!");
        if (!Modifier.isFinal(field.getModifiers())) throw new IllegalArgumentException("Button " + field.getName() + " is not final!");
        if (field.getType() != Runnable.class) throw new IllegalArgumentException("Button " + field.getName() + " is not of type Runnable!");
        return data;
    }

    private static ConfigEntry assertEntry(Field field) {
        ConfigEntry data = assertAccessibleEntry(null, field);
        String name = field.getName();
        if (data == null) return null;
        if (!Modifier.isStatic(field.getModifiers()))
            throw new IllegalArgumentException("Entry " + name + " is not static!");
        return data;
    }

    private static Class<?> getFieldType(Object instance, Field field, EntryType entry) {
        if (entry == EntryType.LIST) return List.class;

        Class<?> type = field.getType();
        if (type == Observable.class) {
            try {
                type = ((Observable<?>) field.get(instance)).type();
            } catch (IllegalAccessException e) {
                throw new IllegalArgumentException("Entry " + field.getName() + " is not accessible!");
            }
        }

        if (type.isArray()) {
            if (!entry.isAllowedInArrays()) {
                throw new IllegalArgumentException("Entry " + field.getName() + " is an array but its type is not allowed in arrays!");
            }
            type = type.getComponentType();
        }
        return type;
    }

    private static ConfigEntry assertAccessibleEntry(Object instance, Field field) {
        ConfigEntry data = field.getAnnotation(ConfigEntry.class);
        String name = field.getName();
        if (data == null) return null;
        EntryType type = getEntryType(field);
        List<String> errors = new ArrayList<>();
        if (!Modifier.isPublic(field.getModifiers())) errors.add("Entry is not public!");
        if (type.mustBeFinal() && !Modifier.isFinal(field.getModifiers())) errors.add("Entry must be final!");
        if (!type.mustBeFinal() && Modifier.isFinal(field.getModifiers())) errors.add("Entry must not be final!");
        if (!type.test(getFieldType(instance, field, type))) errors.add("Entry has an invalid type for " + type + "!");
        if (data.id().contains(".")) errors.add(data.id() + " is an invalid id!");
        if (!errors.isEmpty()) {
            throw new IllegalArgumentException(
                    "Entry " + name + " is invalid!\n\t" + String.join("\n\t", errors) + "\n"
            );
        }
        return data;
    }

    private static <T extends Annotation> T assertAnnotation(AnnotatedElement element, Class<T> annotation) {
        T instance = element.getAnnotation(annotation);
        if (instance == null) {
            throw new IllegalArgumentException("Class " + element + " is missing required annotation " + annotation.getName());
        }
        return instance;
    }

    private static void assertValidClass(Class<?> config) {
        List<String> errors = new ArrayList<>();
        if (!Modifier.isPublic(config.getModifiers())) errors.add("Config class must be public!");
        if (config.getEnclosingClass() != null && !Modifier.isStatic(config.getModifiers())) errors.add("Inner config class must be static!");
        if (config.isEnum()) errors.add("Config class cannot be an enum!");
        if (config.isInterface()) errors.add("Config class cannot be an interface!");
        if (config.isAnnotation()) errors.add("Config class cannot be an annotation!");
        if (config.isRecord()) errors.add("Config class cannot be a record!");

        if (!errors.isEmpty()) {
            throw new IllegalArgumentException(
                    "Config class " + config.getName() + " is invalid!\n\t" + String.join("\n\t", errors) + "\n"
            );
        }
    }

    private static EntryType getEntryType(Field field) {
        Class<?> fieldType = field.getType();
        if (List.class.isAssignableFrom(fieldType)) return EntryType.LIST;
        if (fieldType == Observable.class) fieldType = ((Observable<?>) ParsingUtils.getField(field, null)).type();
        if (fieldType.isArray()) fieldType = fieldType.getComponentType();
        return getEntryType(fieldType);
    }

    private static EntryType getEntryType(Class<?> type) {
        if (type.getAnnotation(ConfigObject.class) != null) return EntryType.OBJECT;
        if (List.class.isAssignableFrom(type)) return EntryType.LIST;
        if (type == Long.TYPE || type == Long.class) return EntryType.LONG;
        if (type == Integer.TYPE || type == Integer.class) return EntryType.INTEGER;
        if (type == Short.TYPE || type == Short.class) return EntryType.SHORT;
        if (type == Byte.TYPE || type == Byte.class) return EntryType.BYTE;
        if (type == Double.TYPE || type == Double.class) return EntryType.DOUBLE;
        if (type == Float.TYPE || type == Float.class) return EntryType.FLOAT;
        if (type == Boolean.TYPE || type == Boolean.class) return EntryType.BOOLEAN;
        if (type == String.class) return EntryType.STRING;
        if (type.isEnum()) return EntryType.ENUM;
        throw new IllegalArgumentException("Entry " + type + " is not a valid type!");
    }

    private static Class<?> getListObjectType(Field field) {
        Type generic = field.getGenericType();
        if (!(generic instanceof ParameterizedType pt)) return null;
        var arguments = pt.getActualTypeArguments();
        return arguments.length == 1 && arguments[0] instanceof Class<?> clazz ? clazz : null;
    }

    public static EntryType resolveElementType(Class<?> type) {
        return getEntryType(type);
    }

    private static EntryType getValueEntryType(Class<?> type) {
        return getEntryType(type);
    }
}