package com.teamresourceful.resourcefulconfig.api.types;

import com.teamresourceful.resourcefulconfig.api.patching.ConfigPatchEvent;
import com.teamresourceful.resourcefulconfig.api.types.elements.ResourcefulConfigEntryElement;
import com.teamresourceful.resourcefulconfig.api.types.entries.ResourcefulConfigEntry;
import com.teamresourceful.resourcefulconfig.api.types.entries.ResourcefulConfigObjectEntry;
import com.teamresourceful.resourcefulconfig.api.types.info.ResourcefulConfigInfo;
import org.jetbrains.annotations.NotNull;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

public interface ResourcefulConfig {

    default int version() {
        return 0;
    }

    @NotNull
    default List<ResourcefulConfigElement> elements() {
        return List.of();
    }

    @NotNull
    LinkedHashMap<String, ResourcefulConfig> categories();

    @NotNull
    ResourcefulConfigInfo info();

    String id();

    default boolean canBulkReset() {
        return info().canBulkReset();
    }

    /**
     * Resets all entries in this config and its subcategories that allow bulk reset.
     * Does not persist changes to disk; call {@link #save()} explicitly.
     */
    default void reset() {
        reset(_ -> true);
    }

    /**
     * Resets entries in this config and its subcategories that allow bulk reset and match {@code filter}.
     * {@code filter} is evaluated against leaf entry elements only (value/list entries and
     * {@link ResourcefulConfigObjectEntry} child entries, not enclosing object entry elements).
     * Does not persist changes to disk; call {@link #save()} explicitly.
     */
    default void reset(Predicate<ResourcefulConfigElement> filter) {
        if (!canBulkReset()) return;
        for (ResourcefulConfigElement element : elements()) {
            if (!(element instanceof ResourcefulConfigEntryElement entryElement)) continue;
            ResourcefulConfigEntry entry = entryElement.entry();
            if (!entry.canBulkReset()) continue;
            if (entry instanceof ResourcefulConfigObjectEntry objectEntry) {
                objectEntry.reset(filter);
            } else if (filter.test(element)) {
                entry.reset();
            }
        }
        for (ResourcefulConfig category : categories().values()) {
            category.reset(filter);
        }
    }

    void save();

    void load(Consumer<ConfigPatchEvent> handler);

}
