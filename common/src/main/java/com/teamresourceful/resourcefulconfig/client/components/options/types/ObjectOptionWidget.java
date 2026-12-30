package com.teamresourceful.resourcefulconfig.client.components.options.types;

import com.teamresourceful.resourcefulconfig.api.types.entries.ResourcefulConfigObjectEntry;
import com.teamresourceful.resourcefulconfig.client.UIConstants;
import com.teamresourceful.resourcefulconfig.client.components.ModSprites;
import com.teamresourceful.resourcefulconfig.client.components.base.BaseWidget;
import com.teamresourceful.resourcefulconfig.client.components.options.Options;
import com.teamresourceful.resourcefulconfig.client.components.options.OptionsListWidget;
import com.teamresourceful.resourcefulconfig.client.screens.base.ModalOverlay;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.input.MouseButtonEvent;
import org.jetbrains.annotations.NotNull;

public class ObjectOptionWidget extends BaseWidget {

    private static final int WIDTH = 100;
    private static final int SIZE = 12;
    private static final int SPACING = 4;
    private static final int PADDING = 2;

    private final ResourcefulConfigObjectEntry entry;

    public ObjectOptionWidget(ResourcefulConfigObjectEntry entry) {
        super(WIDTH, 16);

        this.entry = entry;
    }

    @Override
    protected void extractWidgetRenderState(@NotNull GuiGraphicsExtractor graphics) {
        graphics.blitSprite(GuiPipeline.TEXTURED, ModSprites.ofButton(this.isHovered()), getX(), getY(), getWidth(), getHeight());

        int contentWidth = font.width(UIConstants.EDIT) + SPACING + SIZE;

        graphics.blitSprite(
                GuiPipeline.TEXTURED,
                ModSprites.EDIT,
                getX() + (getWidth() - contentWidth) / 2, getY() + PADDING,
                SIZE, SIZE
        );
        graphics.text(
                font, UIConstants.EDIT,
                getX() + (getWidth() - contentWidth) / 2 + SIZE + SPACING,
                getY() + (getHeight() - font.lineHeight) / 2 + 1,
                UIConstants.TEXT_TITLE
        );

        this.applyCursor(graphics);
    }

    @Override
    public void onClick(@NotNull MouseButtonEvent event, boolean bl) {
        new ObjectEditOverlay(this.entry).open();
    }

    private static class ObjectEditOverlay extends ModalOverlay {

        private final ResourcefulConfigObjectEntry entry;
        private OptionsListWidget optionsList = null;

        protected ObjectEditOverlay(ResourcefulConfigObjectEntry entry) {
            super();
            this.entry = entry;

            this.title = entry.getTitle(UIConstants.EDIT_OBJECT);
        }

        @Override
        protected void rebuildWidgets() {
            OptionsListWidget oldList = this.optionsList;
            super.rebuildWidgets();
            this.optionsList.update(oldList);
        }

        @Override
        protected void init() {
            super.init();

            this.optionsList = addRenderableWidget(new OptionsListWidget(this.contentWidth, this.contentHeight));
            this.optionsList.setPosition(this.left, this.top);
            Options.populateOptions(this.optionsList, this.entry.elements());
        }
    }
}
