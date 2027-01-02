package com.teamresourceful.resourcefulconfig.api.types.entries;

import com.teamresourceful.resourcefulconfig.api.types.ResourcefulConfigElement;
import com.teamresourceful.resourcefulconfig.api.types.elements.ResourcefulConfigEntryElement;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.function.Predicate;

public interface ResourcefulConfigObjectEntry extends ResourcefulConfigEntry {

    @NotNull
    default List<ResourcefulConfigElement> elements() {
        return List.of();
    }

    default Object instance() {
        return null;
    }

    default Component getTitle(@NotNull Component fallback) {
        return fallback;
    }

    @Override
    default void reset() {
        reset(_ -> true);
    }

    /**
     * Resets all child entries allowed for bulk reset that satisfy {@code filter}.
     * Does not persist changes to disk.
     */
    default void reset(Predicate<ResourcefulConfigElement> filter) {
        for (ResourcefulConfigElement element : elements()) {
            if (!(element instanceof ResourcefulConfigEntryElement entryElement)) continue;
            ResourcefulConfigEntry entry = entryElement.entry();
            if (!entry.canBulkReset()) continue;
            if (entry instanceof ResourcefulConfigObjectEntry nested) {
                nested.reset(filter);
            } else if (filter.test(element)) {
                entry.reset();
            }
        }
    }

}
