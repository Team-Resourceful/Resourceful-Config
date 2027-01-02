package com.teamresourceful.resourcefulconfig.api.types.entries;

import com.teamresourceful.resourcefulconfig.api.types.options.EntryData;
import com.teamresourceful.resourcefulconfig.api.types.options.EntryType;
import com.teamresourceful.resourcefulconfig.api.types.options.Option;

public interface ResourcefulConfigEntry {

    EntryType type();

    EntryData options();

    default boolean canBulkReset() {
        return !options().hasOption(Option.NO_RESET);
    }

    void reset();
}
