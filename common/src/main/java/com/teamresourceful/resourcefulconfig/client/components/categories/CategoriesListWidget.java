package com.teamresourceful.resourcefulconfig.client.components.categories;

import com.teamresourceful.resourcefulconfig.client.components.ModSprites;
import com.teamresourceful.resourcefulconfig.client.components.base.ListWidget;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import org.jetbrains.annotations.NotNull;

public class CategoriesListWidget extends ListWidget {

    public CategoriesListWidget(int width, int height) {
        super(0, 0, width, height);
    }

    @Override
    public void extractWidgetRenderState(@NotNull GuiGraphicsExtractor graphics) {
        graphics.blitSprite(GuiPipeline.TEXTURED, ModSprites.CONTAINER, getX(), getY(), getWidth(), getHeight());
        super.extractWidgetRenderState(graphics);
    }
}
