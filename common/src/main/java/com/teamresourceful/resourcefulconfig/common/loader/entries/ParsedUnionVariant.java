package com.teamresourceful.resourcefulconfig.common.loader.entries;

import com.teamresourceful.resourcefulconfig.api.types.options.TranslatableValue;

public record ParsedUnionVariant(
        String id,
        TranslatableValue title,
        Class<?> objectType
) {
}
