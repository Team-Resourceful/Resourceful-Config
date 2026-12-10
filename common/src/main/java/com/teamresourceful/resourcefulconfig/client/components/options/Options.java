package com.teamresourceful.resourcefulconfig.client.components.options;

import com.teamresourceful.resourcefulconfig.api.annotations.ConfigOption;
import com.teamresourceful.resourcefulconfig.api.client.ResourcefulConfigUI;
import com.teamresourceful.resourcefulconfig.api.client.options.ResourcefulConfigOptionUI;
import com.teamresourceful.resourcefulconfig.api.types.ResourcefulConfigButton;
import com.teamresourceful.resourcefulconfig.api.types.ResourcefulConfigElement;
import com.teamresourceful.resourcefulconfig.api.types.elements.ResourcefulConfigEntryElement;
import com.teamresourceful.resourcefulconfig.api.types.elements.ResourcefulConfigSeparatorElement;
import com.teamresourceful.resourcefulconfig.api.types.entries.ResourcefulConfigEntry;
import com.teamresourceful.resourcefulconfig.api.types.entries.ResourcefulConfigListEntry;
import com.teamresourceful.resourcefulconfig.api.types.entries.ResourcefulConfigObjectEntry;
import com.teamresourceful.resourcefulconfig.api.types.entries.ResourcefulConfigValueEntry;
import com.teamresourceful.resourcefulconfig.api.types.options.EntryData;
import com.teamresourceful.resourcefulconfig.api.types.options.Option;
import com.teamresourceful.resourcefulconfig.client.UIConstants;
import com.teamresourceful.resourcefulconfig.client.components.ModSprites;
import com.teamresourceful.resourcefulconfig.client.components.base.CustomButton;
import com.teamresourceful.resourcefulconfig.client.components.base.SpriteButton;
import com.teamresourceful.resourcefulconfig.client.components.options.range.DecimalOptionRange;
import com.teamresourceful.resourcefulconfig.client.components.options.range.OptionRange;
import com.teamresourceful.resourcefulconfig.client.components.options.range.WholeOptionRange;
import com.teamresourceful.resourcefulconfig.client.components.options.types.BooleanOptionWidget;
import com.teamresourceful.resourcefulconfig.client.components.options.types.ColorOptionWidget;
import com.teamresourceful.resourcefulconfig.client.components.options.types.DraggableListOptionWidget;
import com.teamresourceful.resourcefulconfig.client.components.options.types.KeybindOptionWidget;
import com.teamresourceful.resourcefulconfig.client.components.options.types.ListOptionWidget;
import com.teamresourceful.resourcefulconfig.client.components.options.types.MultilineStringOptionWidget;
import com.teamresourceful.resourcefulconfig.client.components.options.types.NumberOptionWidget;
import com.teamresourceful.resourcefulconfig.client.components.options.types.ObjectOptionWidget;
import com.teamresourceful.resourcefulconfig.client.components.options.types.RangeOptionWidget;
import com.teamresourceful.resourcefulconfig.client.components.options.types.ResetableWidget;
import com.teamresourceful.resourcefulconfig.client.components.options.types.StringOptionWidget;
import com.teamresourceful.resourcefulconfig.common.utils.ModUtils;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

public final class Options {

