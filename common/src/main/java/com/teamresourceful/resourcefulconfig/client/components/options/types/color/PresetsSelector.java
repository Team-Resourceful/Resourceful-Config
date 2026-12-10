package com.teamresourceful.resourcefulconfig.client.components.options.types.color;

import com.mojang.blaze3d.platform.InputConstants;
import com.teamresourceful.resourcefulconfig.client.UIConstants;
import com.teamresourceful.resourcefulconfig.client.components.ModSprites;
import com.teamresourceful.resourcefulconfig.client.components.base.BaseWidget;
import com.teamresourceful.resourcefulconfig.client.components.options.types.ColorOptionWidget;
import com.teamresourceful.resourcefulconfig.client.utils.State;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;

public class PresetsSelector extends BaseWidget {

    private static final List<HsbColor> MINECRAFT_COLORS = List.of(
            HsbColor.fromRgb(0xFFff5555), HsbColor.fromRgb(0xFFffaa00),
            HsbColor.fromRgb(0xFFffff55), HsbColor.fromRgb(0xFF55ff55),
            HsbColor.fromRgb(0x55ffff), HsbColor.fromRgb(0xFF5555ff),
            HsbColor.fromRgb(0xFFff55ff), HsbColor.fromRgb(0xFFffffff),
            HsbColor.fromRgb(0xFFaaaaaa), HsbColor.fromRgb(0xFFaa0000),
            HsbColor.fromRgb(0xFF00aa00), HsbColor.fromRgb(0xFF00aaaa),
            HsbColor.fromRgb(0xFF0000aa), HsbColor.fromRgb(0xFFaa00aa),
            HsbColor.fromRgb(0xFF555555), HsbColor.fromRgb(0xFF000000)
    );

    private final int[] presets;
    private final State<ColorOptionWidget.PresetType> type;
    private final HsbState state;
    private final boolean withAlpha;

    private Collection<HsbColor> colors = new ArrayList<>();
    private ColorOptionWidget.PresetType lastType;

    public PresetsSelector(int width, int[] presets, State<ColorOptionWidget.PresetType> type, HsbState state, boolean withAlpha) {
        super(width, (width / 8 * 2) + 4);
        this.presets = presets;
        this.type = type;
        this.state = state;
        this.withAlpha = withAlpha;
        this.getColors();
    }

    private Collection<HsbColor> getColors() {
        if (this.lastType != this.type.get()) {
            this.colors = switch (this.type.get()) {
                case DEFAULTS -> {
                    List<HsbColor> colors = new ArrayList<>();
                    for (int preset : this.presets) {
                        int color = withAlpha ? preset : preset | 0xFF000000;
                        colors.add(HsbColor.fromRgb(color));
                    }
                    yield colors;
                }
                case RECENTS -> RecentColorStorage.getRecentColors(this.withAlpha);
                case MC_COLORS -> MINECRAFT_COLORS;
            };
            this.lastType = this.type.get();
        }
        return this.colors;
    }

    @Override
    protected void extractWidgetRenderState(@NotNull GuiGraphicsExtractor graphics) {
        graphics.blitSprite(GuiPipeline.TEXTURED, ModSprites.ACCENT, this.getX(), this.getY(), this.getWidth(), this.getHeight());
        graphics.blitSprite(GuiPipeline.TEXTURED, ModSprites.BUTTON, this.getX() + 1, this.getX() + 1, this.getWidth() - 2, this.getHeight() - 2);

        int mouseX = graphics.mouseX();
        int mouseY = graphics.mouseY();

        int size = (this.getWidth() - 18) / 8;

        int i = 0;
        for (HsbColor color : getColors()) {
            if (i >= 16) break; // Only render the first 16 colors 2x8 grid
            int j = i % 8;
            int k = i / 8;
            int x = this.getX() + 3 + (j * size) + (2 * j);
            int y = this.getY() + 3 + (k * size) + (2 * k);
            int rgba = color.toRgba();
            graphics.fill(x, y, x + size, y + size, rgba);
            graphics.outline(x, y, size, size, 0xFFDDDDDD);
            if (mouseX >= x && mouseX <= x + size && mouseY >= y && mouseY <= y + size) {
                graphics.outline(x, y, size, size, 0xFF000000);
                Screen screen = Minecraft.getInstance().gui.screen();
                if (screen != null) {
                    if (!withAlpha) rgba &= 0x00FFFFFF;


                    var text = UIConstants.PRESET_SELECTOR_OPEN.withColor(rgba | 0xFF000000)
                            .append(UIConstants.argComponent(UIConstants.PRESET_SELECTOR, String.format(Locale.ROOT, "#%06X", rgba)).withColor(0xFFFFFFFF))
                            .append(UIConstants.PRESET_SELECTOR_CLOSE.withColor(rgba | 0xFF000000));

                    graphics.setTooltipForNextFrame(text, mouseX, mouseY);
                }

                this.applyCursor(graphics);
            }
            i++;
        }
    }

    @Override
    public boolean mouseClicked(@NotNull MouseButtonEvent event, boolean bl) {
        if (event.input() != InputConstants.MOUSE_BUTTON_LEFT) return false;
        int size = (this.getWidth() - 18) / 8;
        int i = 0;
        for (HsbColor color : getColors()) {
            if (i >= 16) break;
            int j = i % 8;
            int k = i / 8;
            int x = this.getX() + 3 + (j * size) + (2 * j);
            int y = this.getY() + 3 + (k * size) + (2 * k);
            if (event.x() >= x && event.x() <= x + size && event.y() >= y && event.y() <= y + size) {
                RecentColorStorage.add(this.state.get());
                this.lastType = null;
                this.state.set(color);
                return true;
            }
            i++;
        }
        return false;
    }
}
