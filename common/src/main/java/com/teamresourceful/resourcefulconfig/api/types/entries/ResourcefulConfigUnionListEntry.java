package com.teamresourceful.resourcefulconfig.api.types.entries;

import com.teamresourceful.resourcefulconfig.api.types.options.TranslatableValue;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

public interface ResourcefulConfigUnionListEntry extends ResourcefulConfigListEntry {

    Map<String, TranslatableValue> variants();

    @Nullable String variant(int index);

    void add(int index, String variant);

    default void add(String variant) {
        this.add(this.size(), variant);
    }
}