    public static void populateOptions(OptionsListWidget widget, List<ResourcefulConfigElement> elements) {
        for (ResourcefulConfigElement element : elements) {
            if (element.isHidden()) {
                continue;
            }

            var renderer = ResourcefulConfigUI.getElementRenderer(element);
            if (renderer != null) {
                widget.add(new OptionItem(renderer.title(), renderer.description(), renderer.widgets()));
            } else {
                switch (element) {
                    case ResourcefulConfigButton button -> widget.add(new OptionItem(
                            Component.translatable(button.title()),
                            Component.translatable(button.description()),
                            List.of(new CustomButton(96, 12, Component.translatable(button.text()), button::invoke))
                    ));
                    case ResourcefulConfigEntryElement entry when entry.entry() instanceof ResourcefulConfigValueEntry value ->
                            populateValueEntry(widget, value);
                    case ResourcefulConfigEntryElement entry when entry.entry() instanceof ResourcefulConfigListEntry list ->
                            populateListEntry(widget, list);
                    case ResourcefulConfigEntryElement entry when entry.entry() instanceof ResourcefulConfigObjectEntry object ->
                            widget.add(new OptionItem(object, List.of(new ObjectOptionWidget(object))));
                    case ResourcefulConfigSeparatorElement separator -> widget.add(
                            new SeparatorItem(separator.title().toComponent(), separator.description().toComponent())
                    );
                    default -> {
                    }
                }
            }
        }
    }

    private static void populateListEntry(OptionsListWidget list, ResourcefulConfigListEntry entry) {
        var reset = SpriteButton.builder(12, 12)
                .padding(2)
                .sprite(ModSprites.RESET)
                .tooltip(UIConstants.RESET)
                .onPress(entry::reset)
                .build();

        list.add(new OptionItem(entry, List.of(new ListOptionWidget(entry), reset)));
    }

    public static List<AbstractWidget> entryWidgets(ResourcefulConfigValueEntry entry) {
        final EntryData data = entry.options();
        List<AbstractWidget> widgets = new ArrayList<>();

        switch (entry.type()) {
            case BOOLEAN -> widgets.add(new BooleanOptionWidget(entry::getBoolean, entry::setBoolean));
            case STRING -> {
                if (data.hasOption(Option.MULTILINE)) {
                    widgets.add(new MultilineStringOptionWidget(entry::getString, entry::setString));
                } else if (entry.isArray()) {
                    widgets.add(new MultilineStringOptionWidget(
                            () -> String.join("\n", (String[]) entry.getArray()),
                            s -> entry.setArray(s.split("\n"))
                    ));
                } else {
                    widgets.add(new StringOptionWidget(entry::getString, entry::setString));
                }
            }
            case ENUM -> {
                if (entry.isArray()) {
                    if (data.hasOption(Option.DRAGGABLE)) {
                        widgets.add(DraggableListOptionWidget.of(entry, data));
                    } else {
                        widgets.add(ResourcefulConfigOptionUI.select(
                                data.getOrDefaultOption(Option.SELECT, UIConstants.SELECT),
                                List.of(ModUtils.getEnumConstants(entry.objectType())),
                                () -> List.of(entry.getArray()),
                                it -> entry.setArray(it.toArray())
                        ));
                    }
                } else {
                    widgets.add(ResourcefulConfigOptionUI.dropdown(
                            Component.empty(),
                            List.of(ModUtils.getEnumConstants(entry.objectType())),
                            entry::getEnum,
                            entry::setEnum
                    ));
                }
            }
            case INTEGER -> {
                OptionRange range = WholeOptionRange.of(entry);
                if (range.hasRange() && data.hasOption(Option.SLIDER)) {
                    widgets.add(new RangeOptionWidget(range));
                } else if (data.hasOption(Option.COLOR)) {
                    ConfigOption.Color color = data.getOption(Option.COLOR);
                    widgets.add(new ColorOptionWidget(
                            color.presets(),
                            color.alpha(),
                            () -> color.alpha() ? entry.getInt() : entry.getInt() | 0xFF000000,
                            value -> {
                                value = color.alpha() ? value : value & 0x00FFFFFF;
                                entry.setInt(value);
                            }
                    ));
                    widgets.add(new StringOptionWidget(
                            () -> "#" + String.format("%06X", entry.getInt()),
                            s -> {
                                try {
                                    if (s.length() == 8 && !color.alpha()) {
                                        s = s.substring(2);
                                    }
                                    if (s.length() == 3) {
                                        s = "" + s.charAt(0) + s.charAt(0) + s.charAt(1) + s.charAt(1) + s.charAt(2) + s.charAt(2);
                                    }
                                    entry.setInt(Long.decode(s).intValue());
                                    return true;
                                } catch (NumberFormatException e) {
                                    return false;
                                }
                            },
                            false
                    ));
                } else if (data.hasOption(Option.KEYBIND)) {
                    widgets.add(KeybindOptionWidget.forLegacy(entry::getInt, entry::setInt));
                } else {
                    widgets.add(new NumberOptionWidget<>(
                            entry::getInt, entry::setInt,
                            parseNumber(data, Integer::parseInt),
                            NumberOptionWidget.INTEGER_FILTER
                    ));
                }
            }
            case BYTE, SHORT, LONG -> {
                OptionRange range = WholeOptionRange.of(entry);
                if (range.hasRange() && data.hasOption(Option.SLIDER)) {
                    widgets.add(new RangeOptionWidget(range));
                } else {
                    widgets.add(switch (entry.type()) {
                        case BYTE -> new NumberOptionWidget<>(
                                entry::getByte,
                                entry::setByte,
                                parseNumber(data, Byte::parseByte),
                                NumberOptionWidget.INTEGER_FILTER);
                        case SHORT -> new NumberOptionWidget<>(
                                entry::getShort,
                                entry::setShort,
                                parseNumber(data, Short::parseShort),
                                NumberOptionWidget.INTEGER_FILTER);
                        case LONG -> new NumberOptionWidget<>(
                                entry::getLong,
                                entry::setLong,
                                parseNumber(data, Long::parseLong),
                                NumberOptionWidget.INTEGER_FILTER);
                        default -> throw new IllegalStateException("Unexpected value: " + entry.type());
                    });
                }
            }
            case FLOAT, DOUBLE -> {
                OptionRange range = DecimalOptionRange.of(entry);
                if (range.hasRange() && data.hasOption(Option.SLIDER)) {
                    widgets.add(new RangeOptionWidget(range));
                } else {
                    widgets.add(switch (entry.type()) {
                        case FLOAT -> new NumberOptionWidget<>(
                                entry::getFloat,
                                entry::setFloat,
                                Float::parseFloat,
                                NumberOptionWidget.DECIMAL_FILTER);
                        case DOUBLE -> new NumberOptionWidget<>(
                                entry::getDouble,
                                entry::setDouble,
                                Double::parseDouble,
                                NumberOptionWidget.DECIMAL_FILTER);
                        default -> throw new IllegalStateException("Unexpected value: " + entry.type());
                    });
                }
            }
            case OBJECT -> throw new IllegalStateException("Unexpected value: " + entry.type());
        }

        return widgets;
    }

