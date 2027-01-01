package com.teamresourceful.resourcefulconfig.client;

import com.teamresourceful.resourcefulconfig.api.types.entries.ResourcefulConfigEntry;
import com.teamresourceful.resourcefulconfig.api.types.entries.ResourcefulConfigListEntry;
import com.teamresourceful.resourcefulconfig.api.types.entries.ResourcefulConfigObjectEntry;
import com.teamresourceful.resourcefulconfig.api.types.entries.ResourcefulConfigUnionListEntry;
import com.teamresourceful.resourcefulconfig.api.types.entries.ResourcefulConfigValueEntry;
import com.teamresourceful.resourcefulconfig.api.types.options.TranslatableValue;
import com.teamresourceful.resourcefulconfig.client.components.ModSprites;
import com.teamresourceful.resourcefulconfig.client.components.base.SpriteButton;
import com.teamresourceful.resourcefulconfig.client.components.options.OptionItem;
import com.teamresourceful.resourcefulconfig.client.components.options.Options;
import com.teamresourceful.resourcefulconfig.client.components.options.OptionsListWidget;
import com.teamresourceful.resourcefulconfig.client.components.options.types.DropdownWidget;
import com.teamresourceful.resourcefulconfig.client.components.options.types.ObjectOptionWidget;
import com.teamresourceful.resourcefulconfig.client.screens.base.CloseableScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.util.StringRepresentable;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

@ApiStatus.Internal
public class ListScreen extends Screen implements CloseableScreen {

    private final Screen parent;
    private final ResourcefulConfigListEntry entry;
    private OptionsListWidget optionsList = null;

    public ListScreen(Screen parent, ResourcefulConfigListEntry entry) {
        super(CommonComponents.EMPTY);
        this.parent = parent;
        this.entry = entry;
    }

    @Override
    protected void rebuildWidgets() {
        OptionsListWidget oldList = this.optionsList;
        super.rebuildWidgets();
        this.optionsList.update(oldList);
    }

    @Override
    protected void init() {
        int contentWidth = this.width - UIConstants.PAGE_PADDING * 2;
        int headerHeight = 12 + UIConstants.PAGE_PADDING * 2;

        this.optionsList = addRenderableWidget(
                new OptionsListWidget(contentWidth, this.height - headerHeight - UIConstants.PAGE_PADDING)
        );
        this.optionsList.setPosition(UIConstants.PAGE_PADDING, headerHeight);

        for (int i = 0; i < entry.size(); i++) {
            final int index = i;
            ResourcefulConfigEntry itemEntry = entry.get(index);

            List<AbstractWidget> widgets = new ArrayList<>();

            if (itemEntry instanceof ResourcefulConfigObjectEntry objectEntry) {
                widgets.add(new ObjectOptionWidget(objectEntry));
            } else if (itemEntry instanceof ResourcefulConfigValueEntry valueEntry) {
                widgets.addAll(Options.entryWidgets(valueEntry));
            }

            widgets.add(SpriteButton.builder(12, 12)
                    .padding(2)
                    .sprite(ModSprites.CHEVRON_UP)
                    .tooltip(UIConstants.MOVE_UP)
                    .disabled(index == 0)
                    .onPress(() -> {
                        if (index > 0) {
                            entry.move(index, index - 1);
                            rebuildWidgets();
                        }
                    })
                    .build());
            widgets.add(SpriteButton.builder(12, 12)
                    .padding(2)
                    .sprite(ModSprites.CHEVRON_DOWN)
                    .tooltip(UIConstants.MOVE_DOWN)
                    .disabled(index == entry.size() - 1)
                    .onPress(() -> {
                        if (index < entry.size() - 1) {
                            entry.move(index, index + 1);
                            rebuildWidgets();
                        }
                    })
                    .build());
            widgets.add(SpriteButton.builder(12, 12)
                    .padding(2)
                    .sprite(ModSprites.RESET)
                    .tooltip(UIConstants.RESET)
                    .onPress(() -> {
                        if (entry instanceof ResourcefulConfigUnionListEntry unionEntry) {
                            var variant = unionEntry.variant(index);
                            unionEntry.remove(index);
                            if (variant != null) {
                                unionEntry.add(index, variant);
                            } else {
                                unionEntry.add(index);
                            }
                        } else {
                            entry.remove(index);
                            entry.add(index);
                        }
                        rebuildWidgets();
                    })
                    .build());
            widgets.add(SpriteButton.builder(12, 12)
                    .padding(2)
                    .sprite(ModSprites.DELETE)
                    .tooltip(UIConstants.REMOVE_ITEM)
                    .onPress(() -> {
                        entry.remove(index);
                        rebuildWidgets();
                    })
                    .build());

            this.optionsList.add(new OptionItem(
                    entry.getTitle(index),
                    entry.getDescription(index),
                    widgets
            ));
        }

        addRenderableWidget(SpriteButton.builder(12, 12)
                .padding(2)
                .sprite(ModSprites.CHEVRON_LEFT)
                .onPress(this::onClose)
                .tooltip(UIConstants.BACK)
                .build()
        ).setPosition(UIConstants.PAGE_PADDING, UIConstants.PAGE_PADDING);

        var title = entry.options().title().toComponent().withColor(UIConstants.TEXT_TITLE);
        addRenderableWidget(new StringWidget(title, font))
                .setPosition((this.width - font.width(title)) / 2, UIConstants.PAGE_PADDING + 5);

        if (entry instanceof ResourcefulConfigUnionListEntry unionEntry) {
            List<VariantOption> options = unionEntry.variants().entrySet().stream()
                    .map(it -> new VariantOption(it.getKey(), it.getValue()))
                    .toList();
            addRenderableWidget(new DropdownWidget<>(
                    UIConstants.ADD_ITEM,
                    options,
                    () -> null,
                    option -> unionEntry.add(option.id())
            )).setPosition(this.width - 80 - UIConstants.PAGE_PADDING, UIConstants.PAGE_PADDING);
        } else {
            addRenderableWidget(SpriteButton.builder(12, 12)
                    .padding(2)
                    .sprite(ModSprites.ADD)
                    .onPress(() -> {
                        entry.add();
                        rebuildWidgets();
                    })
                    .tooltip(UIConstants.ADD_ITEM_TOOLTIP)
                    .build()
            ).setPosition(this.width - 16 - UIConstants.PAGE_PADDING, UIConstants.PAGE_PADDING);
        }
    }

    @Override
    public void extractBackground(@NotNull GuiGraphicsExtractor graphics) {
        graphics.fill(0, 0, this.width, this.height, UIConstants.BACKGROUND);
    }

    @Override
    public boolean mouseClicked(@NotNull MouseButtonEvent event, boolean bl) {
        if (this.getChildAt(event.x(), event.y()).isEmpty()) {
            setFocused(null);
            return false;
        }
        return super.mouseClicked(event, bl);
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().gui.setScreen(parent);
    }

    @Override
    public void onClosed(@Nullable Screen screen) {
    }

    private record VariantOption(String id, TranslatableValue title) implements StringRepresentable {

        @Override
        public @NotNull String getSerializedName() {
            return this.title.toLocalizedString();
        }
    }
}
