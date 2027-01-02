package com.teamresourceful.resourcefulconfig.common.info;

import com.teamresourceful.resourcefulconfig.api.annotations.ConfigInfo;
import com.teamresourceful.resourcefulconfig.api.annotations.ConfigOption;
import com.teamresourceful.resourcefulconfig.api.types.info.ResourcefulConfigColor;
import com.teamresourceful.resourcefulconfig.api.types.info.ResourcefulConfigInfo;
import com.teamresourceful.resourcefulconfig.api.types.info.ResourcefulConfigInfoButton;
import com.teamresourceful.resourcefulconfig.api.types.info.ResourcefulConfigLink;
import com.teamresourceful.resourcefulconfig.api.types.options.TranslatableValue;

public record ParsedInfo(
        TranslatableValue title,
        TranslatableValue description,
        String icon,
        ResourcefulConfigColor color,
        ResourcefulConfigLink[] links,
        boolean isHidden,
        boolean canBulkReset
) implements ResourcefulConfigInfo {

    public static final ResourcefulConfigInfo EMPTY = ParsedInfo.of("", ParsedColor.DEFAULT, false, true);

    public ParsedInfo(
            TranslatableValue title,
            TranslatableValue description,
            String icon,
            ResourcefulConfigColor color,
            ResourcefulConfigLink[] links,
            boolean isHidden
    ) {
        this(title, description, icon, color, links, isHidden, true);
    }

    public static ResourcefulConfigInfo of(Class<?> clazz, String id) {
        ResourcefulConfigColor color = color(clazz);

        ConfigInfo info = clazz.getAnnotation(ConfigInfo.class);
        boolean hidden = clazz.getAnnotation(ConfigOption.Hidden.class) != null;
        boolean canBulkReset = !clazz.isAnnotationPresent(ConfigOption.NoReset.class);
        if (info == null) {
            ResourcefulConfigInfo providerInfo = ConfigInfoLoader.load(clazz, id);
            if (providerInfo != null) {
                return !canBulkReset && providerInfo.canBulkReset()
                        ? new NoResetInfo(providerInfo)
                        : providerInfo;
            }
            return of(id, color, hidden, canBulkReset);
        }
        TranslatableValue title = new TranslatableValue(info.title(), info.titleTranslation());
        TranslatableValue description = new TranslatableValue(info.description(), info.descriptionTranslation());
        String icon = info.icon();
        ResourcefulConfigLink[] links = new ResourcefulConfigLink[info.links().length];
        for (int i = 0; i < info.links().length; i++) {
            links[i] = ParsedLink.of(info.links()[i]);
        }
        return new ParsedInfo(title, description, icon, color, links, hidden, canBulkReset);
    }

    private static ResourcefulConfigColor color(Class<?> clazz) {
        ResourcefulConfigColor color = ParsedColor.of(clazz);
        if (color == null) color = ParsedGradient.of(clazz);
        if (color == null) color = ParsedColor.DEFAULT;
        return color;
    }

    private static ResourcefulConfigInfo of(String id, ResourcefulConfigColor color, boolean hidden, boolean canBulkReset) {
        return new ParsedInfo(new TranslatableValue(id), TranslatableValue.EMPTY, "box", color, new ResourcefulConfigLink[0], hidden, canBulkReset);
    }

    private record NoResetInfo(ResourcefulConfigInfo delegate) implements ResourcefulConfigInfo {
        @Override
        public TranslatableValue title() {
            return this.delegate.title();
        }

        @Override
        public TranslatableValue description() {
            return this.delegate.description();
        }

        @Override
        public String icon() {
            return this.delegate.icon();
        }

        @Override
        public ResourcefulConfigColor color() {
            return this.delegate.color();
        }

        @Override
        public ResourcefulConfigLink[] links() {
            return this.delegate.links();
        }

        @Override
        public ResourcefulConfigInfoButton[] buttons() {
            return this.delegate.buttons();
        }

        @Override
        public boolean isHidden() {
            return this.delegate.isHidden();
        }

        @Override
        public boolean canBulkReset() {
            return false;
        }
    }

}