    private static void populateValueEntry(OptionsListWidget list, ResourcefulConfigValueEntry entry) {
        List<AbstractWidget> widgets = new ArrayList<>(entryWidgets(entry));

        var reset = SpriteButton.builder(12, 12)
                .padding(2)
                .sprite(ModSprites.RESET)
                .tooltip(UIConstants.RESET)
                .onPress(resetValue(entry, widgets))
                .build();

        widgets.add(reset);
        list.add(new OptionItem(entry, widgets));
    }

    private static Runnable resetValue(ResourcefulConfigEntry entry, List<AbstractWidget> widgets) {
        return () -> {
            entry.reset();
            for (AbstractWidget widget : widgets) {
                if (widget instanceof ResetableWidget resetable) {
                    resetable.reset();
                }
            }
        };
    }

    private static <T extends Number> Function<String, T> parseNumber(EntryData options, Function<String, T> parser) {
        return s -> {
            T value = parser.apply(s);
            if (options.hasOption(Option.RANGE)) {
                ConfigOption.Range range = options.getOption(Option.RANGE);
                if (value.doubleValue() < range.min()) {
                    throw new NumberFormatException();
                } else if (value.doubleValue() > range.max()) {
                    throw new NumberFormatException();
                }
            }
            return value;
        };
    }
}